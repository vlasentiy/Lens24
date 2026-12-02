
#include <thread>
#include <utility>

#include "RecognitionCore.h"
#include "IServiceContainer.h"
#include "IFrameStorage.h"
#include "IEdgesDetector.h"
#include "IRecognitionResult.h"
#include "IDateRecognizer.h"
#include "INumberRecognizer.h"
#include "ITorchDelegate.h"
#include "ITorchManager.h"
#include "INameRecognizer.h"

#include "Utils.h"

#define kDateRecognitionAttempts  5

bool IRecognitionCore::GetInstance(shared_ptr<IRecognitionCore> &recognitionCore,
                                   const shared_ptr<IRecognitionCoreDelegate>& recognitionDelegate,
                                   const shared_ptr<ITorchDelegate>& torchDelegate, int bytesPerRow)
{
    recognitionCore = make_shared<CRecognitionCore>(recognitionDelegate, torchDelegate, bytesPerRow);
    return recognitionCore != 0;
}

CRecognitionCore::CRecognitionCore(const shared_ptr<IRecognitionCoreDelegate>& delegate, const shared_ptr<ITorchDelegate>& torchDelegate, int bytesPerRow) : _delegate(delegate), _orientation(Lens24OrientationPortrait), _mode(Lens24ModeNone), _deployed(false), _shuttingDown(false)
{
    _isIdle.store(false);
    _isBusy.store(false);
    _bufferSizeY.store(0);
    _bufferSizeUV.store(0);
    _bytesPerRow.store(0);
    _dateRecognitionAttempts.store(0);
    _pixelFormat.store(Lens24PixelFormat::NV12);
    
    IServiceContainerFactory::CreateServiceContainer(_serviceContainerPtr);
    
    _serviceContainerPtr->Initialize();
    _frameStorage = _serviceContainerPtr->resolve<IFrameStorage>();
    
    // Provisional geometry; ProcessFrame re-sizes the storage from the real plane stride.
    if(bytesPerRow > 0) {
        ConfigureFrameGeometry((size_t)bytesPerRow * 1280, (size_t)bytesPerRow * 640, bytesPerRow);
    }
    
    _edgesDetector = _serviceContainerPtr->resolve<IEdgesDetector>();
    _recognitionResult = _serviceContainerPtr->resolve<IRecognitionResult>();
    _torchManager = _serviceContainerPtr->resolve<ITorchManager>();
    
    if(auto torchManager = _torchManager.lock()) {
        torchManager->SetDelegate(torchDelegate);
    }
}

CRecognitionCore::~CRecognitionCore()
{
    Shutdown();
    _isIdle.store(false);
    _edges.clear();
    _currentFrame.release();
}

void CRecognitionCore::Shutdown()
{
    _shuttingDown.store(true);
    {
        std::unique_lock<std::mutex> lock(_isBusyMutex);
        _isBusyVar.wait(lock, [this] { return !_isBusy.load(); });
    }
    std::lock_guard<std::mutex> lock(_workerMutex);
    if (_workerThread.joinable()) {
        if (_workerThread.get_id() == std::this_thread::get_id()) {
            _workerThread.detach();
        } else {
            _workerThread.join();
        }
    }
}

void CRecognitionCore::ClearBusy()
{
    _isBusy.store(false);
    _isBusyVar.notify_one();
}

void CRecognitionCore::SetRecognitionMode(Lens24Mode flag)
{
    _mode = flag;

    if (_mode&Lens24ModeNumber) {
        _numberRecognizer = _serviceContainerPtr->resolve<INumberRecognizer>();
        if(auto numberRecognizer = _numberRecognizer.lock()) {
            numberRecognizer->SetRecognitionMode(flag);
        }
    }
    if (_mode&Lens24ModeDate) {
        _dateRecognizer = _serviceContainerPtr->resolve<IDateRecognizer>();
        if(auto dateRecognizer = _dateRecognizer.lock()) {
            dateRecognizer->SetRecognitionMode(flag);
        }
    }
    if (_mode&Lens24ModeName) {
        _nameRecognizer = _serviceContainerPtr->resolve<INameRecognizer>();
        if(auto nameRecognizer = _nameRecognizer.lock()) {
            nameRecognizer->SetRecognitionMode(flag);
        }
    }
}

