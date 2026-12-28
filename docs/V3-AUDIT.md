# Prime Data Tracker v2.0.0 — V3 Audit Report

তারিখ: 2026-12-28 · Auditor: audit stream · Scope: `app/src` পুরোটা (4টি Kotlin file, 1,639 line + manifest + res) + build file + test। **কোনো code change করা হয়নি।**

Pack context: Robi 50GB, শুরু 2026-12-26, expiry 2027-01-25।
Screenshot বাগ: 27 Dec মোট খরচ 3.71GB → 28 Dec app মোট 2.46GB (শুধু আজকের), গড় 1.24GB, projection 5 Feb, আজ 2.46GB > নিরাপদ 1.70GB তবু "নিরাপদ বাজেটের মধ্যে"।

---

## ০. এক লাইনে রায়

App-টা **NetworkStatsManager ব্যবহারই করে না** — root দিয়ে `su -c dumpsys netstats detail` parse করে (`Engine.kt:190-215`), আর **নিজে কোনো ইতিহাস জমায় না**: প্রতিবার শূন্য থেকে Android-এর dump দিয়েই হিসাব বানায় (`Store.kt:99-110`)। Android-এর netstats history থেকে 26–27 Dec-এর bucket সরে যেতেই app-এর কাছে সেগুলো চিরতরে হারিয়ে গেছে, কারণ app-এর ভেতরে সেগুলোর কোনো copy ছিল না, আর total কমে গেছে কিনা সেটা ধরার কোনো guard-ও নেই। গড়/projection/insight — তিনটাই এই কাটা total থেকে বানানো, তাই তিনটাই ভুল। Insight-এর আলাদা logic বাগও আছে: ওটা আজকের খরচের সঙ্গে বাজেট তুলনাই করে না।

মজার প্রমাণ: `docs/UPGRADE_GUIDE.md:2`-তে লেখা আছে — *"History app-এ জমে না — প্রতিবার netstats থেকে পড়ে, তাই data হারানোর ঝুঁকি নেই।"* ঠিক এই ধারণাটাই ভুল প্রমাণিত হয়েছে।

---

## ১. File inventory

| File | Line | কাজ | অবস্থা |
|---|---|---|---|
| `MainActivity.kt` | 1,046 | পুরো UI: 4 tab, chart, dialog, setting form | কাজ করে; formula UI-তে duplicate (§৭) |
| `Engine.kt` | 360 | `PackConfig`, dump parser, `compute()`, `Calc`, `Fmt` | মূল engine; `Calc` UI-তে unused |
| `Store.kt` | 177 | SharedPreferences config/cache, collect pipeline, notification, 6h alarm | persistent history নেই (§৩) |
| `Widget.kt` | 56 | Home-screen widget + boot/alarm receiver | cache-only display (§৫) |
| `AndroidManifest.xml` | 49 | 3 permission, 1 activity, 2 receiver | `PACKAGE_USAGE_STATS` নেই |
| `res/layout/widget_data.xml` | — | widget layout, hardcoded light রং | dark mode-এ মানানসই নয় |
| `res/xml/widget_info.xml` | — | widget 4×2, `updatePeriodMillis=1800000` (30 min) | ঠিক আছে |
| `res/values*/themes.xml`, `strings.xml`, drawable/mipmap | — | theme (light/dark), icon | ঠিক আছে |
| `app/src/test/.../EngineTest.kt` | 101 | 8টি unit test | parser/compute-এর happy path; history-loss-এর কোনো test নেই |

কোনো dummy button/option নেই — সব control-ই সত্যিকারের কাজ করে (নিচে যাচাই)। সমস্যা dummy নয়, সমস্যা **data ধরে রাখার ব্যবস্থা না থাকা** আর **insight logic**।

## ২. Tab / section / button inventory

### Header (সব tab-এ) — `MainActivity.kt:148-197`
- Title "Prime Data Tracker" + pack নাম · মেয়াদ · শেষ update সময় — কাজ করে।
- Refresh button (`:172-174`) — সত্যিই আবার collect করে; loading-এর সময় spinner বসে। কাজ করে।
- Bottom nav 4 tab: হোম / দিন / App / প্যাক (`:141-146`) — কাজ করে। Back press-এ হোমে ফেরে (`:139`)।

