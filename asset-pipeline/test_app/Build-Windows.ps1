[CmdletBinding()]
param(
    [string]$OutputDirectory = (Join-Path $PSScriptRoot '..\..\dist'),
    [string]$AppVersion = '0.1.1',
    [string]$Channel = 'alpha'
)

# Builds two Windows x64 release files in dist:
#   Tasktics-<version>-<channel>-setup.exe     per-user installer (Inno Setup)
#   Tasktics-<version>-<channel>-portable.exe  single file that unpacks itself on first run
# Needs JDK 25, Inno Setup 6, and the .NET Framework 4 compiler that ships with Windows.

$ErrorActionPreference = 'Stop'

if ($AppVersion -notmatch '^\d+\.\d+\.\d+$') {
    throw 'AppVersion must look like 0.1.1.'
}
if ($Channel -notmatch '^[a-z0-9]+$') {
    throw 'Channel must be lowercase letters or digits, such as alpha.'
}

function Find-Tool([string]$Name, [string[]]$Candidates) {
    $command = Get-Command $Name -CommandType Application -ErrorAction SilentlyContinue | Select-Object -First 1
    if ($command) { return $command.Source }
    foreach ($candidate in $Candidates) {
        if ($candidate -and (Test-Path -LiteralPath $candidate)) { return $candidate }
    }
    throw "Required tool not found: $Name"
}

$projectRoot = (Resolve-Path (Join-Path $PSScriptRoot '..\..')).Path
$jdkBin = Split-Path (Get-Command javac -CommandType Application).Source -Parent
$jarTool = Join-Path $jdkBin 'jar.exe'
$jpackageTool = Join-Path $jdkBin 'jpackage.exe'
$iscc = Find-Tool 'ISCC.exe' @(
    (Join-Path $env:LOCALAPPDATA 'Programs\Inno Setup 6\ISCC.exe'),
    (Join-Path ${env:ProgramFiles(x86)} 'Inno Setup 6\ISCC.exe'),
    (Join-Path $env:ProgramFiles 'Inno Setup 6\ISCC.exe'))
$csc = Find-Tool 'csc.exe' @((Join-Path $env:WINDIR 'Microsoft.NET\Framework64\v4.0.30319\csc.exe'))
$powershell = (Get-Command powershell.exe -ErrorAction Stop).Source
$packaging = Join-Path $PSScriptRoot 'packaging'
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
$releaseName = "Tasktics-$AppVersion-$Channel"

$workRoot = Join-Path ([IO.Path]::GetTempPath()) ('tasktics-build-' + [guid]::NewGuid().ToString('N'))
New-Item -ItemType Directory -Path $workRoot | Out-Null

