<#
.SYNOPSIS
  Manage one explicit, encrypted PhoneBox SMB share. Run locally in elevated Windows PowerShell.
  Does not start remote desktop, create accounts, change NTFS ACLs, or disable existing firewall rules.
.EXAMPLE
  .\windows-remote-files.ps1 -Action Configure -Folder C:\Users\Owner\PhoneBoxShared -User phoneboxreader -PeerIp 100.90.80.70
.EXAMPLE
  .\windows-remote-files.ps1 -Action Revoke
#>
[CmdletBinding(SupportsShouldProcess, ConfirmImpact='High')]
param(
    [ValidateSet('Status','Configure','Revoke')][string]$Action = 'Status',
    [string]$Folder,
    [string]$User,
    [string]$PeerIp,
    [switch]$AllowWrite
)
Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'
$shareName = 'PhoneBoxFiles'
$ruleName = 'PhoneBox-SMB-PrivatePeer'
$marker = 'Managed by PhoneBox local administrator'
$principal = [Security.Principal.WindowsPrincipal][Security.Principal.WindowsIdentity]::GetCurrent()
if (-not $principal.IsInRole([Security.Principal.WindowsBuiltInRole]::Administrator)) {
    throw 'Abra o Windows PowerShell como administrador local.'
}
function Test-VpnIp([string]$Value) {
    if ($Value -notmatch '^100\.(6[4-9]|[789][0-9]|1[01][0-9]|12[0-7])\.(0|[1-9][0-9]{0,2})\.(0|[1-9][0-9]{0,2})$') { return $false }
    $ip = $null
    return [Net.IPAddress]::TryParse($Value,[ref]$ip) -and $ip.AddressFamily -eq [Net.Sockets.AddressFamily]::InterNetwork
}
function Get-OwnedShare {
    $share = Get-SmbShare -Name $shareName -ErrorAction SilentlyContinue
    if ($share -and $share.Description -ne $marker) { throw 'Já existe um compartilhamento com este nome que não pertence ao PhoneBox.' }
    return $share
}
function Get-OwnedRule {
    $rule = Get-NetFirewallRule -Name $ruleName -ErrorAction SilentlyContinue
    if ($rule -and $rule.Description -ne $marker) { throw 'Já existe uma regra de firewall com este nome que não pertence ao PhoneBox.' }
    return $rule
}
$share = Get-OwnedShare
$rule = Get-OwnedRule
if ($Action -eq 'Status') {
    if ($share) {
        $share | Select-Object Name, Path, EncryptData, FolderEnumerationMode
        Get-SmbShareAccess -Name $shareName
    } else { Write-Host 'Compartilhamento PhoneBox desativado.' }
    if ($rule) { $rule | Select-Object Name, Enabled; $rule | Get-NetFirewallAddressFilter }
    return
}
if ($Action -eq 'Revoke') {
    if ($PSCmdlet.ShouldProcess($shareName, 'Revogar compartilhamento e regra própria do PhoneBox')) {
        if ($share) { Remove-SmbShare -Name $shareName -Force -Confirm:$false }
        if ($rule) { Remove-NetFirewallRule -Name $ruleName -Confirm:$false }
        Write-Host 'Compartilhamento removido; arquivos e permissões NTFS preservados.'
    }
    return
}
if (-not $Folder -or -not $User -or -not (Test-VpnIp $PeerIp)) { throw 'Informe Folder, User e o IPv4 Tailscale exato do dispositivo autorizado.' }
if ($share -or $rule) { throw 'Configuração já existe ou está incompleta. Execute Status e, se necessário, Revoke antes de reconfigurar.' }
if ($User -notmatch '^[A-Za-z0-9_.-]{1,20}$') { throw 'Informe o nome simples de uma conta local dedicada.' }
$account = Get-LocalUser -Name $User
if (-not $account.Enabled) { throw 'A conta está desabilitada.' }
$admins = Get-LocalGroupMember -SID 'S-1-5-32-544'
if (@($admins | Where-Object { $_.SID.Value -eq $account.SID.Value }).Count -gt 0) { throw 'Não use conta administradora para arquivos remotos.' }
$identity = "$env:COMPUTERNAME\$($account.Name)"
$item = Get-Item -LiteralPath $Folder
if (-not $item.PSIsContainer -or $item.PSProvider.Name -ne 'FileSystem' -or $item.Name -ne 'PhoneBoxShared') { throw 'Selecione uma pasta local dedicada chamada PhoneBoxShared.' }
$path = $item.FullName
if ($path -notmatch '^[A-Za-z]:\\' -or $path -eq [IO.Path]::GetPathRoot($path)) { throw 'Use uma pasta em disco local, não a raiz ou um caminho UNC.' }
$cursor = $item
while ($null -ne $cursor) {
    if ($cursor.Attributes -band [IO.FileAttributes]::ReparsePoint) { throw 'Junções e links simbólicos não são permitidos na cadeia da pasta.' }
    $cursor = $cursor.Parent
}
# The operator is responsible for contents, including nested links, and NTFS ACLs.
$links = @(Get-ChildItem -LiteralPath $path -Recurse -Force -Attributes ReparsePoint -ErrorAction Stop | Select-Object -First 1)
if ($links.Count) { throw 'Remova links/junções da pasta dedicada antes de compartilhar.' }
$vpn = @(Get-NetIPAddress -AddressFamily IPv4 | Where-Object { (Test-VpnIp $_.IPAddress) -and $_.InterfaceAlias -match 'Tailscale' -and $_.AddressState -eq 'Preferred' })
if ($vpn.Count -ne 1 -or $vpn[0].IPAddress -eq $PeerIp) { throw 'Conecte o Tailscale e informe o endereço de outro dispositivo autorizado.' }
$profiles = @(Get-NetFirewallProfile)
if (@($profiles | Where-Object { $_.Enabled -ne 'True' -or $_.DefaultInboundAction -eq 'Allow' }).Count) { throw 'Firewall desabilitado ou entrada padrão liberada. Corrija antes de compartilhar.' }
if ((Get-SmbServerConfiguration).EnableSMB1Protocol) { throw 'SMB1 está habilitado. Desative-o manualmente antes de continuar.' }
$mode = if ($AllowWrite) { 'leitura e alteração' } else { 'somente leitura' }
Write-Warning 'Revise outras regras SMB/445 existentes e a política Tailscale. Esta ferramenta NÃO remove permissões ou regras de terceiros e não garante isolamento se outras regras permitem acesso.'
Write-Warning 'Configure antes as permissões NTFS da pasta para a conta dedicada. Não dê acesso à pasta a usuários ou grupos desnecessários.'
if (-not $PSCmdlet.ShouldProcess("$path / $identity / $PeerIp", "Criar compartilhamento SMB criptografado ($mode) e regra VPN específica")) { return }
$createdShare = $false
try {
    $argsShare = @{ Name=$shareName; Path=$path; Description=$marker; EncryptData=$true; FolderEnumerationMode='AccessBased' }
    if ($AllowWrite) { $argsShare.ChangeAccess = $identity } else { $argsShare.ReadAccess = $identity }
    New-SmbShare @argsShare | Out-Null
    $createdShare = $true
    # Remove default broad allow entries if the platform added any; keep only the dedicated principal.
    foreach ($entry in @(Get-SmbShareAccess -Name $shareName)) {
        if ($entry.AccessControlType -eq 'Allow' -and $entry.AccountName -ne $identity) {
            Revoke-SmbShareAccess -Name $shareName -AccountName $entry.AccountName -Force | Out-Null
        }
    }
    $grants = @(Get-SmbShareAccess -Name $shareName | Where-Object AccessControlType -eq 'Allow')
    $expected = if ($AllowWrite) { 'Change' } else { 'Read' }
    if ($grants.Count -ne 1 -or $grants[0].AccountName -ne $identity -or $grants[0].AccessRight -ne $expected) { throw 'Permissões SMB diferentes da configuração solicitada.' }
    New-NetFirewallRule -Name $ruleName -DisplayName 'PhoneBox SMB private peer' -Description $marker -Direction Inbound -Action Allow -Protocol TCP -LocalPort 445 -LocalAddress $vpn[0].IPAddress -RemoteAddress $PeerIp -InterfaceAlias $vpn[0].InterfaceAlias -Profile Any | Out-Null
    Write-Host "Acesso: smb://$($vpn[0].IPAddress)/$shareName ; usuário: $identity ; modo: $mode"
} catch {
    if ($createdShare) { Remove-SmbShare -Name $shareName -Force -Confirm:$false -ErrorAction SilentlyContinue }
    if (Get-OwnedRule) { Remove-NetFirewallRule -Name $ruleName -Confirm:$false -ErrorAction SilentlyContinue }
    throw
}
