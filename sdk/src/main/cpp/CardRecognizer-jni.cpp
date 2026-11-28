#include <memory>
#include <mutex>
#include <string>
#include <jni.h>
#include <android/log.h>
#include <zlib.h>
#include <sys/stat.h>
#include <stdio.h>
#include "CrossPlatform/Include/Public/IRecognitionCore.h"
#include "CrossPlatform/Include/Public/IRecognitionCoreDelegate.h"
#include "CrossPlatform/Include/Public/ITorchDelegate.h"
#include "CrossPlatform/Recognizer/RecognitionCore.h"
#include "jniImpl/FrameIngest.h"

#define DEBUG_TAG "CardRecognizerJNI"

#ifdef NDEBUG
#define LOGI(...)
#else
#define LOGI(...) \
    ((void)__android_log_print(ANDROID_LOG_INFO, DEBUG_TAG, __VA_ARGS__))
#endif

extern "C" {
    static std::shared_ptr<IRecognitionCore> g_core = nullptr;
    static std::mutex g_core_mutex;

    static uint8_t frame_tmp_y[lens24::kProcessFrameWidth * lens24::kProcessFrameHeight];
    static uint8_t frame_tmp_uv[lens24::kProcessFrameWidth * lens24::kProcessFrameHeight / 2];

    static std::shared_ptr<IRecognitionCore> GetCoreSnapshot() {
        std::lock_guard<std::mutex> lock(g_core_mutex);
        return g_core;
    }

    static bool FileExists(const std::string& name) {
        struct stat buffer;
        return (stat(name.c_str(), &buffer) == 0);
    }

    static void UnzipFile(const std::string& path) {
        std::string zipPath = path + ".gz";
        if (!FileExists(zipPath)) {
            return;
        }

        if (FileExists(path)) {
            return;
        }

        LOGI("Unzipping model: %s", zipPath.c_str());

        gzFile srcFile = gzopen(zipPath.c_str(), "rb");
        if (!srcFile) {
            return;
        }

        FILE *dstFile = fopen(path.c_str(), "wb");
        if (!dstFile) {
            gzclose(srcFile);
            return;
        }

        bool success = true;
        char buffer[32768];
        int len;
        while ((len = gzread(srcFile, buffer, sizeof(buffer))) > 0) {
            if (fwrite(buffer, 1, len, dstFile) != (size_t)len) {
                success = false;
                break;
            }
        }
        if (len < 0) {
            success = false;
        }

        fclose(dstFile);
        gzclose(srcFile);

        if (!success) {
            remove(path.c_str());
        }
    }

    static jboolean GetJStringContent(JNIEnv *AEnv, jstring AStr, std::string &ARes) {
        if (!AStr) {
            ARes.clear();
            AEnv->ThrowNew(AEnv->FindClass("java/lang/NullPointerException"), "ProcessFrame() error");
            return JNI_FALSE;
        }

        const char *s = AEnv->GetStringUTFChars(AStr, NULL);
        if (s == nullptr) {
            return JNI_FALSE;
        }
        ARes = s;
        AEnv->ReleaseStringUTFChars(AStr, s);
        return JNI_TRUE;
    }

    static void setRect(JNIEnv *env, const Rect cvRect, jobject jRectDst)
    {
        jclass rectClass = env->GetObjectClass(jRectDst);
        jfieldID leftFieldID = env->GetFieldID(rectClass, "left", "I");
        jfieldID topFieldID = env->GetFieldID(rectClass, "top", "I");
        jfieldID rightFieldID = env->GetFieldID(rectClass, "right", "I");
        jfieldID bottomFieldID = env->GetFieldID(rectClass, "bottom", "I");

        env->SetIntField(jRectDst, leftFieldID, cvRect.x);
        env->SetIntField(jRectDst, topFieldID, cvRect.y);
        env->SetIntField(jRectDst, rightFieldID, cvRect.x + cvRect.height);
        env->SetIntField(jRectDst, bottomFieldID, cvRect.y + cvRect.width);
    }

    static inline Lens24RecognizerOrientation getFromJOrientation(int jWorkAreaOrientation) {
        switch (jWorkAreaOrientation) {
            case 1 :
                return Lens24RecognizerOrientationPortrait; // WORK_AREA_ORIENTATION_PORTRAIT
            case 2 :
                return Lens24RecognizerOrientationPortraitUpsideDown; // WORK_AREA_ORIENTATION_PORTRAIT_UPSIDE_DOWN
            case 3 :
                return Lens24RecognizerOrientationLandscapeRight; // WORK_AREA_ORIENTATION_LANDSCAPE_RIGHT
            case 4 :
                return Lens24RecognizerOrientationLandscapeLeft; // WORK_AREA_ORIENTATION_LANDSCAPE_LEFT
            default:
                return Lens24RecognizerOrientationUnknown;
        }
    }

    static inline const char *woOrientationName(Lens24RecognizerOrientation v) {
        switch (v) {
            case Lens24RecognizerOrientationPortrait:
                return "Portrait";
            case Lens24RecognizerOrientationPortraitUpsideDown:
                return "Portrait Upside-down";
            case Lens24RecognizerOrientationLandscapeRight:
                return "Landscape right";
            case Lens24RecognizerOrientationLandscapeLeft:
                return "Landscape left";
            case Lens24RecognizerOrientationUnknown:
            default:
                return "Unknown";
        }
    }

    JNIEXPORT void JNICALL
    Java_lens24_ndk_RecognitionCoreNdk_nativeSetDataPath(JNIEnv *env, jobject instance,
                                                                   jstring path_, jint recognitionMode) {
        std::string stdPath;

        if (!GetJStringContent(env, path_, stdPath)) return;
        auto core = GetCoreSnapshot();
        if (core == nullptr) return;

        stdPath += "/";

        if (recognitionMode & Lens24RecognizerModeNumber) {
            UnzipFile(stdPath + "NumberRecognition/NumberRecognition.caffemodel");
            core->SetPathNumberRecognitionStruct(stdPath + "NumberRecognition/NumberRecognition.prototxt");
            core->SetPathNumberRecognitionModel(stdPath + "NumberRecognition/NumberRecognition.caffemodel");

            UnzipFile(stdPath + "NumberLocalization/loc_x.caffemodel");
            core->SetPathNumberLocalizationXModel(stdPath + "NumberLocalization/loc_x.caffemodel");
            core->SetPathNumberLocalizationXStruct(stdPath + "NumberLocalization/loc_x.prototxt");

            UnzipFile(stdPath + "NumberLocalization/loc_y.caffemodel");
            core->SetPathNumberLocalizationYModel(stdPath + "NumberLocalization/loc_y.caffemodel");
            core->SetPathNumberLocalizationYStruct(stdPath + "NumberLocalization/loc_y.prototxt");
        }

        if (recognitionMode & Lens24RecognizerModeDate) {
            UnzipFile(stdPath + "DateRecognition/DateRecognition.caffemodel");
            core->SetPathDateRecognitionModel(stdPath + "DateRecognition/DateRecognition.caffemodel");
            core->SetPathDateRecognitionStruct(stdPath + "DateRecognition/DateRecognition.prototxt");

            UnzipFile(stdPath + "DateLocalization/DateLocalizationL0.caffemodel");
            core->SetPathDateLocalization0Model(stdPath + "DateLocalization/DateLocalizationL0.caffemodel");
            core->SetPathDateLocalization0Struct(stdPath + "DateLocalization/DateLocalizationL0.prototxt");

            UnzipFile(stdPath + "DateLocalization/DateLocalizationL1.caffemodel");
            core->SetPathDateLocalization1Model(stdPath + "DateLocalization/DateLocalizationL1.caffemodel");
            core->SetPathDateLocalization1Struct(stdPath + "DateLocalization/DateLocalizationL1.prototxt");

            UnzipFile(stdPath + "DateLocalization/cascade_date.xml");
            core->SetPathDateLocalizationViola(stdPath + "DateLocalization/cascade_date.xml");
        }

        if (recognitionMode & Lens24RecognizerModeName) {
            UnzipFile(stdPath + "NameLocalization/NameLocalizationX.caffemodel");
            core->SetPathNameLocalizationXModel(stdPath + "NameLocalization/NameLocalizationX.caffemodel");
            core->SetPathNameLocalizationXStruct(stdPath + "NameLocalization/NameLocalizationX.prototxt");

            UnzipFile(stdPath + "NameLocalization/cascade_name.xml");
            core->SetPathNameYLocalizationViola(stdPath + "NameLocalization/cascade_name.xml");

            UnzipFile(stdPath + "NameRecognition/NameSpaceCharRecognition.caffemodel");
            core->SetPathNameSpaceCharModel(stdPath + "NameRecognition/NameSpaceCharRecognition.caffemodel");
            core->SetPathNameSpaceCharStruct(stdPath + "NameRecognition/NameSpaceCharRecognition.prototxt");
            core->SetPathNameListTxt(stdPath + "NameRecognition/names.txt");
        }
    }

    JNIEXPORT void JNICALL
    Java_lens24_ndk_RecognitionCoreNdk_nativeInit(JNIEnv *env, jclass type) {

        shared_ptr<IRecognitionCoreDelegate> coreDelegate;
        IRecognitionCoreDelegate::GetInstance(coreDelegate, env);

        shared_ptr<ITorchDelegate> torchDelegate;
        ITorchDelegate::GetInstance(torchDelegate, env);

        std::lock_guard<std::mutex> lock(g_core_mutex);
        IRecognitionCore::GetInstance(g_core, coreDelegate, torchDelegate);
    }

    JNIEXPORT void JNICALL
    Java_lens24_ndk_RecognitionCoreNdk_nativeSetRecognitionMode(JNIEnv *env,
                                                                                      jobject instance,
                                                                                      jint recognitionMode) {
        auto core = GetCoreSnapshot();
        if (core == nullptr) return;
        core->SetRecognitionMode((Lens24RecognizerMode)recognitionMode);
    }

    JNIEXPORT void JNICALL
    Java_lens24_ndk_RecognitionCoreNdk_nativeDeploy(JNIEnv *env,
                                                                       jobject instance) {
        auto core = GetCoreSnapshot();
        if (core == nullptr) return;
        core->Deploy();
    }

    JNIEXPORT void JNICALL
    Java_lens24_ndk_RecognitionCoreNdk_nativeSetOrientation(JNIEnv *env,
                                                                            jobject instance,
                                                                            jint cardRectOrientation) {
        auto core = GetCoreSnapshot();
        if (core == nullptr) return;
        LOGI("nativeSetOrientation() orientation: %s", woOrientationName(getFromJOrientation(cardRectOrientation)));
        core->SetOrientation(getFromJOrientation(cardRectOrientation));
    }

    JNIEXPORT void JNICALL
    Java_lens24_ndk_RecognitionCoreNdk_nativeCalcWorkingArea(JNIEnv *env,
                                                                         jobject instance,
                                                                         jint frameWidth,
                                                                         jint frameHeight,
                                                                         jint captureAreaWidth,
                                                                         jobject dstRect) {
        auto core = GetCoreSnapshot();
        if (core == nullptr) return;
        LOGI("nativeCalcWorkingArea() size: %ux%u, width: %u", frameWidth, frameHeight, captureAreaWidth);
        Rect rect = core->CalcWorkingArea(cv::Size(frameWidth, frameHeight), captureAreaWidth);
        setRect(env, rect, dstRect);
    }

    JNIEXPORT void JNICALL
    Java_lens24_ndk_RecognitionCoreNdk_nativeDestroy(JNIEnv *env, jclass type) {
        std::lock_guard<std::mutex> lock(g_core_mutex);
        g_core.reset();
    }

    JNIEXPORT void JNICALL
    Java_lens24_ndk_RecognitionCoreNdk_nativeResetResult(JNIEnv *env,
                                                                         jobject instance) {
        auto core = GetCoreSnapshot();
        if (core == nullptr) return;
        core->ResetResult();
    }

    JNIEXPORT void JNICALL
    Java_lens24_ndk_RecognitionCoreNdk_nativeSetIdle(JNIEnv *env, jobject instance,
                                                                     jboolean idle) {
        auto core = GetCoreSnapshot();
        if (core == nullptr) return;
        core->SetIdle(idle);

    }

    JNIEXPORT jboolean JNICALL
    Java_lens24_ndk_RecognitionCoreNdk_nativeIsIdle(JNIEnv *env,
                                                                    jobject instance) {
        auto core = GetCoreSnapshot();
        if (core == nullptr) return JNI_FALSE;
        return (jboolean) core->IsIdle();
    }

    JNIEXPORT void JNICALL
    Java_lens24_ndk_RecognitionCoreNdk_nativeSetTorchStatus(JNIEnv *env,
                                                                            jobject instance,
                                                                            jboolean isTurnedOn) {
        auto core = GetCoreSnapshot();
        if (core == nullptr) return;
        core->SetTorchStatus(isTurnedOn);
    }

    JNIEXPORT jint JNICALL
    Java_lens24_ndk_RecognitionCoreNdk_nativeProcessFrameYV12(JNIEnv *env,
                                                                              jobject instance,
                                                                              jint src_width,
                                                                              jint src_height,
                                                                              jint rotation,
                                                                              jbyteArray buffer_) {


        DetectedLineFlags lineFlags = DetectedLineNoneFlag;
        const jsize arrayLen = env->GetArrayLength(buffer_);
        if (arrayLen < 0) {
            return (jint) lineFlags;
        }

        uint8_t *buffer = (uint8_t *)env->GetByteArrayElements(buffer_, NULL);
        if (buffer == nullptr) {
            return (jint) lineFlags;
        }

        const size_t dstWh = static_cast<size_t>(lens24::kProcessFrameWidth)
                * static_cast<size_t>(lens24::kProcessFrameHeight);

        const bool rotated = lens24::RotateYv12ToPortrait(
                buffer,
                static_cast<size_t>(arrayLen),
                src_width,
                src_height,
                rotation,
                frame_tmp_y,
                dstWh,
                frame_tmp_uv,
                dstWh / 2);

        if (!rotated) {
            env->ReleaseByteArrayElements(buffer_, (jbyte *) buffer, JNI_ABORT);
            return (jint) lineFlags;
        }

        auto core = GetCoreSnapshot();
        if (core == nullptr) {
            env->ReleaseByteArrayElements(buffer_, (jbyte *) buffer, JNI_ABORT);
            return (jint) lineFlags;
        }

        try {
            core->ProcessFrame(lineFlags,
                               frame_tmp_y,
                               frame_tmp_uv,
                               dstWh,
                               dstWh / 2
            );
        } catch (...) {
            env->ReleaseByteArrayElements(buffer_, (jbyte *) buffer, JNI_ABORT);
            env->ThrowNew(env->FindClass("java/lang/Exception"), "ProcessFrame() error");
            return (jint) lineFlags;
        }

        env->ReleaseByteArrayElements(buffer_, (jbyte *) buffer, JNI_ABORT);

        return lineFlags;
    }
}
