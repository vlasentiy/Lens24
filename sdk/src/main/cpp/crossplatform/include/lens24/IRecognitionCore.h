#ifndef LENS24_IRECOGNITION_CORE_H
#define LENS24_IRECOGNITION_CORE_H

#include <memory>
#include <string>
#include <opencv2/opencv.hpp>
#include "lens24/Enums.h"
#include "lens24/PixelFormat.h"

typedef enum DetectedLineFlags {
    DetectedLineNoneFlag = 0,
    DetectedLineTopFlag = 1,
    DetectedLineBottomFlag = 2,
    DetectedLineLeftFlag = 4,
    DetectedLineRightFlag = 8
} DetectedLineFlags;

class IRecognitionResult;
class IRecognitionCoreDelegate;
class ITorchDelegate;

class IRecognitionCore {
public:
    virtual ~IRecognitionCore() {}

    static bool GetInstance(std::shared_ptr<IRecognitionCore>& recognitionCore,
                            const std::shared_ptr<IRecognitionCoreDelegate>& recognitionDelegate,
                            const std::shared_ptr<ITorchDelegate>& torchDelegate,
                            int bytesPerRow);

    virtual void SetRecognitionMode(Lens24Mode flag) = 0;

    /** Returns false when any enabled recognizer failed to load its model or cascade. */
    virtual bool Deploy() = 0;

    virtual void SetPathNumberRecognitionModel(const std::string& path) = 0;
    virtual void SetPathNumberRecognitionStruct(const std::string& path) = 0;
    virtual void SetPathNumberLocalizationXModel(const std::string& path) = 0;
    virtual void SetPathNumberLocalizationXStruct(const std::string& path) = 0;
    virtual void SetPathNumberLocalizationYModel(const std::string& path) = 0;
    virtual void SetPathNumberLocalizationYStruct(const std::string& path) = 0;
    virtual void SetPathDateRecognitionModel(const std::string& path) = 0;
    virtual void SetPathDateRecognitionStruct(const std::string& path) = 0;
    virtual void SetPathDateLocalization0Model(const std::string& path) = 0;
    virtual void SetPathDateLocalization0Struct(const std::string& path) = 0;
    virtual void SetPathDateLocalization1Model(const std::string& path) = 0;
    virtual void SetPathDateLocalization1Struct(const std::string& path) = 0;
    virtual void SetPathDateLocalizationViola(const std::string& path) = 0;
    virtual void SetPathNameYLocalizationViola(const std::string& path) = 0;
    virtual void SetPathNameLocalizationXModel(const std::string& path) = 0;
    virtual void SetPathNameLocalizationXStruct(const std::string& path) = 0;
    virtual void SetPathNameSpaceCharModel(const std::string& path) = 0;
    virtual void SetPathNameSpaceCharStruct(const std::string& path) = 0;
    virtual void SetPathNameListTxt(const std::string& path) = 0;

    virtual void SetOrientation(Lens24Orientation orientation) = 0;

    virtual bool IsIdle() const = 0;
    virtual void SetIdle(bool isIdle) = 0;
    virtual void ResetResult() = 0;
    virtual void SetTorchStatus(bool status) = 0;

    virtual cv::Rect CalcWorkingArea(cv::Size frameSize, int captureAreaWidth) = 0;

    /** bytesPerRow is the Y-plane stride; frame height is derived from bufferSizeY. */
    virtual void ProcessFrame(DetectedLineFlags& edgeFlags,
                              void* bufferY,
                              void* bufferUV,
                              size_t bufferSizeY,
                              size_t bufferSizeUV,
                              int bytesPerRow,
                              Lens24PixelFormat fmt) = 0;
};

#endif /* LENS24_IRECOGNITION_CORE_H */