### হোম tab — `HomeTab` (`:282-439`)
| Section | কী দেখায় | অবস্থা |
|---|---|---|
| Alert banner (`:291-311`) | warn/danger/limit পার হলে | কাজ করে, তবে threshold-ভিত্তিক মাত্র |
| Usage ring (`:448-485`) | মোট খরচ / 50GB / % | total ভুল হলে এটাও ভুল (§৩) |
| বাকি আছে / নিরাপদ দৈনিক বাজেট / মেয়াদ বাকি (`:324-328`) | remaining, remaining÷daysLeft, daysLeft | formula ঠিক, input (total) কাটা |
| আজ খরচ / দৈনিক গড় / এই গতিতে শেষ (`:334-346`) | today, avg, projection date + confidence | avg/projection ভুল (§৪) |
| PaceBar (`:488-527`) | avg ÷ safePerDay অনুপাত | আজকের খরচ দেখেই না (§৪.৩) |
| আজ কোন সময়ে কত (`:351-360`) | 2-ঘণ্টার slot bar chart | কাজ করে, bucket-ভাগ আনুপাতিক অনুমান |
| Smart insight (`:361-402`) | এক লাইনের মন্তব্য + top-3 app | **logic বাগ** (§৪.৩) |
| Download/Upload (`:404-429`) | rx/tx bar | কাজ করে |
| Footer (`:430-437`) | "mobile only, WiFi বাদ · N bucket · শেষ update" | bucket count-এ pack-শুরুর আগের bucket-ও গোনা (`Engine.kt:317`) — সংখ্যাটা বিভ্রান্তিকর |

### দিন tab — `DaysTab` (`:569-680`)
- শেষ ১৪ দিনের bar chart (`:571-598`): যেদিনের data নেই সেদিন **0 ধরে** bar আঁকে (`:573`) — হারানো দিন আর সত্যিকারের 0-খরচের দিন আলাদা করা যায় না। 26–27 Dec হারানোর পর chart-এ ওই দিনগুলো 0 দেখাবে, কোনো সতর্কতা ছাড়াই।
- সবচেয়ে বেশি/কম দিন (`:600-611`), সপ্তাহের তুলনা (`:615-641`), দিনভিত্তিক তালিকা (`:642-676`) — সবই `perDay` থেকে, অর্থাৎ dump-এ যা আছে তাই।
- `weekPrevAvailable` (`Engine.kt:321-322`): pack শুরুর 7 দিন পার হলেই "আগের সপ্তাহের হিসাব আছে" ধরে নেয় — data সত্যিই আছে কিনা যাচাই করে না। Data হারালে আগের সপ্তাহ 0 দেখাবে "আসল হিসাব" হিসেবে।

### App tab — `AppsTab` (`:686-752`)
- Search field (`:708-716`) — নাম/package দিয়ে filter, কাজ করে।
- Filter cycle-button: সব → User → System (`:724-726`) — কাজ করে, তবে menu নয়, চাপ দিয়ে ঘোরাতে হয়।
- Sort cycle-button: খরচ → নাম → Download → Upload (`:727-729`) — কাজ করে।
- **ছোট বাগ:** header লেখা সবসময় "সবচেয়ে বেশি খরচ আগে" (`:720`) — নাম/download অনুযায়ী sort করলেও লেখা বদলায় না।
- App row tap → detail dialog (`:739`, `:755-774`): মোট, ⬇/⬆, package, VPN নোট — কাজ করে। দিনভিত্তিক app হিসাব নেই।
- % হিসাব: app total ÷ device total (`:795`) — কিন্তু app-গুলোর যোগফল (`appAttributedTotal`) আর device total আলাদা উৎস; `Summary.unattributed` (`Engine.kt:82`) হিসাব করা হয় কিন্তু **কোথাও দেখানো হয় না**, তাই % যোগ করে 100% নাও হতে পারে, ব্যাখ্যা ছাড়াই।

### প্যাক tab — `PackTab` (`:856-1024`)
- Pack-এর হিসাব card (`:880-937`): মোট/বাকি/ব্যবহার %, মেয়াদ গেছে/মোট মেয়াদ, প্রতি GB খরচ, খরচ হওয়া ও বাকি data-র দাম — কাজ করে।
- "হিসাব share করো" button (`:913-935`): text report বানিয়ে Android share sheet — সত্যিই কাজ করে।
- Pack setting form (`:938-1014`): নাম, সীমা (GB), দাম, সতর্কতা (GB), জরুরি (GB), শুরু তারিখ, মেয়াদ শেষ তারিখ + Save / Cancel। Validation আছে (`:965-982`: সীমা>0, সতর্কতা<জরুরি≤সীমা, expiry>start)। কাজ করে।
- **সীমাবদ্ধতা:** শুধু তারিখ বদলানো যায়, **সময় বদলানো যায় না** — Save-এর সময় আগের start-এর ঘণ্টা-মিনিট ধরে রাখা হয় (`:973-979`)। Default start hardcoded `2026-12-26 21:42 +06` (`Engine.kt:27-29`, যাচাই করা: `1798299720000` = 26 Dec 21:42 Asia/Dhaka; expiry `1800891720000` = 25 Jan 21:42, ঠিক 30.0 দিন)। Pack আসলে এর আগে শুরু হয়ে থাকলে 21:42-এর আগের খরচ হিসাবেই ঢুকবে না (`Engine.kt:240` — bucket-এর pack-শুরুর আগের অংশ কেটে ফেলা হয়)।
- যা **নেই**: start time picker, theme toggle (system অনুসরণ করে, `MainActivity.kt:101`), notification on/off, refresh interval, WiFi হিসাবের option, manual baseline/সংশোধন (হারানো data হাতে বসানোর কোনো পথ নেই), history reset/export file।

