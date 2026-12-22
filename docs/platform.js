function detectPlatform() {
  const platform = navigator.userAgentData?.platform || "";
  const ua = navigator.userAgent;
  if (/iPhone|iPad|iPod|iOS|Android|CrOS|Chrome ?OS/i.test(platform + " " + ua)) return "";
  for (const name of [platform, ua]) {
    if (/Macintosh|Mac OS|macOS/i.test(name)) return navigator.maxTouchPoints > 1 ? "" : "macos";
    if (/Windows/i.test(name)) return "windows";
    if (/Linux/i.test(name)) return "linux";
  }
  return "";
}
