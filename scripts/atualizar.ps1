<#
.SYNOPSIS
Atualiza o StoreBase instalado neste computador e volta atrás se a versão nova não subir.

.DESCRIPTION
É o que a tela Atualização chama. Passos: confere o que é preciso, para o sistema, faz o backup, baixa a versão
publicada, monta e liga. Se a montagem falhar, volta o programa anterior (o banco não foi tocado). Se a versão nova
não subir, o backup é restaurado num banco separado, que toma o lugar do atual. O banco da tentativa não é apagado:
fica com o nome <banco>_falha_<data>.

Para voltar o banco, o usuário do banco precisa ser dono dele e poder criar bancos (CREATEDB).
O resultado fica em logs\atualizacao.json e o registro em logs\atualizar.log.
#>
$ErrorActionPreference = 'Stop'
$projeto = Split-Path -Parent $PSScriptRoot
Set-Location $projeto
New-Item -ItemType Directory -Force -Path (Join-Path $projeto 'logs') | Out-Null
$resultado = Join-Path $projeto 'logs\atualizacao.json'
$quando = Get-Date -Format 'yyyy-MM-dd-HHmmss'
$senhaAnterior = $env:PGPASSWORD

function Gravar([string]$Situacao, [string]$Mensagem) {
    $json = @{ situacao = $Situacao; mensagem = $Mensagem; quando = (Get-Date -Format 's') } | ConvertTo-Json -Compress
    Set-Content -Path $resultado -Value $json -Encoding UTF8
    Write-Host "$Situacao - $Mensagem"
}

function Conferir([string]$Mensagem) {
    if ($LASTEXITCODE -ne 0) { throw $Mensagem }
}

# Um computador pode ter o seu próprio instalador (Java e Maven fora do PATH, por exemplo): ele vale.
function Instalar {
    $proprio = if ($env:USERPROFILE) { Join-Path $env:USERPROFILE 'StoreBase-inicio\instalar-neste-pc.ps1' }
    $instalador = if ($proprio -and (Test-Path $proprio)) { $proprio } else { Join-Path $projeto 'scripts\instalar.ps1' }
    & $powershell -NoProfile -ExecutionPolicy Bypass -File $instalador
    Conferir 'A montagem do sistema falhou.'
}

function Parar {
    & $powershell -NoProfile -ExecutionPolicy Bypass -File (Join-Path $projeto 'scripts\instalar.ps1') -Remover
    Conferir 'Não consegui parar o sistema.'
}

# Responder uma vez não basta: a preparação do banco termina depois que o servidor já atende.
function Esperar-Sistema {
    $limite = (Get-Date).AddMinutes(5)
    $seguidas = 0
    while ((Get-Date) -lt $limite) {
        try {
            Invoke-WebRequest -Uri 'http://localhost:8080/' -UseBasicParsing -TimeoutSec 5 | Out-Null
            $seguidas++
        } catch {
            $seguidas = 0
        }
        if ($seguidas -ge 4) { return $true }
        Start-Sleep -Seconds 5
    }
    return $false
}

function Achar-Ferramenta([string]$Nome) {
    $comando = Get-Command $Nome -CommandType Application -ErrorAction SilentlyContinue | Select-Object -First 1
    if ($comando) { return $comando.Source }
    $achado = Get-ChildItem "C:\Program Files\PostgreSQL\*\bin\$Nome.exe" -ErrorAction SilentlyContinue |
        Sort-Object { [double]$_.Directory.Parent.Name } -Descending |
        Select-Object -First 1 -ExpandProperty FullName
    if (-not $achado) { throw "Não achei o $Nome. Ele vem com o PostgreSQL." }
    return $achado
}

function Consultar([string]$Base, [string]$Sql) {
    $saida = & $psql --host $servidor --port $porta --username $env:DB_USER --no-password --dbname $Base `
        --tuples-only --no-align --set ON_ERROR_STOP=1 --command $Sql
    Conferir "O banco recusou um comando. Veja logs\atualizar.log."
    return "$saida".Trim()
}

# Restaura num banco novo e só então troca os nomes: nada é apagado.
function Voltar-Banco([string]$Arquivo) {
    $novo = "${banco}_volta_$($quando -replace '-', '')"
    $falha = "${banco}_falha_$($quando -replace '-', '')"
    Consultar 'postgres' "CREATE DATABASE `"$novo`"" | Out-Null
    $erros = Join-Path $projeto 'logs\restauracao.log'
    $anterior = $ErrorActionPreference
    $ErrorActionPreference = 'Continue'
    & $pgRestore --host $servidor --port $porta --username $env:DB_USER --no-password --no-owner `
        --dbname $novo $Arquivo 2> $erros
    $codigo = $LASTEXITCODE
    $ErrorActionPreference = $anterior
    if ($codigo -ne 0) {
        # Um pg_restore mais novo que o servidor manda um ajuste que ele não conhece: só isso é tolerado.
        $graves = @(Get-Content $erros | Where-Object { $_ -match 'error:' -and $_ -notmatch 'transaction_timeout' })
        if ($graves.Count -gt 0) { throw "O backup não voltou. Veja logs\restauracao.log." }
    }
    Consultar 'postgres' ("SELECT pg_terminate_backend(pid) FROM pg_stat_activity " +
        "WHERE datname = '$banco' AND pid <> pg_backend_pid()") | Out-Null
    Consultar 'postgres' "ALTER DATABASE `"$banco`" RENAME TO `"$falha`"" | Out-Null
    try {
        Consultar 'postgres' "ALTER DATABASE `"$novo`" RENAME TO `"$banco`"" | Out-Null
    } catch {
        Consultar 'postgres' "ALTER DATABASE `"$falha`" RENAME TO `"$banco`"" | Out-Null
        throw
    }
}