## ৩. মূল বাগ: আগের দিনের data কেন হারালো

### ৩.১ হিসাবের উৎস — NetworkStatsManager নয়, root dumpsys parse
- `Engine.collectDump()` (`Engine.kt:190-215`): `ProcessBuilder("su", "-c", "dumpsys netstats detail")`, 60s timeout, output-এ "Dev stats" না থাকলে error ("KernelSU Next → Superuser-এ Allow করো")।
- `Engine.parseNetstats()` (`:130-187`): "Dev stats" ও "Uid stats" section থেকে mobile+metered ident-এর 2-ঘণ্টার bucket (`st=… rb=… tb=…`) parse করে; একই `src+st` duplicate হলে বড়টা রাখে (`:179-186`)।
- `Engine.compute()` (`:217-325`): bucket pack-সীমানা/দিন-সীমানা পার হলে আনুপাতিক ভাগ (`:240-246`, `:258-277`); device total থাকলে সেটাই মোট (`:280`), নইলে app যোগফল।
- **grep প্রমাণ:** `NetworkStatsManager`, `querySummaryForDevice`, `queryDetailsForUid`, `TYPE_MOBILE`, `TYPE_WIFI`, `PACKAGE_USAGE_STATS` — `app/src`-তে একটাও নেই। Manifest-এ permission মাত্র 3টি: `POST_NOTIFICATIONS`, `RECEIVE_BOOT_COMPLETED`, `QUERY_ALL_PACKAGES` (`AndroidManifest.xml:4-9`)।

### ৩.২ Persistent record নেই — এটাই root cause (code দিয়ে প্রমাণিত)
- `Store.collectLocked()` (`Store.kt:99-110`): প্রতিবার dump → parse → compute → cache → notify। **আগের collect-এর bucket কোথাও জমা থাকে না।**
- SharedPreferences-এ যা থাকে: pack config (`Store.kt:20-49`), আর cache হিসেবে মাত্র `cache_total` (Float), `cache_today` (Float), `cache_at` (`:52-64`)। এর মধ্যে `cache_today` লেখা হয় কিন্তু **কখনো পড়া হয় না**; `cachedAt()` function আছে কিন্তু **কখনো ডাকা হয় না** (grep প্রমাণ)। `cache_total` শুধু widget দেখায় (`Widget.kt:24`)।
- **Monotonic guard নেই:** নতুন total আগের cache-এর চেয়ে কম হলেও `saveCache()` নিঃশর্তে overwrite করে (`Store.kt:52-59`)। 3.71GB → 2.46GB কমে যাওয়াটা app ধরতেই পারেনি, সতর্কতাও দেয়নি।
- অর্থাৎ হিসাবের একমাত্র স্মৃতি Android-এর netstats history। সেখান থেকে 26–27 Dec-এর bucket সরে গেলেই app-এর পক্ষে ফেরত আনা অসম্ভব — নিজের কাছে copy নেই।

### ৩.৩ Android-এর দিক থেকে bucket কেন সরলো — অনুমান (dump ছাড়া প্রমাণ সম্ভব নয়)
Code থেকে এটা প্রমাণ করা যায় না; সম্ভাব্য কারণগুলো, সম্ভাব্যতার ক্রমে:
1. **Ident বদলে যাওয়া (সবচেয়ে সম্ভাব্য অনুমান):** parser ident-কে MD5 hash করে `src` বানায় (`Engine.kt:109-113`) এবং শুধু `type=0/MOBILE` + subscriberId-ওয়ালা + `metered != false` ident গোনে (`:95-107`, `:148`)। SIM re-register, metered flag বদল, roaming, VPN on/off বা reboot-এর পর ident বদলালে পুরনো ident-এর history Android prune করতে পারে, আর নতুন ident-এ শুধু আজকের bucket থাকে — screenshot-এর "মোট = আজ" ঠিক এই ছবি।
2. **Netstats history rotation/pruning:** Android-এর history সীমিত; তবে মাত্র 1–2 দিনে rotation অস্বাভাবিক, তাই একা এটা কম সম্ভাব্য।
3. **Parser section চিনতে ব্যর্থ:** `sectionOf()` (`:115-128`) নির্দিষ্ট prefix-ই চেনে; dump format বদলালে পুরো section বাদ পড়ে (`:144`)। কিন্তু তাহলে আজকের data-ও আসত না — আজকের এসেছে, তাই এটা মূল কারণ নয়।
4. Start date logic দায়ী নয়: start hardcoded 26 Dec 21:42 ঠিকই আছে, 27 Dec-এ 3.71GB দেখিয়েছিল মানে তখন bucket ছিল। Query range বলেও কিছু নেই — পুরো dump পড়ে `left = max(bucketStart, packStart)` দিয়ে ছাঁটা হয় (`:240`)।

