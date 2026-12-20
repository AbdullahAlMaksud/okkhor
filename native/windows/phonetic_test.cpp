// Standalone regression test. No system hooks, user input, clipboard or live
// database. Verify the event stream against an isolated Win32 text control.
#define OKKHOR_INPUT_TEST
#include "phonetic.cpp"
#include <cassert>
extern "C" Input *ok_preview();
int main() {
  // Exercise both popup layouts without displaying a window or installing hooks.
  {
    using namespace candidate_panel;
    HDC dc = GetDC(nullptr);
    RECT work{0, 0, 800, 600};
    const auto words = L"আমি  【আমার】  ami";
    const auto horizontal = layout(dc, work, words, false);
    assert(row.size() == 3 && row[1].selected && horizontal.cy == 45);
    assert(row[0].bounds.right < row[1].bounds.left);
    const auto vertical = layout(dc, work, words, true);
    assert(row.size() == 3 && row[1].selected && vertical.cy > horizontal.cy);
    assert(row[0].bounds.right == row[1].bounds.right);
    assert(row[0].bounds.bottom < row[1].bounds.top);
    assert(row[2].bounds.bottom < vertical.cy);
    work.right = 100;
    work.bottom = 80;
    const auto tiny = layout(dc, work, words, true);
    assert(tiny.cx <= 100 && tiny.cy <= 80 && row[2].bounds.bottom < tiny.cy);
    ReleaseDC(nullptr, dc);
  }
  FocusWatch health;
  for (unsigned tick = 0; tick < 119; ++tick)
    assert(!health.stalled(0));
  assert(!health.stalled(1));
  for (unsigned tick = 0; tick < 119; ++tick)
    assert(!health.stalled(1));
  assert(health.stalled(1));
  engine = ok_preview();
  Target first{};
  first.version = 1;
  Target second{};
  second.version = 2;
  auto type = [&](const char *s) {
    while (*s) {
      auto c = *s++;
      assert(apply(first, towupper(c), false, false));
    }
  };
  for (const auto vowel : {L'A', L'E'}) {
    Target bar = first;
    bar.root = reinterpret_cast<HWND>(1);
    bar.addressBar = true;
    bar.version = generation;
    assert(apply(bar, 'K', false, false));
    changed(nullptr, EVENT_OBJECT_FOCUS, bar.root, OBJID_CLIENT, -42, 0, 0);
    assert(!same(bar, composing));
    bar.version = generation;
    assert(same(bar, composing));
    assert(apply(bar, vowel, false, false));
    assert(testOutput == (vowel == 'A' ? L"কা" : L"কে"));
    auto other = bar;
    other.addressBar = false;
    assert(!same(other, composing));
    changed(nullptr, EVENT_SYSTEM_FOREGROUND, bar.root, 0, 0, 0, 0);
    assert(!ok_pending(engine));
    testOutput.clear();
  }
  type("k");
  assert(apply(first, VK_OEM_COMMA, false, false));
  assert(testOutput == L"ক,");
  assert(apply(first, VK_OEM_COMMA, false, false));
  assert(testOutput == L"ক্");
  type("k");
  assert(testOutput == L"ক্ক");
  reset();
  testOutput.clear();
  type("a");
  assert(testOutput == L"আ");
  type("m");
  assert(testOutput == L"আম");
  type("i");
  assert(testOutput == L"আমি");
  assert(ok_pending(engine));
  assert(wide(ok_label(engine)).find(L"আমি") != std::wstring::npos);
  type(" banglay gan gai");
  assert(apply(first, VK_RETURN, false, false));
  assert(testOutput == L"আমি বাংলায় গান গাই");
  HWND edit = CreateWindowExW(0, L"EDIT", L"", WS_POPUP, 0, 0, 300, 40, nullptr,
                              nullptr, GetModuleHandleW(nullptr), nullptr);
  assert(edit && classicEdit(edit) && writableEdit(edit));
  HWND password =
      CreateWindowExW(0, L"EDIT", L"", WS_POPUP | ES_PASSWORD, 0, 0, 300, 40,
                      nullptr, nullptr, GetModuleHandleW(nullptr), nullptr);
  HWND readOnly =
      CreateWindowExW(0, L"EDIT", L"", WS_POPUP | ES_READONLY, 0, 0, 300, 40,
                      nullptr, nullptr, GetModuleHandleW(nullptr), nullptr);
  assert(password && readOnly && !writableEdit(password) &&
         !writableEdit(readOnly));
  assert(SUCCEEDED(CoInitializeEx(nullptr, COINIT_APARTMENTTHREADED)));
  IUIAutomation *uia = nullptr;
  assert(SUCCEEDED(CoCreateInstance(__uuidof(CUIAutomation), nullptr,
                                    CLSCTX_INPROC_SERVER, IID_PPV_ARGS(&uia))));
  RECT bounds{};
  IUIAutomationElement *normal = nullptr, *secret = nullptr;
  assert(SUCCEEDED(uia->ElementFromHandle(edit, &normal)));
  assert(SUCCEEDED(uia->ElementFromHandle(password, &secret)));
  assert(editable(normal, bounds, false));
  assert(!editable(secret, bounds, false));
  secret->Release();
  normal->Release();
  uia->Release();
  CoUninitialize();
  DestroyWindow(password);
  DestroyWindow(readOnly);
  auto batch = outputEvents(testOutput, 0);
  assert(batch.size() == testOutput.size() * 2);
  for (size_t i = 0; i < batch.size(); i += 2) {
    assert(batch[i].ki.dwFlags == KEYEVENTF_UNICODE);
    assert(batch[i + 1].ki.dwFlags == (KEYEVENTF_KEYUP | KEYEVENTF_UNICODE));
    SendMessageW(edit, WM_CHAR, batch[i].ki.wScan, 1);
  }
  wchar_t actual[200] = {};
  GetWindowTextW(edit, actual, 200);
  assert(testOutput == actual);
  // Exercise each intermediate frame through the real Win32 EDIT messages.
  SetWindowTextW(edit, L"prefix: ");
  SendMessageW(edit, EM_SETSEL, 8, 8);
  Target typed{nullptr, edit};
  reset();
  auto letter = [&](DWORD k) { return apply(typed, k, false, false); };
  auto check = [&](const wchar_t *expected) {
    GetWindowTextW(edit, actual, 200);
    assert(std::wstring(actual) == expected);
  };
  assert(letter('K'));
  check(L"prefix: ক");
  assert(letter('H'));
  check(L"prefix: খ");
  assert(letter(VK_BACK));
  check(L"prefix: ক");
  assert(letter(VK_ESCAPE));
  check(L"prefix: ");
  for (char c : std::string("BANGLA"))
    assert(letter(c));
  check(L"prefix: বাংলা");
  assert(letter(VK_UP));
  check(L"prefix: bangla");
  assert(letter(VK_DOWN));
  check(L"prefix: বাংলা");
  assert(letter(VK_SPACE));
  check(L"prefix: বাংলা ");
  assert(letter('A'));
  SendMessageW(edit, EM_SETSEL, 1, 1);
  assert(!letter(VK_BACK));
  check(L"prefix: বাংলা আ");
  reset();
  DestroyWindow(edit);
  testOutput.clear();
  type("ami");
  assert(apply(first, VK_BACK, false, false));
  type("i");
  assert(apply(first, VK_OEM_PERIOD, false, false));
  assert(testOutput == L"আমি।");
  testOutput.clear();
  type("ami");
  assert(apply(first, VK_ESCAPE, false, false));
  assert(!ok_pending(engine));
  type("ami");
  assert(!apply(second, VK_SPACE, false, false));
  assert(testOutput == L"আমি");
  testOutput.clear();
  type("ami");
  assert(apply(first, VK_UP, false, false));
  assert(apply(first, VK_SPACE, false, false));
  assert(testOutput == L"ami ");
  testOutput.clear();
  assert(ok_key(engine, 258, true));
  assert(!apply(first, 'A', false, false));
  assert(ok_key(engine, 258, true));
  type("bangla ");
  assert(testOutput == L"বাংলা ");
  assert(translate('A', true, false) == 'A' &&
         translate('A', false, false) == 'a');
  assert(translate(VK_TAB, false, false) == 260);
  assert(!editable(nullptr, first.bounds, false));
  ok_destroy(engine);
  engine = ok_fixed(true);
  mode = nationalFlag | banglaFlag;
  reset();
  testOutput.clear();
  type("gfmd");
  assert(testOutput == L"আমি");
  // With no pending virama the focused editor handles a regular Space.
  assert(!apply(first, VK_SPACE, false, false));
  testOutput.clear();
  type("hf");
  assert(apply(first, 'Q', true, false));
  assert(apply(first, 'V', true, false));
  type("f");
  assert(apply(first, 'G', true, false));
  assert(testOutput == L"বাংলা।");
  assert(apply(first, 'J', false, false, true));
  assert(testOutput == L"বাংলা।ক্ষ");
  ok_destroy(engine);
  puts("PASS: Bengali phrase, UTF-16 Win32 EDIT, English toggle, candidates, "
       "backspace, punctuation, cancel, password, read-only, UI Automation and "
       "focus change");
}
