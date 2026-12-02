#ifndef LENS24_INEURAL_NETWORK_RESULT_H
#define LENS24_INEURAL_NETWORK_RESULT_H

#include "lens24/IBaseObj.h"

using namespace std;

struct ProbabilityData {
    ProbabilityData(float maxProbability, const vector<pair<int, float>>& raw, int idx)
        : maxProbability(maxProbability), raw(raw), idx(idx) {}

    float maxProbability;
    vector<pair<int, float>> raw;
    int idx;
};

class INeuralNetworkResult : public IBaseObj {
public:
    virtual ~INeuralNetworkResult() {}

    virtual int GetMaxIndex() const = 0;
    virtual int GetMaxIndexInPossibleIndexes(const vector<int>& possibleIdxs) const = 0;
    virtual float GetMaxProbability() const = 0;
    virtual void GetSecondValue(int& secondValue, float& probabilityDiff) const = 0;
    virtual vector<pair<int, float>> GetRawResult() const = 0;
};

#endif /* LENS24_INEURAL_NETWORK_RESULT_H */
