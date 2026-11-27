#include <jni.h>
#include <string>
#include <cstdint>
#include "whisper.h"

extern "C" {

JNIEXPORT jlong JNICALL Java_com_infrapilot_voicetotext_WhisperJni_init(JNIEnv* env, jclass, jstring modelPath) {
    const char* path = env->GetStringUTFChars(modelPath, 0);
    whisper_context_params cparams = whisper_context_default_params();
    cparams.flash_attn = true;
    whisper_context* ctx = whisper_init_from_file_with_params(path, cparams);
    env->ReleaseStringUTFChars(modelPath, path);
    return (jlong)(uintptr_t)ctx;
}

JNIEXPORT jstring JNICALL Java_com_infrapilot_voicetotext_WhisperJni_transcribe(JNIEnv* env, jclass, jlong ctxPtr, jfloatArray pcm, jstring lang, jboolean beam, jstring prompt, jint audioCtx) {
    whisper_context* ctx = (whisper_context*)(uintptr_t)ctxPtr;
    if (!ctx) return env->NewStringUTF("");
    jfloat* data = env->GetFloatArrayElements(pcm, 0);
    int n = (int)env->GetArrayLength(pcm);
    const char* language = env->GetStringUTFChars(lang, 0);
    const char* prm = prompt ? env->GetStringUTFChars(prompt, 0) : nullptr;

    whisper_full_params params = whisper_full_default_params(beam ? WHISPER_SAMPLING_BEAM_SEARCH : WHISPER_SAMPLING_GREEDY);
    if (beam) params.beam_search.beam_size = 5;
    params.language = language;
    params.translate = false;
    params.print_progress = false;
    params.print_realtime = false;
    params.print_timestamps = false;
    params.print_special = false;
    params.no_timestamps = false;
    params.n_threads = 6;
    if (audioCtx > 0) params.audio_ctx = audioCtx;
    if (prm && prm[0]) params.initial_prompt = prm;

    std::string out;
    if (whisper_full(ctx, params, data, n) == 0) {
        int nseg = whisper_full_n_segments(ctx);
        for (int i = 0; i < nseg; i++) {
            long long t0 = (long long)whisper_full_get_segment_t0(ctx, i) * 10;
            long long t1 = (long long)whisper_full_get_segment_t1(ctx, i) * 10;
            const char* txt = whisper_full_get_segment_text(ctx, i);
            out += std::to_string(t0) + "|" + std::to_string(t1) + "|";
            if (txt) {
                std::string s = txt;
                size_t p;
                while ((p = s.find('\n')) != std::string::npos) s.replace(p, 1, " ");
                out += s;
            }
            out += "\n";
        }
    }
    env->ReleaseFloatArrayElements(pcm, data, JNI_ABORT);
    env->ReleaseStringUTFChars(lang, language);
    if (prm) env->ReleaseStringUTFChars(prompt, prm);
    return env->NewStringUTF(out.c_str());
}

JNIEXPORT void JNICALL Java_com_infrapilot_voicetotext_WhisperJni_freeCtx(JNIEnv*, jclass, jlong ctxPtr) {
    whisper_context* ctx = (whisper_context*)(uintptr_t)ctxPtr;
    if (ctx) whisper_free(ctx);
}
}
