#pragma once
// The popup is a non-activating window. Painting into a back buffer avoids
// flicker as the size and selected candidate change during composition.
namespace candidate_panel {
struct Item {
  std::wstring word;
  bool selected;
  int width;
  RECT bounds{};
};
static std::vector<Item> row;
static bool dark;
static int scale = 96;
static HFONT face = nullptr;
inline int px(int n) { return MulDiv(n, scale, 96); }
inline void shape(HDC dc, RECT r, int radius, COLORREF color) {
  auto brush = CreateSolidBrush(color);
  auto old = SelectObject(dc, brush),
       pen = SelectObject(dc, GetStockObject(NULL_PEN));
  RoundRect(dc, r.left, r.top, r.right, r.bottom, radius, radius);
  SelectObject(dc, pen);
  SelectObject(dc, old);
  DeleteObject(brush);
}
inline LRESULT CALLBACK paint(HWND w, UINT m, WPARAM wp, LPARAM lp) {
  if (m == WM_ERASEBKGND)
    return 1;
  if (m == WM_NCHITTEST)
    return HTTRANSPARENT;
  if (m != WM_PAINT)
    return DefWindowProcW(w, m, wp, lp);
  PAINTSTRUCT ps{};
  auto output = BeginPaint(w, &ps);
  RECT box{};
  GetClientRect(w, &box);
  auto dc = CreateCompatibleDC(output);
  auto image = CreateCompatibleBitmap(output, box.right, box.bottom);
  auto prev = SelectObject(dc, image), old = SelectObject(dc, face);
  SetBkMode(dc, TRANSPARENT);
  auto line = CreateSolidBrush(dark ? RGB(62, 90, 84) : RGB(191, 213, 204));
  FillRect(dc, &box, line);
  DeleteObject(line);
  InflateRect(&box, -1, -1);
  shape(dc, box, px(21), dark ? RGB(21, 41, 38) : RGB(252, 255, 253));
  for (auto &it : row) {
    RECT r = it.bounds;
    if (it.selected)
      shape(dc, r, px(15), dark ? RGB(120, 227, 191) : RGB(6, 115, 91));
    SetTextColor(dc, it.selected
                         ? (dark ? RGB(14, 49, 41) : RGB(255, 255, 255))
                         : (dark ? RGB(210, 233, 225) : RGB(49, 72, 68)));
    DrawTextW(dc, it.word.c_str(), -1, &r,
              DT_SINGLELINE | DT_VCENTER | DT_CENTER | DT_NOPREFIX |
                  DT_END_ELLIPSIS);
  }
  BitBlt(output, 0, 0, box.right + 1, box.bottom + 1, dc, 0, 0, SRCCOPY);
  SelectObject(dc, old);
  SelectObject(dc, prev);
  DeleteObject(image);
  DeleteDC(dc);
  EndPaint(w, &ps);
  return 0;
}
inline HWND create(HINSTANCE instance) {
  WNDCLASSW c{};
  c.hInstance = instance;
  c.lpfnWndProc = paint;
  c.lpszClassName = L"OkkhorCandidateStrip";
  c.style = CS_DROPSHADOW;
  if (!RegisterClassW(&c))
    return nullptr;
  HDC screen = GetDC(nullptr);
  scale = GetDeviceCaps(screen, LOGPIXELSX);
  ReleaseDC(nullptr, screen);
  face =
      CreateFontW(-px(18), 0, 0, 0, FW_MEDIUM, FALSE, FALSE, FALSE,
                  DEFAULT_CHARSET, 0, 0, CLEARTYPE_QUALITY, 0, L"Noto Serif Bengali");
  return CreateWindowExW(WS_EX_TOOLWINDOW | WS_EX_NOACTIVATE | WS_EX_TOPMOST |
                             WS_EX_TRANSPARENT,
                         c.lpszClassName, L"", WS_POPUP, 0, 0, 0, 0, nullptr,
                         nullptr, instance, nullptr);
}
inline SIZE layout(HDC dc, RECT work, const std::wstring &label, bool vertical) {
  row.clear();
  const int maxWidth = std::min(px(680), int(work.right - work.left));
  int width = px(12);
  for (size_t i = 0; i < label.size();) {
    auto j = label.find(L"  ", i);
    auto word = label.substr(i, j - i);
    bool selected =
        !word.empty() && word.front() == L'【' && word.back() == L'】';
    if (selected)
      word = word.substr(1, word.size() - 2);
    SIZE sz{};
    GetTextExtentPoint32W(dc, word.data(), int(word.size()), &sz);
    int span = std::min(int(sz.cx) + px(23), maxWidth - px(15));
    if (vertical) {
      row.push_back({word, selected, span});
      width = std::max(width, span + px(12));
    } else if (selected) {
      while (!row.empty() && width + span > maxWidth) {
        width -= row.front().width + px(3);
        row.erase(row.begin());
      }
    }
    if (!vertical && width + span <= maxWidth) {
      row.push_back({word, selected, span});
      width += span + px(3);
    }
    if (j == std::wstring::npos)
      break;
    i = j + 2;
  }
  const int count = vertical ? int(row.size()) : 1;
  const int height = std::min(px(12) + count * px(33) + (count - 1) * px(3),
                              int(work.bottom - work.top));
  if (!vertical)
    width -= px(3);
  int x = px(6), y = px(6);
  const int step = (height - px(12) + px(3)) / std::max(1, count);
  for (auto &it : row) {
    it.bounds = {x, y, vertical ? width - px(6) : x + it.width, y + step - px(3)};
    if (vertical)
      y += step;
    else
      x += it.width + px(3);
  }
  return {width, height};
}
inline void show(HWND w, POINT pos, RECT work, const std::wstring &label,
                 bool useDark, bool vertical) {
  if (work.right - work.left < px(24) || work.bottom - work.top < px(45))
    return;
  dark = useDark;
  auto dc = GetDC(w);
  auto previous = SelectObject(dc, face);
  const SIZE size = layout(dc, work, label, vertical);
  SelectObject(dc, previous);
  ReleaseDC(w, dc);
  int width = size.cx, h = size.cy;
  if (pos.y + h > work.bottom)
    pos.y -= h + px(36);
  RECT old{};
  GetWindowRect(w, &old);
  if (old.right - old.left != width || old.bottom - old.top != h) {
    auto mask = CreateRoundRectRgn(0, 0, width + 1, h + 1, px(22), px(22));
    if (!SetWindowRgn(w, mask, FALSE))
      DeleteObject(mask);
  }
  SetWindowPos(w, HWND_TOPMOST,
               std::clamp(pos.x, work.left, work.right - width),
               std::clamp(pos.y, work.top, work.bottom - h), width, h,
               SWP_NOACTIVATE | SWP_SHOWWINDOW);
  InvalidateRect(w, nullptr, FALSE);
}
} // namespace candidate_panel
