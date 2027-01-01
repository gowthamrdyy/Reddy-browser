[Setup]
AppId=ReddyBrowserDesktop
AppName=Reddy Browser
SetupIconFile=..\design\icons\Reddy.ico
AppVersion={#ReleaseVersion}
DefaultDirName={localappdata}\Programs\Reddy Browser
PrivilegesRequired=lowest
ArchitecturesAllowed=x64
ArchitecturesInstallIn64BitMode=x64
OutputDir=..
OutputBaseFilename=Reddy-Windows-x64-Setup
Compression=lzma2/fast
SolidCompression=yes
WizardStyle=modern
UninstallDisplayIcon={app}\Reddy.exe
CloseApplications=yes
RestartApplications=no

[Files]
Source: "..\build\windows64\Reddy\*"; DestDir: "{app}"; Flags: recursesubdirs createallsubdirs ignoreversion

[Icons]
Name: "{userprograms}\Reddy Browser"; Filename: "{app}\Reddy.exe"; WorkingDir: "{app}"
