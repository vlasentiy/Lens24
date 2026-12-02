#!/usr/bin/env python3
"""
Convert Lens24 Caffe .caffemodel weights to FP16 for accuracy / size experiments.

Modes:
  roundtrip  FP32 -> FP16 -> FP32 in BlobProto field 5 (standard float blobs).
             No native code changes; APK size unchanged. Use this to validate scan accuracy.
  packed     Weights stored as raw FP16 in BlobProto field 8 (unknown to stock proto);
             field 5 cleared. Requires the blob.cpp FP16 loader patch in this repo.

Usage:
  python3 scripts/quantize_caffemodel_fp16.py --mode roundtrip \\
      sdk/src/main/assets/data/model --in-place

  python3 scripts/quantize_caffemodel_fp16.py --mode packed \\
      sdk/src/main/assets/data/model -o /tmp/models-fp16-packed

Then gzip outputs as .caffemodel.gz (same as shipping layout) or use --gzip.
"""

from __future__ import annotations

import argparse
import gzip
import shutil
import struct
import sys
from pathlib import Path
from typing import List, Tuple

# Protobuf wire types
WT_VARINT = 0
WT_64 = 1
WT_LEN = 2
WT_32 = 5
WT_START_GROUP = 3
WT_END_GROUP = 4

BLOB_DATA_FIELD = 5
BLOB_FP16_FIELD = 8


def read_varint(data: bytes, pos: int) -> Tuple[int, int]:
    result = 0
    shift = 0
    while pos < len(data):
        b = data[pos]
        pos += 1
        result |= (b & 0x7F) << shift
        if not (b & 0x80):
            return result, pos
        shift += 7
        if shift > 63:
            raise ValueError("varint too long")
    raise ValueError("truncated varint")


def write_varint(value: int) -> bytes:
    out = bytearray()
    while True:
        to_write = value & 0x7F
        value >>= 7
        if value:
            out.append(to_write | 0x80)
        else:
            out.append(to_write)
            break
    return bytes(out)


def write_field(field_num: int, wire: int, payload: bytes) -> bytes:
    tag = (field_num << 3) | wire
    return write_varint(tag) + write_varint(len(payload)) + payload


def parse_fields(data: bytes) -> List[Tuple[int, int, bytes]]:
    """Return list of (field_num, wire_type, payload)."""
    fields: List[Tuple[int, int, bytes]] = []
    pos = 0
    while pos < len(data):
        tag, pos = read_varint(data, pos)
        field_num = tag >> 3
        wire = tag & 7
        if wire == WT_VARINT:
            _, pos = read_varint(data, pos)
            fields.append((field_num, wire, b""))
        elif wire == WT_64:
            pos += 8
            fields.append((field_num, wire, b""))
        elif wire == WT_LEN:
            length, pos = read_varint(data, pos)
            payload = data[pos : pos + length]
            pos += length
            fields.append((field_num, wire, payload))
        elif wire in (WT_32, WT_64):
            width = 4 if wire == WT_32 else 8
            fields.append((field_num, wire, data[pos : pos + width]))
            pos += width
        else:
            raise ValueError(f"unsupported wire type {wire} at offset {pos}")
    return fields


def unpack_floats(packed: bytes) -> List[float]:
    if len(packed) % 4 != 0:
        raise ValueError(f"packed float length {len(packed)} not multiple of 4")
    return list(struct.unpack(f"<{len(packed) // 4}f", packed))


def pack_floats(values: List[float]) -> bytes:
    return struct.pack(f"<{len(values)}f", *values)


def float_to_fp16_bits(value: float) -> int:
    f32 = struct.unpack("<I", struct.pack("<f", value))[0]
    sign = (f32 >> 31) & 1
    exp = (f32 >> 23) & 0xFF
    frac = f32 & 0x7FFFFF
    if exp == 255:
        return (sign << 15) | 0x7C00 | (frac != 0) << 10
    if exp == 0 and frac == 0:
        return sign << 15
    # renormalize to fp32 implicit 1
    f = frac | 0x800000
    exp = exp - 127 + 15
    if exp >= 31:
        return (sign << 15) | 0x7C00
    if exp <= 0:
        if exp < -10:
            return sign << 15
        f >>= 1 - exp
        exp = 0
        return (sign << 15) | (f >> 13)
    return (sign << 15) | (exp << 10) | ((f >> 13) & 0x3FF)


def fp16_bits_to_float(bits: int) -> float:
    sign = (bits >> 15) & 1
    exp = (bits >> 10) & 0x1F
    frac = bits & 0x3FF
    if exp == 0:
        if frac == 0:
            return -0.0 if sign else 0.0
        val = frac / 1024.0 * (2.0 ** -14)
        return -val if sign else val
    if exp == 31:
        return float("-inf") if sign and frac == 0 else (float("inf") if frac == 0 else float("nan"))
    val = (1.0 + frac / 1024.0) * (2.0 ** (exp - 15))
    return -val if sign else val


