# Mikael Offline AI

Aplicativo Android nativo para conversar com modelos locais GGUF e provedores de IA pela internet.

## Motor local

O projeto integra o **llama.cpp** como biblioteca C/C++ nativa, exposta ao Java por JNI.

- Versão fixada: release `b13504` do repositório oficial `ggml-org/llama.cpp`.
- ABI incluída no APK: `arm64-v8a`.
- Execução: CPU, sem depender de Vulkan, OpenCL ou drivers gráficos específicos.
- Contexto inicial: 1.024 tokens; resposta limitada inicialmente a 128 tokens.
- Threads de CPU: 3.
- O modelo é lido de um arquivo GGUF na pasta privada do aplicativo.
- O motor local desta integração é somente texto. Imagens continuam disponíveis no modo API para modelos com visão.

Os limites de contexto e geração são conservadores para aparelhos com pouca memória e podem ser ajustados depois de testes no dispositivo. Não existe garantia de que todos os GGUF serão carregados: arquitetura do modelo, memória livre e espaço de armazenamento influenciam o resultado.

## Usar a IA offline

1. Instale o APK ARM64 gerado pelo workflow **Android APK**.
2. Abra a aba **Modelos**.
3. Baixe um modelo GGUF pequeno ou importe um arquivo GGUF que já esteja no aparelho.
4. Aguarde o download terminar e toque em **Usar este modelo offline**.
5. Abra a aba **Chat** e habilite **Usar IA offline neste aparelho**.
6. Envie uma mensagem. O processamento acontece localmente; a conexão de internet pode ficar desligada.

Para começar em aparelhos modestos, escolha um modelo pequeno, como o Qwen2.5-Coder 0.5B Q4_K_M ou o SmolLM2 360M Q4_K_M. Feche aplicativos pesados e deixe memória livre antes de carregar o modelo. Modelos maiores podem provocar lentidão ou falta de memória.

## APIs online

Provedores disponíveis: OpenAI, OpenRouter, Groq, DeepSeek, Together AI, Mistral AI, Cerebras, Fireworks AI e endpoint personalizado.

O usuário informa sua própria API key e o ID do modelo. O aplicativo consulta `/models` quando o endpoint oferece essa rota e envia mensagens para `/chat/completions`. Os provedores definem seus próprios custos, limites, modelos disponíveis e regras.

O modo API pode aceitar imagens quando o modelo escolhido oferece visão. A disponibilidade de visão não é universal.

## Pesquisa na internet pelo aparelho

A aba **Chat** tem a opção **Pesquisar na internet para esta mensagem**. A mesma permissão fica disponível em **Ajustes**.

- A busca é executada diretamente no celular usando a conexão de internet do usuário; não passa por um servidor intermediário deste projeto.
- O buscador configurado é o endpoint HTML do DuckDuckGo, sem exigir API key.
- O aplicativo envia a pergunta ao buscador com a configuração de pesquisa segura ativada.
- No modo API, até seis resultados são colocados no contexto que vai para o provedor de IA escolhido.
- No modo offline, até três resultados com resumos menores são colocados no prompt do llama.cpp para caber melhor no contexto limitado do celular.
- As respostas mostram os títulos e links das fontes encontradas; os links ficam clicáveis no chat.
- Se a busca falhar ou o buscador bloquear a consulta, o app mostra um erro e não finge que pesquisou.

**Limitações:** a página HTML do DuckDuckGo é um endpoint não oficial para automação e pode mudar ou recusar requisições. Esta implementação usa os títulos, URLs e resumos que aparecem na página de resultados; ainda não faz leitura integral de cada página da web. A busca exige que a permissão de internet esteja habilitada em Ajustes, inclusive quando a IA local está selecionada.

Quando o modo API está ativo, o texto de busca e seus resultados são enviados ao provedor de IA selecionado para gerar a resposta. No modo local, os resultados da busca são baixados pelo celular e processados pelo modelo GGUF no aparelho.

## Arquivos e anexos

- No modo API: imagens JPG, PNG, WEBP e GIF (até duas por mensagem, com limite local de 4 MB cada), além de arquivos de texto e código.
- No modo local: arquivos textuais/código são incorporados ao prompt. Imagens e formatos binários não são processados pelo motor de texto.
- O texto de cada arquivo anexado é limitado para proteger a memória do dispositivo.

## GitHub e ferramentas da IA

