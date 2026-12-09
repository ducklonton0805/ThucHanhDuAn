param(
    [switch]$Initialize,
    [switch]$Seed,
    [switch]$NoAdb,
    [switch]$SetupOnly,
    [string]$Device = "",
    [string]$SqlServer = "",
    [string]$Database = "",
    [string]$PythonExecutable = ""
)
$ErrorActionPreference = 'Stop'
$env:PYTHONUTF8 = '1'
$env:PYTHONIOENCODING = 'utf-8'
if ($SqlServer) { $env:HNUE_SQLSERVER = $SqlServer }
if ($Database) { $env:HNUE_DATABASE = $Database }
$venv = Join-Path $PSScriptRoot '.venv'
$python = Join-Path $venv 'Scripts/python.exe'
if (-not (Test-Path -LiteralPath $python)) {
    if ($PythonExecutable) {
        if (-not (Test-Path -LiteralPath $PythonExecutable)) { throw 'PythonExecutable does not exist.' }
        $launcher = $PythonExecutable
        $launcherArgs = @()
    } elseif (Get-Command py -ErrorAction SilentlyContinue) {
        $launcher = (Get-Command py).Source
        $launcherArgs = @('-3')
    } elseif (Get-Command python -ErrorAction SilentlyContinue) {
        $launcher = (Get-Command python).Source
        $launcherArgs = @()
    } else {
        throw 'Install Python 3.11+ and reopen PowerShell, or pass -PythonExecutable.'
    }
    & $launcher @launcherArgs -c "import sys; assert sys.version_info >= (3,11), 'Python 3.11+ required'"
    if ($LASTEXITCODE -ne 0) { throw 'Python 3.11+ is required.' }
    & $launcher @launcherArgs -m venv $venv
    if ($LASTEXITCODE -ne 0) { throw 'Could not create backend/.venv.' }
}
& $python -c "import importlib.util,sys; sys.exit(0 if importlib.util.find_spec('pyodbc') else 1)"
if ($LASTEXITCODE -ne 0) {
    & $python -m pip install --disable-pip-version-check -r (Join-Path $PSScriptRoot 'requirements.txt')
    if ($LASTEXITCODE -ne 0) { throw 'Could not install backend dependencies.' }
}
$secretWasSet = $false
try {
    if ($Initialize -and -not $Seed) {
        $secret = Read-Host 'Initial admin password (at least 10 characters)' -AsSecureString
        $env:HNUE_ADMIN_PASSWORD = [System.Net.NetworkCredential]::new('', $secret).Password
        $secretWasSet = $true
    }
    $bootstrapArgs = @((Join-Path $PSScriptRoot 'bootstrap.py'))
    if ($Seed) { $bootstrapArgs += '--development' }
    & $python @bootstrapArgs
    if ($LASTEXITCODE -ne 0) { throw 'SQL setup failed. Check SQL Server, ODBC Driver 18 and Windows Authentication permissions.' }
    if ($SetupOnly) { return }
    if (-not $NoAdb) {
        $connect = Join-Path (Split-Path $PSScriptRoot -Parent) 'tools/connect-device.ps1'
        & $connect -Device $Device
    }
    try {
        $health = Invoke-RestMethod 'http://127.0.0.1:8765/api/health' -TimeoutSec 2
        if ($health.status -eq 'ok') { throw 'HNUE API is already running on port 8765. Use that process or stop it before starting another.' }
    } catch {
        if ($_.Exception.Message -like 'HNUE API is already*') { throw }
    }
    Write-Host 'API: http://127.0.0.1:8765/api ; SQL default: .\SQLEXPRESS / HNUE_Learning'
    Write-Host 'Keep this terminal open while using the app. Ctrl+C stops the API.'
    & $python (Join-Path $PSScriptRoot 'server.py')
    if ($LASTEXITCODE -ne 0) { throw 'API process stopped with an error.' }
} finally {
    if ($secretWasSet) { Remove-Item Env:HNUE_ADMIN_PASSWORD -ErrorAction SilentlyContinue }
}