def floats_to_fp16_bytes(values: List[float]) -> bytes:
    return struct.pack(f"<{len(values)}H", *[float_to_fp16_bits(v) for v in values])


def fp16_bytes_to_floats(raw: bytes) -> List[float]:
    if len(raw) % 2 != 0:
        raise ValueError("fp16 blob length must be even")
    bits = struct.unpack(f"<{len(raw) // 2}H", raw)
    return [fp16_bits_to_float(b) for b in bits]


def transform_blob_proto(data: bytes, mode: str) -> Tuple[bytes, int, int]:
    tensors = 0
    weights = 0
    out = bytearray()
    raw_fields = []
    p = 0
    while p < len(data):
        tag, p = read_varint(data, p)
        field_num = tag >> 3
        wire = tag & 7
        if wire == WT_VARINT:
            val, p = read_varint(data, p)
            raw_fields.append((field_num, wire, val))
        elif wire == WT_LEN:
            ln, p = read_varint(data, p)
            raw_fields.append((field_num, wire, data[p : p + ln]))
            p += ln
        elif wire == WT_32:
            raw_fields.append((field_num, wire, data[p : p + 4]))
            p += 4
        elif wire == WT_64:
            raw_fields.append((field_num, wire, data[p : p + 8]))
            p += 8
        else:
            raise ValueError(f"unsupported wire {wire}")

    for field_num, wire, payload in raw_fields:
        if wire == WT_LEN and field_num == BLOB_DATA_FIELD:
            if len(payload) >= 4 and len(payload) % 4 == 0:
                floats = unpack_floats(payload)
                if len(floats) > 0:
                    tensors += 1
                    weights += len(floats)
                    if mode == "roundtrip":
                        payload = pack_floats(
                            [
                                fp16_bits_to_float(float_to_fp16_bits(v))
                                for v in floats
                            ]
                        )
                        out += write_field(BLOB_DATA_FIELD, WT_LEN, payload)
                        continue
                    out += write_field(
                        BLOB_FP16_FIELD, WT_LEN, floats_to_fp16_bytes(floats)
                    )
                    continue
        if wire == WT_LEN and field_num == BLOB_FP16_FIELD and mode == "packed":
            continue
        if wire == WT_VARINT:
            out += write_varint((field_num << 3) | WT_VARINT) + write_varint(payload)
        elif wire == WT_LEN:
            out += write_field(field_num, WT_LEN, payload)
        elif wire == WT_32:
            out += write_varint((field_num << 3) | WT_32) + payload
        elif wire == WT_64:
            out += write_varint((field_num << 3) | WT_64) + payload
    return bytes(out), tensors, weights


def transform_layer_parameter(data: bytes, mode: str) -> Tuple[bytes, int, int]:
    tensors = weights = 0
    out = bytearray()
    p = 0
    while p < len(data):
        tag, p = read_varint(data, p)
        field_num = tag >> 3
        wire = tag & 7
        if wire == WT_VARINT:
            val, p = read_varint(data, p)
            out += write_varint(tag) + write_varint(val)
        elif wire == WT_LEN:
            ln, p = read_varint(data, p)
            chunk = data[p : p + ln]
            p += ln
            if field_num == 7:
                chunk, t, w = transform_blob_proto(chunk, mode)
                tensors += t
                weights += w
            out += write_field(field_num, WT_LEN, chunk)
        elif wire == WT_32:
            out += write_varint(tag) + data[p : p + 4]
            p += 4
        elif wire == WT_64:
            out += write_varint(tag) + data[p : p + 8]
            p += 8
    return bytes(out), tensors, weights


def transform_v1_layer(data: bytes, mode: str) -> Tuple[bytes, int, int]:
    tensors = weights = 0
    out = bytearray()
    p = 0
    while p < len(data):
        tag, p = read_varint(data, p)
        field_num = tag >> 3
        wire = tag & 7
        if wire == WT_VARINT:
            val, p = read_varint(data, p)
            out += write_varint(tag) + write_varint(val)
        elif wire == WT_LEN:
            ln, p = read_varint(data, p)
            chunk = data[p : p + ln]
            p += ln
            if field_num == 6:
                chunk, t, w = transform_blob_proto(chunk, mode)
                tensors += t
                weights += w
            out += write_field(field_num, WT_LEN, chunk)
        elif wire == WT_32:
            out += write_varint(tag) + data[p : p + 4]
            p += 4
        elif wire == WT_64:
            out += write_varint(tag) + data[p : p + 8]
            p += 8
    return bytes(out), tensors, weights