bool CRecognitionCore::Deploy()
{
    if (_mode == Lens24ModeNone) return false;
    
    if (auto numberRecognizer = _numberRecognizer.lock()) {
        numberRecognizer->SetDelegate(_delegate);
        if(!numberRecognizer->Deploy()) return false;
    }
    
    if (auto dateRecognizer = _dateRecognizer.lock()) {
        dateRecognizer->SetDelegate(_delegate);
        if(!dateRecognizer->Deploy()) return false;
    }
    
    if (auto nameRecognizer = _nameRecognizer.lock()) {
        nameRecognizer->SetDelegate(_delegate);
        if(!nameRecognizer->Deploy()) return false;
    }
    
    _deployed = true;
    return true;
}

void CRecognitionCore::SetOrientation(Lens24Orientation orientation)
{
    _orientation = orientation;
}

cv::Rect CRecognitionCore::CalcWorkingArea(cv::Size frameSize, int captureAreaWidth)
{
    if(auto edgesDetector = _edgesDetector.lock()) {
        return edgesDetector->CalcWorkingArea(frameSize, captureAreaWidth, _orientation);
    }
    
    return Rect(0,0,0,0);
}

void CRecognitionCore::SetIdle(bool isIdle)
{
    if (!isIdle) {
        _dateRecognitionAttempts.store(0);
        if(auto recognitionResult = _recognitionResult.lock()) {
            recognitionResult->Reset();
        }
    }
    else {
        // Going idle ends the session: drop the torch so it neither stays lit after
        // dismissal nor leaves TorchManager stuck "on" for the next session.
        SetTorchStatus(false);
    }
    
    _isIdle.store(isIdle);
}

bool CRecognitionCore::IsIdle() const
{
    return _isIdle.load();
}

void CRecognitionCore::ResetResult()
{
    _dateRecognitionAttempts.store(0);
    if(auto recognitionResult = _recognitionResult.lock()) {
        recognitionResult->Reset();
    }
}

void CRecognitionCore::SetPathNumberRecognitionModel(const string& path)
{
    if (auto numberRecognizer = _numberRecognizer.lock()) {
        numberRecognizer->SetPathNumberRecognitionModel(path);
    }
}

void CRecognitionCore::SetPathNumberRecognitionStruct(const string& path)
{
    if (auto numberRecognizer = _numberRecognizer.lock()) {
        numberRecognizer->SetPathNumberRecognitionStruct(path);
    }
}

void CRecognitionCore::SetPathNumberLocalizationXModel(const string& path)
{
    if (auto numberRecognizer = _numberRecognizer.lock()) {
        numberRecognizer->SetPathNumberLocalizationXModel(path);
    }
}

void CRecognitionCore::SetPathNumberLocalizationXStruct(const string& path)
{
    if (auto numberRecognizer = _numberRecognizer.lock()) {
        numberRecognizer->SetPathNumberLocalizationXStruct(path);
    }
}

void CRecognitionCore::SetPathNumberLocalizationYModel(const string& path)
{
    if (auto numberRecognizer = _numberRecognizer.lock()) {
        numberRecognizer->SetPathNumberLocalizationYModel(path);
    }
}

void CRecognitionCore::SetPathNumberLocalizationYStruct(const string& path)
{
    if (auto numberRecognizer = _numberRecognizer.lock()) {
        numberRecognizer->SetPathNumberLocalizationYStruct(path);
    }
}

void CRecognitionCore::SetPathDateRecognitionModel(const string& path)
{
    if (auto dateRecognizer = _dateRecognizer.lock()) {
        dateRecognizer->SetPathDateRecognitionModel(path);
    }
}

void CRecognitionCore::SetPathDateRecognitionStruct(const string& path)
{
    if (auto dateRecognizer = _dateRecognizer.lock()) {
        dateRecognizer->SetPathDateRecognitionStruct(path);
    }
}

