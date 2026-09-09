//
//  TorchDelegate.m
//  CardRecognizer
//
//  Created by Vladimir Tchernitski on 28/10/15.
//  Copyright © 2015 Vladimir Tchernitski. All rights reserved.
//

#include "ITorchDelegate.h"
#include "TorchDelegate.h"
#include "JniHelpers.h"

bool ITorchDelegate::GetInstance(shared_ptr<ITorchDelegate> &torchDelegate, void* platformDelegate/* = NULL*/)
{
    torchDelegate = make_shared<CTorchDelegate>(platformDelegate);
    return torchDelegate != 0;
}

CTorchDelegate::CTorchDelegate(void *env)
{
    JNIEnv *jenv = (JNIEnv*)env;
    jenv->GetJavaVM(&_jvm);
    _clazz = nullptr;

    jclass tmp = jenv->FindClass("lens24/ndk/RecognitionCoreNdk");
    if (tmp != nullptr) {
        _clazz = (jclass)jenv->NewGlobalRef(tmp);
        jenv->DeleteLocalRef(tmp);
        _method = jenv->GetStaticMethodID(_clazz, "onTorchStatusChanged", "(Z)V");
    }

    ClearJniException(jenv);
}

CTorchDelegate::~CTorchDelegate()
{
    DeleteGlobalRef(_jvm, reinterpret_cast<jobject>(_clazz));
    _clazz = nullptr;
}

void CTorchDelegate::TorchStatusDidChange(bool status)
{
    bool needDetach = false;
    JNIEnv* jenv = AttachCurrentThreadIfNeeded(_jvm, needDetach);
    if (jenv == nullptr || _clazz == nullptr || _method == nullptr) {
        return;
    }

    jenv->CallStaticVoidMethod(_clazz, _method, status);
    ClearJniException(jenv);

    if (needDetach) {
        _jvm->DetachCurrentThread();
    }
}

