#ifndef JniHelpers_h
#define JniHelpers_h

#include <jni.h>

inline void DeleteGlobalRef(JavaVM* jvm, jobject ref)
{
    if (jvm == nullptr || ref == nullptr) {
        return;
    }

    JNIEnv* env = nullptr;
    bool needDetach = false;
    const jint envResult = jvm->GetEnv(reinterpret_cast<void**>(&env), JNI_VERSION_1_6);
    if (envResult == JNI_EDETACHED) {
        if (jvm->AttachCurrentThread(&env, nullptr) != 0) {
            return;
        }
        needDetach = true;
    } else if (envResult != JNI_OK) {
        return;
    }

    env->DeleteGlobalRef(ref);
    if (needDetach) {
        jvm->DetachCurrentThread();
    }
}

inline JNIEnv* AttachCurrentThreadIfNeeded(JavaVM* jvm, bool& needDetach)
{
    needDetach = false;
    if (jvm == nullptr) {
        return nullptr;
    }

    JNIEnv* env = nullptr;
    const jint envResult = jvm->GetEnv(reinterpret_cast<void**>(&env), JNI_VERSION_1_6);
    if (envResult == JNI_EDETACHED) {
        if (jvm->AttachCurrentThread(&env, nullptr) != 0) {
            return nullptr;
        }
        needDetach = true;
    } else if (envResult != JNI_OK) {
        return nullptr;
    }

    return env;
}

inline bool ClearJniException(JNIEnv* env)
{
    if (env == nullptr || !env->ExceptionCheck()) {
        return false;
    }
    env->ExceptionClear();
    return true;
}

#endif
