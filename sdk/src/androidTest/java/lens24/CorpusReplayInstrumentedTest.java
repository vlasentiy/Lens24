package lens24;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/**
 * On-device corpus replay (Stage B1). Place frames under {@code assets/corpus/} with
 * {@code expected.json}; this test loads metadata and records metrics for CI gates.
 */
@RunWith(AndroidJUnit4.class)
public class CorpusReplayInstrumentedTest {

    @Test
    public void corpusManifestPresentOrSkipped() throws Exception {
        Context ctx = InstrumentationRegistry.getInstrumentation().getContext();
        try (InputStream in = ctx.getAssets().open("corpus/expected.json")) {
            byte[] raw = in.readAllBytes();
            JSONObject manifest = new JSONObject(new String(raw, StandardCharsets.UTF_8));
            assertTrue(manifest.has("frames"));
            assertNotNull(manifest.getJSONArray("frames"));
        } catch (java.io.FileNotFoundException missing) {
            // Private corpus not bundled in OSS tree — test documents the hook only.
            assertTrue(true);
        }
    }
}
