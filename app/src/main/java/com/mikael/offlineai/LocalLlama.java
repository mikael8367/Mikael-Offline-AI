package com.mikael.offlineai;

import java.io.File;

/** Java facade for the on-device llama.cpp JNI runtime. */
public final class LocalLlama {
    private static final int CONTEXT_SIZE = 1024;
    private static final int THREADS = 3;
    private static volatile boolean nativeAvailable;

    static {
        try {
            System.loadLibrary("mikael_llama");
            nativeAvailable = true;
        } catch (UnsatisfiedLinkError error) {
            nativeAvailable = false;
        }
    }

    private LocalLlama() {}

    private static native String nativeLoadModel(String path, int contextSize, int threads);
    private static native String nativeGenerate(String prompt, int maxTokens);
    private static native void nativeUnloadModel();

    public static boolean isAvailable() {
        return nativeAvailable;
    }

    public static synchronized void load(String modelPath) throws Exception {
        if (!nativeAvailable) {
            throw new Exception("O motor nativo não está incluído neste APK. Confira se o build ARM64 terminou corretamente.");
        }
        File model = new File(modelPath);
        if (!model.isFile() || !model.canRead() || model.length() <= 0) {
            throw new Exception("O arquivo GGUF não existe, está vazio ou não pode ser lido.");
        }

        String error = nativeLoadModel(model.getAbsolutePath(), CONTEXT_SIZE, THREADS);
        if (error != null && !error.isEmpty()) throw new Exception(error);
    }

    public static synchronized String generate(String modelPath, String prompt) throws Exception {
        load(modelPath);
        String result = nativeGenerate(prompt, 128);
        if (result == null || result.isEmpty()) {
            throw new Exception("O modelo local não retornou uma resposta.");
        }
        if (result.startsWith("O motor ") || result.startsWith("Falha ")
                || result.startsWith("Não foi possível") || result.startsWith("Nenhum modelo")
                || result.startsWith("Digite ") || result.startsWith("A mensagem ")) {
            throw new Exception(result);
        }
        return result;
    }

    public static synchronized void unload() {
        if (nativeAvailable) nativeUnloadModel();
    }
}
