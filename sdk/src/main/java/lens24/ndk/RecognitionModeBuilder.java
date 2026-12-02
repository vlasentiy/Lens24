package lens24.ndk;

import androidx.annotation.RestrictTo;
import lens24.ui.ScanCardRequest;

import static lens24.ndk.RecognitionConstants.RECOGNIZER_MODE_DATE;
import static lens24.ndk.RecognitionConstants.RECOGNIZER_MODE_GRAB_CARD_IMAGE;
import static lens24.ndk.RecognitionConstants.RECOGNIZER_MODE_NAME;
import static lens24.ndk.RecognitionConstants.RECOGNIZER_MODE_NUMBER;

@RestrictTo(RestrictTo.Scope.LIBRARY)
public final class RecognitionModeBuilder {

    private RecognitionModeBuilder() {
    }

    @RecognitionConstants.RecognitionMode
    public static int fromScanCardRequest(ScanCardRequest request) {
        int recognitionMode = RECOGNIZER_MODE_NUMBER;
        if (request.isScanCardHolderEnabled()) recognitionMode |= RECOGNIZER_MODE_NAME;
        if (request.isScanExpirationDateEnabled()) recognitionMode |= RECOGNIZER_MODE_DATE;
        if (request.isGrabCardImageEnabled()) recognitionMode |= RECOGNIZER_MODE_GRAB_CARD_IMAGE;
        return recognitionMode;
    }
}
