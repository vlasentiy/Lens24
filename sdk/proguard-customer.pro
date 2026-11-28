-keep class lens24.utils.CardImageCache { *; }

# JNI FindClass("lens24/debug/Lens24FrameDump") — keep for host app release minify.
-keep class lens24.debug.Lens24FrameDump { *; }

-keep class lens24.ndk.RecognitionCore { *; }
-keep class lens24.intent.** { *; }
-keep class lens24.ui.ScanCardRequest {
    public <init>(...);
    public *;
}
-dontnote lens24.ndk.RecognitionCore