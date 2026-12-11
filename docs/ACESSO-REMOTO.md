# Acesso remoto — PhoneBox

Esta edição do PhoneBox adiciona um menu Android para abrir clientes externos de acesso à área de trabalho, arquivos e VPN. Não inclui um servidor RDP, SMB ou SFTP próprio. Não há instalação silenciosa nem compartilhamento de senhas com o PhoneBox.

## Módulo Windows (0.9.31)

Clique com o botão direito no ícone PhoneBox ao lado do relógio → **Acesso remoto e arquivos**. O painel local mostra o IPv4 Tailscale e abre RustDesk, configuração de pareamento, assistente de compartilhamento e console para revogação. Não existe endpoint remoto para liberar essas permissões.

Para uma configuração SMB dedicada, o pacote Windows inclui `windows-remote-files.ps1`. Leia o código antes de executar. Crie manualmente uma pasta local chamada `PhoneBoxShared`, uma conta Windows sem privilégio administrativo com senha forte e permissões NTFS apenas para o conteúdo necessário. No Windows PowerShell elevado, no diretório do pacote:

```powershell
.\windows-remote-files.ps1 -Action Configure -Folder 'C:\Users\SeuUsuario\PhoneBoxShared' -User phoneboxreader -PeerIp 100.90.80.70
```

Troque os valores de exemplo pelo caminho, usuário local e IP Tailscale do celular. O padrão é leitura; acrescente `-AllowWrite` apenas se quiser alteração. O script pede confirmação, cria um compartilhamento SMB com criptografia obrigatória e uma regra de firewall para o IP VPN exato. Não altera ACL NTFS, não cria contas, não abre portas no roteador e não remove regras de terceiros. Revise regras SMB existentes (inclusive IPv6) e as políticas de acesso do Tailscale; outras regras podem permitir tráfego adicional. Não use links/junções nem inclua material confidencial na pasta. No Material Files, use o endereço `smb://IP-DO-PC/PhoneBoxFiles` com a conta autorizada. O cliente deve suportar SMB3 criptografado.

```powershell
.\windows-remote-files.ps1 -Action Status
.\windows-remote-files.ps1 -Action Revoke
```

Revogar remove o compartilhamento e a regra própria sem excluir arquivos. Para revogar o desktop, encerre a sessão no RustDesk e remova as autorizações ou desative o serviço no próprio aplicativo. Para revogar a rede, remova o dispositivo no Tailscale. Não desative proteções do Windows. A área de trabalho continua dependente do RustDesk e o acesso aos arquivos do SMB; não há acesso a discos completos nem servidor web de arquivos próprio.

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
