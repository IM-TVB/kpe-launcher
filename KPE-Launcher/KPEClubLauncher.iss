; KPE Launcher — Inno Setup installer script (supports both fresh install and in-place update!)
;
; Replaces jpackage --type exe, since jpackage/WiX has no supported way to run custom
; cleanup logic during uninstall.
;
; UPGRADE / UPDATE SUPPORT:
;   - Uses a fixed AppId so running a newer setup .exe over an existing installation
;     automatically detects the installed version, reuses its folder (UsePreviousAppDir=yes),
;     closes the running launcher if open, cleans old runtime modules in [InstallDelete]
;     so jlink images never collide, and preserves all player settings (%APPDATA%\.kpelauncher)
;     and game files (%APPDATA%\.minecraft).

#define MyAppName "KPE Launcher"
#define MyAppVersion "2.2.109"
; Compile with  ISCC /DLegacy32 KPEClubLauncher.iss  for the 32-bit installer (works on 32-bit AND
; 64-bit Windows, and on older PCs). Without it you get the 64-bit installer.
#ifdef Legacy32
  #define MyArchLabel "x86"
#else
  #define MyArchLabel "x64"
#endif
#define MyAppPublisher "KPE Club"
#if FileExists(AddBackslash(SourcePath) + "installer\app-config.iss")
  #include "installer\app-config.iss"
#else
  #define MyAppURL "https://kpeclub.site"
#endif

#if !FileExists(AddBackslash(SourcePath) + "target\runtime\bin\javaw.exe")
  #error "target\runtime\ is missing! Before compiling KPEClubLauncher.iss in Inno Setup, run build-win64.bat (or run 'mvn clean package' followed by 'jlink' as shown in README.md) to generate target\runtime\."
#endif