void CRecognitionCore::SetPathDateLocalization0Model(const string& path)
{
    if (auto dateRecognizer = _dateRecognizer.lock()) {
        dateRecognizer->SetPathDateLocalization0Model(path);
    }
}

void CRecognitionCore::SetPathDateLocalization0Struct(const string& path)
{
    if (auto dateRecognizer = _dateRecognizer.lock()) {
        dateRecognizer->SetPathDateLocalization0Struct(path);
    }
}

void CRecognitionCore::SetPathDateLocalization1Model(const string& path)
{
    if (auto dateRecognizer = _dateRecognizer.lock()) {
        dateRecognizer->SetPathDateLocalization1Model(path);
    }
}

void CRecognitionCore::SetPathDateLocalization1Struct(const string& path)
{
    if (auto dateRecognizer = _dateRecognizer.lock()) {
        dateRecognizer->SetPathDateLocalization1Struct(path);
    }
}

void CRecognitionCore::SetPathDateLocalizationViola(const string& path)
{
    if (auto dateRecognizer = _dateRecognizer.lock()) {
        dateRecognizer->SetPathDateLocalizationViola(path);
    }
}

void CRecognitionCore::SetPathNameYLocalizationViola(const string& path)
{
    if (auto nameRecognizer = _nameRecognizer.lock()) {
        nameRecognizer->SetPathNameYLocalizationViola(path);
    }
}

void CRecognitionCore::SetPathNameLocalizationXModel(const string& path)
{
    if (auto nameRecognizer = _nameRecognizer.lock()) {
        nameRecognizer->SetPathNameLocalizationXModel(path);
    }
}

void CRecognitionCore::SetPathNameLocalizationXStruct(const string& path)
{
    if (auto nameRecognizer = _nameRecognizer.lock()) {
        nameRecognizer->SetPathNameLocalizationXStruct(path);
    }
}

void CRecognitionCore::SetPathNameSpaceCharModel(const string& path)
{
    if (auto nameRecognizer = _nameRecognizer.lock()) {
        nameRecognizer->SetPathNameSpaceCharModel(path);
    }
}

void CRecognitionCore::SetPathNameSpaceCharStruct(const string& path)
{
    if (auto nameRecognizer = _nameRecognizer.lock()) {
        nameRecognizer->SetPathNameSpaceCharStruct(path);
    }
}

void CRecognitionCore::SetPathNameListTxt(const string& path)
{
    if (auto nameRecognizer = _nameRecognizer.lock()) {
        nameRecognizer->SetPathNameListTxt(path);
    }
}

bool CRecognitionCore::ConfigureFrameGeometry(size_t bufferSizeY, size_t bufferSizeUV, int bytesPerRow)
{
    if (bytesPerRow <= 0 || bufferSizeY == 0 || bufferSizeUV == 0) {
        return false;
    }

    if (_bytesPerRow.load() == bytesPerRow &&
        _bufferSizeY.load() == bufferSizeY &&
        _bufferSizeUV.load() == bufferSizeUV) {
        return true;
    }

    auto frameStorage = _frameStorage.lock();
    if (!frameStorage || !frameStorage->SetBufferSizes(bufferSizeY, bufferSizeUV)) {
        return false;
    }

    _bufferSizeY.store(bufferSizeY);
    _bufferSizeUV.store(bufferSizeUV);
    _bytesPerRow.store(bytesPerRow);

    return true;
}