**নিশ্চিত সিদ্ধান্ত:** Android যেই কারণেই সরাক, app-এর নকশাই দায়ী — নিজস্ব ledger না থাকায় একবারের dump-পরিবর্তনেই ইতিহাস শেষ। v3-তে ledger বসালে Android-এর আচরণ যাই হোক, data হারাবে না (§৮)।

### ৩.৪ Reinstall / update-এ কী হয়
- **Update (উপরে install):** SharedPreferences থাকে — config/cache বাঁচে। কিন্তু history তো app-এ ছিলই না, তাই update কিছু ফেরত আনে না।
- **Uninstall + reinstall:** prefs মুছে যায় → config hardcoded default-এ ফেরে (কাকতালীয়ভাবে বর্তমান pack-এর সঙ্গেই মেলে, `Engine.kt:21-30`), cache শূন্য, notification flag reset। `allowBackup="true"` আছে (`AndroidManifest.xml:16`) কিন্তু backup rules file নেই — Google Auto Backup prefs ফেরত আনবে কিনা নিশ্চিত নয় (অনুমান)।
- Netstats system-side, app reinstall-এ মোছে না — কিন্তু Android আগেই prune করে থাকলে সেখানেও নেই।

## ৪. সংখ্যা দিয়ে বাগ পুনর্গঠন (screenshot-এর হিসাব মিলিয়ে)

Screenshot-এর সংখ্যা থেকে সময় বের করা যায়: avg = total ÷ elapsedDays (`Engine.kt:285`) → elapsed = 2.46 ÷ 1.24 = **1.98 দিন** → সময় ≈ **28 Dec 21:19**। যাচাই: daysLeft = 28.02 দিন, safe = (50−2.46) ÷ 28.02 = **1.70GB** ✓; projection = এখন + 47.54 ÷ 1.24 = 38.3 দিন → **5 Feb** ✓ (`MainActivity.kt:286-289`)। অর্থাৎ app নিজের formula ঠিকই চালিয়েছে — **input total-টাই কাটা** (2.46 = শুধু 28 Dec)।

### ৪.১ গড় 1.24GB কেন ভুল
`avgPerDay = total / elapsedDays` (`Engine.kt:282-285`)। Numerator-এ 26–27 Dec নেই, denominator-এ পুরো 1.98 দিন আছে → গড় অর্ধেকেরও কম। আসল হিসাব (নিম্নসীমা): 27 Dec পর্যন্ত 3.71 + 28 Dec 2.46 = **≥6.17GB**, আসল গড় **≥3.11GB/দিন** — app দেখাচ্ছে 1.24, অর্থাৎ **2.5 গুণ কম**।
আলাদা নকশা-দুর্বলতা: data না হারালেও এই গড়ে আংশিক প্রথম সন্ধ্যা (26 Dec 21:42 থেকে) আর আংশিক আজকের দিন মেশানো; `fullDaysOfData` শুধু confidence label-এ ব্যবহৃত (`Engine.kt:75-81`), গড়ে নয়।

### ৪.২ Projection 5 Feb কেন optimistic ভুল
`projDays = remaining / avgPerDay` (`MainActivity.kt:286-288`) — remaining-ও বেশি (47.54, আসল ≤43.83), avg-ও কম (1.24, আসল ≥3.11) — দুই দিক থেকেই ভুল জমেছে। আসল গতিতে শেষ হওয়ার তারিখ ≈ **11–12 Jan**, expiry 25 Jan-এর **আগে**; app বলছে 5 Feb, expiry-র **পরে**। অর্থাৎ সিদ্ধান্তই উল্টে গেছে: আসলে pack আগেই শেষ হবে, app বলছে নিরাপদ।

