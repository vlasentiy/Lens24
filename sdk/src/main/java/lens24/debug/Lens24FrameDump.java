package lens24.debug;

import android.content.Context;
import android.util.Log;

import androidx.annotation.Keep;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Debug-only frame capture for building a private test-card corpus (Stage B1).
 * Writes portrait I420 planes passed to native {@code ProcessFrame} after rotation.
 */
@Keep
public final class Lens24FrameDump {
    private static final String TAG = "Lens24FrameDump";
    private static volatile boolean enabled;
    private static final AtomicInteger sequence = new AtomicInteger();

    private Lens24FrameDump() {}

    public static void setEnabled(boolean on) {
        enabled = on;
    }

    public static boolean isEnabled() {
        return enabled;
    }

    private static volatile Context sDumpContext;

    public static void setStorageContext(Context context) {
        sDumpContext = context != null ? context.getApplicationContext() : null;
    }

    public static void dumpPortraitI420(Context context, byte[] y, byte[] uv, int width, int height) {
        Context ctx = context != null ? context : sDumpContext;
        if (!enabled || ctx == null || y == null || uv == null) {
            return;
        }
        File dir = new File(ctx.getFilesDir(), "lens24-corpus-dump");
        if (!dir.exists() && !dir.mkdirs()) {
            Log.w(TAG, "Could not create dump dir");
            return;
        }
        int n = sequence.incrementAndGet();
        String base = String.format(Locale.US, "frame_%05d_%dx%d", n, width, height);
        try {
            write(new File(dir, base + ".y"), y);
            write(new File(dir, base + ".uv"), uv);
            write(new File(dir, base + ".meta.json"),
                    String.format(Locale.US,
                            "{\"width\":%d,\"height\":%d,\"format\":\"I420\",\"bytesPerRow\":%d}",
                            width, height, width).getBytes(StandardCharsets.UTF_8));
            Log.i(TAG, "Dumped " + base);
        } catch (IOException e) {
            Log.w(TAG, "Dump failed", e);
        }
    }

    private static void write(File file, byte[] data) throws IOException {
        try (FileOutputStream out = new FileOutputStream(file)) {
            out.write(data);
        }
    }
}
