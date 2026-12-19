#include <jni.h>
#include <android/log.h>

#include "llama.h"

#include <algorithm>
#include <cstdint>
#include <mutex>
#include <random>
#include <string>
#include <vector>

#define LOG_TAG "MikaelOfflineAI"
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)

namespace {
std::mutex g_mutex;
bool g_backend_ready = false;
llama_model * g_model = nullptr;
llama_context * g_context = nullptr;
const llama_vocab * g_vocab = nullptr;
llama_sampler * g_sampler = nullptr;
llama_batch_ext * g_batch = nullptr;
std::string g_model_path;

constexpr const char * SYSTEM_PROMPT =
        "Você é um assistente de programação útil. Responda em português do Brasil quando "
        "o usuário escrever em português. Analise o código com cuidado, explique limitações "
        "e nunca invente resultados de testes.";

void free_model_locked() {
    if (g_batch != nullptr) {
        llama_batch_ext_free(g_batch);
        g_batch = nullptr;
    }
    if (g_sampler != nullptr) {
        llama_sampler_free(g_sampler);
        g_sampler = nullptr;
    }
    if (g_context != nullptr) {
        llama_free(g_context);
        g_context = nullptr;
    }
    if (g_model != nullptr) {
        llama_model_free(g_model);
        g_model = nullptr;
    }
    g_vocab = nullptr;
    g_model_path.clear();
}

std::string from_java(JNIEnv * env, jstring value) {
    if (value == nullptr) return {};
    const char * chars = env->GetStringUTFChars(value, nullptr);
    if (chars == nullptr) return {};
    std::string result(chars);
    env->ReleaseStringUTFChars(value, chars);
    return result;
}

jstring to_java(JNIEnv * env, const std::string & value) {
    return env->NewStringUTF(value.c_str());
}

bool add_tokens(llama_batch_ext * batch,
                const llama_token * tokens,
                int32_t count,
                llama_pos start_pos) {
    if (batch == nullptr || tokens == nullptr || count <= 0) return false;
    llama_batch_ext_clear(batch);

    for (int32_t i = 0; i < count; ++i) {
        const int32_t index = llama_batch_ext_add_token(batch, 0, tokens[i]);
        if (index < 0) {
            LOGE("Não foi possível adicionar token ao batch: %d", index);
            return false;
        }

        const llama_pos position = start_pos + i;
        llama_batch_ext_set_pos(batch, index, &position);
    }

    llama_batch_ext_set_output_logits(batch, count - 1, true);
    return true;
}

std::string make_chat_prompt(const std::string & user_text) {
    const llama_chat_message messages[] = {
        {"system", SYSTEM_PROMPT},
        {"user", user_text.c_str()}
    };

    const char * templ = llama_model_chat_template(g_model, nullptr);
    if (templ != nullptr) {
        size_t capacity = std::max<size_t>(4096, user_text.size() * 4 + 2048);
        std::vector<char> buffer(capacity);
        int32_t required = llama_chat_apply_template(
                templ, messages, 2, true, buffer.data(), static_cast<int32_t>(buffer.size()));

        if (required > 0 && static_cast<size_t>(required) > buffer.size()
                && required < 1024 * 1024) {
            buffer.resize(static_cast<size_t>(required) + 1);
            required = llama_chat_apply_template(
                    templ, messages, 2, true, buffer.data(),
                    static_cast<int32_t>(buffer.size()));
        }

        if (required > 0 && static_cast<size_t>(required) <= buffer.size()) {
            return std::string(buffer.data(), static_cast<size_t>(required));
        }
        LOGI("Template de chat do GGUF não suportado pela API simplificada; usando ChatML.");
    }

    return std::string("<|im_start|>system\n") + SYSTEM_PROMPT
            + "<|im_end|>\n<|im_start|>user\n" + user_text
            + "<|im_end|>\n<|im_start|>assistant\n";
}
} // namespace

