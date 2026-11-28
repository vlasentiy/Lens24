
#ifndef RecognitionCore_h
#define RecognitionCore_h


#include <atomic>
#include <condition_variable>
#include <memory>
#include <mutex>
#include <thread>
#include "IRecognitionCore.h"
#include "IFrameStorage.h"
#include "IRecognitionCoreDelegate.h"

class IEdgesDetector;
class IRecognitionResult;
class IServiceContainer;
class INumberRecognizer;
class IDateRecognizer;
class ITorchManager;
class ITorchDelegate;
class INameRecognizer;


class CRecognitionCore : public IRecognitionCore, public std::enable_shared_from_this<CRecognitionCore>
{
    
public:
    CRecognitionCore(const shared_ptr<IRecognitionCoreDelegate>& delegate, const shared_ptr<ITorchDelegate>& torchDelegate, int bytesPerRow);
    
    virtual ~CRecognitionCore();
    
public:
    
    virtual void SetRecognitionMode(Lens24Mode flag);
    
    virtual bool Deploy();
    
    virtual void SetPathNumberRecognitionModel(const string& path);
    virtual void SetPathNumberRecognitionStruct(const string& path);
    
    virtual void SetPathNumberLocalizationXModel(const string& path);
    virtual void SetPathNumberLocalizationXStruct(const string& path);
    
    virtual void SetPathNumberLocalizationYModel(const string& path);
    virtual void SetPathNumberLocalizationYStruct(const string& path);
    
    virtual void SetPathDateRecognitionModel(const string& path);
    virtual void SetPathDateRecognitionStruct(const string& path);
    
    virtual void SetPathDateLocalization0Model(const string& path);
    virtual void SetPathDateLocalization0Struct(const string& path);
    
    virtual void SetPathDateLocalization1Model(const string& path);
    virtual void SetPathDateLocalization1Struct(const string& path);
    
    virtual void SetPathDateLocalizationViola(const string& path);
    
    virtual void SetPathNameYLocalizationViola(const string& path);
    
    virtual void SetPathNameLocalizationXModel(const string& path);
    virtual void SetPathNameLocalizationXStruct(const string& path);

    virtual void SetPathNameSpaceCharModel(const string& path);
    virtual void SetPathNameSpaceCharStruct(const string& path);
    
    virtual void SetPathNameListTxt(const string& path);
    
    virtual void SetOrientation(Lens24Orientation orientation);
    
    virtual bool IsIdle() const;
    virtual void SetIdle(bool isIdle);
    virtual void ResetResult();
    
    virtual void SetTorchStatus(bool status);
    
    virtual cv::Rect CalcWorkingArea(cv::Size frameSize, int captureAreaWidth);
    
    virtual void ProcessFrame(DetectedLineFlags& edgeFlags, void* bufferY, void* bufferUV,
                              size_t bufferSizeY, size_t bufferSizeUV, int bytesPerRow,
                              Lens24PixelFormat fmt);

private:
    bool ConfigureFrameGeometry(size_t bufferSizeY, size_t bufferSizeUV, int bytesPerRow);
    cv::Mat CaptureView();
    /** One aligned RGB card mat per recognition pass; shared by result thumbnail and grab-card. */
    cv::Mat EnsureCachedCaptureView();
    void ProcessFrameThreaded(const cv::Mat& frame, const vector<ParametricLine>& edges);
    void Recognize();
    bool RecognizeNumber();
    bool RecognizeDate();
    bool RecognizeName();
    void FinishRecognition();
    void Shutdown();
    void ClearBusy();
    
private:
    
    shared_ptr<IRecognitionCoreDelegate> _delegate;
    shared_ptr<IServiceContainer> _serviceContainerPtr;
    
    weak_ptr<IFrameStorage> _frameStorage;
    weak_ptr<IEdgesDetector> _edgesDetector;
    weak_ptr<IRecognitionResult> _recognitionResult;
    
    weak_ptr<IDateRecognizer> _dateRecognizer;
    weak_ptr<INumberRecognizer> _numberRecognizer;
    weak_ptr<INameRecognizer> _nameRecognizer;
    weak_ptr<ITorchManager> _torchManager;
    
    atomic<bool> _isIdle;
    atomic<bool> _isBusy;
    
    cv::Mat _currentFrame;
    cv::Mat _cachedCaptureView;
    vector<ParametricLine> _edges;
    atomic<size_t> _bufferSizeY;
    atomic<size_t> _bufferSizeUV;
    atomic<int> _bytesPerRow;
    atomic<int> _dateRecognitionAttempts;
    atomic<Lens24PixelFormat> _pixelFormat;
    
    Lens24Orientation _orientation;
    
    Lens24Mode _mode;
    
    bool _deployed;

    std::atomic<bool> _shuttingDown;
    std::mutex _isBusyMutex;
    std::condition_variable _isBusyVar;

    std::mutex _workerMutex;
    std::thread _workerThread;
};

#endif /* RecognitionCore_h */
