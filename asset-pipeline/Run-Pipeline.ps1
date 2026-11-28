[CmdletBinding()]
param(
    [ValidateSet('Pilot', 'Full', 'Fetch')]
    [string]$Stage = 'Full',
    [string[]]$Asset,
    [ValidateSet('environment', 'terrain', 'paths', 'towers', 'traps', 'projectiles', 'enemies')]
    [string[]]$Category,
    [string]$BlenderPath,
    [ValidateRange(1, 128)]
    [int]$Threads = [Math]::Min(8, [Environment]::ProcessorCount),
    [switch]$Offline,
    [switch]$Force,
    [switch]$ValidateOnly
)

$ErrorActionPreference = 'Stop'
$pipelineRoot = $PSScriptRoot
$manifestPath = Join-Path $pipelineRoot 'manifests'
$logDirectory = Join-Path $manifestPath 'logs'
New-Item -ItemType Directory -Force -Path $logDirectory, (Join-Path $pipelineRoot 'blender') | Out-Null
$log = Join-Path $logDirectory ('{0}_{1}.log' -f (Get-Date -Format 'yyyyMMdd_HHmmss_fff'), $Stage.ToLowerInvariant())
$lockPath = Join-Path $manifestPath 'pipeline.lock'
$savedPythonPath = $env:PYTHONPATH
$savedUnbuffered = $env:PYTHONUNBUFFERED

function Find-Blender {
    if ($BlenderPath) {
        return (Resolve-Path -LiteralPath $BlenderPath).Path
    }
    $command = Get-Command blender -CommandType Application -ErrorAction SilentlyContinue | Select-Object -First 1
    if ($command) { return $command.Source }
    $roots = @(
        (Join-Path $env:ProgramFiles 'Blender Foundation'),
        (Join-Path $env:LOCALAPPDATA 'Programs/Blender Foundation'),
        (Join-Path $env:LOCALAPPDATA 'Programs/Blender'),
        (Join-Path $env:LOCALAPPDATA 'Microsoft/WinGet/Packages'),
        (Join-Path $env:ProgramFiles 'Steam/steamapps/common/Blender')
    )
    $programFiles32 = [Environment]::GetEnvironmentVariable('ProgramFiles(x86)')
    if ($programFiles32) {
        $roots += Join-Path $programFiles32 'Blender Foundation'
        $roots += Join-Path $programFiles32 'Steam/steamapps/common/Blender'
    }
    $candidates = foreach ($folder in $roots) {
        if (Test-Path -LiteralPath $folder) {
            Get-ChildItem -LiteralPath $folder -File -Filter blender.exe -Recurse -ErrorAction SilentlyContinue
        }
    }
    $exe = $candidates | Sort-Object { $_.VersionInfo.FileVersionRaw } -Descending | Select-Object -First 1
    if ($exe) { return $exe.FullName }
    throw 'Blender was unavailable on PATH and in the standard Windows locations. Pass -BlenderPath to use a portable install.'
}

try {
    $lock = [IO.File]::Open($lockPath, 'OpenOrCreate', 'ReadWrite', 'None')
} catch [IO.IOException] {
    throw "Another pipeline process holds $lockPath"
}

try {
    $pythonCommand = Get-Command py, python -CommandType Application -ErrorAction SilentlyContinue | Select-Object -First 1
    if (!$pythonCommand) { throw 'Python 3.11+ was unavailable on PATH.' }
    $python = $pythonCommand.Source
    $env:PYTHONUNBUFFERED = '1'
    "$([Environment]::OSVersion.VersionString) / $Stage" | Tee-Object -FilePath $log
    & $python --version 2>&1 | Tee-Object -FilePath $log -Append
    if ($LASTEXITCODE) { throw "Unable to start Python at $python. See $log" }
    $fetchFlags = @()
    if ($Offline -or $ValidateOnly) { $fetchFlags += '--offline' }
    & $python (Join-Path $pipelineRoot 'scripts/fetch.py') @fetchFlags 2>&1 | Tee-Object -FilePath $log -Append
    $fetchCode = $LASTEXITCODE
    if ($Stage -eq 'Fetch') { exit $fetchCode }

    $blender = Find-Blender
    $blenderVersion = & $blender --version | Select-Object -First 1
    "$blenderVersion / $blender" | Tee-Object -FilePath $log -Append
    $dependencies = Join-Path $pipelineRoot 'scripts/python_dependencies'
    $env:PYTHONPATH = "$dependencies$([IO.Path]::PathSeparator)$savedPythonPath"
    & $python -c 'from PIL import Image; assert hasattr(Image, "Resampling")' 2>$null
    if ($LASTEXITCODE) {
        & $python -m pip install --disable-pip-version-check --target $dependencies 'Pillow>=10.4,<13' 2>&1 |
            Tee-Object -FilePath $log -Append
        if ($LASTEXITCODE) { throw "Pillow setup failed. See $log" }
    }

    $stageArg = $Stage.ToLowerInvariant()
    $renderFlags = @('--stage', $stageArg)
    if ($Asset) { $renderFlags += @('--asset') + $Asset }
    if ($Category) { $renderFlags += @('--category') + $Category }
    if ($Force) { $renderFlags += '--force' }
    if ($ValidateOnly) { $renderFlags += '--validate-only' }
    $statusPath = Join-Path $manifestPath ('{0}_render_status.json' -f $stageArg)
    $previousStatus = if (Test-Path -LiteralPath $statusPath) { (Get-Item -LiteralPath $statusPath).LastWriteTimeUtc }
    & $blender -b --disable-autoexec -t $Threads --python-exit-code 1 --python (Join-Path $pipelineRoot 'scripts/render.py') -- @renderFlags 2>&1 |
        Tee-Object -FilePath $log -Append | Where-Object { $_ -match '^PIPELINE|\bError\b|Traceback|Blender quit' }
    $blenderCode = $LASTEXITCODE
    if (!(Test-Path -LiteralPath $statusPath) -or (Get-Item -LiteralPath $statusPath).LastWriteTimeUtc -eq $previousStatus) {
        throw "Blender exited before writing a new render status. See $log"
    }
    & $python (Join-Path $pipelineRoot 'scripts/finish.py') --stage $stageArg 2>&1 | Tee-Object -FilePath $log -Append
    $finishCode = $LASTEXITCODE
    "Run log $log"
    if ($fetchCode -or $blenderCode -or $finishCode) { exit 1 }
} finally {
    $env:PYTHONPATH = $savedPythonPath
    $env:PYTHONUNBUFFERED = $savedUnbuffered
    $lock.Dispose()
}
