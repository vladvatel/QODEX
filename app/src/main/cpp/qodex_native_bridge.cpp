#include <jni.h>
#include <string>
#include <sys/resource.h>
#include <unistd.h>
#include <android/log.h>

#define QODEX_LOG_TAG "QodexNativeBridge"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, QODEX_LOG_TAG, __VA_ARGS__)

namespace {

const char* currentAbi() {
#if defined(__aarch64__)
    return "arm64-v8a";
#elif defined(__arm__)
    return "armeabi-v7a";
#elif defined(__x86_64__)
    return "x86_64";
#elif defined(__i386__)
    return "x86";
#else
    return "unknown";
#endif
}

bool applyMemoryRlimitMb(int maxMemoryMb) {
    if (maxMemoryMb <= 0) return true;
    struct rlimit limit{};
    rlim_t bytes = static_cast<rlim_t>(maxMemoryMb) * 1024ULL * 1024ULL;
    limit.rlim_cur = bytes;
    limit.rlim_max = bytes;
    return setrlimit(RLIMIT_AS, &limit) == 0;
}

} // namespace

extern "C" {

JNIEXPORT jstring JNICALL
Java_com_example_qodex_engine_runtime_QodexNativeBridge_nativeProbeRuntimeAbi(
        JNIEnv* env,
        jobject /* thiz */) {
    LOGI("Probing QODEX native ABI: %s", currentAbi());
    return env->NewStringUTF(currentAbi());
}

/**
 * [TODO-ANDROID-STUDIO] Implement dlopen() + stdout/stderr pipe redirection for
 * compiled C/C++ shared user libraries (Android API 29+ W^X compliant) and embedded
 * CPython/PHP SAPI entrypoints inside forked worker processes with applyMemoryRlimitMb().
 */
JNIEXPORT jint JNICALL
Java_com_example_qodex_engine_runtime_QodexNativeBridge_nativeApplySandboxLimits(
        JNIEnv* /* env */,
        jobject /* thiz */,
        jint maxMemoryMb) {
    return applyMemoryRlimitMb(static_cast<int>(maxMemoryMb)) ? 0 : -1;
}

} // extern "C"
