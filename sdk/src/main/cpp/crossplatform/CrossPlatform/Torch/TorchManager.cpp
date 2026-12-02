
#include "TorchManager.h"

#define kNonTorchTries 10

CTorchManager::CTorchManager() : _status(false), _counter(0)
{
}

CTorchManager::~CTorchManager()
{
    SetStatus(false);
}

void CTorchManager::SetDelegate(const shared_ptr<ITorchDelegate>& delegate)
{
    _torchDelegate = delegate;
}

void CTorchManager::SetStatus(bool status)
{
    // Atomic swap so a manual toggle and the auto-torch trigger cannot both
    // pass the guard and notify the delegate twice for the same transition.
    bool previous = _status.exchange(status);
    if (previous == status) return;

    if (!status) ResetCounter();

    if (_torchDelegate) {
        _torchDelegate->TorchStatusDidChange(status);
    }
}

bool CTorchManager::GetStatus() const
{
    return _status.load();
}

void CTorchManager::IncrementCounter()
{
    if (_counter.fetch_add(1) + 1 > kNonTorchTries) {
        SetStatus(true);
    }
}

void CTorchManager::ResetCounter()
{
    _counter.store(0);
}
