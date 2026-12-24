<#
.SYNOPSIS
Monta o StoreBase e faz o Windows ligá-lo sozinho quando você entrar. Rode de novo depois de cada atualização.

.DESCRIPTION
Para o StoreBase que estiver rodando por estes scripts, compila o servidor e as telas, cria um atalho na
pasta Inicializar do seu usuário e liga o sistema. Faça um backup antes (scripts\backup.ps1): a versão nova
pode mudar o banco ao subir.

.PARAMETER Remover
Para o sistema e tira o atalho. Não apaga nada do projeto nem do banco.
#>
param([switch]$Remover)

$ErrorActionPreference = 'Stop'
$projeto = Split-Path -Parent $PSScriptRoot
$atalho = Join-Path ([Environment]::GetFolderPath('Startup')) 'StoreBase.lnk'

# Só o processo que estes scripts ligaram: é o único com este argumento.
Get-CimInstance Win32_Process -Filter "Name = 'javaw.exe'" |
    Where-Object { $_.CommandLine -like '*--storebase.front.dir=storebase-web/dist*' } |
    ForEach-Object { Stop-Process -Id $_.ProcessId -Force; Wait-Process -Id $_.ProcessId -ErrorAction SilentlyContinue }

if ($Remover) {
    Remove-Item $atalho -ErrorAction SilentlyContinue
    Write-Host 'StoreBase parado e fora da inicialização do Windows.'
    return
}

foreach ($comando in 'mvn', 'npm', 'javaw') {
    if (-not (Get-Command $comando -ErrorAction SilentlyContinue)) {
        throw "Não achei o comando $comando no PATH. Veja os pré-requisitos no README."
    }
}

Set-Location $projeto
& mvn -q -DskipTests clean package
if ($LASTEXITCODE -ne 0) { throw 'A compilação do servidor falhou.' }

Set-Location (Join-Path $projeto 'storebase-web')
& npm ci
if ($LASTEXITCODE -ne 0) { throw 'A instalação das dependências das telas falhou.' }
& npm run build
if ($LASTEXITCODE -ne 0) { throw 'A montagem das telas falhou.' }
Set-Location $projeto

$link = (New-Object -ComObject WScript.Shell).CreateShortcut($atalho)
$link.TargetPath = 'powershell.exe'
$link.Arguments = "-NoProfile -WindowStyle Hidden -ExecutionPolicy Bypass -File `"$PSScriptRoot\iniciar.ps1`""
$link.WorkingDirectory = $projeto
$link.Save()

& (Join-Path $PSScriptRoot 'iniciar.ps1')
Write-Host 'StoreBase ligado. Em um minuto, abra http://localhost:8080' -ForegroundColor Green