void CRecognitionCore::ProcessFrame(DetectedLineFlags& edgeFlags, void* bufferY,
                                    void* bufferUV, size_t bufferSizeY, size_t bufferSizeUV,
                                    int bytesPerRow, Lens24PixelFormat fmt)
{
    if (_shuttingDown.load()) {
        return;
    }

    _pixelFormat.store(fmt);

    if (IsIdle() || !_deployed) return;
    if (bufferY == nullptr || bufferUV == nullptr) return;
    if (bytesPerRow <= 0 || bufferSizeY < (size_t)bytesPerRow || bufferSizeUV == 0) return;

    // The camera can hand us a different stride than we were constructed with
    // (device/format dependent), so adopt the real geometry before touching the planes.
    if (!ConfigureFrameGeometry(bufferSizeY, bufferSizeUV, bytesPerRow)) return;

    const int frameHeight = (int)(bufferSizeY / (size_t)bytesPerRow);
    if (frameHeight <= 0) return;

    Mat frameMatY = cv::Mat(frameHeight, bytesPerRow, CV_8UC1, bufferY); //put buffer in open cv, no memory copied

    if(auto edgesDetector = _edgesDetector.lock()) {
        if(auto recognitionResult = _recognitionResult.lock()) {
            if(auto frameStorage = _frameStorage.lock()) {
                edgeFlags = edgesDetector->DetectEdges(frameMatY, _edges, _currentFrame);
                if (edgeFlags&DetectedLineTopFlag &&  edgeFlags&DetectedLineBottomFlag
                    && edgeFlags&DetectedLineLeftFlag && edgeFlags&DetectedLineRightFlag) {
                    if (!_isBusy.load()) {
                        _isBusy.store(true);

                        if (!(recognitionResult->GetRecognitionStatus() & RecognitionStatusNumber)) {
                            frameStorage->SetRawY(frameMatY.data, bufferUV, _edges, _orientation);
                        }

                        // Snapshot frame/edges before spawning — DetectEdges keeps
                        // updating _currentFrame on the camera thread while we recognize.
                        const cv::Mat frameSnapshot = _currentFrame.clone();
                        const vector<ParametricLine> edgesSnapshot = _edges;

                        // Keep the core alive for the whole run: the owning ObjC object can be
                        // released while this thread is still inside the recognizers.
                        shared_ptr<CRecognitionCore> strongSelf = shared_from_this();

                        std::lock_guard<std::mutex> workerLock(_workerMutex);
                        if (_workerThread.joinable()) {
                            _workerThread.join();
                        }

                        if (_shuttingDown.load()) {
                            ClearBusy();
                            return;
                        }

                        _workerThread = std::thread([strongSelf, frameSnapshot, edgesSnapshot] {
                            // An exception escaping a thread entry point calls std::terminate,
                            // so a bad frame must never propagate out of here.
                            try {
                                strongSelf->ProcessFrameThreaded(frameSnapshot, edgesSnapshot);
                            }
                            catch (const std::exception&) {
                                strongSelf->ClearBusy();
                            }
                            catch (...) {
                                strongSelf->ClearBusy();
                            }
                        });
                    }
                }
            }
        }
    }
}

void CRecognitionCore::FinishRecognition()
{
    if(auto frameStorage = _frameStorage.lock()) {
        frameStorage->PopFrame();
    }
    ClearBusy();
}

void CRecognitionCore::ProcessFrameThreaded(const cv::Mat& frame, const vector<ParametricLine>& edges)
{
    if(auto frameStorage = _frameStorage.lock()) {
        if(frameStorage->SetRawFrame(frame, edges, _orientation)) {
            Recognize();
        }
        else {
            ClearBusy();
        }
    }
}

