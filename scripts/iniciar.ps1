<#
.SYNOPSIS
Liga o StoreBase neste computador, com as telas e a API no mesmo endereço, sem deixar janela aberta.

.DESCRIPTION
Usa as variáveis de ambiente do README (DB_URL, DB_USER, DB_PASSWORD e JWT_SECRET). O servidor só atende
o próprio computador (127.0.0.1); de fora, o acesso é pelo Tailscale. Antes, rode scripts\instalar.ps1.
O registro fica em logs\storebase.log.
#>
$ErrorActionPreference = 'Stop'
$projeto = Split-Path -Parent $PSScriptRoot
Set-Location $projeto

foreach ($nome in 'DB_URL', 'DB_USER', 'DB_PASSWORD', 'JWT_SECRET') {
    if (-not [Environment]::GetEnvironmentVariable($nome)) {
        throw "Falta a variável de ambiente $nome. Veja o passo 2 do README."
    }
}

$jar = Get-ChildItem 'target\storebase-*.jar' -ErrorAction SilentlyContinue |
    Sort-Object LastWriteTime -Descending | Select-Object -First 1
if (-not $jar) { throw 'O sistema ainda não foi montado. Rode scripts\instalar.ps1.' }

# Com o Tailscale publicado, o navegador chega por https://<computador>.<rede>.ts.net.
$tailscale = Get-Command tailscale -CommandType Application -ErrorAction SilentlyContinue | Select-Object -First 1
$exe = if ($tailscale) { $tailscale.Source } else { "$env:ProgramFiles\Tailscale\tailscale.exe" }
if (Test-Path $exe) {
    # Ao ligar o computador, o Tailscale pode demorar um pouco a responder.
    foreach ($tentativa in 1..12) {
        $nomeNaRede = $null
        try { $nomeNaRede = (& $exe status --json | ConvertFrom-Json).Self.DNSName } catch { }
        if ($nomeNaRede) { break }
        Start-Sleep -Seconds 5
    }
    if ($nomeNaRede) { $env:CORS_ORIGINS = 'https://' + $nomeNaRede.TrimEnd('.') }
}

# Caminhos relativos de propósito: a pasta do projeto pode ter espaços e acentos.
$argumentos = @(
    '-jar', "target\$($jar.Name)",
    '--server.address=127.0.0.1',
    '--storebase.front.dir=storebase-web/dist',
    '--springdoc.api-docs.enabled=false',
    '--springdoc.swagger-ui.enabled=false',
    '--logging.file.name=logs/storebase.log'
)
Start-Process javaw -ArgumentList $argumentos -WorkingDirectory $projeto -WindowStyle Hidden