try {
    # Compiles the game into runtime\classes and runs the full UI check before anything is packaged.
    & $powershell -NoProfile -ExecutionPolicy Bypass -File (Join-Path $PSScriptRoot 'Run-TestApp.ps1') -VerifyGame
    if ($LASTEXITCODE -ne 0) {
        throw "Game verification failed with exit code $LASTEXITCODE."
    }

    $stagingDirectory = Join-Path $workRoot 'input'
    New-Item -ItemType Directory -Path $stagingDirectory | Out-Null
    & $jarTool --create --file (Join-Path $stagingDirectory 'Tasktics.jar') --main-class PackagedTasktics -C $classDirectory .
    if ($LASTEXITCODE -ne 0) {
        throw "JAR packaging failed with exit code $LASTEXITCODE."
    }

    $assetDirectory = Join-Path $stagingDirectory 'asset-pipeline'
    $gameDirectory = Join-Path $assetDirectory 'test_app'
    New-Item -ItemType Directory -Force -Path $gameDirectory | Out-Null
    Copy-Item -LiteralPath (Join-Path $projectRoot 'asset-pipeline\output') -Destination (Join-Path $assetDirectory 'output') -Recurse
    Copy-Item -LiteralPath (Join-Path $projectRoot 'asset-pipeline\licenses') -Destination (Join-Path $assetDirectory 'licenses') -Recurse
    Copy-Item -LiteralPath (Join-Path $PSScriptRoot 'data') -Destination (Join-Path $gameDirectory 'data') -Recurse
    Copy-Item -LiteralPath (Join-Path $PSScriptRoot 'tasktics.css') -Destination $gameDirectory
    Copy-Item -LiteralPath (Join-Path $PSScriptRoot 'test_app.css') -Destination $gameDirectory

    $imageRoot = Join-Path $workRoot 'image'
    & $jpackageTool `
        --type app-image `
        --name 'Tasktics' `
        --app-version $AppVersion `
        --vendor 'Tasktics' `
        --input $stagingDirectory `
        --main-jar 'Tasktics.jar' `
        --main-class 'PackagedTasktics' `
        --module-path $javafxModuleDirectory `
        --add-modules 'javafx.controls' `
        --java-options '--enable-native-access=javafx.graphics' `
        --dest $imageRoot
    if ($LASTEXITCODE -ne 0) {
        throw "Windows app-image packaging failed with exit code $LASTEXITCODE."
    }
    $appImage = Join-Path $imageRoot 'Tasktics'

    $check = Start-Process -FilePath (Join-Path $appImage 'Tasktics.exe') -ArgumentList '--verify-game=true' -PassThru -Wait -WindowStyle Hidden
    if ($check.ExitCode -ne 0) {
        throw "Packaged game verification failed with exit code $($check.ExitCode)."
    }

    # Installer.
    & $iscc /Qp "/DAppVersion=$AppVersion" "/DChannel=$Channel" "/DSourceDir=$appImage" "/DOutputDir=$outputRoot" (Join-Path $packaging 'Tasktics.iss')
    if ($LASTEXITCODE -ne 0) {
        throw "Installer build failed with exit code $LASTEXITCODE."
    }

    # Portable single file: the app image travels as a resource inside a small launcher.
    Add-Type -AssemblyName System.IO.Compression.FileSystem
    $archive = Join-Path $workRoot 'Tasktics.app.zip'
    [IO.Compression.ZipFile]::CreateFromDirectory($appImage, $archive, [IO.Compression.CompressionLevel]::Optimal, $true)
    $assemblyInfo = Join-Path $workRoot 'AssemblyInfo.cs'
    @"
using System.Reflection;
[assembly: AssemblyTitle("Tasktics Portable")]
[assembly: AssemblyProduct("Tasktics")]
[assembly: AssemblyVersion("$AppVersion.0")]
[assembly: AssemblyFileVersion("$AppVersion.0")]
[assembly: AssemblyInformationalVersion("$AppVersion-$Channel")]
"@ | Set-Content -LiteralPath $assemblyInfo -Encoding utf8
    $portable = Join-Path $outputRoot "$releaseName-portable.exe"
    & $csc /nologo /target:winexe /optimize+ /platform:x64 "/out:$portable" "/resource:$archive,Tasktics.app.zip" `
        /reference:System.IO.Compression.dll /reference:System.IO.Compression.FileSystem.dll `
        /reference:System.Windows.Forms.dll /reference:System.Drawing.dll `
        (Join-Path $packaging 'PortableLauncher.cs') $assemblyInfo
    if ($LASTEXITCODE -ne 0) {
        throw "Portable launcher build failed with exit code $LASTEXITCODE."
    }

    # Unpack this version fresh, then run the same check through the portable launcher.
    $portableCache = Join-Path $env:LOCALAPPDATA "Tasktics\portable-$AppVersion"
    if (Test-Path -LiteralPath $portableCache) {
        Remove-Item -LiteralPath $portableCache -Recurse -Force
    }
    $check = Start-Process -FilePath $portable -ArgumentList '--verify-game=true' -PassThru -Wait
    if ($check.ExitCode -ne 0) {
        throw "Portable game verification failed with exit code $($check.ExitCode)."
    }

    Get-ChildItem -LiteralPath $outputRoot -Filter "$releaseName-*.exe" |
        ForEach-Object { 'Created {0} ({1:N1} MB)' -f $_.FullName, ($_.Length / 1MB) }
} finally {
    $tempRoot = [IO.Path]::GetFullPath([IO.Path]::GetTempPath()).TrimEnd('\') + '\'
    $resolvedWorkRoot = [IO.Path]::GetFullPath($workRoot)
    if ($resolvedWorkRoot.StartsWith($tempRoot, [StringComparison]::OrdinalIgnoreCase) -and (Test-Path -LiteralPath $resolvedWorkRoot)) {
        Remove-Item -LiteralPath $resolvedWorkRoot -Recurse -Force
    }
}
