[CmdletBinding()]
param(
    [string]$OutputDirectory = (Join-Path $PSScriptRoot '..\..\dist'),
    [string]$AppVersion = '0.1.0',
    [string]$Channel = 'alpha'
)

$ErrorActionPreference = 'Stop'

if ($AppVersion -notmatch '^\d+(\.\d+){1,3}$') {
    throw 'AppVersion must contain only numeric version components, such as 0.1.0.'
}

$projectRoot = (Resolve-Path (Join-Path $PSScriptRoot '..\..')).Path
$jdkBin = Split-Path (Get-Command javac -CommandType Application).Source -Parent
$jarTool = Join-Path $jdkBin 'jar.exe'
$jpackageTool = Join-Path $jdkBin 'jpackage.exe'
$powershell = (Get-Command powershell.exe -ErrorAction Stop).Source
$verifyScript = Join-Path $PSScriptRoot 'Run-TestApp.ps1'
$javafxModuleDirectory = Join-Path $PSScriptRoot 'runtime\javafx'
$classDirectory = Join-Path $PSScriptRoot 'runtime\classes'

foreach ($tool in @($jarTool, $jpackageTool)) {
    if (-not (Test-Path -LiteralPath $tool)) {
        throw "Required JDK tool not found: $tool"
    }
}

$outputRoot = if ([IO.Path]::IsPathRooted($OutputDirectory)) {
    [IO.Path]::GetFullPath($OutputDirectory)
} else {
    [IO.Path]::GetFullPath((Join-Path $projectRoot $OutputDirectory))
}
New-Item -ItemType Directory -Force -Path $outputRoot | Out-Null

$workRoot = Join-Path ([IO.Path]::GetTempPath()) ("ambabo-build-" + [guid]::NewGuid().ToString('N'))
New-Item -ItemType Directory -Path $workRoot | Out-Null

try {
    & $powershell -NoProfile -ExecutionPolicy Bypass -File $verifyScript -VerifyGame
    if ($LASTEXITCODE -ne 0) {
        throw "Game verification failed with exit code $LASTEXITCODE."
    }

    $stagingDirectory = Join-Path $workRoot 'input'
    New-Item -ItemType Directory -Path $stagingDirectory | Out-Null
    $jarPath = Join-Path $stagingDirectory 'Ambabo.jar'
    & $jarTool --create --file $jarPath --main-class PackagedAmbabo -C $classDirectory .
    if ($LASTEXITCODE -ne 0) {
        throw "JAR packaging failed with exit code $LASTEXITCODE."
    }

    $assetDirectory = Join-Path $stagingDirectory 'asset-pipeline'
    $gameDirectory = Join-Path $assetDirectory 'test_app'
    New-Item -ItemType Directory -Force -Path $gameDirectory | Out-Null
    Copy-Item -LiteralPath (Join-Path $projectRoot 'asset-pipeline\output') -Destination (Join-Path $assetDirectory 'output') -Recurse
    Copy-Item -LiteralPath (Join-Path $projectRoot 'asset-pipeline\licenses') -Destination (Join-Path $assetDirectory 'licenses') -Recurse
    Copy-Item -LiteralPath (Join-Path $PSScriptRoot 'data') -Destination (Join-Path $gameDirectory 'data') -Recurse
    Copy-Item -LiteralPath (Join-Path $PSScriptRoot 'ambabo.css') -Destination $gameDirectory
    Copy-Item -LiteralPath (Join-Path $PSScriptRoot 'test_app.css') -Destination $gameDirectory

    $appImageDirectory = Join-Path $workRoot 'Projek Ambabo'
    & $jpackageTool `
        --type app-image `
        --name 'Projek Ambabo' `
        --app-version $AppVersion `
        --input $stagingDirectory `
        --main-jar 'Ambabo.jar' `
        --main-class 'PackagedAmbabo' `
        --module-path $javafxModuleDirectory `
        --add-modules 'javafx.controls' `
        --java-options '--enable-native-access=javafx.graphics' `
        --dest $workRoot
    if ($LASTEXITCODE -ne 0) {
        throw "Windows app-image packaging failed with exit code $LASTEXITCODE."
    }

    $packagedExecutable = Join-Path $appImageDirectory 'Projek Ambabo.exe'
    $packagedVerification = Start-Process -FilePath $packagedExecutable -ArgumentList '--verify-game=true' -PassThru -Wait -WindowStyle Hidden
    if ($packagedVerification.ExitCode -ne 0) {
        throw "Packaged game verification failed with exit code $($packagedVerification.ExitCode)."
    }

    @"
Projek Ambabo $Channel build v$AppVersion (Windows x64)

Extract this folder, then run "Projek Ambabo.exe".
Java and JavaFX are bundled; no separate installation is needed.
Game saves are stored in the .ambabo folder under your Windows home directory.
"@ | Set-Content -LiteralPath (Join-Path $appImageDirectory 'README.txt') -Encoding utf8

    $archivePath = Join-Path $outputRoot "Projek-Ambabo-Windows-x64-v$AppVersion-$Channel.zip"
    if (Test-Path -LiteralPath $archivePath) {
        Remove-Item -LiteralPath $archivePath -Force
    }
    & $jarTool --create --file $archivePath --no-manifest -C $workRoot 'Projek Ambabo'
    if ($LASTEXITCODE -ne 0) {
        throw "ZIP packaging failed with exit code $LASTEXITCODE."
    }
    Write-Output "Created $archivePath"
} finally {
    $tempRoot = [IO.Path]::GetFullPath([IO.Path]::GetTempPath()).TrimEnd('\') + '\'
    $resolvedWorkRoot = [IO.Path]::GetFullPath($workRoot)
    if ($resolvedWorkRoot.StartsWith($tempRoot, [StringComparison]::OrdinalIgnoreCase) -and (Test-Path -LiteralPath $resolvedWorkRoot)) {
        Remove-Item -LiteralPath $resolvedWorkRoot -Recurse -Force
    }
}