### ৪.৩ "নিরাপদ বাজেটের মধ্যে" — আলাদা logic বাগ (data ঠিক থাকলেও হতো)
- Smart insight (`MainActivity.kt:364-371`): তুলনা করে শুধু `avgPerDay > safePerDay` কিনা। **আজকের খরচ (2.46) বাজেটের (1.70) 145% হলেও** গড় কম থাকায় else-branch-এ গিয়ে বলে "Pack ঠিক পথে আছে — গড় খরচ নিরাপদ বাজেটের মধ্যে।"
- PaceBar (`:488-515`)-ও একই: ratio = avg ÷ safe, আজকের খরচ দেখেই না; লেখা "গতি নিরাপদ বাজেটের মধ্যে আছে"।
- উপরন্তু safePerDay নিজেই ফুলে আছে: remaining কাটা total থেকে, আসল safe ≈ 43.83 ÷ 28.02 = **1.56GB**, app দেখাচ্ছে 1.70। আজকের 2.46 আসল বাজেটের **157%**।

## ৫. WiFi, widget, alerts, settings — বর্তমান অবস্থা

### WiFi হিসাব: নেই, ইচ্ছাকৃতভাবে বাদ
`isMobileIdent()` (`Engine.kt:95-100`): `type=1/17/WIFI/VPN/ETHERNET` ident সরাসরি বাদ; `metered=false` ident-ও বাদ (`:148`)। Footer-এ লেখাও আছে "mobile only, WiFi বাদ" (`MainActivity.kt:432`)। WiFi-র আলাদা হিসাব/section কোথাও নেই। VPN চললে: device total-এ underlying mobile ধরা পড়ে, কিন্তু app-wise খরচ VPN app-এর UID-তে জমে (dialog-এ নোট আছে, `:767`) — Dark Tunnel ব্যবহারে app তালিকা বিকৃত হবে, মোট ঠিক থাকবে।

### Widget (`Widget.kt`, `widget_data.xml`, `widget_info.xml`)
- দেখায়: pack নাম, ব্যবহৃত/সীমা, progress bar, বাকি (`Widget.kt:28-34`)। আজকের খরচ, নিরাপদ বাজেট, মেয়াদ, শেষ update সময় — **কিছুই নেই**; cache পুরনো হলেও বোঝার উপায় নেই।
- `onUpdate`-এ cache দিয়ে আঁকে, পেছনে thread-এ collect চালায় (`:13-19`); system 30-min period (`widget_info.xml`) + প্রতিটি collect-এর পর `updateWidgets()` (`Store.kt:58,171-175`)।
- Collect ব্যর্থ হলে নীরবে পুরনো cache-ই থাকে (`Widget.kt:17`) — stale data নীরব।
- রং hardcoded light (`#10222B`, `#5A6B70`, teal `#0E7C86`) — app-এর emerald (`#167A61`) ও dark theme-এর সঙ্গে মেলে না। Tap করলে app খোলে (`:35-39`) — কাজ করে।

### Alerts (`Store.kt:112-155`)
- তিন threshold: warn 40GB / danger 45GB / limit 50GB (default, `Engine.kt:24-25`), প্রতিটা pack-এ একবার করে, flag SharedPreferences-এ।
- Check হয় শুধু collect-এর সময়: app খুললে, widget update-এ, আর 6-ঘণ্টার inexact alarm-এ (`Store.kt:157-169`, `MainActivity.kt:99`, boot-এ `Widget.kt:47-49`)। Alarm inexact — Doze-এ দেরি হতে পারে।
- **যা নেই:** আজ বাজেট পার হলে alert, গতি বেশি হলে alert, মেয়াদ শেষের alert, দৈনিক summary। বর্তমান গতিতে (≥3.11GB/দিন) 40GB warn আসবে যখন আসলে প্রায় শেষ — কার্যত অকেজো সতর্কতা।
- Notification permission app খোলার সময় একবার চাওয়া হয় (`MainActivity.kt:93-98`); না দিলে flag বসে না, পরের collect-এ আবার চেষ্টা (`Store.kt:152-154`) — এই অংশটা ঠিকঠাক। একই notification ID 1001 — নতুনটা পুরনোটাকে overwrite করে।
- **বাগ:** যেকোনো setting Save করলেই তিন flag reset (`Store.kt:44-47`) — শুধু দাম বদলালেও warn notification আবার আসবে।

### Settings
§২ প্যাক tab দেখো। সংক্ষেপে: pack-এর 7টি field + validation কাজ করে; সময়, theme, notification, interval, WiFi, baseline — কোনো option নেই।

## ৬. Signing / version / build

