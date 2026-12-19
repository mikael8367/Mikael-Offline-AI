# Mikael Offline AI

Aplicativo Android nativo, com foco em uma futura IA local para programação.

## Estado atual

Esta primeira base prepara o projeto Android e a automação de compilação do APK.

- Interface inicial com navegação inferior animada: Início, Modelos e Configurações.
- Seletor de arquivos GGUF e gravação local da seleção.
- Sem chave de API e sem permissão de internet nesta base.
- GitHub Actions compila um APK de depuração e publica o arquivo APK diretamente, sem ZIP extra.
- Testes unitários verificam a aceitação e rejeição de nomes de arquivos GGUF.

**Importante:** o motor de inferência (que efetivamente executa o modelo GGUF e gera respostas) ainda não foi integrado. Selecionar um arquivo GGUF nesta versão não faz a IA funcionar. Essa etapa exige escolher e integrar um runtime Android compatível, além de testar consumo de RAM e desempenho em aparelhos modestos.

## Gerar o APK pelo celular

1. Abra a aba **Actions** deste repositório no GitHub.
2. Selecione o workflow **Android APK**.
3. Toque em **Run workflow** e confirme na branch `main`.
4. Quando a execução terminar com sucesso, abra a execução e baixe o artefato `app-debug.apk`.
5. O artefato é o APK diretamente; toque nele para abrir o instalador do Android.

Um novo build também é iniciado automaticamente quando arquivos do projeto são alterados na branch `main`.

## Requisitos de build

- JDK 17
- Gradle 8.9
- Android SDK Platform 35
- Android Build Tools 35.0.0
- Android Gradle Plugin 8.7.3
- JUnit 4.13.2 para os testes unitários

O Android Gradle Plugin 8.7 requer Gradle 8.9 e JDK 17, e suporta até API 35.

## Compatibilidade

- Android mínimo configurado: Android 8.0 (API 26).
- O Galaxy A12 com Android 12 atende ao requisito mínimo.
- Isso não garante que modelos grandes rodem bem: a integração do runtime deverá ser dimensionada e testada para a RAM e o processador do aparelho.

## Estrutura

- `app/`: aplicativo Android.
- `.github/workflows/android-apk.yml`: compilação automatizada do APK.
