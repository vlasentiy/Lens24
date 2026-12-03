# Change Log

## Version 4.0.0 (2026-12-02)

- Shared recognition core **v1.0.0** (synced from lens24-core); `EIGEN_MPL2_ONLY` in native builds.
- Demo app UI refresh, Play signing guard, evaluation watermark APIs.
- Maven Central `io.github.vlasentiy:lens24:4.0.0`; aligns with **lens24f 1.0.0**.

## Version 3.1.0 (2026-03-14)

- Public `ScanCardIntent.Builder.setMainColorArgb(int)` for ARGB frame colors (Flutter/plugins).
- Public `ScanCardIntent.getCard(Intent)` to read scan results without library internals.
- Published scan extras: `RESULT_CARD_IMAGE_URI`, `setWatermarkEnabled` on the builder.
- PAN `CheckSum`: first digits 6/9 (P08-001); Mastercard 2-series 22–27 (P08-006).
- `@RestrictTo(LIBRARY)` on `CardImageCache`.

## Version 3.0.0

Maven Central release aligned with lens24f; prior changelog entries used legacy 1.x numbering.

## Version 1.1.0 (2023-03-14)

Update SDK

## Version 1.0.0 (2022-12-09)

Initial release
