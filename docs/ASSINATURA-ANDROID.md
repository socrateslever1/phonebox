# Distribuição Android própria — PhoneBox 0.9.30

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

No Android: Todas as páginas → Atualizações abre o canal próprio no navegador, sem instalação silenciosa. O mecanismo original via USB exige checksum e permanece disponível. Push e instalação interna sem navegador não fazem parte desta etapa.
