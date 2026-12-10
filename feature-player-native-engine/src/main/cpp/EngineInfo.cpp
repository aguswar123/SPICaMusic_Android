// SPDX-License-Identifier: GPL-3.0-only
#include <jni.h>
#include <oboe/Oboe.h>
#include <soxr.h>

#include <string>

extern "C" JNIEXPORT jstring JNICALL
Java_me_spica27_spicamusic_engine_NativeEngineInfo_nativeDescribe(JNIEnv* env, jobject) {
    const std::string text =
        std::string("Oboe ") + oboe::Version::Text + ", " + soxr_version();
    return env->NewStringUTF(text.c_str());
}