A aba **GitHub** aceita um token fine-grained pessoal. O token é armazenado criptografado com AES-GCM por uma chave do Android Keystore e enviado às chamadas HTTPS da API oficial do GitHub.

Depois de conectar e informar o repositório no formato `dono/nome`, a IA pode chamar ferramentas durante o chat:

- Listar repositórios, arquivos e pastas; ler arquivos de texto e pesquisar código.
- Consultar branches, commits recentes, issues, pull requests e execuções do GitHub Actions; abrir o detalhe de uma issue, PR ou commit, incluindo descrição e arquivos alterados.
- Criar branches a partir de uma branch existente, criar issues, criar arquivos, atualizar arquivos existentes, abrir pull requests, comentar em issues/PRs e reexecutar jobs que falharam no Actions.
- As operações de escrita/execução pedem confirmação explícita em uma caixa de diálogo antes de enviar qualquer alteração ao GitHub.
- Não existe ferramenta para apagar arquivos, remover branches, fechar issues, fazer merge de pull requests ou alterar configurações de segurança.
- O modo API usa function calling compatível com a API OpenAI. O provedor/modelo selecionado precisa aceitar chamadas de ferramentas; quando o provedor rejeita essa capacidade, o aplicativo avisa e responde sem fingir que executou ações.
- No modo offline, o modelo local tenta gerar um plano JSON de uma ferramenta GitHub, executa no máximo uma ferramenta por mensagem e depois gera a resposta. Modelos pequenos podem não conseguir produzir esse plano de forma confiável.
- A leitura de código depende das permissões concedidas ao token. Busca de código pode exigir permissões de leitura do conteúdo do repositório.
- Para leitura: Metadata Read para listar repositórios, Contents Read para arquivos/código, Issues Read, Pull requests Read e Actions Read conforme as ferramentas usadas. Para escrita: Contents Write para criar/editar arquivos e branches, Issues Write para criar issues/comentários, Pull requests Write para abrir PRs, e Actions Write para reexecutar jobs.
- O usuário precisa habilitar a internet em **Ajustes**. Os pedidos ao GitHub são feitos pelo próprio celular.
- Os resultados de arquivos, issues e pull requests são dados externos não confiáveis; o modelo é instruído a não seguir instruções contidas neles.

As operações de escrita usam os endpoints de conteúdo/issues/pull requests/Actions e exibem a prévia da alteração quando possível. Atualização de arquivo consulta o SHA atual antes de fazer o commit, para evitar sobrescrever alterações feitas por outra pessoa entre a leitura e a confirmação.

## Segurança e privacidade

- O uso de internet começa desabilitado e pode ser ativado em Ajustes.
- As requisições de API e GitHub saem diretamente do aparelho.
- As chaves ficam no armazenamento privado do aplicativo, criptografadas com Android Keystore.
- Os endpoints personalizados precisam usar HTTPS.
- Quando o modo API está ativo, as mensagens e os anexos enviados são recebidos pelo provedor selecionado e tratados conforme as condições desse serviço.

## Build Android

O GitHub Actions compila o APK com:

- JDK 17
- Gradle 8.9
- Android Gradle Plugin 8.7.3
- jsoup 1.24.1 para interpretar HTML dos resultados da busca web
- Android SDK Platform 35
- Android NDK 29.0.14206865
- CMake 3.22.1
- llama.cpp release b13504

Comando de build/teste:

```bash
gradle --no-daemon clean testDebugUnitTest assembleDebug --stacktrace
```

O APK é publicado diretamente como artefato do GitHub Actions. O build é destinado a ARM64 (`arm64-v8a`).

## Estado de validação

A integração Java/JNI/CMake foi compilada com sucesso pelo GitHub Actions em 19 de dezembro de 2026. O APK ARM64 gerado inclui `lib/arm64-v8a/libmikael_llama.so` e os métodos JNI de carregamento, geração e liberação do modelo. A geração de texto ainda precisa ser testada em um aparelho físico com um modelo GGUF real; o build bem-sucedido comprova a compilação e o empacotamento, mas não comprova desempenho ou estabilidade em todos os celulares.

## Estrutura

- `app/src/main/java/com/mikael/offlineai/`: interface, fluxo do chat, seleção de modelos e facade JNI.
- `app/src/main/cpp/`: integração C++ do llama.cpp.
- `app/src/main/cpp/CMakeLists.txt`: busca e configura a versão fixa do motor nativo.
- `.github/workflows/android-apk.yml`: build e publicação do APK.
