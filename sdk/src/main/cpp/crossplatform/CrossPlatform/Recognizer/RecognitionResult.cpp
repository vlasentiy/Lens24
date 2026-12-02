
#include "RecognitionResult.h"
#include "INeuralNetworkResultList.h"

CRecognitionResult::CRecognitionResult() : _recognitionStatus(RecognitionStatusIdle), _postprocessedName("")
{
}

CRecognitionResult::~CRecognitionResult()
{
    Reset();
}

void CRecognitionResult::Reset()
{
    std::lock_guard<std::mutex> lock(_mutex);

    _postprocessedName = "";
    _numberResult = nullptr;
    _dateResult = nullptr;
    _nameResult = nullptr;
    
    _cardImage.release();
    _recognitionStatus = RecognitionStatusIdle;
}

shared_ptr<INeuralNetworkResultList> CRecognitionResult::GetNumberResult() const
{
    std::lock_guard<std::mutex> lock(_mutex);
    return _numberResult;
}

shared_ptr<INeuralNetworkResultList> CRecognitionResult::GetDateResult() const
{
    std::lock_guard<std::mutex> lock(_mutex);
    return _dateResult;
}

shared_ptr<INeuralNetworkResultList> CRecognitionResult::GetNameResult() const
{
    std::lock_guard<std::mutex> lock(_mutex);
    return _nameResult;
}

RecognitionStatus CRecognitionResult::GetRecognitionStatus() const
{
    std::lock_guard<std::mutex> lock(_mutex);
    return _recognitionStatus;
}

cv::Mat CRecognitionResult::GetCardImage() const
{
    std::lock_guard<std::mutex> lock(_mutex);
    return _cardImage;
}

cv::Rect CRecognitionResult::GetNumberRect() const
{
    std::lock_guard<std::mutex> lock(_mutex);
    return _numberRect;
}

cv::Rect CRecognitionResult::GetDateRect() const
{
    std::lock_guard<std::mutex> lock(_mutex);
    return _dateRect;
}

std::string CRecognitionResult::GetPostprocessedName() const
{
    std::lock_guard<std::mutex> lock(_mutex);
    return _postprocessedName;
}

void CRecognitionResult::SetNumberResult(shared_ptr<INeuralNetworkResultList> result)
{
    std::lock_guard<std::mutex> lock(_mutex);
    _numberResult = result;
    _recognitionStatus |= RecognitionStatusNumber;
}

void CRecognitionResult::SetDateResult(shared_ptr<INeuralNetworkResultList> result)
{
    std::lock_guard<std::mutex> lock(_mutex);
    _dateResult = result;
    _recognitionStatus |= RecognitionStatusDate;
}

void CRecognitionResult::SetNameResult(shared_ptr<INeuralNetworkResultList> result)
{
    std::lock_guard<std::mutex> lock(_mutex);
    _nameResult = result;
    _recognitionStatus |= RecognitionStatusName;
}


void CRecognitionResult::SetRecognitionStatus(RecognitionStatus status)
{
    std::lock_guard<std::mutex> lock(_mutex);
    // Callers test this with bitwise &, so phases must accumulate rather than replace.
    _recognitionStatus |= status;
}

void CRecognitionResult::SetCardImage(cv::Mat cardImage)
{
    std::lock_guard<std::mutex> lock(_mutex);
    _cardImage = cardImage;
}

void CRecognitionResult::SetNumberRect(cv::Rect numberRect)
{
    std::lock_guard<std::mutex> lock(_mutex);
    _numberRect = numberRect;
}

void CRecognitionResult::SetDateRect(cv::Rect dateRect)
{
    std::lock_guard<std::mutex> lock(_mutex);
    _dateRect = dateRect;
}

void CRecognitionResult::SetPostprocessedName(std::string name)
{
    std::lock_guard<std::mutex> lock(_mutex);
    _postprocessedName = name;
}
