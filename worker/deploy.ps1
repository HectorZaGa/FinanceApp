param(
    [switch]$SkipHealthCheck
)

$ErrorActionPreference = "Stop"
$workerDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$wranglerToml = Join-Path $workerDir "wrangler.toml"
$outputJson = Join-Path $workerDir "worker-url.json"

$workerName = "finance"
if (Test-Path $wranglerToml) {
    $tomlRaw = Get-Content -Path $wranglerToml -Raw -Encoding UTF8
    if ($tomlRaw -match '(?m)^\s*name\s*=\s*"([^"]+)"') {
        $workerName = $Matches[1].Trim()
    }
}

Push-Location $workerDir
try {
    Write-Host "Desplegando Worker '$workerName' con Wrangler..." -ForegroundColor Cyan

    $localWranglerCmd = Join-Path $workerDir "node_modules\.bin\wrangler.cmd"
    $capturedLines = [System.Collections.Generic.List[string]]::new()

    $prevErrorAction = $ErrorActionPreference
    $ErrorActionPreference = "Continue"
    try {
        if (Test-Path $localWranglerCmd) {
            & $localWranglerCmd deploy 2>&1 | ForEach-Object {
                $line = $_.ToString()
                $capturedLines.Add($line)
                Write-Host $line
            }
        } else {
            & wrangler deploy 2>&1 | ForEach-Object {
                $line = $_.ToString()
                $capturedLines.Add($line)
                Write-Host $line
            }
        }
        $deployExitCode = $LASTEXITCODE
    } finally {
        $ErrorActionPreference = $prevErrorAction
    }

    if ($deployExitCode -ne 0) {
        throw "wrangler deploy falló con código $deployExitCode."
    }

    $fullOutput = ($capturedLines -join "`n")
    $cleanOutput = [regex]::Replace($fullOutput, '\x1B\[[0-9;]*[A-Za-z]', '')

    $urlMatches = [regex]::Matches($cleanOutput, 'https://[a-zA-Z0-9.-]+\.workers\.dev(?:/[^\s"''<>]*)?')
    if ($urlMatches.Count -eq 0) {
        throw "No se pudo extraer la URL *.workers.dev de la salida de Wrangler."
    }

    $selectedUrl = $null
    $prefix = "https://$workerName."
    foreach ($m in $urlMatches) {
        $candidate = $m.Value.TrimEnd('/')
        if ($candidate.StartsWith($prefix, [System.StringComparison]::OrdinalIgnoreCase)) {
            $selectedUrl = $candidate
        }
    }
    if (-not $selectedUrl) {
        $selectedUrl = $urlMatches[$urlMatches.Count - 1].Value.TrimEnd('/')
    }

    $payload = [ordered]@{
        workerName = $workerName
        httpUrl    = $selectedUrl
        deployedAt = (Get-Date).ToUniversalTime().ToString("o")
    }
    $jsonText = ($payload | ConvertTo-Json -Depth 4) + "`n"
    [System.IO.File]::WriteAllText($outputJson, $jsonText, (New-Object System.Text.UTF8Encoding($false)))

    Write-Host ""
    Write-Host "worker-url.json actualizado: $selectedUrl" -ForegroundColor Green

    if (-not $SkipHealthCheck) {
        $healthUrl = "$selectedUrl/health"
        Write-Host "Verificando $healthUrl ..." -ForegroundColor Cyan
        $resp = Invoke-RestMethod -Uri $healthUrl -Method Get -TimeoutSec 15
        if ($resp -and $resp.ok -eq $true) {
            Write-Host "Health OK -> service: $($resp.service)" -ForegroundColor Green
        } else {
            throw "Respuesta inesperada de /health"
        }
    }
} finally {
    Pop-Location
}
