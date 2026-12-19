package com.mikael.offlineai;

import android.app.DownloadManager;
import android.content.Context;
import android.net.Uri;
import android.os.Environment;

import java.io.File;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public final class ModelCatalog {
    public static final class Model {
        public final String id;
        public final String title;
        public final String fileName;
        public final String sizeLabel;
        public final String description;
        public final String url;
        public final boolean recommended;

        Model(String id, String title, String fileName, String sizeLabel,
              String description, String url, boolean recommended) {
            this.id = id;
            this.title = title;
            this.fileName = fileName;
            this.sizeLabel = sizeLabel;
            this.description = description;
            this.url = url;
            this.recommended = recommended;
        }
    }

    private static final List<Model> MODELS = Collections.unmodifiableList(Arrays.asList(
        new Model(
            "smollm2-360",
            "SmolLM2 360M Instruct · Q4_K_M",
            "SmolLM2-360M-Instruct-Q4_K_M.gguf",
            "aprox. 271 MB",
            "Modelo geral bem pequeno. Menos especializado em programação.",
            "https://huggingface.co/bartowski/SmolLM2-360M-Instruct-GGUF/resolve/main/SmolLM2-360M-Instruct-Q4_K_M.gguf",
            true
        ),
        new Model(
            "qwen-general-05",
            "Qwen2.5 0.5B Instruct · Q4_K_M",
            "Qwen2.5-0.5B-Instruct-Q4_K_M.gguf",
            "aprox. 398 MB",
            "Modelo geral compacto para conversas e tarefas simples.",
            "https://huggingface.co/bartowski/Qwen2.5-0.5B-Instruct-GGUF/resolve/main/Qwen2.5-0.5B-Instruct-Q4_K_M.gguf",
            true
        ),
        new Model(
            "qwen-coder-05",
            "Qwen2.5-Coder 0.5B · Q4_K_M",
            "Qwen2.5-Coder-0.5B-Instruct-Q4_K_M.gguf",
            "aprox. 398 MB",
            "Modelo compacto especializado em código. Melhor primeiro teste para programação em celulares modestos.",
            "https://huggingface.co/bartowski/Qwen2.5-Coder-0.5B-Instruct-GGUF/resolve/main/Qwen2.5-Coder-0.5B-Instruct-Q4_K_M.gguf",
            true
        ),
        new Model(
            "qwen-coder-15",
            "Qwen2.5-Coder 1.5B · Q4_K_M",
            "Qwen2.5-Coder-1.5B-Instruct-Q4_K_M.gguf",
            "aprox. 986 MB",
            "Modelo maior. Pode consumir RAM demais e ficar lento em aparelhos de entrada.",
            "https://huggingface.co/bartowski/Qwen2.5-Coder-1.5B-Instruct-GGUF/resolve/e19732d7cef41d0776ccebee16325e41d94c59af/Qwen2.5-Coder-1.5B-Instruct-Q4_K_M.gguf",
            false
        )
    ));

    private ModelCatalog() {}

    public static List<Model> all() { return MODELS; }

    public static File modelDirectory(Context context) {
        File base = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS);
        File directory = new File(base == null ? context.getFilesDir() : base, "models");
        if (!directory.exists()) directory.mkdirs();
        return directory;
    }

    public static File localFile(Context context, Model model) {
        return new File(modelDirectory(context), model.fileName);
    }

    public static long download(Context context, Model model) {
        File folder = modelDirectory(context);
        if (!folder.exists() && !folder.mkdirs()) {
            throw new IllegalStateException("Não foi possível criar a pasta de modelos.");
        }
        DownloadManager manager = (DownloadManager) context.getSystemService(Context.DOWNLOAD_SERVICE);
        if (manager == null) throw new IllegalStateException("Gerenciador de downloads indisponível.");

        DownloadManager.Request request = new DownloadManager.Request(Uri.parse(model.url));
        request.setTitle(model.title);
        request.setDescription("Baixando modelo GGUF para uso local");
        request.setMimeType("application/octet-stream");
        request.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
        request.setAllowedOverMetered(true);
        request.setAllowedOverRoaming(false);
        request.setDestinationInExternalFilesDir(context, Environment.DIRECTORY_DOWNLOADS,
                "models/" + model.fileName);
        return manager.enqueue(request);
    }
}
