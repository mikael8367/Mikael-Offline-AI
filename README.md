# Mikael Offline AI

Aplicativo Android nativo para conversar com provedores de IA, anexar conteúdo e baixar modelos GGUF.

## Funcionalidades desta versão

- Interface com abas inferiores: **Chat**, **Modelos**, **GitHub** e **Ajustes**, com transições animadas.
- Provedores de IA selecionáveis: OpenAI, OpenRouter, Groq, DeepSeek, Together AI, Mistral AI, Cerebras, Fireworks AI e endpoint personalizado.
- Campo para API key e ID de modelo, com consulta da rota `/models` para carregar os modelos disponíveis ao token.
- Chat por API usando a internet do próprio aparelho. Não há servidor intermediário deste projeto.
- Anexo de imagens JPG, PNG, WEBP e GIF (até duas imagens por mensagem, 4 MB cada), sujeito ao suporte de visão do modelo.
- Anexo de arquivos de texto e código, como TXT, Markdown, JSON, XML, Java, Kotlin, Python, C/C++, JavaScript, YAML e outros formatos textuais (até 300 KB por arquivo).
- Conexão GitHub por token fine-grained: verifica o usuário e lista até 12 repositórios recentes. Esta integração é somente de leitura; não faz commits, não edita arquivos e não apaga nada.
- Chaves de API e token GitHub protegidos com AES-GCM e uma chave criada no Android Keystore.
- Controle para habilitar/desabilitar o uso de internet no app. Começa desabilitado.
- Catálogo de modelos GGUF com download em segundo plano pelo Android DownloadManager.

## Limitação importante dos modelos offline

O aplicativo **baixa e armazena** os arquivos GGUF, mas o motor nativo de inferência ainda não foi integrado. Portanto, nesta versão, baixar ou importar um GGUF não permite conversar com ele offline. O chat funcional desta versão usa uma API configurada pelo usuário.

Modelos do catálogo:

| Modelo | Tamanho aproximado | Observação |
|---|---:|---|
| SmolLM2 360M Instruct Q4_K_M | 271 MB | Geral e compacto |
| Qwen2.5 0.5B Instruct Q4_K_M | 398 MB | Geral |
| Qwen2.5-Coder 0.5B Q4_K_M | 398 MB | Especializado em programação |
| Qwen2.5-Coder 1.5B Q4_K_M | 986 MB | Mais pesado; pode ficar lento em celulares modestos |

Tamanhos e arquivos vêm dos repositórios GGUF de [bartowski no Hugging Face](https://huggingface.co/bartowski). Verifique o espaço livre antes de baixar.

## APIs e privacidade

- O app envia as mensagens, imagens e arquivos textuais diretamente ao endpoint do provedor escolhido quando o usuário habilita internet e envia uma conversa.
- O provedor escolhido recebe o conteúdo necessário para responder e aplica seus próprios termos, limites, preços e regras.
- As chaves não são escritas no código-fonte nem no README. São criptografadas no armazenamento privado do app.
- Todos os endpoints personalizados precisam usar HTTPS.
- Os modelos e APIs disponíveis, seus preços e seus limites são definidos pelos respectivos serviços; o app não promete uso gratuito.
- Imagens dependem de um modelo com suporte a visão. Nem todo ID de modelo aceita imagens.
- O aplicativo não inclui opção para desativar ou contornar salvaguardas dos serviços conectados.

## Conectar o GitHub

1. Gere um token fine-grained nas configurações do GitHub.
2. Selecione apenas os repositórios necessários.
3. Para visualizar somente metadados de repositórios, conceda apenas **Metadata: Read-only** quando exigido.
4. Cole o token na aba GitHub e toque em **Salvar token e conectar**.

A integração atual só consulta o usuário autenticado e os repositórios. Ela não realiza operações de escrita.

## Compilar o APK pelo celular

O GitHub Actions compila e publica o arquivo `app-debug.apk` diretamente como artefato.

1. Abra a aba **Actions** do repositório.
2. Selecione **Android APK**.
3. Toque em **Run workflow** e selecione a branch `main`.
4. Quando terminar, abra a execução e baixe o artefato `app-debug.apk`.
5. Abra o APK no Android para instalar.

O workflow também roda automaticamente após alterações relevantes na branch `main`.

## Requisitos

- JDK 17
- Gradle 8.9
- Android Gradle Plugin 8.7.3
- Android SDK Platform 35
- Android Build Tools 35.0.0
- JUnit 4.13.2
- Android mínimo configurado: API 26 (Android 8.0)

O Galaxy A12 com Android 12 atende ao requisito mínimo do aplicativo. Isso não garante que o futuro runtime local ou modelos maiores terão desempenho adequado nesse aparelho.

## Testes

O workflow executa:

```bash
gradle --no-daemon clean testDebugUnitTest assembleDebug
```

Os testes atuais cobrem a validação da extensão GGUF e a configuração do catálogo de provedores.

## Estrutura

- `app/`: aplicativo Android.
- `app/src/main/java/com/mikael/offlineai/`: interface, armazenamento seguro, clientes de API/GitHub e catálogo GGUF.
- `.github/workflows/android-apk.yml`: build e publicação do APK.
