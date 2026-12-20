Unicode true
RequestExecutionLevel user
CRCCheck force
SetCompressor /SOLID lzma
!ifdef Portable
  ; The portable stub waits for the tray app for the entire session.
  ; Limit its LZMA dictionary to 1 MiB while it holds the extracted files.
  SetCompressorDictSize 1
!endif
ManifestDPIAware true
Name "Okkhor"
BrandingText "Okkhor ${VERSION}  |  Windows x64"
!include "FileFunc.nsh"
!include "LogicLib.nsh"
!define ROOT "..\..\build"
!define ICON_FILE "..\..\desktop\icons\icon.ico"
!define UNINSTALL "Software\Microsoft\Windows\CurrentVersion\Uninstall\Okkhor"
VIProductVersion "${VERSION}.0"
VIAddVersionKey "ProductName" "Okkhor"
VIAddVersionKey "ProductVersion" "${VERSION}"
VIAddVersionKey "FileVersion" "${VERSION}"
VIAddVersionKey "LegalCopyright" "Okkhor contributors"

; Keep a single explicit list for portable, setup and removal.
!macro CopyFile dir name
  File "${ROOT}\${dir}${name}"
!macroend
!macro RemoveFile dir name
  Delete "$INSTDIR\${dir}${name}"
!macroend
!macro Payload action
  !if "${action}" == "CopyFile"
    SetOutPath "$INSTDIR"
  !endif
  !insertmacro ${action} "" "Okkhor.exe"
  !insertmacro ${action} "" "OkkhorPhonetic.exe"
  !insertmacro ${action} "" "WebView2Loader.dll"
  !if "${action}" == "CopyFile"
    SetOutPath "$INSTDIR\notices"
  !endif
  !insertmacro ${action} "notices\" "jatiya.txt"
  !insertmacro ${action} "notices\" "lucide.txt"
  !insertmacro ${action} "notices\" "noto-serif.txt"
  !insertmacro ${action} "notices\" "noto.txt"
  !insertmacro ${action} "notices\" "okkhor.txt"
  !insertmacro ${action} "notices\" "react.txt"
  !insertmacro ${action} "notices\" "upodesh.txt"
  SetOutPath "$INSTDIR"
!macroend

!ifdef Portable
VIAddVersionKey "FileDescription" "Okkhor Portable (x64)"
Icon "${ICON_FILE}"
OutFile "${ROOT}\Okkhor-Portable-x64.exe"
SilentInstall silent
Section
  InitPluginsDir
  StrCpy $INSTDIR "$PLUGINSDIR\Okkhor"
  !insertmacro Payload CopyFile
  ${GetParameters} $R0
  StrCpy $1 "--portable"
  ${If} $R0 == "/CHECK"
    StrCpy $1 "--check-package"
  ${ElseIf} $R0 == "/TRAY"
    StrCpy $1 "--portable --hidden"
  ${EndIf}
  StrCpy $0 1
  ExecWait '"$INSTDIR\Okkhor.exe" $1' $0
  SetErrorLevel $0
  SetOutPath "$TEMP"
  Sleep 500
