# DariStyles – Release vorbereiten
#
# Aufruf im Projektordner (PowerShell):
#     .\tools\release.ps1
#
# Was passiert:
#   1. Baut die Jars für 1.21.11 und 26.2
#   2. Kopiert sie nach release\
#   3. Signiert jede Jar mit deinem privaten Schlüssel (%USERPROFILE%\.daristyles\signing-key.pk8)
#   4. Zeigt dir, was du bei GitHub hochladen musst
#
# Vorher: mod_version in gradle.properties erhöhen (z. B. 0.1.0 -> 0.2.0),
# sonst sehen deine Freunde kein Update.

$ErrorActionPreference = "Stop"
Set-Location (Split-Path $PSScriptRoot -Parent)

$version = (Select-String -Path gradle.properties -Pattern '^mod_version=(.+)$').Matches[0].Groups[1].Value.Trim()
$repo = (Select-String -Path gradle.properties -Pattern '^github_repo=(.+)$').Matches[0].Groups[1].Value.Trim()
Write-Host "DariStyles $version wird gebaut..." -ForegroundColor Magenta

if (-not (Test-Path "$env:USERPROFILE\.daristyles\signing-key.pk8")) {
    throw "Privater Schlüssel fehlt: $env:USERPROFILE\.daristyles\signing-key.pk8 (Backup zurückkopieren!)"
}

.\gradlew.bat build --no-configuration-cache -q
if ($LASTEXITCODE -ne 0) { throw "Build 1.21.11 fehlgeschlagen" }
.\gradlew.bat -p versions/26.2 build --no-configuration-cache -q
if ($LASTEXITCODE -ne 0) { throw "Build 26.2 fehlgeschlagen" }

New-Item -ItemType Directory -Force release | Out-Null
Get-ChildItem release -Filter "daristyles-*" | Remove-Item -Force

$jars = @(
    "build\libs\daristyles-$version+1.21.11.jar",
    "versions\26.2\build\libs\daristyles-$version+26.2.jar"
)
foreach ($jar in $jars) {
    if (-not (Test-Path $jar)) { throw "Jar fehlt: $jar" }
    Copy-Item $jar release\
    $copied = Join-Path release (Split-Path $jar -Leaf)
    java tools/SignTool.java sign $copied
    if ($LASTEXITCODE -ne 0) { throw "Signieren fehlgeschlagen: $copied" }
}

Write-Host ""
Write-Host "Fertig! Jetzt bei GitHub veröffentlichen:" -ForegroundColor Green
Write-Host "  1. Öffne https://github.com/$repo/releases/new"
Write-Host "  2. Tag:   v$version   (genau so, mit kleinem v)"
Write-Host "  3. Titel: DariStyles $version"
Write-Host "  4. Diese 4 Dateien aus dem Ordner release\ hineinziehen:"
Get-ChildItem release -Filter "daristyles-*" | ForEach-Object { Write-Host "       $($_.Name)" }
Write-Host "  5. 'Publish release' klicken"
Write-Host ""
Write-Host "Beim nächsten Spielstart sehen deine Freunde den Update-Knopf im Menü (B)."