- `app/build.gradle.kts:14-20`: `applicationId = com.primemonir.datatracker`, `minSdk 26`, `targetSdk 37`, **`versionCode = 2`, `versionName = "2.0.0"`** — aapt2 দিয়ে APK যাচাই করা, মিলেছে।
- **কোনো `signingConfig` নেই** (grep প্রমাণ)। Build type তিনটি (`:22-41`): `release` (R8+shrink, কিন্তু signing ছাড়া — release APK install-যোগ্য হবে না), `debug`, আর `optimized` (`initWith(debug)` + R8 + non-debuggable) — **বিতরণ করা APK এই optimized-টাই** (`app/build/outputs/apk/optimized/app-optimized.apk`, 1.33MB; debug 13.2MB)।
- Signer যাচাই (apksigner): `CN=Android Debug`, cert SHA-256 `e02402e8038e8ef092004b44ceaffa05b289f69cd5fe02af067438e4bc7761bf` — অর্থাৎ **debug keystore দিয়ে signed**। Keystore file repo-তে নেই, `~/.android/`-ও নেই — AGP-র auto-generated debug key, toolchain/gradle-home-এর কোথাও। **ঝুঁকি:** VM/toolchain মুছলে নতুন debug key তৈরি হবে → একই package-এর update install হবে না (signature mismatch) → uninstall করতে হবে → prefs/config যাবে। PM Unlock-এর মতো permanent keystore এখানে নেই।
- `build.sh` (9 line): `JAVA_HOME`/`GRADLE_USER_HOME`/`ANDROID_HOME` toolchain-এ বসিয়ে Gradle 9.9.3 launcher সরাসরি `java -cp` দিয়ে `--no-daemon --offline` চালায়; argument pass-through (`./build.sh :app:assembleOptimized` জাতীয়)। Offline local Maven repo `settings.gradle.kts:5,15` (`PM_LOCAL_MAVEN` env বা `~/workspace/local-maven`)।
- Dependency: Compose BOM 2026.12.00, material3, activity-compose, core-ktx (`app/build.gradle.kts:67-78`)। `kotlinx-coroutines-android` ও `lifecycle-runtime-ktx` dependency আছে কিন্তু source-এ **ব্যবহার নেই** (grep প্রমাণ) — thread+Handler দিয়েই কাজ চলে। `libs.versions.toml`-এ datastore/navigation/json ইত্যাদি catalog entry আছে, app-এ ব্যবহৃত নয়।
- Test: 8টি (`EngineTest.kt`) — Fmt, Calc, আংশিক-দিন গড়, boundary split, future bucket, mobile-only parse+dedupe, safe budget। **History হারানো, total কমে যাওয়া, insight logic — কোনোটার test নেই।**

## ৭. ছোট বাগ / dead code তালিকা

1. `Calc` object (`Engine.kt:329-341`) UI-তে একবারও ব্যবহৃত নয় — UI formula নিজে বানায় (`MainActivity.kt:284-285,871,904`), অথচ comment বলছে "UI কোথাও নিজে formula বানাবে না" (`Engine.kt:328`)। দুই জায়গায় formula থাকলে একদিন অমিল হবেই।
2. `cache_today` লেখা হয়, পড়া হয় না; `cachedAt()` ডাকা হয় না; `saveCache`-এর `cfg` parameter unused (`Store.kt:52`)।
3. `Summary.unattributed` হিসাব হয়, দেখানো হয় না (`Engine.kt:82`)।
4. Collect lock-এ আটকালে error "হিসাব ইতিমধ্যে update হচ্ছে…" (`Store.kt:90`) হোমে "শেষ update ব্যর্থ" হিসেবে দেখায় (`MainActivity.kt:312-317`) — benign ঘটনা, ভয়ের লেখা।
5. `devSeen` কিন্তু `devTotal == 0` হলে total = appTotal অথচ rx/tx = dev-এর 0 (`Engine.kt:280` বনাম `:308-309`) — Download/Upload 0 দেখাবে। Edge case।
6. Footer bucket count-এ pack-শুরুর আগের bucket-ও গোনা (`Engine.kt:317`)।
7. App tab header লেখা sort অনুযায়ী বদলায় না (`MainActivity.kt:720`)।
8. `cache_total` Float — 50GB-তে precision ধাপ ~4KB, ব্যবহারিক ক্ষতি নেই, তবে ledger-এর জন্য Long লাগবে।
9. `CollectReceiver` `exported=false` (`AndroidManifest.xml:41-47`) — BOOT_COMPLETED সত্যিই পৌঁছায় কিনা device-এ যাচাই করা হয়নি (অনুমান: protected broadcast বলে পৌঁছানো উচিত, প্রমাণ নেই)।
10. প্রতিবার collect-এ `su` ডাকা হয় — KernelSU prompt/deny হলে 60s পর্যন্ত আটকে থাকতে পারে (`Engine.kt:202`)। Root ছাড়া কোনো fallback নেই।