SectionEnd
!else
!include "MUI2.nsh"
!include "x64.nsh"
VIAddVersionKey "FileDescription" "Okkhor Setup (x64)"
OutFile "${ROOT}\Okkhor-Setup-x64.exe"
InstallDir "$LOCALAPPDATA\Programs\Okkhor"
InstallDirRegKey HKCU "${UNINSTALL}" "InstallLocation"
ShowInstDetails show
ShowUninstDetails show
!define MUI_ICON "${ICON_FILE}"
!define MUI_UNICON "${ICON_FILE}"
!define MUI_WELCOMEFINISHPAGE_BITMAP "${ROOT}\wizard.bmp"
!define MUI_UNWELCOMEFINISHPAGE_BITMAP "${ROOT}\wizard.bmp"
!define MUI_ABORTWARNING
!define MUI_WELCOMEPAGE_TITLE "Okkhor ${VERSION} Setup"
!define MUI_WELCOMEPAGE_TEXT "Install the Bangla keyboard for your Windows account. No administrator access is required.$\r$\n$\r$\nSave your work and exit Okkhor from the system tray before continuing.$\r$\n$\r$\nOkkhor needs Microsoft Edge WebView2 Runtime. Voice typing requires the separate Okkhor Voice installer."
!insertmacro MUI_PAGE_WELCOME
!insertmacro MUI_PAGE_COMPONENTS
!insertmacro MUI_PAGE_DIRECTORY
!insertmacro MUI_PAGE_INSTFILES
!define MUI_FINISHPAGE_RUN "$INSTDIR\Okkhor.exe"
!define MUI_FINISHPAGE_RUN_TEXT "Start Okkhor"
!define MUI_FINISHPAGE_TEXT "Okkhor is installed for your account.$\r$\n$\r$\nUse F12 to switch between Bangla and English with the default shortcut. You can change shortcuts in Settings."
!insertmacro MUI_PAGE_FINISH
!insertmacro MUI_UNPAGE_WELCOME
!define MUI_UNCONFIRMPAGE_TEXT_TOP "Exit Okkhor from the system tray before removing it. Your dictionary, settings and downloaded voice model will stay in your user profile."
!insertmacro MUI_UNPAGE_CONFIRM
!insertmacro MUI_UNPAGE_INSTFILES
!insertmacro MUI_UNPAGE_FINISH
!insertmacro MUI_LANGUAGE "English"

Function .onInit
  ${IfNot} ${RunningX64}
    MessageBox MB_OK|MB_ICONSTOP "Okkhor requires 64-bit Windows." /SD IDOK
    Abort
  ${EndIf}
FunctionEnd

; Never kill an active keyboard or discard an unsaved scratchpad.
!macro CheckClosed filename
  ${If} ${FileExists} "$INSTDIR\${filename}"
    ClearErrors
    FileOpen $0 "$INSTDIR\${filename}" a
    ${If} ${Errors}
      MessageBox MB_OK|MB_ICONSTOP "Cannot update ${filename}. Exit Okkhor from the tray and check folder permissions." /SD IDOK
      Abort
    ${EndIf}
    FileClose $0
  ${EndIf}
!macroend

Section "Okkhor keyboard" Core
  SectionIn RO
  SetShellVarContext current
  ReadRegStr $0 HKCU "${UNINSTALL}" "InstallLocation"
  ${If} $0 != ""
  ${AndIf} $0 != $INSTDIR
  ${AndIf} ${FileExists} "$0\Uninstall.exe"
    MessageBox MB_OK|MB_ICONSTOP "Please uninstall the previous copy before changing the installation folder." /SD IDOK
    Abort
  ${EndIf}
  ${IfNot} ${FileExists} "$INSTDIR\Uninstall.exe"
  ${OrIfNot} ${FileExists} "$INSTDIR\Okkhor.exe"
    FindFirst $0 $1 "$INSTDIR\*"
    ${DoWhile} $1 != ""
      ${If} $1 != "."
      ${AndIf} $1 != ".."
        FindClose $0
        MessageBox MB_OK|MB_ICONSTOP "Choose an empty folder for Okkhor." /SD IDOK
        Abort
      ${EndIf}
      FindNext $0 $1
    ${Loop}
    FindClose $0
  ${EndIf}
  !insertmacro CheckClosed "Okkhor.exe"
  !insertmacro CheckClosed "OkkhorPhonetic.exe"
  ; Retire only the files from the pre-0.5.1 voice runtime on upgrade.
  ${If} ${FileExists} "$INSTDIR\Uninstall.exe"
  ${AndIf} ${FileExists} "$INSTDIR\notices\whisper.cpp.txt"
    !insertmacro CheckClosed "whisper\whisper-cli.exe"
    Delete "$INSTDIR\whisper\whisper-cli.exe"
    Delete "$INSTDIR\whisper\ggml-base.dll"
    Delete "$INSTDIR\whisper\ggml-cpu.dll"
    Delete "$INSTDIR\whisper\ggml.dll"
    Delete "$INSTDIR\whisper\SDL2.dll"
    Delete "$INSTDIR\whisper\whisper.dll"
    Delete "$INSTDIR\notices\whisper.cpp.txt"
    RMDir "$INSTDIR\whisper"
  ${EndIf}
  !insertmacro Payload CopyFile
  WriteUninstaller "$INSTDIR\Uninstall.exe"
  WriteRegStr HKCU "${UNINSTALL}" "DisplayName" "Okkhor"
  WriteRegStr HKCU "${UNINSTALL}" "DisplayVersion" "${VERSION}"
  WriteRegStr HKCU "${UNINSTALL}" "DisplayIcon" "$INSTDIR\Okkhor.exe"
  WriteRegStr HKCU "${UNINSTALL}" "InstallLocation" "$INSTDIR"
  WriteRegStr HKCU "${UNINSTALL}" "UninstallString" '"$INSTDIR\Uninstall.exe"'
  WriteRegStr HKCU "${UNINSTALL}" "QuietUninstallString" '"$INSTDIR\Uninstall.exe" /S'
  WriteRegDWORD HKCU "${UNINSTALL}" "NoModify" 1
  WriteRegDWORD HKCU "${UNINSTALL}" "NoRepair" 1
