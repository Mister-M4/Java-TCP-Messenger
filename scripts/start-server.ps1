param([string]$BindAddress = '127.0.0.1', [int]$Port = 5555)
$ErrorActionPreference = 'Stop'
Push-Location $PSScriptRoot
try {
    & java '-Dprocess.name=server' -jar '.\lib\server-1.0.0.jar' $BindAddress $Port '.\data' '.\config\lobbies.properties'
    if ($LASTEXITCODE -ne 0) { throw 'Server terminated with an error. See logs.' }
} finally { Pop-Location }
