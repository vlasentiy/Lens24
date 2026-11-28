-keep class lens24.utils.CardImageCache { *; }

-keep class lens24.ndk.RecognitionCore { *; }
-keep class lens24.intent.** { *; }
-keep class lens24.ui.ScanCardRequest {
    public <init>(...);
    public *;
}
-dontnote lens24.ndk.RecognitionCore