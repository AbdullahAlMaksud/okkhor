Unicode true
RequestExecutionLevel user
CRCCheck force
SetCompressor /SOLID lzma
ManifestDPIAware true
!include "LogicLib.nsh"
!include "x64.nsh"
!define ROOT "..\..\build"
!define DIR "$LOCALAPPDATA\Okkhor\voice-v1"
!define KEY "Software\Microsoft\Windows\CurrentVersion\Uninstall\OkkhorVoice"
Name "Okkhor Voice"
Icon "..\..\desktop\icons\icon.ico"
OutFile "${ROOT}\Okkhor-Voice-x64.exe"
VIProductVersion "${VERSION}.0"
VIAddVersionKey "ProductName" "Okkhor Voice"
VIAddVersionKey "FileDescription" "Okkhor Voice for Windows x64"
VIAddVersionKey "FileVersion" "${VERSION}"
VIAddVersionKey "ProductVersion" "${VERSION}"
VIAddVersionKey "LegalCopyright" "Okkhor contributors"
Caption "Okkhor Voice ${VERSION}"
BrandingText "Okkhor Voice | Windows x64"
Page components
Page instfiles
UninstPage uninstConfirm
UninstPage instfiles
ComponentText "Install voice typing for this Windows account. Works with Okkhor ${VERSION} (Setup, Portable and Folder). Download the offline model separately inside Okkhor. Stop any recording or model download before installing."
UninstallText "Remove voice typing for this account? Your keyboard, saved models and preferences will stay. Stop any recording or model download first."

!macro Runtime action
  !insertmacro ${action} "whisper-cli.exe"
  !insertmacro ${action} "ggml-base.dll"
  !insertmacro ${action} "ggml-cpu.dll"
  !insertmacro ${action} "ggml.dll"
  !insertmacro ${action} "SDL2.dll"
  !insertmacro ${action} "whisper.dll"
!macroend
!macro CopyRuntime name
  File "${ROOT}\whisper\${name}"
!macroend
!macro DeleteRuntime name
  Delete "$INSTDIR\whisper\${name}"
!macroend
!macro CheckIdle
  StrCpy $INSTDIR "${DIR}"
  ${If} ${FileExists} "$INSTDIR\OkkhorVoice.exe"
    ClearErrors
    FileOpen $0 "$INSTDIR\OkkhorVoice.exe" a
    ${If} ${Errors}
      MessageBox MB_OK|MB_ICONSTOP "Okkhor Voice is busy. Please try again after voice typing or downloads finish." /SD IDOK
      SetErrorLevel 2
      Abort
    ${EndIf}
    FileClose $0
  ${EndIf}
!macroend

Section "Voice typing and Whisper runtime"
  SectionIn RO
  ${IfNot} ${RunningX64}
    Abort "Okkhor Voice needs Windows x64."
  ${EndIf}
  !insertmacro CheckIdle
  ${IfNot} ${FileExists} "$INSTDIR\Uninstall.exe"
  ${AndIf} ${FileExists} "$INSTDIR\*.*"
    FindFirst $0 $1 "$INSTDIR\*"
    ${DoWhile} $1 != ""
      ${If} $1 != "."
      ${AndIf} $1 != ".."
        FindClose $0
        SetErrorLevel 2
        Abort "Okkhor Voice requires an empty installation folder."
      ${EndIf}
      FindNext $0 $1
    ${Loop}
    FindClose $0
  ${EndIf}
  SetOutPath "$INSTDIR\whisper"
  !insertmacro Runtime CopyRuntime
  SetOutPath "$INSTDIR"
  File "${ROOT}\notices\whisper.cpp.txt"
  File "${ROOT}\OkkhorVoice.exe"
  WriteUninstaller "$INSTDIR\Uninstall.exe"
  WriteRegStr HKCU "${KEY}" "DisplayName" "Okkhor Voice"
  WriteRegStr HKCU "${KEY}" "DisplayVersion" "${VERSION}"
  WriteRegStr HKCU "${KEY}" "InstallLocation" "$INSTDIR"
  WriteRegStr HKCU "${KEY}" "UninstallString" '"$INSTDIR\Uninstall.exe"'
  WriteRegStr HKCU "${KEY}" "QuietUninstallString" '"$INSTDIR\Uninstall.exe" /S'
  WriteRegDWORD HKCU "${KEY}" "NoModify" 1
  WriteRegDWORD HKCU "${KEY}" "NoRepair" 1
SectionEnd

Section "Uninstall"
  !insertmacro CheckIdle
  !insertmacro Runtime DeleteRuntime
  Delete "$INSTDIR\OkkhorVoice.exe"
  Delete "$INSTDIR\whisper.cpp.txt"
  Delete "$INSTDIR\Uninstall.exe"
  SetOutPath "$TEMP"
  RMDir "$INSTDIR\whisper"
  RMDir "$INSTDIR"
  DeleteRegKey HKCU "${KEY}"
SectionEnd
