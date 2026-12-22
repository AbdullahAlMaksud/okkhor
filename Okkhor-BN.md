# অক্ষর · Okkhor

ফোনেটিকে **ami** অথবা জাতীয় লেআউটে **gfmd** লিখলেই **আমি**। লিনাক্সে একটি IBus প্যাকেজে পাবেন দুটি লেআউট।

[লিনাক্স ও উইন্ডোজ ডাউনলোড](https://abdullahalmaksud.github.io/okkhor/download.html) · [Ubuntu ও Debian DEB](https://github.com/AbdullahAlMaksud/okkhor/releases/latest/download/okkhor-ibus_amd64.deb) · [Linux ZIP](https://github.com/AbdullahAlMaksud/okkhor/releases/latest/download/Okkhor-IBus-x86_64.zip) · [হ্যাশ যাচাই](https://github.com/AbdullahAlMaksud/okkhor/releases/latest/download/SHA256SUMS.txt) · [English](README.md)

[দুই লেআউটের কী-ম্যাপ ও লেখার নিয়ম · চার পৃষ্ঠার বাংলা PDF](https://github.com/AbdullahAlMaksud/okkhor/releases/latest/download/Okkhor-Layout-BN.pdf)

## লিনাক্সে কেন অক্ষর?

ইনস্টলের আগেই [ব্রাউজারে দুই লেআউটে লিখে দেখুন](https://abdullahalmaksud.github.io/okkhor/#try)। নিজের কীবোর্ড বা পর্দার বোতাম দিয়ে লিখে বাংলা লেখাটা কপি করতে পারবেন।

- **Super + Space দিয়ে বদলান।** একই IBus প্যাকেজ থেকে GNOME-এ ফোনেটিকের জন্য `Bangla (Okkhor)` আর জাতীয় লেআউটের জন্য `Bangla (BD)` যোগ করুন। আলাদা অ্যাপ খোলা বা নতুন প্যাকেজ রিপোজিটরি যোগ করার দরকার নেই।
- **বানান মনে রাখে।** ফোনেটিকে ইন্টারনেট ছাড়াই সাজেশন পাবেন। আপনার বেছে নেওয়া বানান এই কম্পিউটারেই থাকে। অ্যাপ যে ঘরগুলোকে ব্যক্তিগত, পাসওয়ার্ড বা PIN হিসেবে চিহ্নিত করে, সেখানে অক্ষর বাংলা রূপান্তর বন্ধ রাখে।

[ibus-avro](https://linux.omicronlab.com/)-তে ফোনেটিক ও অভিধানভিত্তিক সাজেশন আছে। [OpenBangla](https://openbangla.org/)-তে প্রভাত ও মুনীর অপটিমাসহ আরও লেআউট পাবেন। আপনার কাজে ফোনেটিক আর জাতীয় লেআউটই যথেষ্ট হলে অক্ষরের একটি সুবিধা হলো কম মেমরি ব্যবহার। আমাদের পরীক্ষায় তিনটির মধ্যে অক্ষর সবচেয়ে কম মেমরি নিয়েছে।

| ফোনেটিক কীবোর্ড | লেখা শেষে মেমরি (PSS) | প্রতি কী চাপে IBus-এর সাড়া দেওয়ার সময় |
| --- | ---: | ---: |
| অক্ষর 0.3.2 | 6.6 MiB | 1.20 ms |
| OpenBangla 2.0.0 | 20.8 MiB | 1.03 ms |
| ibus-avro 1.2+git20230914-3 | 44.2 MiB | 19.53 ms |

একটি Ubuntu 26.04 কম্পিউটারে সাজেশন চালু রেখে প্রতিটি কীবোর্ডে একই ৬০টি শব্দ ছয়বার লিখেছি। টেবিলে ছয়বারের মধ্যমা দেখানো হয়েছে। OpenBangla সবচেয়ে দ্রুত সাড়া দিয়েছে। সময়ের হিসাবে পর্দায় লেখা ফুটে ওঠার সময় ধরা হয়নি। [পরীক্ষার পদ্ধতি, সময়ের তারতম্য ও স্ক্রিপ্ট](benchmarks/README.md) · [কাঁচা ফলাফল](benchmarks/results.jsonl)

## Linux

**পুরোনো পূর্ণ DEB বদলালে খাতা, টুলবার ও ভয়েস সরে যাবে। আগে লেখা সেভ করুন।** ব্যক্তিগত অভিধান থেকে যাবে। নতুন প্যাকেজ অফলাইনে চলে। আলাদা অ্যাপ খুলতে হয় না।

### Ubuntu ও Debian-এ ইনস্টল ও আপডেট

ওপরের DEB লিংক থেকে `okkhor-ibus_amd64.deb` ফাইলটি নামান।

<details>
<summary>ইনস্টলের আগে যাচাই করুন (ঐচ্ছিক)</summary>

একই রিলিজ থেকে [SHA256SUMS.txt](https://github.com/AbdullahAlMaksud/okkhor/releases/latest/download/SHA256SUMS.txt) একই ফোল্ডারে নামান। সেখানে টার্মিনাল খুলে এই কমান্ড চালান। ফলাফলে `OK` না এলে ইনস্টল করবেন না।

```sh
grep -E '^[0-9a-f]{64}  okkhor-ibus_amd64\.deb$' SHA256SUMS.txt | sha256sum -c -
```

</details>

DEB ফাইলে **ডাবল ক্লিক** করে প্যাকেজ ইনস্টলারে **Install** চাপুন। অথবা ফাইলটি যে ফোল্ডারে আছে, সেখানে **Open in Terminal** বেছে এই কমান্ড চালান।

```sh
sudo apt install ./okkhor-ibus_amd64.deb
```

### GitHub CLI দিয়ে ইনস্টল ও আপডেট

Ubuntu 24.04 ও Debian 13-এ DEB পরীক্ষা করা হয়েছে। আগে থেকেই [GitHub CLI](https://cli.github.com/) ব্যবহার করলে `gh auth status` দিয়ে লগইন আছে কি না দেখুন। নিচের কমান্ডে নতুন ফোল্ডারে ফাইল নামবে, হ্যাশ মিলবে, তারপর APT দিয়ে ইনস্টল হবে। আপডেটের জন্য একই কমান্ড আবার চালান। GitHub অ্যাকাউন্ট না থাকলে ওপরের সরাসরি ডাউনলোড ব্যবহার করুন।

```sh
dir=$(mktemp -d) && cd "$dir" &&
gh release download -R AbdullahAlMaksud/okkhor \
  -p 'okkhor-ibus_amd64.deb' -p 'SHA256SUMS.txt' &&
grep -E '^[0-9a-f]{64}  okkhor-ibus_amd64\.deb$' SHA256SUMS.txt | sha256sum -c - &&
sudo apt install ./okkhor-ibus_amd64.deb
```

### Fedora ও অন্যান্য লিনাক্সে ZIP দিয়ে ইনস্টল ও আপডেট

`Okkhor-IBus-x86_64.zip` একটি খালি ফোল্ডারে নামান। x86-64 কম্পিউটারে IBus 1.5.26 বা নতুন সংস্করণ এবং সামঞ্জস্যপূর্ণ glibc ও GLib লাগবে। ZIP দিয়ে ইনস্টল ও অপসারণ Debian 13 ও Fedora 44-এ পরীক্ষা করা হয়েছে।

<details>
<summary>ইনস্টলের আগে যাচাই করুন (ঐচ্ছিক)</summary>

একই রিলিজ থেকে [SHA256SUMS.txt](https://github.com/AbdullahAlMaksud/okkhor/releases/latest/download/SHA256SUMS.txt) একই ফোল্ডারে নামান। সেখানে টার্মিনাল খুলে এই কমান্ড চালান। ফলাফলে `OK` না এলে ইনস্টল করবেন না।

```sh
grep -E '^[0-9a-f]{64}  Okkhor-IBus-x86_64\.zip$' SHA256SUMS.txt | sha256sum -c -
```

</details>

ZIP ফাইলের ফোল্ডারে টার্মিনাল খুলে নিচের কমান্ডগুলো চালান।

```sh
unzip Okkhor-IBus-x86_64.zip &&
cd Okkhor-IBus &&
sudo bash install.sh
```

আনইনস্টলের জন্য `Okkhor-IBus` ফোল্ডারটি রাখুন। আপডেটে নতুন ZIP দিয়ে একই ধাপ অনুসরণ করুন। DEB ও ZIP একসঙ্গে ইনস্টল করবেন না।

### কীবোর্ড যোগ ও ব্যবহার

লগআউট করে আবার ঢুকুন। **Settings → Keyboard → Input Sources → Add → Bangla** থেকে আগে **Okkhor**, তারপর **BD** যোগ করুন। আগে থেকে Okkhor Phonetic থাকলে শুধু BD যোগ করুন। আগের ডিফল্ট নিজে থেকে বদলাবে না।

| ক্রম | নাম | ব্যবহার |
| --- | --- | --- |
| ১ | English (US) | আগের ইংরেজি কীবোর্ড |
| ২ | Bangla (Okkhor) | ফোনেটিক। `ami` → আমি, `hobe` → হবে |
| ৩ | Bangla (BD) | জাতীয়। `gfmd` → আমি, `hfQVfG` → বাংলা। |

[Ubuntu Settings-এর ছবি দেখুন](docs/assets/input-sources.png)

**Super + Space** দিয়ে বদলান। ফোনেটিকে ↑ ↓ দিয়ে শব্দ বাছুন। Enter দিয়ে বসান, Space দিলে সঙ্গে ফাঁকও বসবে। Esc দিয়ে বাতিল করুন। সাজেশনের দুই পাশে সমান ফাঁক রাখতে GNOME Shell 46–50-এ Extensions থেকে **Okkhor Suggestions** চালু করুন। সিস্টেমের রং থাকবে। কালো প্যানেল চাইলে এক্সটেনশনের সেটিংসে **Black panel** চালু করুন।

জাতীয়তে বড় হাতের অক্ষরের জন্য Shift চাপুন। আগে ব্যঞ্জনবর্ণ, পরে কার দিন। `jd` → কি, `jgN` → ক্ষ, `Aj` → র্ক, `jz` → ক্র, `jZ` → ক্য। `g` দিয়ে পরের অক্ষর যুক্ত করুন, শুধু হসন্তের জন্য `gg` চাপুন। [সম্পূর্ণ কী-ম্যাপ](engine/national.json) ও [উৎস](THIRD-PARTY.md) দেখুন।

কীবোর্ড না দেখালে আবার লগইন করে `ibus list-engine | grep okkhor` চালান। অন্য ডেস্কটপে `ibus-setup` দেখুন। Fcitx থেকে IBus-এ যেতে চাইলে Ubuntu-তে `im-config` খুলে IBus বেছে আবার লগইন করুন।

### সরানো ও পুরোনো সংস্করণ

আগে US বেছে দুটি বাংলা সোর্স সরান। DEB হলে `sudo apt remove okkhor-ibus` চালান। ZIP হলে আগের Okkhor-IBus ফোল্ডারে `sudo bash uninstall.sh` চালান। এরপর আবার লগইন করুন। ইনস্টলের পদ্ধতি বদলালেও আগে পুরোনো প্যাকেজ সরান।

[পুরোনো ডেস্কটপ, Fcitx ও Flatpak](https://github.com/AbdullahAlMaksud/okkhor/releases/tag/v0.2.0) এবং [সাইন করা Flatpak রিপোজিটরি](https://abdullahalmaksud.github.io/okkhor/okkhor.flatpakref) আলাদা আছে। Flatpak দিয়ে নতুন IBus সোর্স যোগ হয় না। স্থানান্তরের আগে লেখা সেভ করে পুরোনো অ্যাপ ও Fcitx-এ Okkhor বন্ধ করুন। প্রয়োজন হলে `sudo apt remove fcitx5-okkhor` বা `flatpak uninstall --user org.okkhor.keyboard` চালান। অভিধান রাখতে ডেটা ফোল্ডার মুছবেন না।

## macOS

macOS ১৩ বা পরের সংস্করণে চলে, Apple silicon ও Intel দুটোতেই। [Okkhor-macOS.zip](https://github.com/AbdullahAlMaksud/okkhor/releases/latest/download/Okkhor-macOS.zip) নামিয়ে খুলুন, তারপর `install.command` চালান। অক্ষর শুধু আপনার অ্যাকাউন্টে ইনস্টল হবে, অ্যাডমিন পাসওয়ার্ড লাগবে না।

অ্যাপটি নোটারাইজ করা নয়, তাই macOS `install.command` আটকে দিতে পারে। ফাইলটি এই পেজ থেকে নামানো হলে **System Settings → Privacy & Security** খুলে **Open Anyway** চাপুন। এরপর অক্ষরকেও আটকালে একইভাবে অনুমতি দিয়ে `install.command` আবার চালান। নিজে বিল্ড করতে [CONTRIBUTING.md](CONTRIBUTING.md) দেখুন।

**System Settings → Keyboard → Text Input → Edit**-এ **+** চেপে ফোনেটিকের জন্য **Bangla (Okkhor)** যোগ করুন। জাতীয় লেআউট ব্যবহার করলে তবেই **Bangla (BD)** যোগ করুন। তালিকায় না দেখালে তালিকাটি আবার খুলুন, তাতেও না এলে লগ আউট করে আবার লগ ইন করুন। macOS-এর ইনপুট মেনু থেকে কিবোর্ড বদলান।

- **ফোনেটিক** · আমি লিখতে `ami` চাপুন। ↑ বা ↓ দিয়ে বানান বাছুন। Return চাপলে শব্দটি বসবে, Space চাপলে সঙ্গে একটি স্পেসও বসবে। বাতিল করতে Esc আর হসন্তের জন্য `,,` চাপুন।
- **জাতীয়** · আমি লিখতে `gfmd` চাপুন। ওপরের সারির চিহ্নের জন্য Shift আর AltGr-এর জন্য যেকোনো পাশের Option চাপুন।

macOS ২৬ বা পরের সংস্করণে যেকোনো অ্যাপে দুই লেআউটেই **Control+Option+V** চেপে কথা বলা শুরু করুন। একই চাবি আবার চাপলে লেখা বসবে। বাতিল করতে **Esc** চাপুন। ৬০ সেকেন্ড পর রেকর্ডিং নিজে থেকেই থামবে। মডেল না থাকলে অক্ষরের মেনু থেকে **Download Bangla voice model** বেছে একবার Apple থেকে নামিয়ে নিন। অডিও ম্যাকেই থাকে। বাংলাদেশের উচ্চারণে নির্ভুলতা এখনো মাপা হয়নি।

সরাতে Keyboard সেটিংস থেকে ইনপুট সোর্স দুটি বাদ দিয়ে `uninstall.command` চালান। অ্যাপটি Trash-এ যাবে। আপনার অভিধান `~/Library/Application Support/Okkhor` ফোল্ডারেই থাকবে।

## Windows

Windows x64-এ Microsoft Edge WebView2 Runtime লাগবে। খাতার লেখা রেখে সিস্টেম ট্রে থেকে আগের কপিটি বন্ধ করুন।

- [সেটআপ](https://github.com/AbdullahAlMaksud/Okkhor/releases/latest/download/Okkhor-Setup-x64.exe) চালিয়ে ফোল্ডার ও শর্টকাট বেছে নিন। পরে Windows Settings থেকে সরাতে পারবেন।
- [পোর্টেবল](https://github.com/AbdullahAlMaksud/Okkhor/releases/latest/download/Okkhor-Portable-x64.exe) ফাইলটি সরাসরি চালান। প্রয়োজনীয় ফাইল সাময়িকভাবে খোলা হয়। তিন সংস্করণের সেটিংস, ব্যক্তিগত অভিধান ও মডেল `%LOCALAPPDATA%\Okkhor` ফোল্ডারে থাকে।

- [ফোল্ডার ZIP](https://github.com/AbdullahAlMaksud/okkhor/releases/latest/download/Okkhor-Folder-x64.zip) নিয়ে একবার Extract All করুন। সব ফাইল একসঙ্গে রেখে Okkhor.exe চালান। সরাসরি ট্রেতে চালাতে `Okkhor.exe --portable --hidden` ব্যবহার করুন।

উইন্ডোজের ফাইলগুলোতে ডিজিটাল স্বাক্ষর নেই। PowerShell-এ `Get-FileHash .\Okkhor-*-x64.*` চালিয়ে [হ্যাশ মিলিয়ে নিন](https://github.com/AbdullahAlMaksud/Okkhor/releases/latest/download/SHA256SUMS-Windows.txt)। Windows-এ ইংরেজি কীবোর্ড রেখে অক্ষরে F12 দিয়ে বাংলা চালু করুন। ভয়েস টাইপিংয়ের জন্য [অক্ষর ভয়েস](https://github.com/AbdullahAlMaksud/okkhor/releases/latest/download/Okkhor-Voice-x64.exe) একবার ইনস্টল করুন। [অফলাইন ও ক্লাউড ব্যবহারের নিয়ম](VOICE-BN.md) দেখুন।

### অ্যাপে জাতীয় কী-ম্যাপ

লেখার খাতায় লেআউটের পাশে অথবা বাঁ দিকের মেনুতে **কী-ম্যাপ** চাপুন। **জাতীয়** বেছে নিয়ে সাধারণ, Shift, g-এর পর, g → Shift ও AltGr দেখুন। ইংরেজি কী বা বাংলা অক্ষর দিয়ে খুঁজতে পারেন। যেমন `jgN` বা `ক্ষ`। কার ও ফলার অবস্থান বোঝাতে ◌ দেখানো হয়েছে। ম্যাপে অন্য লেআউট দেখলেও খাতার টাইপিং লেআউট বদলাবে না।

### সরাসরি ট্রেতে চালু করা

পোর্টেবল ফাইলের ফোল্ডারে PowerShell খুলে চালান।

```powershell
.\Okkhor-Portable-x64.exe /TRAY
```

সেটআপ দিয়ে ইনস্টল করলে সেটিংসে Windows লগইনের সময় চালুর অপশনটিও ব্যবহার করতে পারেন। ট্রে আইকনের মেনু বা ফ্লোটিং টুলবারের লোগো থেকে খাতা খুলুন। সেটিংসে ভাসমান টুলবার চালু করুন। **টুলবারের মাপ** থেকে কম্প্যাক্ট, স্মল বা নরমাল বেছে নিন। পরের বারও একই মাপ থাকবে। শুধু কীবোর্ড ও টুলবার চালু থাকলে WebView2 খোলার প্রয়োজন হয় না।

- টুলবার ও ট্রেতে সবুজের ওপর সাদা **অ** মানে বাংলা, বেগুনির ওপর সাদা **A** মানে ইংরেজি। Windows-এ তিন থিমেই শুরুর ছবির রং একই থাকে।
- **সাজেশনের বিন্যাস** থেকে পাশাপাশি বা ওপর-নিচে বেছে নিন। খাতা ও Windows-এর অন্য অ্যাপে এই পছন্দ কার্যকর হয়।
- ফোনেটিকে `,` দিলে কমা, `,,` দিলে হসন্ত (◌্) হয়। যেমন `k,,` → ক্ ও `k,,k` → ক্ক। জাতীয় লেআউটে আগের মতোই `gg` ব্যবহার করুন।
- খাতার ওপরের হলুদ বোতাম উইন্ডো ছোট করে। সবুজ বোতাম বড় করে বা আগের মাপে ফেরায়। লাল বোতাম খাতা বন্ধ করে, ট্রেতে কীবোর্ড চলতে থাকে। অক্ষর পুরোপুরি বন্ধ করার আগে প্রয়োজনীয় লেখা রেখে নিন।
- **অক্ষর সম্পর্কে** পাতায় নির্মাতার যোগাযোগের তথ্য ও FlowCopy-এর লিংক পাবেন।

খাতায় × চাপলে লেখা চলতি সেশনের জন্য মেমোরিতে থাকে। আবার খুললে সেই লেখা ফিরে পাবেন। ট্রে থেকে অ্যাপ বন্ধ বা কম্পিউটার রিস্টার্ট করার আগে প্রয়োজনীয় লেখা আলাদা করে সংরক্ষণ করুন।

কীবোর্ড হেলপার বন্ধ হয়ে গেলে অক্ষর আবার চালুর চেষ্টা করে। বারবার ব্যর্থ হলে বিরতি ধাপে ধাপে ৩০ সেকেন্ড পর্যন্ত বাড়ে। [Windows পরীক্ষার ফলাফল দেখুন](benchmarks/WINDOWS-0.5.0.md)।

## ইঙ্গিত

[ইঙ্গিত](ingit/) অক্ষরের নিজস্ব অফলাইন সাজেশন লাইব্রেরি। `bang` টাইপ করলে বাংলা, বাংলাদেশ, বাঙালি ইত্যাদি প্রস্তাব করে। আগে সংরক্ষণ করা শব্দ প্রথমে থাকে। সরাসরি ফোনেটিক রূপ ও মূল ইংরেজি লেখাও বেছে নেওয়া যায়।
