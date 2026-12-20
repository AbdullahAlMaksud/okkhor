// Portable Windows input for ordinary editable fields. No driver, registry
// writes, clipboard operations, app injection, or logging.
#ifndef UNICODE
#define UNICODE
#endif
#ifndef _UNICODE
#define _UNICODE
#endif
#define NOMINMAX
// clang-format off
#include <windows.h>
#include <oleauto.h>
#include <uiautomation.h>
// clang-format on
#include "../engine.h"
#include <algorithm>
#include <atomic>
#include <cstdio>
#include <cwctype>
#include <string>
#include <vector>
#include <memory>
#include <mutex>
#include "candidates.h"

namespace {
constexpr ULONG_PTR mark = 0x4F4B5048;

constexpr int banglaFlag = 0x10000;
constexpr int nationalFlag = 0x20000;
DWORD desktopPid;
HANDLE owner;
Input *engine;
HWND panel;

int mode;
bool swallowed[256] = {};
#ifdef OKKHOR_INPUT_TEST
std::wstring testOutput;
#endif
std::atomic<bool> enabled{false};
std::atomic<unsigned> focusProgress{0};

// Count consecutive missed checks, not elapsed wall time. Sleep/resume can
// skip many timer ticks. A hung UI Automation provider cannot be cancelled
// safely in-process, so let the owning tray restart this helper.
struct FocusWatch {
  unsigned previous = 0, missed = 0;
  bool stalled(unsigned progress) {
    if (previous == progress)
      return ++missed >= 120;
    previous = progress;
    missed = 0;
    return false;
  }
};
std::atomic<unsigned> generation{1};

struct Target {
  HWND root = nullptr, focus = nullptr;
  RECT bounds{};
  unsigned version = 0;
  ULONGLONG checked = 0;
  bool addressBar = false;
};
SRWLOCK accessLock = SRWLOCK_INIT;
Target allowed, composing;

bool foreground(Target &t) {
  t.root = GetForegroundWindow();
  if (!t.root)
    return false;
  DWORD pid = 0;
  DWORD thread = GetWindowThreadProcessId(t.root, &pid);
  if (!t.root || !thread || !pid || pid == desktopPid ||
      pid == GetCurrentProcessId())
    return false;
  GUITHREADINFO gui{sizeof(gui)};
  if (!GetGUIThreadInfo(thread, &gui) || !gui.hwndFocus ||
      (gui.flags & (GUI_INMENUMODE | GUI_SYSTEMMENUMODE | GUI_POPUPMENUMODE |
                    GUI_INMOVESIZE)))
    return false;
  t.focus = gui.hwndFocus;
  return true;
}
bool classicEdit(HWND h) {
  wchar_t name[96] = {};
  GetClassNameW(h, name, 96);
  return !_wcsicmp(name, L"Edit") || !_wcsnicmp(name, L"RichEdit", 8);
}
bool writableEdit(HWND h) {
  return IsWindowEnabled(h) &&
         !(GetWindowLongPtrW(h, GWL_STYLE) & (ES_PASSWORD | ES_READONLY));
}
bool editable(IUIAutomationElement *field, RECT &box, bool hasCaret) {
  BOOL password = TRUE, enabledField = FALSE;
  CONTROLTYPEID kind = 0;
  if (!field || FAILED(field->get_CurrentIsPassword(&password)) || password ||
      FAILED(field->get_CurrentIsEnabled(&enabledField)) || !enabledField ||
      FAILED(field->get_CurrentControlType(&kind)))
    return false;
  field->get_CurrentBoundingRectangle(&box);
  VARIANT readOnly;
  VariantInit(&readOnly);
  field->GetCurrentPropertyValueEx(UIA_ValueIsReadOnlyPropertyId, TRUE,
                                   &readOnly);
  bool known = readOnly.vt == VT_BOOL;
  bool writable = known && readOnly.boolVal == VARIANT_FALSE;
  VariantClear(&readOnly);
  if (known && !writable)
    return false;
  if (kind == UIA_EditControlTypeId || kind == UIA_ComboBoxControlTypeId)
    return true;
  return writable || (kind == UIA_DocumentControlTypeId && hasCaret);
}
// Chromium can re-announce accessibility focus when address suggestions open.
// Only the UIA worker queries the field class, never the keyboard callback.
bool addressField(IUIAutomationElement *field) {
  BSTR name = nullptr;
  if (FAILED(field->get_CurrentClassName(&name)) || !name)
    return false;
  const bool result = !wcscmp(name, L"OmniboxViewViews");
  SysFreeString(name);
  return result;
}
#include "range.h"
void publish(Target t) {
  AcquireSRWLockExclusive(&accessLock);
  allowed = t;
  ReleaseSRWLockExclusive(&accessLock);
}
// UI Automation providers can block. Never call them on the keyboard thread.
// Poll only the focused element's type/flags/geometry, never its value.
DWORD WINAPI checkFocus(void *) {
  if (FAILED(CoInitializeEx(nullptr, COINIT_MULTITHREADED)))
    return 1;
  IUIAutomation *uia = nullptr;
  if (FAILED(CoCreateInstance(__uuidof(CUIAutomation), nullptr,
                              CLSCTX_INPROC_SERVER, IID_PPV_ARGS(&uia)))) {
    CoUninitialize();
    return 2;
  }
  while (WaitForSingleObject(owner, 0) == WAIT_TIMEOUT) {
    Target t{};
    t.version = generation.load();
    bool ok = enabled.load() && foreground(t);
    if (ok) {
      if (classicEdit(t.focus)) {
        ok = writableEdit(t.focus);
        GetWindowRect(t.focus, &t.bounds);
      } else {
        IUIAutomationElement *focused = nullptr;
        GUITHREADINFO gui{sizeof(gui)};
        bool caret = GetGUIThreadInfo(0, &gui) && gui.hwndCaret;
        ok = SUCCEEDED(uia->GetFocusedElement(&focused)) &&
             editable(focused, t.bounds, caret);
        if (ok)
          t.addressBar = addressField(focused);
        if (focused)
          focused->Release();
      }
    }
    t.checked = GetTickCount64();
    publish(ok ? t : Target{});
    focusProgress.fetch_add(1, std::memory_order_relaxed);
    if (WaitForSingleObject(replace_range::wake, enabled ? 45 : 90) ==
        WAIT_OBJECT_0)
      replace_range::process(uia);
  }
  uia->Release();
  CoUninitialize();
  return 0;
}
bool current(Target &t) {
  AcquireSRWLockShared(&accessLock);
  t = allowed;
  ReleaseSRWLockShared(&accessLock);
  if (!t.root || t.version != generation || GetTickCount64() - t.checked > 400)
    return false;
  Target now;
  if (!foreground(now) || now.root != t.root || now.focus != t.focus)
    return false;
  if (classicEdit(t.focus) && !writableEdit(t.focus))
    return false;
  return true;
}
bool same(const Target &a, const Target &b) {
  return a.root == b.root && a.focus == b.focus && a.version == b.version &&
         a.addressBar == b.addressBar;
}
std::wstring wide(const char *utf8);
#include "inline.h"
ULONGLONG recheckUntil = 0;
void reset() {
  recheckUntil = 0;
  draft.clear();
  editEnd = -1;
  composing = {};
  ok_reset(engine);
  if (panel && IsWindowVisible(panel))
    ShowWindow(panel, SW_HIDE);
}
void CALLBACK changed(HWINEVENTHOOK, DWORD event, HWND window, LONG object,
                      LONG, DWORD, DWORD) {
  const auto version = ++generation;
  if (event == EVENT_OBJECT_FOCUS && object == OBJID_CLIENT && window &&
      window == composing.root && composing.addressBar && ok_pending(engine)) {
    // Invalidate the old target immediately. Keep the composition only if a
    // fresh editable-field check confirms the same omnibox and native focus.
    composing.version = version;
    recheckUntil = GetTickCount64() + 150;
    if (replace_range::wake)
      SetEvent(replace_range::wake);
    return;
  }
  reset();
}
std::wstring wide(const char *utf8) {
  int n = MultiByteToWideChar(CP_UTF8, 0, utf8, -1, nullptr, 0);
  std::wstring out(n, 0);
  MultiByteToWideChar(CP_UTF8, 0, utf8, -1, out.data(), n);
  if (n)
    out.pop_back();
  return out;
}
void display(const Target &t) {
  if (!panel)
    return;
  auto label = wide(ok_label(engine));
  if (label.empty()) {
    ShowWindow(panel, SW_HIDE);
    return;
  }
  POINT pos = {t.bounds.left + 4, t.bounds.bottom + 4};
  GUITHREADINFO gui{sizeof(gui)};
  if (GetGUIThreadInfo(0, &gui) && gui.hwndCaret) {
    pos = {gui.rcCaret.left, gui.rcCaret.bottom + 5};
    ClientToScreen(gui.hwndCaret, &pos);
  } else if (t.bounds.bottom - t.bounds.top > 130 || IsRectEmpty(&t.bounds)) {
    GetCursorPos(&pos);
    pos.y += 24;
  }
  MONITORINFO m{sizeof(m)};
  GetMonitorInfoW(MonitorFromPoint(pos, MONITOR_DEFAULTTONEAREST), &m);
  candidate_panel::show(panel, pos, m.rcWork, label, ok_dark(engine),
                        ok_vertical_suggestions(engine));
}

void loadMode() {
  int next = ok_mode(engine);
  if (next != mode) {
    reset();
    mode = next;
    enabled.store((mode & banglaFlag) != 0);
  }
}
int translate(DWORD vk, bool shift, bool caps) {
  if (vk >= 'A' && vk <= 'Z')
    return (int)vk + ((shift != caps) ? 0 : 32);
  if (vk >= '0' && vk <= '9')
    return shift ? ")!@#$%^&*("[vk - '0'] : (int)vk;
  switch (vk) {
  case VK_SPACE:
  case VK_RETURN:
  case VK_BACK:
  case VK_ESCAPE:
    return (int)vk;
  case VK_UP:
    return 256;
  case VK_DOWN:
    return 257;
  case VK_TAB:
  case VK_LEFT:
  case VK_RIGHT:
  case VK_HOME:
  case VK_END:
  case VK_DELETE:
    return 260;
  case VK_OEM_1:
    return shift ? ':' : ';';
  case VK_OEM_PLUS:
    return shift ? '+' : '=';
  case VK_OEM_COMMA:
    return shift ? '<' : ',';
  case VK_OEM_MINUS:
    return shift ? '_' : '-';
  case VK_OEM_PERIOD:
    return shift ? '>' : '.';
  case VK_OEM_2:
    return shift ? '?' : '/';
  case VK_OEM_3:
    return shift ? '~' : 96;
  case VK_OEM_4:
    return shift ? '{' : '[';
  case VK_OEM_5:
    return shift ? '|' : '\\';
  case VK_OEM_6:
    return shift ? '}' : ']';
  case VK_OEM_7:
    return shift ? '"' : 39;
  default:
    return 0;
  }
}
bool apply(Target target, DWORD vk, bool shift, bool caps, bool altGr = false) {
  if (!same(composing, target))
    reset();
  int k = translate(vk, shift, caps && !(mode & nationalFlag));
  if ((mode & nationalFlag) && (k == 256 || k == 257)) k = 260;
  if (altGr && k >= 33 && k <= 126) k |= 0x1000;
  if (!k || !ok_key(engine, k, true))
    return false;
  composing = target;
  if (!sendWord(target, k == 260 ? (WORD)vk : 0)) {
    reset();
    return false;
  }
  display(target);
  return true;
}
LRESULT CALLBACK pointerChange(int code, WPARAM w, LPARAM data) {
  if (code == HC_ACTION &&
      (w == WM_LBUTTONDOWN || w == WM_RBUTTONDOWN || w == WM_MBUTTONDOWN)) {
    ++generation;
    if (ok_pending(engine))
      reset();
  }
  return CallNextHookEx(nullptr, code, w, data);
}
bool pressed(int vk) { return GetAsyncKeyState(vk) < 0; }
LRESULT CALLBACK phonetic(int code, WPARAM w, LPARAM lp) {
  auto pass = [&]() { return CallNextHookEx(nullptr, code, w, lp); };
  if (code != HC_ACTION)
    return pass();
  auto &event = *(const KBDLLHOOKSTRUCT *)lp;
  const DWORD vk = event.vkCode;
  if (vk > 255 || (event.flags & LLKHF_INJECTED) || event.dwExtraInfo == mark)
    return pass();
  if (w == WM_KEYUP || w == WM_SYSKEYUP) {
    if (swallowed[vk]) {
      swallowed[vk] = false;
      return 1;
    }
    return pass();
  }
  const bool toggle = mode != 0 && vk == DWORD(mode & 0xffff);
  if (!toggle && !enabled)
    return pass();
  const bool altGr = (mode & nationalFlag) && pressed(VK_RMENU) &&
                     !pressed(VK_SHIFT) && !pressed(VK_LMENU) && (vk >= '0' && vk <= 'Z' || vk >= VK_OEM_1);
  if ((!altGr && (w != WM_KEYDOWN || pressed(VK_CONTROL) || pressed(VK_MENU))) ||
      pressed(VK_LWIN) || pressed(VK_RWIN)) {
    if (ok_pending(engine))
      reset();
    return pass();
  }
  if (toggle && !pressed(VK_SHIFT)) {
    Target fg;
    if (!foreground(fg))
      return pass();
    if (!swallowed[vk]) {
      Target t;
      if (ok_pending(engine) && current(t) && same(t, composing) &&
          ok_key(engine, 260, true))
        sendWord(t);
      reset();
      ok_key(engine, 258, true);
      loadMode();
    }
    swallowed[vk] = true;
    return 1;
  }
  if (!enabled)
    return pass();
  Target t;
  if (!current(t)) {
    reset();
    return pass();
  }
  if ((pressed(VK_SHIFT) &&
       (vk == VK_LEFT || vk == VK_RIGHT || vk == VK_HOME || vk == VK_END)) ||
      (vk >= VK_NUMPAD0 && vk <= VK_DIVIDE)) {
    reset();
    return pass();
  }
  if (apply(t, vk, pressed(VK_SHIFT), (GetKeyState(VK_CAPITAL) & 1) != 0, altGr)) {
    swallowed[vk] = true;
    return 1;
  }
  return pass();
}
} // namespace

