#ifndef LENS24_INEURAL_NETWORK_RESULT_LIST_H
#define LENS24_INEURAL_NETWORK_RESULT_LIST_H

#include "lens24/IBaseObj.h"
#include "lens24/INeuralNetworkResult.h"

using namespace std;

class INeuralNetworkResultList : public IBaseObj {
public:
    virtual ~INeuralNetworkResultList() {}

    typedef vector<shared_ptr<INeuralNetworkResult>>::iterator ResultIterator;
    typedef vector<shared_ptr<INeuralNetworkResult>>::const_iterator ConstResultIterator;

    virtual void PushBack(const shared_ptr<INeuralNetworkResult>& result) = 0;
    virtual int Size() const = 0;
    virtual void Clear() = 0;
    virtual ResultIterator Begin() = 0;
    virtual ConstResultIterator Begin() const = 0;
    virtual ResultIterator End() = 0;
    virtual ConstResultIterator End() const = 0;
    virtual shared_ptr<INeuralNetworkResult> GetAtIndex(int idx) = 0;
    virtual float GetMeanConfidence() const = 0;
};

#endif /* LENS24_INEURAL_NETWORK_RESULT_LIST_H */
