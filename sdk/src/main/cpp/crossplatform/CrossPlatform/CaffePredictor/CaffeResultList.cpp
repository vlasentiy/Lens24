
#include "CaffeResultList.h"


CCaffeResultList::~CCaffeResultList()
{
}


void CCaffeResultList::PushBack(const shared_ptr<INeuralNetworkResult>& result)
{
    _resultList.push_back(result);
}

void CCaffeResultList::Clear()
{
    _resultList.clear();
}


int CCaffeResultList::Size() const
{
    return (int)_resultList.size();
}

shared_ptr<INeuralNetworkResult> CCaffeResultList::GetAtIndex(int idx)
{
    // Returns null rather than throwing: callers run on a detached thread where an
    // escaping exception would call std::terminate.
    if (idx < 0 || idx >= (int)_resultList.size()) {
        return nullptr;
    }

    return _resultList[idx];
}

float CCaffeResultList::GetMeanConfidence() const
{
    if (_resultList.empty()) {
        return 0.f;
    }

    float blockConfidence = 0.f;
    for(auto it=this->Begin(); it != this->End(); ++it)
    {
        shared_ptr<INeuralNetworkResult> result = *it;
        blockConfidence += result->GetMaxProbability();
    }

    return blockConfidence / static_cast<float>(_resultList.size());
}
