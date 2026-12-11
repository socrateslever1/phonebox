# Distribuição Android própria — PhoneBox 0.9.33

O identificador Android foi mantido para preservar a comunicação com o agente. Uma assinatura nova não atualiza uma instalação original assinada com chave diferente. Não desinstale sem backup e planejamento de migração.

No computador do mantenedor, instale JDK 17, Python 3 e GitHub CLI. Autentique com `gh auth login`. Clone a main e execute:

```powershell
python tools/setup-android-signing.py "$HOME/PhoneBoxKeys/phonebox-release.p12"
```

O script cria uma chave PKCS12 protegida, fixa o SHA-256 público e envia os quatro secrets por entrada padrão. Faça backup cifrado da chave e guarde a senha separadamente. Nunca publique a chave nem troque o certificado para contornar uma falha.

Depois execute:

```powershell
gh workflow run android-release.yml --repo socrateslever1/phonebox --ref main
```

Ou abra [Android release (signed)](https://github.com/socrateslever1/phonebox/actions/workflows/android-release.yml) → Run workflow. O fluxo testa, compila, verifica assinatura e SHA-256, e publica sem depender dos certificados desktop. Não sobrescreve releases. Não execute o fluxo multiplataforma para a mesma tag depois da publicação Android; a release somente Android não contém instalador desktop.

No Android: Todas as páginas → Atualizações abre o canal próprio no navegador, sem instalação silenciosa. O mecanismo original via USB exige checksum e permanece disponível. Em Todas as páginas → Atualizações → Ativar avisos de novas versões, o Android agenda consultas periódicas (aproximadamente uma hora, sujeitas ao sistema e à rede), inclusive sem PC conectado. A notificação abre a central oficial. Não é push FCM nem instalação automática. Pré-releases são ignoradas.

O workflow Windows independente gera instaladores e ZIP verificados em uma pré-release `windows-v<versão>`. Essa pré-release não altera a release mais recente utilizada pelo atualizador Android. A assinatura Authenticode não é herdada do projeto original; sem certificado próprio, o Windows pode exibir alertas. Não contorne proteções de segurança.

A central oficial de downloads distingue os canais. `android-test-v<versão>` é uma pré-release de avaliação, assinada com chave de debug do runner, incompatível com atualizações permanentes; o fluxo de produção nunca seleciona essa tag. Não desinstale uma instalação existente sem backup.

Linux/macOS usam `desktop-test-v<versão>` com pacotes nativos, SHA-256 e atestação de proveniência. O macOS recebe assinatura ad hoc de avaliação, não notarizada; não é identidade permanente nem atualização silenciosa. O instalador Unix seleciona seu pacote de avaliação por arquitetura e procura o APK somente no canal Android de produção. A central oficial atualiza os links quando os pacotes aparecem nas releases.
