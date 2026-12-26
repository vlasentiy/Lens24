<p align="center">
  <img width="200" src="https://github.com/vlasentiy/assets/blob/main/lens24_logo.svg" alt="Lens24 logo">
</p>

<h1 align="center">Lens24 for Android</h1>

<p align="center">
  <strong>On-device credit and payment card scanning for Android apps — no network required.</strong>
</p>

<p align="center">
  <a href="https://central.sonatype.com/artifact/io.github.vlasentiy/lens24"><img src="https://img.shields.io/maven-central/v/io.github.vlasentiy/lens24.svg" alt="Maven Central"></a>
  <img src="https://img.shields.io/badge/API-24%2B-blue.svg?style=flat" alt="minSdk 24">
  <a href="LICENSE.md"><img src="https://img.shields.io/badge/license-MIT-blue.svg" alt="MIT License"></a>
</p>

<p align="center">
  <img src="https://github.com/vlasentiy/assets/blob/main/lens24-android-demo.gif" width="360" alt="Scan demo"> &nbsp;&nbsp;&nbsp;
</p>

## Table of contents

- [Overview](#overview)
- [Flutter](#flutter)
- [Features](#features)
- [How it works](#how-it-works)
- [Requirements](#requirements)
- [Quick start](#quick-start)
- [Scan UI customization](#scan-ui-customization)
- [Handling results](#handling-results)
- [Demo app](#demo-app)
- [Build from source](#build-from-source)
- [License](#license)

## Overview

Lens24 is an Android library (AAR) that opens a ready-made scan screen, reads the card with the device camera, and returns structured data to your app. Recognition runs **entirely on device** using native code (OpenCV, Caffe models, and a shared recognition core).

Unlike many card-scanning samples and wrappers, Lens24 **does not use [ML Kit](https://developers.google.com/ml-kit)** or other generic on-device text APIs. Those recognizers target arbitrary documents; Lens24 ships **card-specific models and heuristics** (PAN localization, digit recognition, optional expiry and embossed name) tuned for payment cards in a live camera preview.

That matters in production:

- **Predictable behavior** — results do not depend on Play Services ML module versions or OEM differences in generic OCR pipelines.
- **Offline by design** — no cloud OCR, no ML Kit network-backed models; frames stay on the device.
- **Payment-oriented output** — structured `Card` fields and checksum validation, not a blob of recognized text you must parse yourself.
- **Purpose-built stack** — bundled native recognizer and scan UI, not a thin layer over platform text recognition.

Typical integration for **native Android** apps: add a Maven dependency, request camera permission, launch `ScanCardIntent`, and handle the result with `ScanCardCallback` or `ActivityResult`.

**Current version:** `4.0.0` (`io.github.vlasentiy:lens24`). The Maven Central badge above updates when the artifact is synced; until then, depend on `4.0.0` explicitly as in [Quick start](#quick-start).

## Flutter

For **Flutter** apps, use **[lens24f](https://github.com/vlasentiy/lens24f)** ([pub.dev](https://pub.dev/packages/lens24f)) instead of wiring this AAR yourself. The plugin uses this SDK on Android (Maven `io.github.vlasentiy:lens24:4.0.0`) and the [Lens24 iOS SDK](https://github.com/vlasentiy/Lens24_iOS), with one Dart API, offline license verification, and platform setup documented in the [integration guide](https://github.com/vlasentiy/lens24f/blob/main/doc/INTEGRATION.md).

Native Android (Kotlin/Java) projects should follow [Quick start](#quick-start) below.

## Features

| Capability | Details |
|------------|---------|
| **Primary account number (PAN)** | Digits-only number with checksum validation |
| **Expiration date** | Optional; `MM/yy` when enabled |
| **Cardholder name** | Optional OCR on embossed/printed name |
| **Card image** | Optional JPEG in the success callback or via intent extras |
| **UI** | Toolbar, hints, accent color, manual-entry button, vibration |
| **Distribution** | [Maven Central](https://central.sonatype.com/artifact/io.github.vlasentiy/lens24) (`io.github.vlasentiy:lens24`) |

## How it works

```mermaid
flowchart LR
  App["Your app"] --> Intent["ScanCardIntent"]
  Intent --> Activity["ScanCardActivity"]
  Activity --> CameraX["CameraX preview"]
  CameraX --> Core["RecognitionCore NDK"]
  Core --> Card["Card + optional Bitmap"]
  Card --> Callback["ScanCardCallback / Activity result"]
```

1. Your activity builds an `Intent` with `ScanCardIntent.Builder`.
2. `ScanCardActivity` shows the scan UI and drives CameraX.
3. Frames are processed by the native recognizer (bundled models in the AAR).
4. On success, a `Card` parcelable (and optionally a bitmap or cache file path) is returned.

Implementation details and the runnable reference app live in the [`demo`](demo/) module (`DemoScanCardIntentFactory`, `CardDetailsActivity`).

## Requirements

| Item | Value |
|------|--------|
| **Minimum SDK** | 24 |
| **ABIs** | `armeabi-v7a`, `arm64-v8a` |
| **Camera** | Runtime `CAMERA` permission in the **host app** before starting the scan |
| **Orientation** | Scan activity is portrait-only |

The library merges camera-related permissions and registers `ScanCardActivity` in its manifest; your app is still responsible for requesting camera access at runtime (see the demo flow).

## Quick start

### 1. Add the dependency

**Gradle (Kotlin DSL)** — `settings.gradle.kts` / version catalogs should already resolve `mavenCentral()`.

```kotlin
dependencies {
    implementation("io.github.vlasentiy:lens24:4.0.0")
}
```

**Gradle (Groovy)**

```groovy
dependencies {
    implementation 'io.github.vlasentiy:lens24:4.0.0'
}
```

Release notes: [CHANGELOG.md](CHANGELOG.md).

### 2. Request camera permission

Request `Manifest.permission.CAMERA` (or use `ActivityResultContracts.RequestPermission`) before calling `launch()` on the scan intent.

### 3. Start the scanner

**Kotlin**

```kotlin
class MyActivity : AppCompatActivity() {

    private val scanLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
        ScanCardCallback.Builder()
            .setOnSuccess { card: Card, bitmap: Bitmap? -> onCardScanned(card, bitmap) }
            .setOnBackPressed { /* user closed scanner */ }
            .setOnManualInput { /* user chose manual entry */ }
            .setOnError { /* recognition / setup failed */ }
            .build()
    )

    private fun onCardScanned(card: Card, bitmap: Bitmap?) {
        val pan = card.cardNumber
        val holder = card.cardHolderName
        val expiry = card.expirationDate
    }

    private fun scanCard() {
        val intent = ScanCardIntent.Builder(this)
            .setScanCardHolder(true)
            .setScanExpirationDate(true)
            .setSaveCard(true)
            .setToolbarTitle("Scan card")
            .setMainColor(R.color.primary_color_dark)
            .build()
        scanLauncher.launch(intent)
    }
}
```

**Java**

```java
public class MyActivity extends AppCompatActivity {

    private final ActivityResultLauncher<Intent> scanLauncher =
            registerForActivityResult(
                    new ActivityResultContracts.StartActivityForResult(),
                    new ScanCardCallback.Builder()
                            .setOnSuccess(this::onCardScanned)
                            .setOnBackPressed(() -> { })
                            .setOnManualInput(() -> { })
                            .setOnError(() -> { })
                            .build());

    private void onCardScanned(@NonNull Card card, @Nullable Bitmap bitmap) {
        String pan = card.getCardNumber();
        String holder = card.getCardHolderName();
        String expiry = card.getExpirationDate();
    }

    private void scanCard() {
        Intent intent = new ScanCardIntent.Builder(this)
                .setScanCardHolder(true)
                .setScanExpirationDate(true)
                .setSaveCard(true)
                .setToolbarTitle("Scan card")
                .setMainColor(R.color.primary_color_dark)
                .build();
        scanLauncher.launch(intent);
    }
}
```

Imports: `lens24.intent.ScanCardIntent`, `ScanCardCallback`, `Card`, plus AndroidX Activity Result APIs.

## Scan UI customization

| Builder method | Default | Purpose |
|----------------|---------|---------|
| `setScanExpirationDate` | `true` | Read expiry from the card |
| `setScanCardHolder` | `true` | Read cardholder name |
| `setSaveCard` | `false` | Return a JPEG of the card in the callback |
| `setVibrationEnabled` | `true` | Haptic feedback on successful read |
| `setHint` / `setBottomHint` | `null` | Text above / below the frame |
| `setToolbarTitle` | `null` | Action bar title |
| `setManualInputButtonText` | `null` | Label for manual entry; `null` hides the button |
| `setMainColor` | brand green | Frame and accents via `@ColorRes` |
| `setMainColorArgb` | — | Same as above with a packed ARGB (`ColorInt`) |
| `setWatermarkEnabled` | `false` | Evaluation watermark on the scan UI |

## Handling results

**Recommended:** `ScanCardCallback` (see above) decodes the card and optional bitmap and maps cancel vs error result codes.

**Manual handling:** use `ScanCardIntent.getCard(resultData)` on `RESULT_OK`. When `setSaveCard(true)`:

- `ScanCardIntent.RESULT_CARD_IMAGE` — JPEG bytes (read synchronously in the result callback).
- `ScanCardIntent.RESULT_CARD_IMAGE_URI` — path to a cache JPEG; delete when finished if you read the file yourself.

Cancel reasons: `ScanCardIntent.BACK_PRESSED`, `ScanCardIntent.ADD_MANUALLY_PRESSED` (via `RESULT_CANCEL_REASON`). Errors use `ScanCardIntent.RESULT_CODE_ERROR`.

ProGuard / R8: consumer rules ship with the AAR (`consumerProguardFiles`).

## Demo app

<a href="https://play.google.com/store/apps/details?id=lens24.demo&hl=en&gl=US">
  <img alt="Get it on Google Play" src="https://play.google.com/intl/en_us/badges/static/images/badges/en_badge_web_generic.png" width="210">
</a>

The [`demo`](demo/) module in this repo mirrors Play Store behavior (without copying ad keys into your app). Kotlin reference sample: [`demo/samples/CardDetailsActivityKotlin.kt`](demo/samples/CardDetailsActivityKotlin.kt).

## Build from source

```bash
git clone https://github.com/vlasentiy/Lens24.git
cd Lens24
./gradlew :demo:assembleDebug
```

Modules: `:sdk` (library), `:demo` (sample application). Publishing uses [Gradle Maven Publish](https://github.com/vanniktech/gradle-maven-publish-plugin) configured in `sdk/build.gradle`.

## License

Lens24 is licensed under the [MIT License](LICENSE.md).

Third-party components (Caffe, OpenCV, libyuv, protobuf, and others) are listed in [LICENSE-ThirdParty.txt](LICENSE-ThirdParty.txt). SDK AARs ship those notices under `assets/licenses/`. The Play Store demo app adds [demo/LICENSE-ThirdParty-Demo.txt](demo/LICENSE-ThirdParty-Demo.txt) for demo-only dependencies (e.g. Lottie, AdMob).
