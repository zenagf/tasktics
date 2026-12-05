[CmdletBinding(DefaultParameterSetName = 'Play')]
param(
    [Parameter(ParameterSetName = 'Combat')][switch]$Verify,
    [Parameter(ParameterSetName = 'Game')][switch]$VerifyGame,
    [Parameter(ParameterSetName = 'Inspector')][switch]$Inspect
)

$ErrorActionPreference = 'Stop'
$jdk = (Get-Command javac -CommandType Application).Source | Split-Path -Parent
$fxVersion = '25.0.5'
$maven = 'https://repo.maven.apache.org/maven2'
$modules = Join-Path $PSScriptRoot 'build/javafx'
$classes = Join-Path $PSScriptRoot 'build/classes'
$resources = Join-Path $PSScriptRoot 'src/main/resources'
$assets = Join-Path $PSScriptRoot 'asset-pipeline'
$previews = Join-Path $PSScriptRoot 'build/previews'
New-Item -ItemType Directory -Force -Path $modules, $classes | Out-Null

function Get-MavenJar($Artifact, $TargetDirectory) {
    $name = Split-Path $Artifact -Leaf
    $target = Join-Path $TargetDirectory $name
    if (Test-Path -LiteralPath $target) { return $target }
    $url = "$maven/$Artifact"
    $pending = "$target.part"
    # -UseBasicParsing keeps Windows PowerShell 5.1 off the old Internet Explorer engine.
    Invoke-WebRequest -Uri $url -OutFile $pending -UseBasicParsing
    Invoke-WebRequest -Uri "$url.sha1" -OutFile "$pending.sha1" -UseBasicParsing
    $expected = (Get-Content -LiteralPath "$pending.sha1" -Raw).Trim().Split()[0]
    Remove-Item -LiteralPath "$pending.sha1"
    if ((Get-FileHash -LiteralPath $pending -Algorithm SHA1).Hash -ne $expected) {
        throw "Checksum failed for $url"
    }
    Move-Item -LiteralPath $pending -Destination $target
    return $target
}

foreach ($module in @('base', 'graphics', 'controls')) {
    $null = Get-MavenJar "org/openjfx/javafx-$module/$fxVersion/javafx-$module-$fxVersion-win.jar" $modules
}
# src/main holds the game. src/check holds the self checks that -Verify and -VerifyGame run.
$javaFiles = Get-ChildItem -LiteralPath (Join-Path $PSScriptRoot 'src/main/java'), (Join-Path $PSScriptRoot 'src/check/java') -Filter '*.java' -File -Recurse |
    Select-Object -ExpandProperty FullName
& (Join-Path $jdk 'javac.exe') --module-path $modules --add-modules javafx.controls -encoding UTF-8 -d $classes @javaFiles
if ($LASTEXITCODE) { exit $LASTEXITCODE }

if ($Verify -or $VerifyGame) {
    $verifyArg = if ($VerifyGame) { '--verify-game=true' } else { '--verify=true' }
    & (Join-Path $jdk 'java.exe') --module-path $modules --add-modules javafx.controls --enable-native-access=javafx.graphics -cp $classes tasktics.TaskticsApp "--resources=$resources" "--assets=$assets" "--previews=$previews" $verifyArg
    exit $LASTEXITCODE
}

$launchArgs = @(
    '--module-path', ('"{0}"' -f $modules),
    '--add-modules', 'javafx.controls',
    '--enable-native-access=javafx.graphics',
    '-cp', ('"{0}"' -f $classes),
    'tasktics.TaskticsApp',
    ('"--resources={0}"' -f $resources),
    ('"--assets={0}"' -f $assets)
)
if ($Inspect) {
    $launchArgs += '--inspect=true'
}
$process = Start-Process -FilePath (Join-Path $jdk 'javaw.exe') -ArgumentList $launchArgs -PassThru
"Tasktics started (PID $($process.Id))."