extern "C"
JNIEXPORT jstring JNICALL
Java_com_mikael_offlineai_LocalLlama_nativeLoadModel(
        JNIEnv * env, jclass, jstring j_path, jint requested_context, jint requested_threads) {
    std::lock_guard<std::mutex> lock(g_mutex);

    const std::string path = from_java(env, j_path);
    if (path.empty()) return to_java(env, "Caminho do modelo vazio.");

    if (g_context != nullptr && g_model_path == path) {
        return to_java(env, "");
    }

    free_model_locked();

    if (!g_backend_ready) {
        llama_backend_init();
        g_backend_ready = true;
    }

    llama_model_params model_params = llama_model_default_params();
    model_params.n_gpu_layers = 0; // CPU: funciona em ARM64 sem depender de GPU/Vulkan.

    LOGI("Carregando GGUF: %s", path.c_str());
    g_model = llama_model_load_from_file(path.c_str(), model_params);
    if (g_model == nullptr) {
        return to_java(env, "O llama.cpp não conseguiu abrir esse GGUF. Verifique se o download terminou e se o arquivo não está corrompido.");
    }

    g_vocab = llama_model_get_vocab(g_model);
    if (g_vocab == nullptr) {
        free_model_locked();
        return to_java(env, "O arquivo foi aberto, mas não contém um vocabulário compatível.");
    }

    llama_context_params context_params = llama_context_default_params();
    const int context_size = std::max(512, std::min(2048, static_cast<int>(requested_context)));
    const int thread_count = std::max(1, std::min(4, static_cast<int>(requested_threads)));
    context_params.n_ctx = static_cast<uint32_t>(context_size);
    context_params.n_batch = static_cast<uint32_t>(std::min(context_size, 256));
    context_params.n_ubatch = static_cast<uint32_t>(std::min(context_size, 128));
    context_params.n_threads = thread_count;
    context_params.n_threads_batch = thread_count;
    context_params.n_seq_max = 1;

    g_context = llama_init_from_model(g_model, context_params);
    if (g_context == nullptr) {
        free_model_locked();
        return to_java(env, "O modelo foi aberto, mas não foi possível reservar memória para o contexto. Tente um GGUF menor.");
    }

    g_sampler = llama_sampler_chain_init(llama_sampler_chain_default_params());
    if (g_sampler == nullptr) {
        free_model_locked();
        return to_java(env, "Não foi possível inicializar o amostrador de tokens.");
    }
    llama_sampler_chain_add(g_sampler, llama_sampler_init_top_k(40));
    llama_sampler_chain_add(g_sampler, llama_sampler_init_top_p(0.90f, 1));
    llama_sampler_chain_add(g_sampler, llama_sampler_init_temp(0.70f));
    llama_sampler_chain_add(g_sampler, llama_sampler_init_dist(LLAMA_DEFAULT_SEED));

    g_batch = llama_batch_ext_init(g_context);
    if (g_batch == nullptr) {
        free_model_locked();
        return to_java(env, "Não foi possível reservar o batch de inferência.");
    }

    g_model_path = path;
    LOGI("Modelo carregado; contexto=%d, threads=%d", context_size, thread_count);
    return to_java(env, "");
}

