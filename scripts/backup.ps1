<#
.SYNOPSIS
Gera o backup do banco do StoreBase num arquivo com a data e a hora no nome.

.DESCRIPTION
Usa as mesmas variáveis de ambiente do sistema: DB_URL, DB_USER e DB_PASSWORD.
Não precisa parar o servidor. O README explica como restaurar.

.PARAMETER Pasta
Onde gravar. Sem ela, a pasta backups do projeto, que o Git ignora.

.EXAMPLE
powershell -ExecutionPolicy Bypass -File scripts\backup.ps1

.EXAMPLE
powershell -ExecutionPolicy Bypass -File scripts\backup.ps1 -Pasta D:\Backups
#>
param(
    [string]$Pasta = (Join-Path (Split-Path -Parent $PSScriptRoot) 'backups')
)

$ErrorActionPreference = 'Stop'

function Sair([string]$Mensagem) {
    Write-Host "Backup não gerado: $Mensagem" -ForegroundColor Red
    exit 1
}

foreach ($nome in 'DB_URL', 'DB_USER', 'DB_PASSWORD') {
    if (-not [Environment]::GetEnvironmentVariable($nome)) {
        Sair "falta a variável de ambiente $nome. Veja o passo 2 do README."
    }
}

if ($env:DB_URL -notmatch '^jdbc:postgresql://(?<servidor>[^:/?]+)(:(?<porta>\d+))?/(?<banco>[^?]+)') {
    Sair 'DB_URL precisa ter o formato jdbc:postgresql://servidor:porta/banco.'
}
$servidor = $Matches.servidor
$porta = if ($Matches.porta) { $Matches.porta } else { '5432' }
$banco = $Matches.banco

# O instalador do Windows não põe o pg_dump no PATH.
$comando = Get-Command pg_dump -CommandType Application -ErrorAction SilentlyContinue | Select-Object -First 1
if ($comando) {
    $pgDump = $comando.Source
} else {
    $pgDump = Get-ChildItem 'C:\Program Files\PostgreSQL\*\bin\pg_dump.exe' -ErrorAction SilentlyContinue |
        Sort-Object { [double]$_.Directory.Parent.Name } -Descending |
        Select-Object -First 1 -ExpandProperty FullName
}
if (-not $pgDump) {
    Sair 'não achei o pg_dump. Ele vem com o PostgreSQL: ponha a pasta bin da instalação no PATH.'
}

New-Item -ItemType Directory -Force -Path $Pasta | Out-Null
$arquivo = Join-Path (Resolve-Path $Pasta).Path "storebase-$(Get-Date -Format 'yyyy-MM-dd-HHmmss').backup"

$senhaAnterior = $env:PGPASSWORD
$env:PGPASSWORD = $env:DB_PASSWORD
try {
    & $pgDump --host $servidor --port $porta --username $env:DB_USER --no-password --format custom --file $arquivo $banco
    $codigo = $LASTEXITCODE
} finally {
    $env:PGPASSWORD = $senhaAnterior
}

if ($codigo -ne 0) {
    # Um arquivo pela metade passaria por backup bom.
    Remove-Item $arquivo -ErrorAction SilentlyContinue
    Sair "o pg_dump falhou com o código $codigo. A causa está na mensagem acima."
}

$tamanho = [math]::Ceiling((Get-Item $arquivo).Length / 1KB)
Write-Host "Backup gerado: $arquivo ($tamanho KB)" -ForegroundColor Green