def transform_net_parameter(data: bytes, mode: str) -> Tuple[bytes, int, int]:
    tensors = weights = 0
    out = bytearray()
    p = 0
    while p < len(data):
        tag, p = read_varint(data, p)
        field_num = tag >> 3
        wire = tag & 7
        if wire == WT_VARINT:
            val, p = read_varint(data, p)
            out += write_varint(tag) + write_varint(val)
        elif wire == WT_LEN:
            ln, p = read_varint(data, p)
            chunk = data[p : p + ln]
            p += ln
            if field_num == 100:
                chunk, t, w = transform_layer_parameter(chunk, mode)
                tensors += t
                weights += w
            elif field_num == 2:
                chunk, t, w = transform_v1_layer(chunk, mode)
                tensors += t
                weights += w
            out += write_field(field_num, WT_LEN, chunk)
        elif wire == WT_32:
            out += write_varint(tag) + data[p : p + 4]
            p += 4
        elif wire == WT_64:
            out += write_varint(tag) + data[p : p + 8]
            p += 8
    return bytes(out), tensors, weights


def transform_message(data: bytes, mode: str) -> Tuple[bytes, int, int]:
    return transform_net_parameter(data, mode)


def convert_file(src: Path, dst: Path, mode: str, gzip_out: bool) -> Tuple[int, int]:
    if src.suffix == ".gz":
        raw = gzip.open(src, "rb").read()
        base_name = src.name[: -len(".caffemodel.gz")]
    elif src.suffixes[-2:] == [".caffemodel", ".gz"]:
        raw = gzip.open(src, "rb").read()
        base_name = src.name[: -len(".caffemodel.gz")]
    elif src.name.endswith(".caffemodel"):
        raw = src.read_bytes()
        base_name = src.name[: -len(".caffemodel")]
    else:
        raise ValueError(f"unexpected model path: {src}")

    converted, tensors, weights = transform_message(raw, mode)
    if tensors == 0:
        print(f"warning: {src}: no weight tensors transformed", file=sys.stderr)

    dst.parent.mkdir(parents=True, exist_ok=True)
    if gzip_out:
        out_path = dst if str(dst).endswith(".gz") else dst.with_suffix(".caffemodel.gz")
        with gzip.open(out_path, "wb", compresslevel=9) as f:
            f.write(converted)
    else:
        out_path = dst if str(dst).endswith(".caffemodel") else dst.with_suffix(".caffemodel")
        out_path.write_bytes(converted)

    print(f"{src.name}: tensors={tensors} weights={weights} -> {out_path}")
    return tensors, weights


def collect_models(root: Path) -> List[Path]:
    files = sorted(root.rglob("*.caffemodel.gz"))
    if not files:
        files = sorted(root.rglob("*.caffemodel"))
    return files


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument(
        "model_dir",
        type=Path,
        help="Directory containing models (e.g. sdk/src/main/assets/data/model)",
    )
    parser.add_argument(
        "--mode",
        choices=("roundtrip", "packed"),
        default="roundtrip",
        help="roundtrip = accuracy test without native changes; packed = smaller files + loader patch",
    )
    parser.add_argument(
        "-o",
        "--output",
        type=Path,
        help="Output directory (mirrors layout). Default: <model_dir> when --in-place",
    )
    parser.add_argument(
        "--in-place",
        action="store_true",
        help="Overwrite .caffemodel.gz next to sources (backs up to .caffemodel.fp32.bak.gz)",
    )
    parser.add_argument(
        "--gzip",
        action="store_true",
        default=True,
        help="Write .caffemodel.gz (default: true)",
    )
    parser.add_argument(
        "--no-gzip",
        action="store_false",
        dest="gzip",
        help="Write uncompressed .caffemodel",
    )
    args = parser.parse_args()

    if args.in_place and args.output:
        parser.error("use either --in-place or --output, not both")

    models = collect_models(args.model_dir)
    if not models:
        print(f"no .caffemodel(.gz) under {args.model_dir}", file=sys.stderr)
        return 1

    out_root = args.model_dir if args.in_place else args.output
    if out_root is None:
        parser.error("specify --output or --in-place")

    total_t = total_w = 0
    for src in models:
        rel = src.relative_to(args.model_dir)
        if args.in_place:
            backup = src.with_name(src.name + ".fp32.bak")
            if not backup.exists():
                shutil.copy2(src, backup)
                print(f"backup: {backup}")
            dst = src
        else:
            dst = out_root / rel

        t, w = convert_file(src, dst, args.mode, args.gzip)
        total_t += t
        total_w += w

    print(f"done: mode={args.mode} tensors={total_t} weights={total_w}")
    if args.mode == "packed":
        print("rebuild the SDK so blob.cpp FP16 loading is included before testing.")
    else:
        print("rebuild/reinstall the app and run your usual card scan regression.")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