[Setup]
AppId={{8F2C9B3A-4D1E-4A7B-9C5F-1A2B3C4D5E6F}
AppName={#MyAppName}
AppVersion={#MyAppVersion}
AppVerName={#MyAppName} {#MyAppVersion}
AppPublisher={#MyAppPublisher}
AppPublisherURL={#MyAppURL}
AppSupportURL={#MyAppURL}
AppUpdatesURL={#MyAppURL}
AppCopyright=Copyright (C) 2026 {#MyAppPublisher}
VersionInfoVersion={#MyAppVersion}.0
VersionInfoCompany={#MyAppPublisher}
VersionInfoDescription={#MyAppName} Installer
VersionInfoTextVersion={#MyAppVersion}
VersionInfoCopyright=Copyright (C) 2026 {#MyAppPublisher}
VersionInfoProductName={#MyAppName}
VersionInfoProductVersion={#MyAppVersion}
VersionInfoOriginalFileName=KPE-Launcher-Setup-{#MyAppVersion}-{#MyArchLabel}.exe
PrivilegesRequired=lowest
DefaultDirName={autopf}\{#MyAppName}
DefaultGroupName={#MyAppName}
UsePreviousAppDir=yes
UsePreviousTasks=yes
DirExistsWarning=no
CloseApplications=no
RestartApplications=no
DisableProgramGroupPage=yes
DisableWelcomePage=no
LicenseFile=installer\LICENSE.txt
OutputDir=Output
OutputBaseFilename=KPE-Launcher-Setup-{#MyAppVersion}-{#MyArchLabel}
Compression=lzma2/ultra64
SolidCompression=yes
LZMADictionarySize=131072
LZMANumFastBytes=273
; Dark modern theme on Inno Setup 6.6+ / 7.x (styles both Setup and Uninstall windows + dialogs);
; falls back cleanly to modern style on older Inno Setup 6.0-6.5.
#if VER >= 0x06060000
WizardStyle=modern dark includetitlebar
WizardImageBackColor=$141414
WizardSmallImageBackColor=$000000
#else
WizardStyle=modern
#endif
WizardSizePercent=115,115
WizardImageFile=installer\wizard-image.bmp
WizardSmallImageFile=installer\wizard-small.bmp
SetupIconFile=src\main\resources\images\icon.ico
UninstallDisplayIcon={app}\icon.ico
UninstallDisplayName={#MyAppName}
#ifdef Legacy32
MinVersion=10.0
#else
MinVersion=10.0
ArchitecturesAllowed=x64compatible
ArchitecturesInstallIn64BitMode=x64compatible
#endif

[Languages]
Name: "english"; MessagesFile: "compiler:Default.isl"

[Tasks]
Name: "desktopicon"; Description: "Create a desktop shortcut"; GroupDescription: "Additional shortcuts:"

[InstallDelete]
; When updating an existing installation, remove the old jlink runtime folders inside {app}
; first so stale modules/DLLs from a previous version never mix with the new runtime.
; Player data in %APPDATA%\.kpelauncher and %APPDATA%\.minecraft is NEVER touched during an update.
Type: filesandordirs; Name: "{app}\bin"
Type: filesandordirs; Name: "{app}\conf"
Type: filesandordirs; Name: "{app}\legal"
Type: filesandordirs; Name: "{app}\lib"

[Files]
; Bundles the entire jlink runtime image (Java runtime + your app's module)
Source: "target\runtime\*"; DestDir: "{app}"; Flags: ignoreversion recursesubdirs createallsubdirs

; Custom icon for shortcuts and Add/Remove Programs
Source: "src\main\resources\images\icon.ico"; DestDir: "{app}"; Flags: ignoreversion
Source: "installer\KPEClub-Publisher.cer"; DestDir: "{app}"; Flags: ignoreversion skipifsourcedoesntexist

[Icons]
Name: "{group}\{#MyAppName}"; Filename: "{app}\bin\javaw.exe"; \
    Parameters: "-XX:+DisableAttachMechanism -XX:TieredStopAtLevel=1 -Xshare:auto -Xms64m -Xmx192m -XX:+UseSerialGC -XX:MinHeapFreeRatio=10 -XX:MaxHeapFreeRatio=20 -Djavafx.animation.pulse=30 -Djavafx.animation.fullspeed=false -m site.kpeclub.launcher/site.kpeclub.launcher.Main"; \
    WorkingDir: "{app}"; IconFilename: "{app}\icon.ico"
Name: "{autodesktop}\{#MyAppName}"; Filename: "{app}\bin\javaw.exe"; \
    Parameters: "-XX:+DisableAttachMechanism -XX:TieredStopAtLevel=1 -Xshare:auto -Xms64m -Xmx192m -XX:+UseSerialGC -XX:MinHeapFreeRatio=10 -XX:MaxHeapFreeRatio=20 -Djavafx.animation.pulse=30 -Djavafx.animation.fullspeed=false -m site.kpeclub.launcher/site.kpeclub.launcher.Main"; \
    WorkingDir: "{app}"; IconFilename: "{app}\icon.ico"; Tasks: desktopicon

[Run]
Filename: "{app}\bin\javaw.exe"; \
    Parameters: "-XX:+DisableAttachMechanism -XX:TieredStopAtLevel=1 -Xshare:auto -Xms64m -Xmx192m -XX:+UseSerialGC -XX:MinHeapFreeRatio=10 -XX:MaxHeapFreeRatio=20 -Djavafx.animation.pulse=30 -Djavafx.animation.fullspeed=false -m site.kpeclub.launcher/site.kpeclub.launcher.Main"; \
    Description: "Launch {#MyAppName} now"; Flags: nowait postinstall

[Messages]
FinishedHeadingLabel=Setup Complete
FinishedLabel={#MyAppName} {#MyAppVersion} has been installed on your computer.%n%nYou're all set — leave "Launch {#MyAppName} now" checked below to jump straight in.
UninstallAppTitle=Uninstall {#MyAppName}
UninstallAppFullTitle=Uninstall {#MyAppName} {#MyAppVersion}
ConfirmUninstall=Are you sure you want to uninstall {#MyAppName} {#MyAppVersion}?%n%n- Will be removed: {#MyAppName} app, bundled Java runtime, and shortcuts.%n- Always safe: Your Minecraft worlds, mods, and saves (.minecraft) will NOT be touched.%n%nNext, you can choose whether to keep or delete your saved launcher settings.
UninstallStatusLabel=Removing {#MyAppName} files and shortcuts...
UninstalledAll={#MyAppName} has been completely removed from your computer.%n%nYour Minecraft worlds, mods, and game versions in %APPDATA%\.minecraft were not touched.
UninstalledMost={#MyAppName} has been removed.%n%nSome files could not be removed automatically and can be deleted manually.%nYour Minecraft worlds, mods, and game versions in %APPDATA%\.minecraft were not touched.

[Code]
const
  UninstallRegKey = 'Software\Microsoft\Windows\CurrentVersion\Uninstall\{8F2C9B3A-4D1E-4A7B-9C5F-1A2B3C4D5E6F}_is1';

var
  ExistingVersion: String;
  IsUpgradeInstall: Boolean;
  HasExistingSettings: Boolean;

  // Native static text controls for live uninstall progress
  UninstallStep1Label: TNewStaticText;
  UninstallStep2Label: TNewStaticText;
  UninstallStep3Label: TNewStaticText;
  UninstallUICreated: Boolean;

function GetInstalledVersion(): String;
begin
  Result := '';
  if not RegQueryStringValue(HKLM, UninstallRegKey, 'DisplayVersion', Result) then
    RegQueryStringValue(HKCU, UninstallRegKey, 'DisplayVersion', Result);
end;

procedure CloseRunningLauncher();
var
  ResultCode: Integer;
begin
  // Silently close any running KPE Launcher runtime javaw.exe before replacing or removing files
  Exec(ExpandConstant('{sys}\WindowsPowerShell\v1.0\powershell.exe'),
    '-NoProfile -NonInteractive -WindowStyle Hidden -Command "Get-Process javaw,java -ErrorAction SilentlyContinue | Where-Object { $_.Path -and ($_.Path -like ''' + ExpandConstant('{app}') + '\*'' -or $_.Path -like ''*\KPE Launcher\*'' -or $_.Path -like ''*\KPE Club Launcher\*'') } | Stop-Process -Force -ErrorAction SilentlyContinue"',
    '', SW_HIDE, ewWaitUntilTerminated, ResultCode);
end;

procedure InitializeWizard();
begin
  ExistingVersion := GetInstalledVersion();
  HasExistingSettings := FileExists(ExpandConstant('{userappdata}\.kpelauncher\settings.json'));
  IsUpgradeInstall := (ExistingVersion <> '') or FileExists(ExpandConstant('{autopf}\{#MyAppName}\bin\javaw.exe')) or FileExists(ExpandConstant('{autopf}\KPE Launcher\bin\javaw.exe')) or HasExistingSettings;
  if IsUpgradeInstall then
  begin
    if ExistingVersion <> '' then
      WizardForm.WelcomeLabel1.Caption := 'Update {#MyAppName} (' + ExistingVersion + ' -> {#MyAppVersion})'
    else
      WizardForm.WelcomeLabel1.Caption := 'Update {#MyAppName} to {#MyAppVersion}';

    WizardForm.WelcomeLabel2.Caption :=
      'An existing installation of {#MyAppName} was detected on your computer.' + #13#10 + #13#10 +
      'Setup will update {#MyAppName} to version {#MyAppVersion} in place while keeping all of your ' +
      'saved settings, accounts, mods, modpacks, and Minecraft worlds.' + #13#10 + #13#10 +
      'Click Next to continue with the update.';

    WizardForm.FinishedLabel.Caption :=
      '{#MyAppName} has been updated to version {#MyAppVersion} on your computer.' + #13#10 + #13#10 +
      'You''re all set — leave "Launch {#MyAppName} now" checked below to jump straight in.';
  end;
end;

function ShouldSkipPage(PageID: Integer): Boolean;
begin
  Result := False;
  // Skip the License agreement and directory selection pages when updating or when settings already exist
  if IsUpgradeInstall and ((PageID = wpLicense) or (PageID = wpSelectDir)) then
    Result := True;
end;

function PrepareToInstall(var NeedsRestart: Boolean): String;
begin
  Result := '';
  NeedsRestart := False;
  CloseRunningLauncher();
end;

procedure SetUninstallStepState(StepIndex: Integer; const StatusText: String; IsDone, IsActive: Boolean);
var
  TargetLabel: TNewStaticText;
begin
  if not UninstallUICreated then Exit;

  TargetLabel := nil;
  if StepIndex = 1 then
    TargetLabel := UninstallStep1Label
  else if StepIndex = 2 then
    TargetLabel := UninstallStep2Label
  else if StepIndex = 3 then
    TargetLabel := UninstallStep3Label;

  if TargetLabel = nil then Exit;

  if IsDone then
  begin
    TargetLabel.Caption := '[Done]  ' + StatusText;
    TargetLabel.Font.Style := [];
  end
  else if IsActive then
  begin
    TargetLabel.Caption := '[...]   ' + StatusText;
    TargetLabel.Font.Style := [fsBold];
  end
  else
  begin
    TargetLabel.Caption := '[Wait]  ' + StatusText;
    TargetLabel.Font.Style := [];
  end;

  if UninstallProgressForm.Visible then
    UninstallProgressForm.Update;
end;

procedure InitializeUninstallProgressForm();
var
  StepsTitleLabel: TNewStaticText;
  SafeTitleLabel: TNewStaticText;
  SafeDescLabel: TNewStaticText;
  ContentLeft: Integer;
  ContentWidth: Integer;
  TopOffset: Integer;
begin
  UninstallUICreated := False;
  if UninstallSilent then Exit;

  UninstallProgressForm.Caption := 'Uninstall {#MyAppName}';
  UninstallProgressForm.PageNameLabel.Caption := 'Uninstalling {#MyAppName}';
  UninstallProgressForm.PageDescriptionLabel.Caption :=
    'Please wait while {#MyAppName} {#MyAppVersion} is safely removed from your computer.';

  ContentLeft := UninstallProgressForm.ProgressBar.Left;
  ContentWidth := UninstallProgressForm.ProgressBar.Width;
  TopOffset := UninstallProgressForm.ProgressBar.Top + UninstallProgressForm.ProgressBar.Height + ScaleY(18);

  StepsTitleLabel := TNewStaticText.Create(UninstallProgressForm);
  StepsTitleLabel.Parent := UninstallProgressForm.InstallingPage;
  StepsTitleLabel.Left := ContentLeft;
  StepsTitleLabel.Top := TopOffset;
  StepsTitleLabel.Width := ContentWidth;
  StepsTitleLabel.AutoSize := False;
  StepsTitleLabel.Caption := 'Uninstall progress:';
  StepsTitleLabel.Font.Style := [fsBold];

  UninstallStep1Label := TNewStaticText.Create(UninstallProgressForm);
  UninstallStep1Label.Parent := UninstallProgressForm.InstallingPage;
  UninstallStep1Label.Left := ContentLeft + ScaleX(4);
  UninstallStep1Label.Top := TopOffset + ScaleY(22);
  UninstallStep1Label.Width := ContentWidth - ScaleX(4);
  UninstallStep1Label.AutoSize := False;

  UninstallStep2Label := TNewStaticText.Create(UninstallProgressForm);
  UninstallStep2Label.Parent := UninstallProgressForm.InstallingPage;
  UninstallStep2Label.Left := ContentLeft + ScaleX(4);
  UninstallStep2Label.Top := TopOffset + ScaleY(44);
  UninstallStep2Label.Width := ContentWidth - ScaleX(4);
  UninstallStep2Label.AutoSize := False;

  UninstallStep3Label := TNewStaticText.Create(UninstallProgressForm);
  UninstallStep3Label.Parent := UninstallProgressForm.InstallingPage;
  UninstallStep3Label.Left := ContentLeft + ScaleX(4);
  UninstallStep3Label.Top := TopOffset + ScaleY(66);
  UninstallStep3Label.Width := ContentWidth - ScaleX(4);
  UninstallStep3Label.AutoSize := False;

  SafeTitleLabel := TNewStaticText.Create(UninstallProgressForm);
  SafeTitleLabel.Parent := UninstallProgressForm.InstallingPage;
  SafeTitleLabel.Left := ContentLeft;
  SafeTitleLabel.Top := TopOffset + ScaleY(100);
  SafeTitleLabel.Width := ContentWidth;
  SafeTitleLabel.AutoSize := False;
  SafeTitleLabel.Caption := 'Your Minecraft files are safe';
  SafeTitleLabel.Font.Style := [fsBold];

  SafeDescLabel := TNewStaticText.Create(UninstallProgressForm);
  SafeDescLabel.Parent := UninstallProgressForm.InstallingPage;
  SafeDescLabel.Left := ContentLeft;
  SafeDescLabel.Top := TopOffset + ScaleY(120);
  SafeDescLabel.Width := ContentWidth;
  SafeDescLabel.Height := ScaleY(36);
  SafeDescLabel.AutoSize := False;
  SafeDescLabel.WordWrap := True;
  SafeDescLabel.Caption :=
    'Your downloaded Minecraft versions, worlds, saves, and mods in %APPDATA%\.minecraft will NOT be touched.';

  UninstallUICreated := True;
  SetUninstallStepState(1, '1. Close any running {#MyAppName} window', False, False);
  SetUninstallStepState(2, '2. Remove {#MyAppName} app, Java runtime, and shortcuts', False, False);
  SetUninstallStepState(3, '3. Check your {#MyAppName} settings (.kpelauncher)', False, False);
end;

function ReadUninstallPreference(SettingsFilePath: String): String;
var
  FileContent: AnsiString;
begin
  Result := '';
  if not FileExists(SettingsFilePath) then Exit;
  if not LoadStringFromFile(SettingsFilePath, FileContent) then Exit;

  if Pos('"uninstallDataPreference": "Keep"', FileContent) > 0 then
    Result := 'Keep'
  else if Pos('"uninstallDataPreference": "Delete"', FileContent) > 0 then
    Result := 'Delete';
end;

procedure CurUninstallStepChanged(CurUninstallStep: TUninstallStep);
var
  BridgeDir: String;
  KpeLauncherDataDir: String;
  SettingsFilePath: String;
  Preference: String;
  Choice: Integer;
  ResultCode: Integer;
  ShouldDelete: Boolean;
  ButtonLabels: TArrayOfString;
begin
  if CurUninstallStep = usUninstall then
  begin
    SetUninstallStepState(1, '1. Closing any running {#MyAppName} window...', False, True);
    CloseRunningLauncher();
    SetUninstallStepState(1, '1. Closed any running {#MyAppName} window', True, False);
    SetUninstallStepState(2, '2. Removing {#MyAppName} app, Java runtime, and shortcuts...', False, True);
  end
  else if CurUninstallStep = usPostUninstall then
  begin
    SetUninstallStepState(2, '2. Removed {#MyAppName} app, Java runtime, and shortcuts', True, False);

    KpeLauncherDataDir := ExpandConstant('{userappdata}\.kpelauncher');
    if not DirExists(KpeLauncherDataDir) then
    begin
      SetUninstallStepState(3, '3. No extra launcher settings folder found', True, False);
      if UninstallUICreated and UninstallProgressForm.Visible then
      begin
        UninstallProgressForm.PageNameLabel.Caption := 'Uninstall Complete';
        UninstallProgressForm.PageDescriptionLabel.Caption :=
          '{#MyAppName} has been removed from your computer.';
        UninstallProgressForm.Update;
      end;
      Exit;
    end;

    SetUninstallStepState(3, '3. Checking your {#MyAppName} settings (.kpelauncher)...', False, True);

    SettingsFilePath := KpeLauncherDataDir + '\settings.json';
    Preference := ReadUninstallPreference(SettingsFilePath);

    if Preference = 'Keep' then
    begin
      ShouldDelete := False;
    end
    else if Preference = 'Delete' then
    begin
      ShouldDelete := True;
    end
    else
    begin
      // Modern Command Link dialog so the choice is unmistakable (no confusing Yes/No prompt)
      SetArrayLength(ButtonLabels, 2);
      ButtonLabels[0] := '&Keep my settings (Recommended)' + #13#10 +
        'Saves your wallpaper, theme, and preferences if you reinstall later.';
      ButtonLabels[1] := '&Delete my settings' + #13#10 +
        'Permanently removes your saved wallpaper, theme, and launcher preferences.';
      Choice := SuppressibleTaskDialogMsgBox(
        'What should we do with your {#MyAppName} settings?',
        'Your Minecraft worlds, mods, resource packs, and game versions in %APPDATA%\.minecraft are ALWAYS safe and will not be touched.' + #13#10 + #13#10 +
        'Settings folder: ' + KpeLauncherDataDir + #13#10 +
        '(Tip: You can pre-set this choice anytime under Settings > On Uninstall.)',
        mbInformation,
        MB_YESNO,
        ButtonLabels,
        0,
        IDYES);
      ShouldDelete := (Choice = IDNO);
    end;

    if ShouldDelete then
    begin
      SetUninstallStepState(3, '3. Removing {#MyAppName} settings (.kpelauncher)...', False, True);
      // Safely unlink any NTFS junctions inside .kpelauncher\mesa\jre-shim-* before DelTree
      Exec(ExpandConstant('{sys}\WindowsPowerShell\v1.0\powershell.exe'),
        '-NoProfile -NonInteractive -WindowStyle Hidden -Command "Get-ChildItem -LiteralPath ''' + KpeLauncherDataDir + '\mesa'' -Filter ''jre-shim-*'' -Directory -ErrorAction SilentlyContinue | ForEach-Object { Get-ChildItem -LiteralPath $_.FullName -Recurse -Force -ErrorAction SilentlyContinue | Where-Object { $_.Attributes -band [IO.FileAttributes]::ReparsePoint } | ForEach-Object { [IO.Directory]::Delete($_.FullName) } }"',
        '', SW_HIDE, ewWaitUntilTerminated, ResultCode);
      // Custom mods folders link back to saves and other player data: remove those links first, and
      // keep the settings folder if any link is still there.
      BridgeDir := KpeLauncherDataDir + '\custom-mods-bridge';
      StringChangeEx(BridgeDir, '''', '''''', True);
      if (not DirExists(KpeLauncherDataDir + '\custom-mods-bridge')) or
         (Exec(ExpandConstant('{sys}\WindowsPowerShell\v1.0\powershell.exe'),
           '-NoProfile -NonInteractive -WindowStyle Hidden -Command "$links = { Get-ChildItem -LiteralPath ''' + BridgeDir + ''' -Directory -Force -ErrorAction SilentlyContinue | ForEach-Object { Get-ChildItem -LiteralPath $_.FullName -Force -ErrorAction SilentlyContinue } | Where-Object { $_.Attributes -band [IO.FileAttributes]::ReparsePoint } }; & $links | ForEach-Object { [IO.Directory]::Delete($_.FullName) }; if (& $links) { exit 1 }; exit 0"',
           '', SW_HIDE, ewWaitUntilTerminated, ResultCode) and (ResultCode = 0)) then
      begin
        DelTree(KpeLauncherDataDir, True, True, True);
        SetUninstallStepState(3, '3. Removed {#MyAppName} settings (.kpelauncher)', True, False);
        if UninstallUICreated and UninstallProgressForm.Visible then
        begin
          UninstallProgressForm.PageNameLabel.Caption := 'Uninstall Complete';
          UninstallProgressForm.PageDescriptionLabel.Caption :=
            '{#MyAppName} and its saved settings have been removed.';
          UninstallProgressForm.Update;
        end;
      end
      else
        SuppressibleMsgBox('Your settings folder was kept because some folder links in it could not be removed safely:' + #13#10 + KpeLauncherDataDir, mbInformation, MB_OK, IDOK);
    end
    else
    begin
      SetUninstallStepState(3, '3. Kept your settings at %APPDATA%\.kpelauncher', True, False);
      if UninstallUICreated and UninstallProgressForm.Visible then
      begin
        UninstallProgressForm.PageNameLabel.Caption := 'Uninstall Complete';
        UninstallProgressForm.PageDescriptionLabel.Caption :=
          '{#MyAppName} was removed. Your saved settings were kept.';
        UninstallProgressForm.Update;
      end;
    end;
  end;
end;
