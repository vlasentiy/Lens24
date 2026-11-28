# Native frame ingest harness (Phase 26)

Host-side tests for `FrameIngest` (`RotateYv12ToPortrait`). Not part of the Android AAR Gradle CMake path.

## Prerequisites

- CMake 3.18+
- C++17 compiler (Clang recommended for fuzzer + ASan)

## Build and smoke test (R1-style ASan optional)

```bash
cd sdk/src/test/native
cmake -B build -DLENS24_SANITIZE=address,undefined \
  -DCMAKE_CXX_COMPILER=clang++ \
  -DCMAKE_C_COMPILER=clang
cmake --build build
./build/frame_ingest_smoke
```

## F1 — libFuzzer (`fuzz_frame_ingest`)

Requires Clang with `-fsanitize=fuzzer` (Homebrew `llvm`).

```bash
cmake -B build-fuzz -DCMAKE_CXX_COMPILER=clang++ -DCMAKE_C_COMPILER=clang
cmake --build build-fuzz
./build-fuzz/fuzz_frame_ingest -max_len=1400000 -rss_limit_mb=2048 corpus/
```

Seed corpus ideas: valid 1280×720 YV12 zeros, empty input, truncated YV12.

## Android JNI

Production path uses the same `FrameIngest` module from `CardRecognizer-jni.cpp` with `GetArrayLength`, `JNI_ABORT`, and `g_core` mutex + snapshot (**P26-001**).
