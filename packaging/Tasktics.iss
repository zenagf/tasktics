; Per-user installer for the Tasktics app image. Build-Windows.ps1 passes the defines below.
#ifndef AppVersion
  #define AppVersion "0.1.1"
#endif
#ifndef Channel
  #define Channel "alpha"
#endif
#ifndef SourceDir
  #error SourceDir must point to the jpackage app image.
#endif
#ifndef OutputDir
  #error OutputDir must point to the release folder.
#endif

[Setup]
AppId={{BF03886B-C055-4666-8AFF-5F4F1D125771}
AppName=Tasktics
AppVersion={#AppVersion}-{#Channel}
AppVerName=Tasktics {#AppVersion} {#Channel}
AppPublisher=Tasktics
VersionInfoVersion={#AppVersion}
DefaultDirName={autopf}\Tasktics
DisableProgramGroupPage=yes
PrivilegesRequired=lowest
ArchitecturesAllowed=x64compatible
ArchitecturesInstallIn64BitMode=x64compatible
OutputDir={#OutputDir}
OutputBaseFilename=Tasktics-{#AppVersion}-{#Channel}-setup
Compression=lzma2/max
SolidCompression=yes
WizardStyle=modern
UninstallDisplayIcon={app}\Tasktics.exe
UninstallDisplayName=Tasktics

[Languages]
Name: "english"; MessagesFile: "compiler:Default.isl"

[Tasks]
Name: "desktopicon"; Description: "{cm:CreateDesktopIcon}"; GroupDescription: "{cm:AdditionalIcons}"; Flags: unchecked

[Files]
Source: "{#SourceDir}\*"; DestDir: "{app}"; Flags: ignoreversion recursesubdirs createallsubdirs

[Icons]
Name: "{autoprograms}\Tasktics"; Filename: "{app}\Tasktics.exe"
Name: "{autodesktop}\Tasktics"; Filename: "{app}\Tasktics.exe"; Tasks: desktopicon

[Run]
Filename: "{app}\Tasktics.exe"; Description: "{cm:LaunchProgram,Tasktics}"; Flags: nowait postinstall skipifsilent
