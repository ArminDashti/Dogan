<#
.SYNOPSIS
    Dogan CLI: rebuild the API and WebUI Docker stack from the latest code.

.EXAMPLE
    .\dogan rebuild
    Rebuild images from current code and recreate containers (data kept).

.EXAMPLE
    .\dogan rebuild remove-data
    Stop the stack, delete its Docker volumes, then rebuild and start fresh.
#>
[CmdletBinding()]
param(
    [Parameter(Position = 0)]
    [string]$Command,
    [Parameter(Position = 1)]
    [string]$Option
)

Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'

$Script:ProjectName = 'dogan'
# Each stack must build from its own directory: `build.context: .` resolves
# against the project directory, so a single combined `up --build` would build
# the WebUI from the API source (and tag it dogan-webui:latest).
$Script:Stacks = @(
    @{
        Directory = (Join-Path $PSScriptRoot 'dogan-api')
        Files     = @('docker-compose.yml')
    },
    @{
        Directory = (Join-Path $PSScriptRoot 'dogan-webui')
        Files     = @('docker-compose.yml', 'docker-compose.override.yml')
    }
)
$Script:NetworkName = 't3-net'

function Show-Usage {
    Write-Host 'Usage:' -ForegroundColor Cyan
    Write-Host '  dogan rebuild               rebuild from latest code, keep data'
    Write-Host '  dogan rebuild remove-data   rebuild and delete all stack volumes'
}

function Invoke-Docker {
    param([string[]]$Arguments)
    & docker @Arguments
    if ($LASTEXITCODE -ne 0) { throw "docker $($Arguments -join ' ') failed (exit $LASTEXITCODE)" }
}

function Invoke-Compose {
    param([string[]]$Arguments)
    $files = foreach ($stack in $Script:Stacks) {
        foreach ($file in $stack.Files) { '-f'; (Join-Path $stack.Directory $file) }
    }
    Invoke-Docker (@('compose', '-p', $Script:ProjectName, '--project-directory', $Script:Stacks[0].Directory) + $files + $Arguments)
}

function Invoke-Build {
    foreach ($stack in $Script:Stacks) {
        $files = foreach ($file in $stack.Files) { '-f'; (Join-Path $stack.Directory $file) }
        Write-Host "Building image(s) from $($stack.Directory)..." -ForegroundColor Cyan
        Invoke-Docker (@('compose', '-p', $Script:ProjectName, '--project-directory', $stack.Directory) + $files + @('build'))
    }
}

function Invoke-Rebuild {
    param([bool]$RemoveData)

    if (-not (docker network ls --filter "name=^$($Script:NetworkName)$" --format '{{.Name}}')) {
        Invoke-Docker @('network', 'create', $Script:NetworkName)
    }

    if ($RemoveData) {
        Write-Host 'Removing stack and its volumes...' -ForegroundColor Yellow
        Invoke-Compose @('down', '-v', '--remove-orphans')
    }

    Invoke-Build

    Write-Host 'Recreating containers from the freshly built images...' -ForegroundColor Cyan
    Invoke-Compose @('up', '-d', '--force-recreate', '--remove-orphans', '--no-build')
    Invoke-Compose @('ps')
}

try {
    if ($Command -ne 'rebuild') {
        Show-Usage
        exit 1
    }

    if ([string]::IsNullOrEmpty($Option)) {
        Invoke-Rebuild -RemoveData $false
    }
    elseif ($Option -eq 'remove-data') {
        Invoke-Rebuild -RemoveData $true
    }
    else {
        throw "Unknown option '$Option'."
    }
}
catch {
    Write-Host $_.Exception.Message -ForegroundColor Red
    Show-Usage
    exit 1
}