extern "C"
JNIEXPORT jstring JNICALL
Java_com_mikael_offlineai_LocalLlama_nativeGenerate(
        JNIEnv * env, jclass, jstring j_prompt, jint requested_tokens) {
    std::lock_guard<std::mutex> lock(g_mutex);

    if (g_model == nullptr || g_context == nullptr || g_vocab == nullptr
            || g_sampler == nullptr || g_batch == nullptr) {
        return to_java(env, "ERROR: Nenhum modelo offline está carregado.");
    }

    const std::string user_text = from_java(env, j_prompt);
    if (user_text.empty()) return to_java(env, "ERROR: Digite uma mensagem para o modelo offline.");

    std::string prompt = make_chat_prompt(user_text);
    const int32_t token_count = -llama_tokenize(
            g_vocab, prompt.c_str(), static_cast<int32_t>(prompt.size()),
            nullptr, 0, true, true);
    if (token_count <= 0 || token_count > 16384) {
        return to_java(env, "ERROR: Não foi possível tokenizar a mensagem. Reduza o tamanho do texto ou dos arquivos anexados.");
    }

    std::vector<llama_token> prompt_tokens(static_cast<size_t>(token_count));
    const int32_t tokenized = llama_tokenize(
            g_vocab, prompt.c_str(), static_cast<int32_t>(prompt.size()),
            prompt_tokens.data(), token_count, true, true);
    if (tokenized < 0) {
        return to_java(env, "ERROR: Falha ao converter o texto em tokens.");
    }
    if (tokenized == 0) return to_java(env, "ERROR: A mensagem não gerou tokens.");

    const int max_new_tokens = std::max(16, std::min(192, static_cast<int>(requested_tokens)));
    const int context_size = static_cast<int>(llama_n_ctx(g_context));
    const int max_prompt_tokens = context_size - max_new_tokens - 2;
    if (max_prompt_tokens < 64) {
        return to_java(env, "ERROR: O contexto configurado é muito pequeno para gerar uma resposta.");
    }
    if (static_cast<int>(prompt_tokens.size()) > max_prompt_tokens) {
        // Preserve the most recent part of the conversation when the context is full.
        prompt_tokens.erase(prompt_tokens.begin(),
                prompt_tokens.end() - max_prompt_tokens);
    }

    llama_memory_clear(llama_get_memory(g_context), true);
    llama_sampler_reset(g_sampler);

    const llama_token * input_tokens = prompt_tokens.data();
    int32_t input_count = static_cast<int32_t>(prompt_tokens.size());
    llama_pos position = 0;
    std::string response;
    response.reserve(static_cast<size_t>(max_new_tokens) * 8);

    for (int generated = 0; generated < max_new_tokens; ++generated) {
        if (position + input_count >= context_size) break;

        if (!add_tokens(g_batch, input_tokens, input_count, position)) {
            return to_java(env, "ERROR: Falha ao preparar o batch para inferência.");
        }

        const int decode_result = llama_process(
                g_context, LLAMA_PROCESS_TYPE_DECODE, g_batch);
        if (decode_result != 0) {
            LOGE("llama_process falhou: %d", decode_result);
            return to_java(env, "ERROR: O motor falhou ao processar os tokens. O modelo pode ser grande demais para a memória disponível.");
        }
        position += input_count;

        const llama_token next_token = llama_sampler_sample(g_sampler, g_context, -1);
        if (llama_vocab_is_eog(g_vocab, next_token)) break;

        char small_buffer[512];
        int32_t piece_size = llama_token_to_piece(
                g_vocab, next_token, small_buffer, sizeof(small_buffer), 0, true);
        if (piece_size < 0) {
            const int32_t required = -piece_size;
            if (required <= 0 || required > 64 * 1024) {
                return to_java(env, "ERROR: O token gerado excedeu o limite de conversão.");
            }
            std::vector<char> large_buffer(static_cast<size_t>(required));
            piece_size = llama_token_to_piece(
                    g_vocab, next_token, large_buffer.data(), required, 0, true);
            if (piece_size < 0) {
                return to_java(env, "ERROR: Falha ao converter um token gerado em texto.");
            }
            response.append(large_buffer.data(), static_cast<size_t>(piece_size));
        } else if (piece_size > 0) {
            response.append(small_buffer, static_cast<size_t>(piece_size));
        }

        input_tokens = &next_token;
        input_count = 1;
    }

    if (response.empty()) {
        return to_java(env, "ERROR: O modelo não produziu texto. Tente outra mensagem ou um modelo GGUF compatível com chat.");
    }
    return to_java(env, response);
}

extern "C"
JNIEXPORT void JNICALL
Java_com_mikael_offlineai_LocalLlama_nativeUnloadModel(JNIEnv *, jclass) {
    std::lock_guard<std::mutex> lock(g_mutex);
    free_model_locked();
}
