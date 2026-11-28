package lens24.utils;

import androidx.annotation.Nullable;
import androidx.annotation.RestrictTo;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;

@RestrictTo(RestrictTo.Scope.LIBRARY)
public final class CardImageCache {

    private static final String CACHE_DIR = "lens24";
    private static final String FILE_PREFIX = "card_image_";
    private static final String FILE_SUFFIX = ".jpg";

    private CardImageCache() {
    }

    @Nullable
    public static File writeJpeg(@Nullable File cacheDir, byte[] jpegBytes) {
        if (cacheDir == null || jpegBytes == null || jpegBytes.length == 0) {
            return null;
        }
        File dir = new File(cacheDir, CACHE_DIR);
        if (!dir.exists() && !dir.mkdirs()) {
            return null;
        }
        File file = new File(dir, FILE_PREFIX + System.currentTimeMillis() + FILE_SUFFIX);
        try (FileOutputStream stream = new FileOutputStream(file)) {
            stream.write(jpegBytes);
            return file;
        } catch (IOException e) {
            deleteQuietly(file);
            return null;
        }
    }

    public static void deleteQuietly(@Nullable File file) {
        if (file != null) {
            //noinspection ResultOfMethodCallIgnored
            file.delete();
        }
    }
}
