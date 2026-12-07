$ErrorActionPreference = 'Stop'
Push-Location $PSScriptRoot
try {
    & java '-Dprocess.name=client' -jar '.\lib\client-1.0.0.jar'
    if ($LASTEXITCODE -ne 0) { throw 'Client terminated with an error. See logs.' }
} finally { Pop-Location }