$parado = $false
$trocou = $false
$inicioNova = $null
$anteriorCommit = $null
$arquivo = $null
try {
    Start-Transcript -Path (Join-Path $projeto 'logs\atualizar.log') | Out-Null
    Gravar 'ANDANDO' 'Conferindo o computador.'
    $powershell = (Get-Process -Id $PID).Path

    foreach ($nome in 'DB_URL', 'DB_USER', 'DB_PASSWORD', 'JWT_SECRET') {
        if (-not [Environment]::GetEnvironmentVariable($nome)) { throw "Falta a variável de ambiente $nome." }
    }
    if ($env:DB_URL -notmatch '^jdbc:postgresql://(?<servidor>[^:/?]+)(:(?<porta>\d+))?/(?<banco>[^?]+)') {
        throw 'DB_URL precisa ter o formato jdbc:postgresql://servidor:porta/banco.'
    }
    $servidor = $Matches.servidor
    $porta = if ($Matches.porta) { $Matches.porta } else { '5432' }
    $banco = $Matches.banco
    $env:PGPASSWORD = $env:DB_PASSWORD
    $psql = Achar-Ferramenta 'psql'
    $pgRestore = Achar-Ferramenta 'pg_restore'

    $alterados = git status --porcelain --untracked-files=no
    Conferir 'O Git não respondeu.'
    if ($alterados) { throw 'Há arquivos do sistema alterados neste computador. Atualize à mão.' }
    $ramo = "$(git rev-parse --abbrev-ref HEAD)".Trim()
    if ($ramo -ne 'main') { throw "O projeto está no ramo $ramo, e não no main. Atualize à mão." }
    $anteriorCommit = "$(git rev-parse HEAD)".Trim()
    git fetch --quiet origin main
    Conferir 'Não consegui baixar a versão nova. Confira a internet.'

    $pode = Consultar $banco ("SELECT (r.rolsuper OR r.rolcreatedb) AND pg_has_role(current_user, d.datdba, 'USAGE') " +
        "FROM pg_roles r, pg_database d WHERE r.rolname = current_user AND d.datname = current_database()")
    if ($pode -ne 't') {
        throw ('O usuário do banco não pode voltar o banco se algo falhar: ele precisa ser dono do banco e ter ' +
            'CREATEDB. Nada foi alterado.')
    }

    Gravar 'ANDANDO' 'Parando o sistema e fazendo o backup.'
    Parar
    $parado = $true
    # Depois de parar: nada é lançado entre o backup e a troca.
    $pasta = Join-Path $projeto 'backups\atualizacao'
    & $powershell -NoProfile -ExecutionPolicy Bypass -File (Join-Path $projeto 'scripts\backup.ps1') -Pasta $pasta
    Conferir 'O backup falhou.'
    $arquivo = Get-ChildItem $pasta -Filter 'storebase-*.backup' | Sort-Object LastWriteTime -Descending |
        Select-Object -First 1 -ExpandProperty FullName
    if (-not $arquivo) { throw 'O backup não gerou arquivo.' }

    Gravar 'ANDANDO' 'Baixando e montando a versão nova. Pode levar alguns minutos.'
    $trocou = $true
    git merge --ff-only --quiet origin/main
    Conferir 'O Git não conseguiu avançar para a versão nova.'
    # O instalador monta e já liga: se o servidor novo escreveu no registro, o banco pode ter mudado.
    $inicioNova = Get-Date
    Instalar

    if (-not (Esperar-Sistema)) { throw 'A versão nova não respondeu em http://localhost:8080.' }
    Gravar 'ATUALIZADO' "Sistema atualizado. O backup de antes está em $arquivo."
} catch {
    $motivo = $_.Exception.Message
    Write-Host "Falhou: $motivo"
    if (-not $parado) {
        Gravar 'FALHOU' "$motivo"
    } else {
        try {
            Gravar 'ANDANDO' "Voltando à versão anterior. Motivo: $motivo"
            Parar
            $registro = Join-Path $projeto 'logs\storebase.log'
            $mudouBanco = $inicioNova -and (Test-Path $registro) -and ((Get-Item $registro).LastWriteTime -ge $inicioNova)
            if ($trocou) {
                git reset --keep --quiet $anteriorCommit
                Conferir 'O Git não voltou para a versão anterior.'
            }
            if ($mudouBanco) { Voltar-Banco $arquivo }
            # Mesmo sem trocar de versão: parar tirou o atalho de inicialização, e o instalador o recria.
            Instalar
            if (-not (Esperar-Sistema)) { throw 'A versão anterior não respondeu.' }
            Gravar 'VOLTOU' "A atualização falhou e a versão anterior está no ar. Motivo: $motivo"
        } catch {
            Gravar 'FALHOU' ("A atualização falhou ($motivo) e a volta também: $($_.Exception.Message) " +
                "O backup está em $arquivo. Veja logs\atualizar.log.")
        }
    }
} finally {
    $env:PGPASSWORD = $senhaAnterior
    try { Stop-Transcript | Out-Null } catch { }
}