## ৮. v3 fix plan — file অনুযায়ী exact technical plan

নীতি: **dump হলো snapshot, ledger হলো সত্য।** একবার দেখা bucket app নিজের কাছে জমিয়ে রাখবে; Android পরে সরালেও হিসাব কমবে না।

### ৮.১ নতুন file: `Ledger.kt` (বা `Store.kt`-তে যোগ)
- SQLite (Room নয় — dependency বাড়ানো ছাড়া `SQLiteOpenHelper`) table `buckets(src TEXT, st_sec INTEGER, dur_sec INTEGER, rx INTEGER, tx INTEGER, first_seen_ms INTEGER, PRIMARY KEY(src, st_sec))` + table `daily_snapshot(day TEXT PRIMARY KEY, total_bytes INTEGER, today_bytes INTEGER, at_ms INTEGER)` + `meta(key, value)` (baseline correction-এর জন্য)।
- প্রতিটি collect-এ: parse করা bucket `INSERT … ON CONFLICT(src,st_sec) DO UPDATE SET rx=MAX(rx,excluded.rx), tx=MAX(tx,excluded.tx)` — bucket বড় হলে update, ছোট হলে পুরনোটাই থাকে (কখনো কমে না)।
- Compute চলবে **ledger-এর সব bucket** দিয়ে, শুধু আজকের dump দিয়ে নয়।
- Monotonic guard: নতুন computed total < আগের snapshot total হলে পুরনো total ধরে রাখা + UI-তে সতর্ক banner "Android history থেকে কিছু data সরে গেছে — জমানো হিসাব দেখানো হচ্ছে"। নীরব overwrite বন্ধ।
- Pack বদলালে (startMs বদল) পুরনো pack-এর bucket archive করে নতুন pack-এর হিসাব আলাদা — startMs দিয়ে filter ইতিমধ্যেই আছে (`Engine.kt:240`), ledger মুছতে হবে না।

### ৮.২ `Engine.kt`
- `compute()`-এর input ledger bucket; signature একই রাখা যায়।
- গড়: `avgPerDay` = পূর্ণ দিনগুলোর যোগফল ÷ পূর্ণ দিনের সংখ্যা (আজকের আংশিক দিন বাদ); পূর্ণ দিন <1 হলে আগের মতোই "হিসাব জমছে"। পাশাপাশি `recent3DayAvg` যোগ (শেষ 3 পূর্ণ দিন)।
- Projection: `remaining / max(avgPerDay, recent3DayAvg)` — optimistic দিকের ভুল ঠেকাতে রক্ষণশীল হার।
- `Summary`-তে নতুন field: `dataGap: Boolean` (dump-এ আগের bucket অনুপস্থিত কিনা), `baselineBytes: Double`।
- Baseline correction: `total += baselineBytes` (meta থেকে) — হারানো 26–27 Dec-এর 3.71GB হাতে বসিয়ে হিসাব মেলানোর পথ।

### ৮.৩ `Store.kt`
- `collectLocked()`: dump → parse → **ledger merge** → ledger থেকে compute → snapshot save → notify। Dump ব্যর্থ হলেও ledger দিয়ে শেষ হিসাব দেখানো যাবে (error banner সহ), ফাঁকা screen নয়।
- Cache Float → Long (`cache_total_bytes`)।
- Notification: threshold flag reset শুধু startMs/limit বদলালে, যেকোনো Save-এ নয়। নতুন alert: আজকের খরচ safePerDay পার হলে (দিনে একবার), আর projection expiry-র আগে হলে সাপ্তাহিক সতর্কতা।
- Alarm 6h-ই থাক, তবে collect সস্তা হবে (ledger merge incremental)।

### ৮.৪ `MainActivity.kt`
- Insight logic নতুন করে: (ক) আজ > safePerDay হলে সবার আগে সেটাই বলবে ("আজ বাজেটের X% খরচ হয়ে গেছে"), (খ) তারপর avg বনাম safe, (গ) projection expiry-র আগে/পরে। PaceBar-এ দুটি marker: গড়ের গতি + আজকের গতি।
- Data-gap banner (ledger guard চালু হলে) + প্যাক tab-এ "হারানো হিসাব সংশোধন" field (baseline GB বসানো/মোছা)।
- Setting-এ start **সময়** picker (date+time), যাতে 21:42 hardcoded ধরে রাখতে না হয়।
- দিন tab: data-নেই দিন আর 0-খরচ দিন আলাদা চিহ্ন (ফাঁকা bar + "তথ্য নেই")।
- সব formula `Calc`-এ সরিয়ে UI duplicate মোছা; `unattributed` App tab-এ "অন্যান্য/System" row হিসেবে দেখানো; header sort লেখা ঠিক করা।

