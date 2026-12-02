
#ifndef TorchManager_h
#define TorchManager_h

#include <atomic>

#include "ITorchManager.h"
#include "ITorchDelegate.h"

class CTorchManager : public ITorchManager
{
    
public:
    CTorchManager();
    
    virtual ~CTorchManager();
    
public:
    virtual void SetDelegate(const shared_ptr<ITorchDelegate>& delegate);
    virtual void SetStatus(bool status);
    virtual bool GetStatus() const;
    virtual void IncrementCounter();
    virtual void ResetCounter();

private:
    
    shared_ptr<ITorchDelegate> _torchDelegate;
    /// Read/written from the main thread (manual toggle) and the recognition thread (auto torch).
    std::atomic<bool> _status;
    std::atomic<int> _counter;
};

#endif /* TorchManager_h */
