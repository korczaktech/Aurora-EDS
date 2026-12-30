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

\n## Etapa 3 — Releases e atualização assistida

A publicação é acionada por tags SemVer no formato `vMAJOR.MINOR.PATCH`. O workflow `.github/workflows/release.yml` compila o Nebula Stage2 para ARM64 e x86_64, gera APK release assinado, verifica a assinatura com `apksigner`, calcula SHA-256 e publica `aurora-eds.apk` e `aurora-eds.apk.sha256` em uma GitHub Release.

### Configuração obrigatória de assinatura

Crie uma chave Android de release fora do repositório e guarde uma cópia segura. Cadastre estes GitHub Actions Secrets no repositório:

- `ANDROID_KEYSTORE_BASE64`: arquivo JKS/PKCS12 codificado em Base64.
- `ANDROID_KEYSTORE_PASSWORD`: senha do keystore.
- `ANDROID_KEY_ALIAS`: alias da chave.
- `ANDROID_KEY_PASSWORD`: senha da chave.

A chave deve ser permanente: todas as versões futuras precisam usar a mesma identidade de assinatura (ou uma linhagem de rotação Android compatível). Nunca faça commit do keystore ou das senhas. Sem esses quatro secrets, a publicação falha intencionalmente e não gera APK release sem assinatura.

### Publicação automática por push

Cada push concluído na branch `main` inicia a publicação. O workflow encontra a última tag `v0.0.X`, incrementa o patch e publica automaticamente a próxima versão: `v0.0.1`, `v0.0.2`, `v0.0.3` e assim por diante. A primeira publicação começa em `0.0.1`; builds de desenvolvimento usam `0.0.0`.

O APK release recebe um `versionCode` crescente, é assinado com a chave permanente e publicado junto com o checksum SHA-256. Se a compilação, os testes ou a assinatura falharem, nenhuma Release é criada e a próxima tentativa continua a partir da última versão efetivamente publicada.

### Atualização assistida

A tela Atualizações consulta a API oficial de Releases do repositório, identifica versões mais novas, baixa os dois assets e verifica o SHA-256. Antes de liberar a instalação, também confere o applicationId, se a versão é superior e se o certificado do APK corresponde ao certificado já instalado. O arquivo fica no cache privado e é compartilhado por FileProvider. A instalação é entregue ao instalador do Android; o sistema exige autorização para instalar fontes externas e confirmação explícita do usuário. O app não instala APK silenciosamente nem contorna as proteções do Android.

O canal implementado é o de Releases estáveis (endpoint `releases/latest`); pré-releases e builds de branches não são oferecidos pelo atualizador.

\n### Política de rollback

O atualizador nunca oferece uma versão igual ou inferior à instalada. Para reverter uma release problemática, publique um hotfix com SemVer e versionCode superiores, restaurando no código o estado estável anterior. O hotfix mantém a mesma chave de assinatura. Não se faz downgrade de APK nem se contorna o instalador do Android; essa política mantém a cadeia de atualização verificável.

A CI também valida o APK release com uma chave temporária, além de testar comparação de versões (upgrade, igualdade e versões anteriores) e a presença de certificado no pacote instalado.
