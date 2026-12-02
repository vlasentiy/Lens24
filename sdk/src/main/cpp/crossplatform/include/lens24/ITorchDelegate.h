#ifndef LENS24_ITORCH_DELEGATE_H
#define LENS24_ITORCH_DELEGATE_H

#include <memory>

using namespace std;

class ITorchDelegate {
public:
    virtual ~ITorchDelegate() {}

    static bool GetInstance(shared_ptr<ITorchDelegate>& torchDelegate, void* platformDelegate = NULL);

    virtual void TorchStatusDidChange(bool status) = 0;
};

#endif /* LENS24_ITORCH_DELEGATE_H */
