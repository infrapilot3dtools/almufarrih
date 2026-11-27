package com.infrapilot.voicetotext;

public class WhisperJni {
    static {
        try { System.loadLibrary("c++_shared"); } catch (Throwable ignored) {}
        System.loadLibrary("ggml-base");
        System.loadLibrary("ggml-cpu");
        System.loadLibrary("ggml");
        System.loadLibrary("whisper");
        System.loadLibrary("whisper-jni");
    }
    public static native long init(String modelPath);
    public static native String transcribe(long ctx, float[] pcm, String lang, boolean beam, String prompt, int audioCtx);
    public static native void freeCtx(long ctx);
}
