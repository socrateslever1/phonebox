# Acesso remoto — PhoneBox

Esta edição do PhoneBox adiciona um menu Android para abrir clientes externos de acesso à área de trabalho, arquivos e VPN. Não inclui um servidor RDP, SMB ou SFTP próprio. Não há instalação silenciosa nem compartilhamento de senhas com o PhoneBox.

## 1. Conexão pela internet

1. Instale o [Tailscale](https://tailscale.com/download) no computador e no Android e autentique ambos na mesma rede privada autorizada.
2. No computador, abra o PhoneBox em `http://127.0.0.1:8765`. Em General → Wi-Fi & Tailscale, habilite a conexão sem USB, salve e reinicie o agente.
3. Emparelhe o telefone pelo QR code, conferindo o código do certificado exibido no computador. O aplicativo original usa HTTPS e certificado fixado na porta 8766.
4. Desconecte o Wi-Fi do telefone e teste usando dados móveis. Não encaminhe as portas 8765 ou 8766 no roteador. Restrinja a porta 8766 aos dispositivos autorizados da rede privada.

## 2. Área de trabalho

- Instale o [RustDesk](https://github.com/rustdesk/rustdesk/releases/latest) no computador e no telefone.
- No computador, autorize explicitamente o acesso; prefira confirmação a cada sessão. Para acesso sem presença física, configure-o no próprio RustDesk com senha forte exclusiva e restrinja as permissões. Se optar por conexão direta pela VPN, configure o acesso IP direto no RustDesk e restrinja o firewall à rede privada autorizada; não publique portas na internet.
- No PhoneBox Android, pressione uma área vazia do painel até abrir Todas as páginas → Acesso remoto → Área de trabalho. Escolha o computador no RustDesk. O PhoneBox não transmite o identificador ou a senha da sessão.
- O computador precisa estar ligado, com o cliente ativo e permissões de captura/controle concedidas pelo sistema operacional.

## 3. Arquivos

- Instale [Material Files](https://github.com/zhanghai/MaterialFiles) no Android.
- No Windows, compartilhe apenas uma pasta necessária (Propriedades → Compartilhamento → Compartilhamento avançado). Use uma conta local específica e senha, desabilite acesso de convidados e conceda apenas leitura quando suficiente. Restrinja SMB (TCP 445) à rede VPN e dispositivos autorizados; nunca faça encaminhamento da porta no roteador.
- No Linux/macOS, prefira SFTP com usuário de privilégio mínimo e chave SSH; confira a chave do servidor. Não exponha o serviço à internet.
- Abra Todas as páginas → Acesso remoto → Arquivos. No Material Files adicione um armazenamento SMB/SFTP usando o IP privado do computador (Tailscale), a pasta compartilhada e sua credencial.
- O cliente gerencia navegação, envio e download conforme as permissões configuradas. As credenciais ficam no cliente escolhido, não no PhoneBox.

## Limites e validação

O menu também fica disponível quando o agente está offline, mas os clientes remotos exigem conexão e configuração própria. Se a fixação de tela do Android estiver ativa, desative-a antes de abrir outro aplicativo. A compatibilidade Android dos clientes externos é independente do PhoneBox. O menu não é uma implementação nativa de streaming ou de armazenamento; é uma integração de lançamento de clientes especializados. Teste com Wi-Fi desligado, com cliente ausente, com acesso revogado e com uma pasta sem permissão de gravação antes de liberar o uso.
