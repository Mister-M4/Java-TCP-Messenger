param([string]$JdkPath = $env:JAVA_HOME)
$ErrorActionPreference = 'Stop'
if (-not $JdkPath -or -not (Test-Path -LiteralPath (Join-Path $JdkPath 'bin\javac.exe'))) {
    throw 'Set JAVA_HOME to your JDK 21 directory or pass -JdkPath.'
}
$env:JAVA_HOME = $JdkPath
$env:PATH = (Join-Path $JdkPath 'bin') + ';' + $env:PATH
$env:GRADLE_USER_HOME = Join-Path $PSScriptRoot '.gradle-user-home'
Push-Location $PSScriptRoot
try {
    & .\gradlew.bat --no-daemon clean test javadoc packageApp
    if ($LASTEXITCODE -ne 0) { throw 'Build failed. Read the Gradle output.' }
} finally { Pop-Location }