### ৮.৫ `Widget.kt` + res
- Widget-এ যোগ: আজকের খরচ, নিরাপদ বাজেট, শেষ update সময়; stale (>12h) হলে লেখা ধূসর/সতর্ক চিহ্ন। রং app theme-এর সঙ্গে মেলানো, dark variant (`layout-night` বা theme attr)।

### ৮.৬ `AndroidManifest.xml`
- অপরিবর্তিত রাখা যায়। ঐচ্ছিক: root না থাকলে fallback হিসেবে `PACKAGE_USAGE_STATS` + NetworkStatsManager — তবে Android 10+ এ `querySummaryForDevice`-এ subscriberId সীমাবদ্ধতা আছে, তাই root dumpsys-ই primary থাকবে; fallback শুধু "root নেই" অবস্থায় মোটামুটি হিসাবের জন্য। BOOT_COMPLETED receiver device-এ যাচাই করে প্রয়োজনে `exported=true`।

### ৮.৭ Build / signing
- `versionCode = 3`, `versionName = "3.0.0"`।
- **Permanent keystore** বানিয়ে `signingConfig` যোগ — তবে সতর্কতা: signer বদলালে বর্তমান debug-signed v2-এর উপরে update install হবে না, একবার uninstall লাগবে (config যাবে, ledger নতুন করে শুরু হবে — baseline field দিয়ে 26–27 Dec-এর হিসাব বসিয়ে নেওয়া যাবে)। বিকল্প: বর্তমান debug keystore file-টা খুঁজে বের করে repo-র বাইরে নিরাপদ জায়গায় permanent করে রাখা, যাতে update-over-install চলতে থাকে। কোনটা — Prime-এর সিদ্ধান্ত।
- Unused dependency (coroutines, lifecycle) বাদ; `release` build type হয় signing সহ ঠিক করা, নয়তো বাদ দিয়ে শুধু `optimized` রাখা।

### ৮.৮ Test যোগ
- Ledger merge: একই bucket ছোট হয়ে ফিরলে total কমে না।
- Dump থেকে পুরনো bucket উধাও হলেও total/perDay অপরিবর্তিত + `dataGap=true`।
- Insight: আজ > safe কিন্তু avg < safe → সতর্ক বার্তাই আসে।
- গড়: আংশিক আজ বাদ দিয়ে পূর্ণ দিনের গড়; projection রক্ষণশীল হার ব্যবহার করে।
- Baseline যোগ/বিয়োগে total/remaining/avg মেলে।

### ৮.৯ তাৎক্ষণিক উদ্ধার (v3 আসার আগেই, Prime-এর জন্য)
27 Dec-এর 3.71GB সংখ্যাটা screenshot-এ আছে — v3-এর baseline field-এ ওটা বসালেই হিসাব আবার সত্যি হবে (মোট ≥6.17GB, গড় ≥3.11GB/দিন, এই গতিতে শেষ ≈11–12 Jan, expiry-র আগে)। ততদিন app-এর গড়/projection/insight বিশ্বাস করা যাবে না; শুধু "আজ খরচ" সংখ্যাটা মোটামুটি ঠিক।

---

## ৯. সারসংক্ষেপ

| প্রশ্ন | উত্তর |
|---|---|
| Dummy button/option আছে? | না — সব control কাজ করে |
| আগের দিন কেন হারালো? | App নিজে history জমায় না; Android dump থেকে bucket সরে গেছে, app-এর কাছে copy নেই, কমে যাওয়া ধরার guard-ও নেই |
| NetworkStatsManager? | ব্যবহারই হয় না; root `dumpsys netstats detail` parse; `PACKAGE_USAGE_STATS` নেই |
| WiFi হিসাব? | নেই, ইচ্ছাকৃত বাদ (`type=1/WIFI` filter) |
| Widget/alerts? | Widget cache-only, stale বোঝা যায় না; alert শুধু 40/45/50GB threshold, বাজেট-alert নেই |
| Signing/version? | versionCode 2, v2.0.0, debug keystore (`CN=Android Debug`, cert `e02402e8…`), permanent keystore নেই — toolchain মুছলে update আটকাবে |
| v3-র মূল fix | Persistent bucket ledger + monotonic guard + baseline correction + insight-এ আজ-বনাম-বাজেট তুলনা |
