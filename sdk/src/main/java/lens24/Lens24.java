package lens24;

import lens24.ndk.RecognitionCore;

/**
 * Lifecycle helpers for the Lens24 SDK.
 */
public final class Lens24 {

    private Lens24() {
    }

    /**
     * Releases native recognition resources held by the SDK singleton.
     * <p>
     * Call when the host app is done using Lens24 for the remainder of the process.
     * Typical call sites are {@code Application.onTerminate()} or a custom logout /
     * SDK-uninstall flow. Do not call from Activity {@code onPause()} or after each
     * scan — the recognition core must stay alive between scan sessions in the same
     * process.
     * <p>
     * Scan UI lifecycle ({@code ScanManager.onPause()} / {@code onResume()}) already
     * stops and restarts the camera/render thread and EGL context without touching the
     * native core.
     */
    public static void release() {
        RecognitionCore.shutdown();
    }
}
