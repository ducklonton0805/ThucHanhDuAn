# Convenience entry point. All setup options are forwarded to backend/start.ps1.
& (Join-Path $PSScriptRoot 'backend/start.ps1') @args