SectionEnd

Section "Start menu shortcut" StartMenu
  CreateShortCut "$SMPROGRAMS\Okkhor.lnk" "$INSTDIR\Okkhor.exe"
  WriteRegDWORD HKCU "${UNINSTALL}" "StartMenu" 1
SectionEnd
Section /o "Desktop shortcut" DesktopLink
  CreateShortCut "$DESKTOP\Okkhor.lnk" "$INSTDIR\Okkhor.exe"
  WriteRegDWORD HKCU "${UNINSTALL}" "DesktopLink" 1
SectionEnd
!insertmacro MUI_FUNCTION_DESCRIPTION_BEGIN
  !insertmacro MUI_DESCRIPTION_TEXT ${Core} "Includes phonetic typing, the national layout and both key maps. Install Okkhor Voice separately for dictation."
  !insertmacro MUI_DESCRIPTION_TEXT ${StartMenu} "Open Okkhor from your Windows Start menu."
  !insertmacro MUI_DESCRIPTION_TEXT ${DesktopLink} "Add an Okkhor shortcut to your desktop."
!insertmacro MUI_FUNCTION_DESCRIPTION_END

Section "Uninstall"
  SetShellVarContext current
  !insertmacro CheckClosed "Okkhor.exe"
  !insertmacro CheckClosed "OkkhorPhonetic.exe"
  ; Remove only the startup entry created for this exact installation.
  ReadRegStr $0 HKCU "Software\Microsoft\Windows\CurrentVersion\Run" "Okkhor"
  ${If} $0 == '"$INSTDIR\Okkhor.exe" --hidden'
    DeleteRegValue HKCU "Software\Microsoft\Windows\CurrentVersion\Run" "Okkhor"
  ${EndIf}
  ReadRegDWORD $0 HKCU "${UNINSTALL}" "StartMenu"
  ${If} $0 == 1
    Delete "$SMPROGRAMS\Okkhor.lnk"
  ${EndIf}
  ReadRegDWORD $0 HKCU "${UNINSTALL}" "DesktopLink"
  ${If} $0 == 1
    Delete "$DESKTOP\Okkhor.lnk"
  ${EndIf}
  !insertmacro Payload RemoveFile
  RMDir "$INSTDIR\whisper"
  RMDir "$INSTDIR\notices"
  Delete "$INSTDIR\Uninstall.exe"
  SetOutPath "$TEMP"
  RMDir "$INSTDIR"
  DeleteRegKey HKCU "${UNINSTALL}"
SectionEnd
!endif