void CRecognitionCore::Recognize()
{
    if (auto recognitionResult = _recognitionResult.lock()) {
        _cachedCaptureView.release();

        // number
        if (_mode&Lens24ModeNumber &&
            !(recognitionResult->GetRecognitionStatus()&RecognitionStatusNumber)) {
            if (!RecognizeNumber()) {
                FinishRecognition();
                return;
            }
        }

        // date
        if (_mode&Lens24ModeDate &&
            !(recognitionResult->GetRecognitionStatus() & RecognitionStatusDate)) {
            if (_dateRecognitionAttempts.load() < kDateRecognitionAttempts) {
                if (!RecognizeDate()) {
                    FinishRecognition();
                    return;
                }
            } else {
                // Max attempts reached without a date — mark phase done so we do not retry
                // forever after each successful number/name pass (attempt counter resets at end).
                recognitionResult->SetRecognitionStatus(RecognitionStatusDate);
            }
        }
        
        if (_mode&Lens24ModeDate || _mode&Lens24ModeNumber) {
            _delegate->RecognitionDidFinish(recognitionResult, (Lens24Mode)(Lens24ModeNumber|Lens24ModeDate));
        }

        // name — finish only when Name is enabled (avoids a second completed callback)
        if (_mode&Lens24ModeName) {
            if (!(recognitionResult->GetRecognitionStatus() & RecognitionStatusName)) {
                if (!RecognizeName()) {
                    // Holder name is best-effort; mark phase done so later passes do not retry.
                    recognitionResult->SetRecognitionStatus(RecognitionStatusName);
                }
            }
            _delegate->RecognitionDidFinish(recognitionResult, Lens24ModeName);
        }

        // After text phases so grab works with any combo (incl. name-only)
        if (_mode&Lens24ModeGrabCardImage) {
            cv::Mat cardMat;
            if (!_cachedCaptureView.empty()) {
                cardMat = std::move(_cachedCaptureView);
            } else {
                cardMat = CaptureView();
            }
            if (!cardMat.empty()) {
                _delegate->CardImageDidExtract(std::move(cardMat));
            }
        }

        _isIdle.store(true);
        FinishRecognition();
        _dateRecognitionAttempts.store(0);
        SetTorchStatus(false);
    }
}

bool CRecognitionCore::RecognizeName()
{
    shared_ptr<INeuralNetworkResultList> result;
    
    if(auto frameStorage = _frameStorage.lock()) {
        if(auto nameRecognizer = _nameRecognizer.lock()) {
            if(auto recognitionResult = _recognitionResult.lock()) {
                Mat frame;
                frameStorage->GetCurrentFrame(frame);
                
                vector<cv::Mat> samples;
                std::string postprocessedName = "";
                result = nameRecognizer->Process(frame, samples, postprocessedName);
                
                if (result) {
                    recognitionResult->SetNameResult(result);
                    recognitionResult->SetPostprocessedName(postprocessedName);
                }
            }
        }
    }
    
    return result != nullptr;
}

bool CRecognitionCore::RecognizeNumber()
{
    cv::Rect boundingRect;
    shared_ptr<INeuralNetworkResultList> result;
    
    if(auto frameStorage = _frameStorage.lock()) {
        if(auto numberRecognizer = _numberRecognizer.lock()) {
            if(auto recognitionResult = _recognitionResult.lock()) {
                Mat frame;
                frameStorage->GetCurrentFrame(frame);
                result = numberRecognizer->Process(frame, boundingRect);
                if(result) {
                    recognitionResult->SetNumberResult(result);
                    recognitionResult->SetNumberRect(boundingRect);
                    // Thumbnail for result/Flutter: aligned RGB from YUV (same path as grab-card),
                    // not the grayscale OCR tile from GetCurrentFrame().
                    cv::Mat colorCard = EnsureCachedCaptureView();
                    if (!colorCard.empty()) {
                        recognitionResult->SetCardImage(colorCard.clone());
                    } else {
                        recognitionResult->SetCardImage(frame.clone());
                    }
                }
                if(auto torchManager = _torchManager.lock()) {
                    torchManager->IncrementCounter();
                }
            }
        }
    }

    return result != nullptr;
}

bool CRecognitionCore::RecognizeDate()
{
    cv::Rect boundingRect;
    shared_ptr<INeuralNetworkResultList> result;
    if(auto frameStorage = _frameStorage.lock()) {
        if(auto dateRecognizer = _dateRecognizer.lock()) {
            if(auto recognitionResult = _recognitionResult.lock()) {
                Mat frame;
                frameStorage->GetCurrentFrame(frame);
                
                vector<cv::Mat> samples;
                result = dateRecognizer->Process(frame, samples, boundingRect);
                
                _dateRecognitionAttempts.fetch_add(1);
                if (result) {
                    _isIdle.store(true);
                    recognitionResult->SetDateResult(result);
                    recognitionResult->SetDateRect(boundingRect);
                }
            }
        }
    }
    
    return result != nullptr;
}

void CRecognitionCore::SetTorchStatus(bool status)
{
    if(auto torchManager = _torchManager.lock()) {
        torchManager->SetStatus(status);
    }
}