#ifndef OKKHOR_INPUT_TEST
int WINAPI wWinMain(HINSTANCE instance, HINSTANCE, PWSTR args, int) {
  desktopPid = wcstoul(args, nullptr, 10);
  if (!desktopPid)
    return 1;
  owner = OpenProcess(SYNCHRONIZE | PROCESS_QUERY_LIMITED_INFORMATION, FALSE,
                      desktopPid);
  if (!owner)
    return 2;
  wchar_t desktop[MAX_PATH] = {}, self[MAX_PATH] = {};
  DWORD length = MAX_PATH;
  if (!QueryFullProcessImageNameW(owner, 0, desktop, &length) ||
      !GetModuleFileNameW(nullptr, self, MAX_PATH))
    return 3;
  auto base = wcsrchr(self, L'\\');
  if (!base)
    return 3;
  *base = 0;
  if (_wcsicmp(desktop, (std::wstring(self) + L"\\Okkhor.exe").c_str()) != 0 &&
      _wcsicmp(desktop,
               (std::wstring(self) + L"\\okkhor-desktop.exe").c_str()) != 0)
    return 3;
  HANDLE unique = CreateMutexW(
      nullptr, FALSE,
      (L"Local\\Okkhor.Phonetic." + std::to_wstring(desktopPid)).c_str());
  if (!unique || GetLastError() == ERROR_ALREADY_EXISTS)
    return 4;
  SetProcessDPIAware();
  engine = ok_create();
  loadMode();
  panel = candidate_panel::create(instance);
  if (!panel)
    return 5;
  auto flags = WINEVENT_OUTOFCONTEXT | WINEVENT_SKIPOWNPROCESS;
  auto focus = SetWinEventHook(EVENT_OBJECT_FOCUS, EVENT_OBJECT_FOCUS, nullptr,
                               changed, 0, 0, flags);
  auto window =
      SetWinEventHook(EVENT_SYSTEM_FOREGROUND, EVENT_SYSTEM_FOREGROUND, nullptr,
                      changed, 0, 0, flags);
  replace_range::wake = CreateEventW(nullptr, FALSE, FALSE, nullptr);
  if (!replace_range::wake)
    return 7;
  HANDLE watcher = CreateThread(nullptr, 0, checkFocus, nullptr, 0, nullptr);
  HHOOK clicks = SetWindowsHookExW(WH_MOUSE_LL, pointerChange, instance, 0);
  HHOOK input = SetWindowsHookExW(WH_KEYBOARD_LL, phonetic, instance, 0);
  if (!input || !clicks || !watcher || !focus || !window)
    return 6;
  HANDLE handles[] = {owner, watcher};
  FocusWatch health;
  const auto heartbeat = SetTimer(nullptr, 1, 90, nullptr);
  if (!heartbeat) return 8;
  for (;;) {
    auto wake =
        MsgWaitForMultipleObjects(2, handles, FALSE, INFINITE, QS_ALLINPUT);
    if (wake != WAIT_OBJECT_0 + 2)
      break;
    MSG m;
    while (PeekMessageW(&m, nullptr, 0, 0, PM_REMOVE)) {
      if (m.message == WM_TIMER && !m.hwnd && m.wParam == heartbeat) {
        if (health.stalled(focusProgress.load(std::memory_order_relaxed)))
          return 9;
        loadMode();
        if (ok_pending(engine)) {
          Target t;
          if (current(t)) {
            recheckUntil = 0;
            if (!same(t, composing))
              reset();
          } else if (GetTickCount64() >= recheckUntil) {
            reset();
          }
        }
      }
      TranslateMessage(&m);
      DispatchMessageW(&m);
    }
  }
  UnhookWindowsHookEx(clicks);
  UnhookWindowsHookEx(input);
  UnhookWinEvent(focus);
  UnhookWinEvent(window);
  DestroyWindow(panel);
  DeleteObject(candidate_panel::face);
  ok_destroy(engine);
  return 0;
}
#endif
