package com.mikael.offlineai;

import java.util.Locale;

/** Small, platform-independent validation helper for local model filenames. */
public final class ModelFileValidator {
    private ModelFileValidator() {
        // Utility class.
    }

    public static boolean hasGgufExtension(String fileName) {
        return fileName != null
                && !fileName.trim().isEmpty()
                && fileName.toLowerCase(Locale.ROOT).endsWith(".gguf");
    }
}
