#ifndef LENS24_IRECOGNITION_CORE_DELEGATE_H
#define LENS24_IRECOGNITION_CORE_DELEGATE_H

#include <memory>
#include <opencv2/opencv.hpp>
#include "lens24/Enums.h"

using namespace std;

class IRecognitionResult;

class IRecognitionCoreDelegate {
public:
    virtual ~IRecognitionCoreDelegate() {}

    static bool GetInstance(shared_ptr<IRecognitionCoreDelegate>& recognitionDelegate,
                            void* platformDelegate = NULL,
                            void* recognizer = NULL);

    virtual void RecognitionDidFinish(const shared_ptr<IRecognitionResult>& result, Lens24Mode resultFlags) = 0;
    virtual void CardImageDidExtract(cv::Mat cardImage) = 0;
};

#endif /* LENS24_IRECOGNITION_CORE_DELEGATE_H */
