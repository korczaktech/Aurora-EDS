# Aurora EDS

IDE Android nativa para editar, validar e executar programas Nebula (.nbx).

## Etapa 1 — IDE
Editor NBX, realce léxico, autocomplete, snippets, numeração de linhas, diagnósticos básicos, explorador de arquivos, persistência local e importação/exportação de arquivos e projetos ZIP.

## Etapa 2 — Compilador e execução
O Stage2 do repositório Nebula é convertido para C11 e compilado pelo Android NDK como biblioteca JNI para ARM64 e x86_64. O aplicativo executa os comandos check, run e emit-c dentro do processo Android, sem depender de shell ou de binário Linux.

No editor, use Verificar, Executar e Gerar C. A saída padrão, erros e código de saída aparecem no Terminal integrado. O arquivo atual é salvo antes de cada operação. A geração C grava o resultado na pasta privada do aplicativo em projects/generated/.

Para gerar as bibliotecas localmente, tenha os repositórios Aurora-EDS e Nebula lado a lado e configure Android SDK/NDK 27.2.12479018:
- NEBULA_DIR=../Nebula ANDROID_NDK_HOME="$ANDROID_HOME/ndk/27.2.12479018" bash scripts/build-nebula-android.sh

## Compilação
Requer JDK 17, Gradle 8.9, Android SDK e NDK 27.2.12479018. O workflow de CI busca o compilador Nebula, gera o C11 e produz as bibliotecas Android para arm64-v8a e x86_64.

Comandos locais:
- gradle :app:testDebugUnitTest
- gradle :app:assembleDebug
- gradle :app:connectedDebugAndroidTest (com emulador/dispositivo conectado)

A publicação de APK em GitHub Releases e a atualização assistida pertencem à Etapa 3.