cv::Mat CRecognitionCore::CaptureView()
{
    Mat normalizedMat;

    if (auto frameStorage = _frameStorage.lock()) {
        if (auto edgesDetector = _edgesDetector.lock()) {
            const size_t bufferSizeY = _bufferSizeY.load();
            const size_t bufferSizeUV = _bufferSizeUV.load();
            const int bytesPerRow = _bytesPerRow.load();

            if (bufferSizeY == 0 || bufferSizeUV == 0 || bytesPerRow <= 0) {
                return normalizedMat;
            }

            const void* srcY = frameStorage->GetYMat();
            const void* srcUV = frameStorage->GetUVMat();
            if (srcY == nullptr || srcUV == nullptr) {
                return normalizedMat;
            }

            const int heightY = (int)(bufferSizeY / (size_t)bytesPerRow);
            if (heightY <= 0) {
                return normalizedMat;
            }

            const Lens24PixelFormat fmt = _pixelFormat.load();
            Mat colorMat;

            if (fmt == Lens24PixelFormat::I420) {
                const size_t planeWidth = (size_t)(bytesPerRow / 2);
                const size_t planeHeight = (size_t)(heightY / 2);
                const size_t planeSize = planeWidth * planeHeight;
                if (planeSize == 0 || bufferSizeUV < planeSize * 2) {
                    return normalizedMat;
                }

                std::vector<unsigned char> imgBuffer(bufferSizeY + planeSize * 2);
                memcpy(imgBuffer.data(), srcY, bufferSizeY);

                const uint8_t* planeBaseAddress = static_cast<const uint8_t*>(srcUV);
                const uint8_t* uPlane = planeBaseAddress;
                const uint8_t* vPlane = planeBaseAddress + planeSize;
                memcpy(imgBuffer.data() + bufferSizeY, uPlane, planeSize);
                memcpy(imgBuffer.data() + bufferSizeY + planeSize, vPlane, planeSize);

                Mat yuv((int)(heightY + heightY / 2), bytesPerRow, CV_8UC1, imgBuffer.data());
                cvtColor(yuv, colorMat, cv::COLOR_YUV2RGB_I420);
            } else {
                const int heightUV = (int)(bufferSizeUV / (size_t)bytesPerRow);
                if (heightUV <= 0) {
                    return normalizedMat;
                }

                std::vector<unsigned char> imgBuffer(bufferSizeY + bufferSizeUV);
                memcpy(imgBuffer.data(), srcY, bufferSizeY);
                memcpy(imgBuffer.data() + bufferSizeY, srcUV, bufferSizeUV);

                Mat yuv(heightY + heightUV, bytesPerRow, CV_8UC1, imgBuffer.data());
                const int cvtCode = (fmt == Lens24PixelFormat::NV21) ? CV_YUV2BGR_NV21 : CV_YUV2BGR_NV12;
                cvtColor(yuv, colorMat, cvtCode);
            }

            const cv::Rect windowRect = edgesDetector->GetInternalWindowRect();
            if (!CUtils::ValidateROI(colorMat, windowRect)) {
                return normalizedMat;
            }

            Mat refinedMat = colorMat(windowRect);

            vector<ParametricLine> lines = frameStorage->GetEdges();
            frameStorage->NormalizeMatrix(refinedMat, lines, normalizedMat);

            Lens24Orientation orientation = frameStorage->GetYUVOrientation();

            if (orientation != Lens24OrientationPortraitUpsideDown &&
                orientation != Lens24OrientationPortrait) {
                CUtils::RotateMatrix90n(normalizedMat, normalizedMat, 90);
            }

            if (normalizedMat.empty()) {
                return normalizedMat;
            }

            cv::resize(normalizedMat, normalizedMat, cv::Size(660, 416));
        }
    }

    return normalizedMat;
}

cv::Mat CRecognitionCore::EnsureCachedCaptureView()
{
    if (_cachedCaptureView.empty()) {
        _cachedCaptureView = CaptureView();
    }
    return _cachedCaptureView;
}
