package com.mikael.offlineai;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Presets use the OpenAI-compatible Chat Completions API. */
public final class ProviderCatalog {
    public static final class Provider {
        public final String id;
        public final String title;
        public final String baseUrl;

        Provider(String id, String title, String baseUrl) {
            this.id = id;
            this.title = title;
            this.baseUrl = baseUrl;
        }

        @Override public String toString() { return title; }
    }

    private static final List<Provider> PROVIDERS;
    static {
        List<Provider> values = new ArrayList<>();
        values.add(new Provider("openai", "OpenAI", "https://api.openai.com/v1"));
        values.add(new Provider("openrouter", "OpenRouter", "https://openrouter.ai/api/v1"));
        values.add(new Provider("groq", "Groq", "https://api.groq.com/openai/v1"));
        values.add(new Provider("deepseek", "DeepSeek", "https://api.deepseek.com"));
        values.add(new Provider("together", "Together AI", "https://api.together.ai/v1"));
        values.add(new Provider("mistral", "Mistral AI", "https://api.mistral.ai/openai/v1"));
        values.add(new Provider("cerebras", "Cerebras", "https://api.cerebras.ai/v1"));
        values.add(new Provider("fireworks", "Fireworks AI", "https://api.fireworks.ai/inference/v1"));
        values.add(new Provider("custom", "Servidor personalizado", ""));
        PROVIDERS = Collections.unmodifiableList(values);
    }

    private ProviderCatalog() {}

    public static List<Provider> all() { return PROVIDERS; }

    public static int indexOf(String id) {
        for (int i = 0; i < PROVIDERS.size(); i++) {
            if (PROVIDERS.get(i).id.equals(id)) return i;
        }
        return 0;
    }

    public static Provider byId(String id) {
        for (Provider provider : PROVIDERS) {
            if (provider.id.equals(id)) return provider;
        }
        return PROVIDERS.get(0);
    }
}
