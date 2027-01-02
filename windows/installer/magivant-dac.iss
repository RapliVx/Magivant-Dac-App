#ifndef AppVersion
  #define AppVersion "4.1.0"
#endif

#ifndef AppSourceDir
  #define AppSourceDir "..\..\desktopApp\build\compose\binaries\main\app\magivant-dac"
#endif

#ifndef OutputDir
  #define OutputDir "..\..\windows\out"
#endif

#define AppName "Magivant DAC"
#define AppPublisher "RapliVx"
#define AppURL "https://github.com/RapliVx/Magivant-Dac-App"
#define AppExeName "magivant-dac.exe"
#define DriverDownloadURL "https://www.leteciel.com/downloads/LETECIEL_USB_Audio_Driver_WHQL_Setup.exe"
#define DriverDownloadPage "https://www.leteciel.com/en/downloads/"
#define DriverSha256 "33160884279e05a03503b5d291679ae41925b02df408618ea675019e50592a08"
#define DriverServiceKey "SYSTEM\CurrentControlSet\Services\CTUAC2"

[Setup]
AppId={{8D6B4A32-3E91-4E5B-9A2F-7F54B2A90C41}
AppName={#AppName}
AppVersion={#AppVersion}
AppPublisher={#AppPublisher}
AppPublisherURL={#AppURL}
AppSupportURL={#AppURL}/issues
AppUpdatesURL={#AppURL}/releases
DefaultDirName={autopf}\{#AppName}
DefaultGroupName={#AppName}
AllowNoIcons=yes
LicenseFile=..\..\LICENSE
OutputDir={#OutputDir}
OutputBaseFilename=Magivant-DAC-Setup-{#AppVersion}-x86_64
SetupIconFile=..\..\desktopApp\src\main\resources\magivant-dac.ico
UninstallDisplayIcon={app}\{#AppExeName}
WizardStyle=modern
WizardImageFile=wizard-sidebar.bmp
WizardSmallImageFile=wizard-small.bmp
ArchitecturesAllowed=x64compatible
ArchitecturesInstallIn64BitMode=x64compatible
Compression=lzma2/ultra64
SolidCompression=yes
PrivilegesRequired=admin
DisableProgramGroupPage=yes

[Languages]
Name: "english"; MessagesFile: "compiler:Default.isl"

[Tasks]
Name: "desktopicon"; Description: "{cm:CreateDesktopIcon}"; GroupDescription: "{cm:AdditionalIcons}"; Flags: unchecked
Name: "installdriver"; Description: "Download and install the official Leteciel WHQL USB Audio driver (recommended)"; GroupDescription: "Hardware driver:"; Flags: checkedonce; Check: ShouldOfferDriverTask

[Files]
Source: "{#AppSourceDir}\*"; DestDir: "{app}"; Flags: ignoreversion recursesubdirs createallsubdirs

[Icons]
Name: "{group}\{#AppName}"; Filename: "{app}\{#AppExeName}"
Name: "{group}\{cm:UninstallProgram,{#AppName}}"; Filename: "{uninstallexe}"
Name: "{autodesktop}\{#AppName}"; Filename: "{app}\{#AppExeName}"; Tasks: desktopicon

[Run]
Filename: "{app}\{#AppExeName}"; Description: "{cm:LaunchProgram,{#StringChange(AppName, '&', '&&')}}"; Flags: nowait postinstall skipifsilent

[Code]
var
  DownloadPage: TDownloadWizardPage;
  DriverTempPath: string;
  DriverReady: Boolean;

function IsDriverInstalled(): Boolean;
begin
  Result := RegKeyExists(HKEY_LOCAL_MACHINE, '{#DriverServiceKey}');
end;

function ShouldOfferDriverTask(): Boolean;
begin
  Result := not IsDriverInstalled();
end;

function OnDownloadProgress(const Url, FileName: String; const Progress, ProgressMax: Int64): Boolean;
begin
  if Progress = ProgressMax then
    Log(Format('Finished downloading %s (%d bytes)', [FileName, ProgressMax]));
  Result := True;
end;

procedure InitializeWizard;
begin
  DownloadPage := CreateDownloadPage(
    'Downloading official USB Audio driver',
    'Fetching the Microsoft WHQL-signed Leteciel USB Audio driver (CTUAC2) from leteciel.com.',
    @OnDownloadProgress
  );
  DriverReady := False;
end;

function NextButtonClick(CurPageID: Integer): Boolean;
begin
  Result := True;
  if (CurPageID = wpReady) and WizardIsTaskSelected('installdriver') and (not IsDriverInstalled()) then
  begin
    DriverTempPath := ExpandConstant('{tmp}\LETECIEL_USB_Audio_Driver_WHQL_Setup.exe');
    DownloadPage.Clear;
    DownloadPage.Add('{#DriverDownloadURL}', ExtractFileName(DriverTempPath), '{#DriverSha256}');
    DownloadPage.Show;
    try
      try
        DownloadPage.Download;
        DriverReady := True;
      except
        if DownloadPage.AbortedByUser then
        begin
          Log('Driver download canceled by user.');
        end
        else
        begin
          MsgBox(
            'Could not download or verify the official Leteciel WHQL USB Audio driver.' + #13#10 +
            'Magivant DAC will still install. You can install the driver later from Settings or from:' + #13#10 +
            '{#DriverDownloadPage}',
            mbInformation,
            MB_OK
          );
        end;
        DriverReady := False;
      end;
    finally
      DownloadPage.Hide;
    end;
  end;
end;

procedure CurStepChanged(CurStep: TSetupStep);
var
  ResultCode: Integer;
begin
  if (CurStep = ssPostInstall) and DriverReady and FileExists(DriverTempPath) then
  begin
    WizardForm.StatusLabel.Caption := 'Installing official Leteciel WHQL USB Audio driver...';
    if Exec(DriverTempPath, '/S', '', SW_HIDE, ewWaitUntilTerminated, ResultCode) then
    begin
      Log(Format('Leteciel WHQL driver installer exited with code %d', [ResultCode]));
      if ResultCode <> 0 then
      begin
        MsgBox(
          Format('The official driver installer exited with code %d.', [ResultCode]) + #13#10 +
          'You can retry from inside Magivant DAC under Settings > Windows USB driver.',
          mbInformation,
          MB_OK
        );
      end;
    end
    else
    begin
      MsgBox(
        'Could not launch the official Leteciel WHQL driver installer.' + #13#10 +
        'You can install it later from inside Magivant DAC under Settings > Windows USB driver.',
        mbInformation,
        MB_OK
      );
    end;
    DeleteFile(DriverTempPath);
  end;
end;
