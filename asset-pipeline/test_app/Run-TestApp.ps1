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
$modules = Join-Path $PSScriptRoot 'runtime/javafx'
$classes = Join-Path $PSScriptRoot 'runtime/classes'
New-Item -ItemType Directory -Force -Path $modules, $classes | Out-Null

function Get-MavenJar($Artifact, $TargetDirectory) {
    $name = Split-Path $Artifact -Leaf
    $target = Join-Path $TargetDirectory $name
    if (Test-Path -LiteralPath $target) { return $target }
    $url = "$maven/$Artifact"
    $pending = "$target.part"
    Invoke-WebRequest -Uri $url -OutFile $pending
    $expected = (Invoke-WebRequest -Uri "$url.sha1").Content.Trim()
    if ((Get-FileHash -LiteralPath $pending -Algorithm SHA1).Hash -ne $expected) {
        throw "Checksum failed for $url"
    }
    Move-Item -LiteralPath $pending -Destination $target
    return $target
}

foreach ($module in @('base', 'graphics', 'controls')) {
    $null = Get-MavenJar "org/openjfx/javafx-$module/$fxVersion/javafx-$module-$fxVersion-win.jar" $modules
}
$javaFiles = Get-ChildItem -LiteralPath $PSScriptRoot -Filter '*.java' -File | Select-Object -ExpandProperty FullName
& (Join-Path $jdk 'javac.exe') --module-path $modules --add-modules javafx.controls -encoding UTF-8 -d $classes @javaFiles
if ($LASTEXITCODE) { exit $LASTEXITCODE }

if ($Verify -or $VerifyGame) {
    $verifyArg = if ($VerifyGame) { '--verify-game=true' } else { '--verify=true' }
    & (Join-Path $jdk 'java.exe') --module-path $modules --add-modules javafx.controls --enable-native-access=javafx.graphics -cp $classes AssetTest "--app=$PSScriptRoot" $verifyArg
    exit $LASTEXITCODE
}

$launchArgs = @(
    '--module-path', ('"{0}"' -f $modules),
    '--add-modules', 'javafx.controls',
    '--enable-native-access=javafx.graphics',
    '-cp', ('"{0}"' -f $classes),
    'AssetTest', ('"--app={0}"' -f $PSScriptRoot)
)
if ($Inspect) {
    $launchArgs += '--inspect=true'
}
$process = Start-Process -FilePath (Join-Path $jdk 'javaw.exe') -ArgumentList $launchArgs -PassThru
"Projek Ambabo started (PID $($process.Id))."
