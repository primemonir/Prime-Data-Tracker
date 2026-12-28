# Prime Data Tracker v3.0.0 — Performance Audit (v3.1-এর জন্য)

> তারিখ: 2026-12-28 · Scope: শুধু static code audit, কোনো code বদলানো হয়নি, build/device test চালানো হয়নি।
> পড়া file: `MainActivity.kt` (3315 line), `NetstatsSource.kt`, `LedgerStore.kt`, `Store.kt`, `Engine.kt`, `Plan.kt`, `Widget.kt` (+ `app/build.gradle.kts`, manifest, widget_info)।
> সংখ্যাগুলো code থেকে গোনা/হিসাব করা estimate — device-এ measure করা নয়। যেখানে estimate, সেখানে বলা আছে।

## রায় (এক লাইনে)

Lag-এর মূল কারণ chart/Canvas বা হিসাবের math নয়। মূল কারণ তিনটা:
**(1) Apps tab-এ সব app row একটাই LazyColumn item-এর ভেতরে — lazy recycling নেই, আর প্রতিটা app icon main thread-এ synchronous PackageManager call + bitmap বানিয়ে লোড হয়; (2) collect অতিরিক্ত ভারী ও অতিরিক্ত ঘন ঘন — প্রতি collect-এ ৩৬–৯০টা NetworkStats binder query + হাজারখানেক PackageManager IPC, আর সেটা প্রতি `onResume`-এ চলে, freshness gate নেই; (3) tab switch-এর AnimatedContent নতুন tab-টাকেই দুইবার compose করে।**
এর ওপরে startup-এ main thread-এ file IO + TSV parse, আর unstable state-এর কারণে যেকোনো ছোট বদলে পুরো screen recompose হয়।

## Severity অনুযায়ী সারাংশ

| # | Finding | জায়গা | Severity |
|---|---------|-------|----------|
| 1 | Apps: সব row এক item-এ, icon main-thread sync load, cache নেই | MainActivity:1892, 2137–2153 | **Critical** |
| 2 | Collect: 2·দিন+30 query + প্রতি UID-তে ৩টা PM IPC × ৪ window, cache নেই | NetstatsSource:93–150, Store:112–128 | **Critical** |
| 3 | Collect প্রতি onResume-এ, freshness/debounce gate নেই | MainActivity:166–213, Store:181–192 | **High** |
| 4 | AnimatedContent নতুন tab দুইবার compose করে | MainActivity:315, 342–353 | **High** |
| 5 | Startup-এ main thread-এ ledger read+parse+summarize | MainActivity:178, Store:159–174 | **High** |
| 6 | Snapshot/Summary unstable → পুরো tree recompose, derivedStateOf একটাও নেই | Engine:153, Store:27, MainActivity:176–362 | **High** |
| 7 | AppsTab-এর filter/sort/merge প্রতি recompose-এ, search keystroke-এ সব row recompose | MainActivity:1712–1765 | **High** |
| 8 | Days: সব দিনের row এক item-এ + প্রতি row-তে নতুন DateTimeFormatter | MainActivity:1530, 579–591 | Medium |
| 9 | Ring animation-এর মান composition-এ পড়া → প্রতি frame recompose | MainActivity:1028 | Medium |
| 10 | BarChart scrub-এ পুরো chart (label+tooltip সহ) recompose | MainActivity:1281–1415 | Medium |
| 11 | Fmt.bytes = String.format প্রতি call-এ; tnum/dateLabel allocation প্রতি recompose-এ | Engine:842–866, MainActivity:149, 579 | Medium |
| 12 | Home-এ insights/chart list composition-এর ভেতরে হিসাব; checkSelfPermission composition-এ | MainActivity:778, 893–917 | Low–Medium |
| 13 | Drawer সবসময় composed (icon সহ); colorScheme/tabs প্রতি recompose-এ নতুন | MainActivity:223, 249, 437–454 | Low |
| 14 | Root dumpsys parse: প্রতি ident line-এ নতুন Regex compile + পুরো line lowercase | Engine:212–227, 241–300 | Medium (শুধু root path-এ) |
| 15 | প্রতি collect-এ পুরো ledger serialize+write; archive list-এ সব file পুরো parse | LedgerStore:160–185, Store:251 | Low |
| 16 | Widget প্রতি ৩০ মিনিটে collect; schedulePeriodic প্রতি onCreate-এ | Widget:15–21, widget_info.xml, MainActivity:163 | Low |

---

## বিস্তারিত finding

### 1. [Critical] Apps tab: LazyColumn আছে, কিন্তু lazy নয় — সব row এক item-এ; icon main thread-এ sync

- **জায়গা:** `MainActivity.kt:1888–1935` (বিশেষ করে `:1892 filtered.forEachIndexed`), `AppIcon` `:2137–2176` (`:2139 remember(pkg)`, `:2141 getApplicationIcon`, `:2142–2146 Bitmap.createBitmap(96,96)+Canvas.draw`)।
- **Mechanism:**
  - পুরো app তালিকা একটাই `item { CardBox { filtered.forEach { AppRow(...) } } }`-এর ভেতরে। `items()` ব্যবহারই হয়নি (পুরো file-এ `items(` = 0 বার)। ফলে LazyColumn কিছুই recycle করে না: Apps tab খুললেই **সব** row (সাধারণত ১০০–৩০০টা UID) একসঙ্গে compose + measure + layout হয়। Item-এর উচ্চতা হতে পারে ~২০০ row × ~৭০dp ≈ ১৪,০০০dp — একটাই বিশাল clipped/bordered card layer, scroll-এও এই giant layer-ই টানা হয়।
  - প্রতিটা row-র icon composition চলাকালীনই main thread-এ লোড হয়: `packageManager.getApplicationIcon(pkg)` (binder IPC + অন্য app-এর APK থেকে resource load) তারপর 96×96 ARGB bitmap allocate (৩৬KB/টা; ২০০টায় ~৭MB) করে drawable rasterize। এটা `remember(pkg)`-তে আছে বলে একই composition জীবদ্দশায় দ্বিতীয়বার হয় না — **কিন্তু কোনো global cache নেই**: tab বদলে ফিরে এলেই (AnimatedContent পুরনো tab dispose করে) সব icon আবার main thread-এ লোড। Home-এর top-3 (`:949`) আর drawer-এর নিজের icon (`:454`)-ও একই পথ।
  - একই সময়ে পেছনে collect চললে (সাধারণত চলেই — finding 3) PackageManager service-এর জন্য main thread আর collect thread প্রতিযোগিতা করে, freeze আরও লম্বা হয়।
- **Fix প্রস্তাব:**
  - `items(filtered, key = { it.uid }) { AppRow(...) }` — card-এর background/border প্রতি row-তে বা প্রথম/শেষ row-তে corner radius দিয়ে ভাগ করে দাও, যাতে দেখতে একই থাকে।
  - Icon-এর জন্য process-level `LruCache<String, ImageBitmap>` + async load (`produceState`/`LaunchedEffect` + `Dispatchers.IO`, placeholder হিসেবে বর্তমান অক্ষর-box)। Cache hit হলে composition-এ শুধু Image। Bitmap size density অনুযায়ী (42dp × density)।
  - এটা একাই Apps tab খোলা/search/scroll-এর lag-এর সবচেয়ে বড় অংশ সরাবে বলে আশা করা যায়।

### 2. [Critical] Collect-এর খরচ: query সংখ্যা দিনের সঙ্গে বাড়ে, PM IPC হাজারখানেক, কোনো cache নেই

- **জায়গা:** `NetstatsSource.kt:78–151` (`queryAll`), `:49–72` (`appsWindow`), `Store.kt:112–128` (`uidToPkg`/`pkgToName`)।
- **Mechanism (code থেকে গোনা):**
  - দিনের loop (`:93`): প্রতি দিনে mobile+WiFi = ২টা `querySummaryForDevice` binder query (`:102–103`); আজকের জন্য আরও ২৪টা hourly query (`:105–116`); pack total ২টা (`:130–131`); app window ৪টা `querySummary` (`:139–148`)। মোট = **2·D + 30** query, যেখানে D = pack শুরুর পর থেকে দিন। Pack-এর ৩য় দিনে ৩৬টা, ৩০তম দিনে **৯০টা**, লম্বা pack-এ guard 400 পর্যন্ত বাড়তে পারে (~৮৩০টা)। প্রতিটা query netstats service-এ binder IPC + service-এর ভেতরে bucket aggregation — সস্তা নয়, বিশেষ করে HiOS-এর মতো ভারী ROM-এ (estimate: প্রতি query কয়েক ms থেকে কয়েক দশ ms; ৯০টায় সহজেই সেকেন্ড-মাপের background কাজ)।
  - তার চেয়েও ভারী: `appsWindow` প্রতি UID-র জন্য `Engine.appName` ডাকে (`NetstatsSource:69`), যা ডাকে `getPackagesForUid` + `getApplicationInfo` + `getApplicationLabel` — **৩টা PackageManager IPC প্রতি UID, প্রতি window-তে**। চারটা window (pack-mobile, pack-wifi, today-mobile, today-wifi) একই UID বারবার resolve করে, কোনো memoization নেই (`Store.uidToPkg`/`pkgToName` প্রতিবার নতুন lambda, ভেতরে cache নেই)। প্রতি window-তে ~১৫০ UID ধরলে এক collect-এ ~১,৮০০ PM IPC (estimate)। Dumpsys path-এও একই: `Engine.bucketsToRaw`-এর `appsOf` ৪ বার (`Engine:450–454, 470–473`)।
  - Collect background thread-এ চলে (`MainActivity:197 thread { Store.collect }`) — তাই সরাসরি main thread block হয় না। Lag আসে পরোক্ষভাবে: CPU/binder/PM contention, অনেকক্ষণ ধরে spinner (`CircularProgressIndicator` + PullToRefresh), আর শেষে snapshot বদলে পুরো screen recompose + ring animation (finding 6, 9)।
  - অতিরিক্ত: প্রতি collect-এ পুরো ledger আবার serialize করে file write (`Store:251` → `LedgerStore:160–173`), যার মধ্যে ৪টা app তালিকার সব line; `mergeAppsMax` ৪টা তালিকা sort করে (`Engine:522–537`)। এগুলো ছোট, কিন্তু query/IPC-র সঙ্গে যোগ হয়।
- **Fix প্রস্তাব (correctness না ভেঙে, ধাপে ধাপে):**
  - **UID→pkg/name এক collect-এ একবারই resolve করো:** `HashMap<Int, Pair<String,String>>` memo, ৪ window + dumpsys সবাই সেটা ব্যবহার করবে। আরও ভালো: process-level cache TTL সহ (app install/uninstall-এ বদলাতে পারে, তাই session-এর বেশি নয়)। এতে PM IPC ~৪ ভাগের ১ ভাগ।
  - **Past complete day প্রতি collect-এ আবার query কোরো না:** ledger-ই source of truth এবং monotonic — পূর্ণ হয়ে যাওয়া দিনের মান reconcile-এ এমনিতেই প্রায় কখনো বদলায় না। স্বাভাবিক collect-এ শুধু আজ (hourly সহ) + pack device total + pack/today app window query করো; পুরো backfill শুধু প্রথম collect / manual refresh / দিনে একবার। এতে query ৯০ → ~৩০। ⚠️ এটা data-semantics ছোঁয় — `V3-ENGINE.md`-র reconcile নিয়ম আর STALE_SOURCE detection-এর সঙ্গে মিলিয়ে test সহ করতে হবে, অন্ধভাবে নয়।
  - বিকল্প/পরিপূরক: `queryDetailsForDevice` একবার ডেকে bucket-গুলো নিজে দিন/ঘণ্টায় ভাগ করা (dumpsys path-এর `bucketsToRaw`-এর মতো)। Bucket duration/semantics আলাদা হতে পারে — আলাদা করে যাচাই লাগবে।
  - Hourly ২৪ query-র বদলে একটা details query দিয়ে ঘণ্টা ভাগ করা যায় কিনা যাচাই করো।

### 3. [High] Collect কতবার চলে — প্রতি onResume-এ, freshness gate নেই

- **জায়গা:** `MainActivity:166–169` (`onResume → resumeCallback`), `:209–213` (`LaunchedEffect(Unit){refresh()}` + resumeCallback বসানো), `:194–207` (`refresh()`), `Store:181–192` (in-flight guard শুধু)।
- **Mechanism:**
  - App খুললে: `LaunchedEffect` থেকে ১ বার collect। তারপর **প্রতিবার** activity resume হলেই আবার পুরো collect: Usage Access settings থেকে ফেরা, app-details settings থেকে ফেরা, share sheet বাতিল, widget pin dialog, notification permission dialog, recents থেকে ফিরে আসা — সবকটাতেই। `Store.collect`-এ শুধু "একসঙ্গে দুটো চলবে না" guard আছে (`AtomicBoolean`, `Store:156, 184`); "শেষ collect কতক্ষণ আগে" এমন কোনো gate নেই। অথচ ledger-এ `lastCollectMs` আছেই।
  - `refresh()`-এর guard-ও ফাঁকা: `if (loading && !firstLoad) return` (`:195`) — প্রথম load চলাকালীন দ্বিতীয় refresh ঢুকে যায় (যেমন প্রথমবার notification permission dialog থেকে resume)। তখন দ্বিতীয় thread `collect`-এ ঢুকে atomic guard-এ আটকে `loadSnapshot()` করে error snapshot ("হিসাব ইতিমধ্যে update হচ্ছে…") post করে, `loading=false; firstLoad=false` করে দেয় (`:203–205`) — আসল collect শেষ হওয়ার আগেই spinner বন্ধ + পুরো UI একবার recompose, তারপর আসল snapshot এলে আবার recompose + ring animate। প্রথম চালুতে এটা চোখে পড়ার মতো ঝাঁকুনি।
  - Tab switch-এ collect চলে **না** (ভালো) — tab lag-এর কারণ finding 1/4/6।
  - Background: widget update প্রতি ৩০ মিনিটে (`widget_info.xml updatePeriodMillis=1800000` → `Widget:18–20` thread collect), ৬ ঘণ্টার alarm (`Store:327–339`), boot-এ collect (`Widget:69–80`)। এগুলো UI lag নয়, battery/CPU খরচ; তবে app খোলা থাকলে widget collect-এর snapshot save → `updateWidgets` (`Store:261, 341–345`) চলতে থাকে।
- **Fix প্রস্তাব:**
  - Resume-collect-এ freshness gate: শেষ সফল collect < ৫–১০ মিনিট আগে হলে resume-এ collect নয় (manual/pull refresh সবসময় force)। Permission বদলে ফিরলে যাতে ধরা পড়ে, সেজন্য `hasUsageAccess` বদলেছে কিনা check করে gate ভাঙা যায়।
  - Single-flight ঠিকমতো: collect চলাকালীন দ্বিতীয় refresh এলে নতুন thread/error snapshot নয় — চলমানটার ফলই ব্যবহার করো (বা নীরবে ignore)।
  - `refresh()` guard সরল করো: `if (loading) return` + force flag আলাদা।

### 4. [High] Tab switch: AnimatedContent নতুন tab-টাকেই দুইবার compose করে

- **জায়গা:** `MainActivity:315–353`।
- **Mechanism:** `content` lambda ভেতরে `when (tab)` — অর্থাৎ current state পড়ে, AnimatedContent-এর দেওয়া target state নয়। `AnimatedContent(targetState = tab) { content() }` — transition চলাকালীন entering আর exiting দুটো slot-ই **নতুন** tab compose করে। ফলে (ক) পুরনো tab আসলে দেখাই যায় না (visual bug-ও বটে), (খ) সবচেয়ে ভারী tab (Apps: সব row + সব icon, finding 1) একই frame-এ **দুবার** compose/measure/layout হয়, fade+slide graphics layer সহ ২২০ms ধরে। Tab switch-এর ঝাঁকুনির সরাসরি কারণ।
- **Fix প্রস্তাব:** `AnimatedContent(targetState = tab) { target -> when (target) { ... } }` — অথবা আরও ভালো, tab switch instant করে দাও / শুধু ছোট fade রাখো (Prime-এর nav-instant পছন্দের সঙ্গেও মেলে)। যেটাই হোক, দুইবার compose বন্ধ হবে।

### 5. [High] Startup path: প্রথম composition-এই main thread-এ file IO + parse + হিসাব

- **জায়গা:** `MainActivity:178` `remember { mutableStateOf(Store.loadSnapshot(ctx)) }`; `Store:159–174`; `LedgerStore:144–158` (`f.readText()` + `LedgerFormat.parse`)।
- **Mechanism:** প্রথম frame-এর আগেই main thread-এ: SharedPreferences প্রথম load (disk থেকে XML parse), ledger file পুরো পড়া + TSV parse (দিন + ৪টা app তালিকা মিলিয়ে শত শত line, প্রতি line-এ `split("\t")`, `LocalDate.parse`, hourly split), `Engine.summarize` (perDay loop, প্রতি দিনে `coverageOf`-এর zone conversion, একাধিক `sumOf`), `Plan.compute`, `hasUsageAccess` AppOps IPC (`Store:171`)। তার ওপর Home-এর প্রথম composition + drawer-এর composition (finding 13) + top-3 icon load। Ledger বড় হলে (app তালিকা বাড়লে) startup freeze বাড়বে।
  - একই ভুল আরও তিন জায়গায় click handler / main post-এ: digit language বদলালে `MainActivity:2668`, reset-all-এর পর `:2945`, archive switch-এ `:3274` — সব `Store.loadSnapshot(ctx)` main thread-এ।
  - `onCreate`-এ আরও: permission check + `requestPermissions` (`:157–162`), `Store.schedulePeriodic` AlarmManager IPC (`:163`) — ছোট, কিন্তু প্রতি cold start-এ।
- **Fix প্রস্তাব:** প্রথম paint-এর জন্য হয় (ক) cache করা prefs মান দিয়ে হালকা placeholder snapshot, নয় (খ) `snapshot = null` + skeleton, আর `loadSnapshot` background thread-এ করে post। বাকি তিন জায়গাতেও একই। (Skeleton ইতিমধ্যে আছে, `:656–683`, শুধু ledger না থাকলে দেখায় — শর্তটা বাড়ানো যায়।)

### 6. [High] Recomposition storm: unstable state সবার ওপরে, derivedStateOf একটাও নেই

- **জায়গা:** `MainActivity:176–362` (AppRoot), `Engine:153–199` (Summary), `Store:27–35` (Snapshot)।
- **Mechanism:**
  - `snapshot`, `loading`, `tab`, `showSettings` সব AppRoot-এ। `Snapshot`/`Summary`-তে `List` field থাকায় Compose-এর চোখে **unstable** (`@Immutable` নেই, ImmutableList নেই) — তাই `HomeTab/DaysTab/AppsTab/PackTab/TopBar/AppDrawer` কোনোটাই skippable নয়। AppRoot-এর যেকোনো state বদল (loading on/off, tab, snapshot) মানেই দৃশ্যমান পুরো tab + top bar + drawer + bottom bar recompose।
  - পুরো codebase-এ `derivedStateOf` **০ বার**; `remember` আছে ৩৪ বার কিন্তু derived data (filtered list, insights, chart values) কোথাও remember করা নয় (finding 7, 12)।
  - Lambda parameter-গুলো (`onRefresh = { refresh() }` ইত্যাদি, `:262–264, 307–310, 319–323`) প্রতি recompose-এ নতুন object — এগুলোও skipping আটকায়।
  - `appColorScheme(dark)` প্রতি AppRoot recompose-এ নতুন ColorScheme বানায় (`:223`, সংজ্ঞা `:107–139`); `tabs` list-ও (`:249–254`)। ColorScheme-এর equals থাকায় হয়তো পুরো theme invalidate হয় না, তবু অকারণ allocation।
- **Fix প্রস্তাব:** `Summary`/`Snapshot`-এ `@Immutable` (ভেতরের list সত্যিই বদলায় না — collect নতুন object বানায়, তাই নিরাপদ) অথবা ImmutableList; lambda-গুলো `remember`-এ স্থির করা; `appColorScheme`/`tabs` remember বা top-level val; loading state-টা শুধু যেখানে লাগে (TopBar spinner, PullToRefresh) সেখানে পড়া — সম্ভব হলে state object পাঠিয়ে read-টা leaf-এ নামানো।

### 7. [High] AppsTab: derived list প্রতি recompose-এ নতুন করে; search-এর প্রতি keystroke-এ সব row

- **জায়গা:** `MainActivity:1702–1765` (`baseApps` merge `:1712–1732`, `filtered` `:1744–1762`, `maxApp` `:1763`), search field `:1776–1797`, row ডাক `:1892–1893`।
- **Mechanism:**
  - `query/network/scopeToday/filter/sort/selected/sortMenu` সব AppsTab-এর মাথায় state। যেকোনো একটা বদলালেই (প্রতি keystroke!) পুরো AppsTab recompose: "মোট" mode-এ দুই তালিকা merge+sort, তারপর filter ×২ (নামে `contains(ignoreCase)` + sort-এ প্রতি app-এর `name.lowercase()` নতুন string), sort, `maxOf`, header-এ `baseApps.sumOf` (`:1862`) — কিছুই `remember`-এ নেই।
  - `AppRow(app, maxApp, grandTotal) { selected = app }` — trailing lambda প্রতি row-তে নতুন, তাই AppRow skippable নয়: keystroke-এ **সব** row recompose (icon bitmap remember-এ বাঁচে, কিন্তু row-র Text/Modifier/layout সব আবার; প্রতিটা row-তে ৩–৪টা `Fmt.bytes` = String.format, finding 11)। Finding 1-এর single-item কাঠামোর সঙ্গে মিলে search typing-এ সরাসরি lag।
- **Fix প্রস্তাব:** `val filtered = remember(baseApps, query, filter, sort) { ... }` (baseApps-এর জন্যও remember); search field আলাদা composable-এ যাতে keystroke list header/chip recompose না করে; AppRow-তে স্থির callback (`onClick: (AppUsage) -> Unit` remember করা, row ভেতরে `clickable { onClick(app) }`); finding 1-এর `items(key=uid)` হলে শুধু দৃশ্যমান row-ই recompose হবে।

### 8. [Medium] Days tab: সব দিনের row এক item-এ + formatter allocation

- **জায়গা:** `MainActivity:1525–1588` (বিশেষ করে `:1530 s.perDay.reversed().forEach`), `dateLabel` `:579–585`, inline formatter `:1560`।
- **Mechanism:** Apps-এর মতোই দিনের তালিকা এক item-এর ভেতরে সব row compose করে (pack ৩০ দিনে ৩০ row — Apps-এর চেয়ে কম, কিন্তু লম্বা pack-এ ৩৬৬ পর্যন্ত)। প্রতি row-তে `dateLabel()` নতুন `DateTimeFormatter.ofPattern(...)` বানায় (locale data সহ ভারী object) + আরেকটা inline `"EEE"` formatter — প্রতি recompose-এ ৬০+ formatter। Heatmap-এও ৭ বার dateLabel (`:1639, 1650`)। TopBar-এও প্রতি recompose-এ dateLabel+timeLabel (`:409–411`)।
- **Fix প্রস্তাব:** দিনের row `items(perDayReversed, key = { it.date })`; formatter-গুলো top-level `val` constant (DateTimeFormatter thread-safe)।

### 9. [Medium] Ring animation composition phase-এ পড়া — প্রতি frame পুরো UsageRing recompose

- **জায়গা:** `MainActivity:1026–1095`, বিশেষ করে `:1028 val animated by animateFloatAsState(...)`।
- **Mechanism:** `by` delegate দিয়ে মানটা composition-এ পড়া হচ্ছে, Canvas draw lambda-র ভেতরে (`:1049–1050`) ব্যবহার হলেও read-টা composition scope-এ register হয়। ফলে ৭০০ms animation-এর প্রতি frame-এ (৬০Hz-এ ~৪২, ১২০Hz-এ ~৮৪ frame) পুরো UsageRing recompose: মাঝখানের ৩টা Text (`Fmt.bytes`, `Fmt.pct` String.format সহ), tick হিসাব, সব। Animation চলে যখন collect শেষে target বদলায় — ঠিক তখনই যখন বাকি screen-ও recompose হচ্ছে (finding 6), ফলে ঝাঁকুনি জমে। একই pattern Skeleton-এ (`:664–673` alpha composition-এ পড়া, ৯০০ms tween অনবরত) — ছোট বলে কম ক্ষতি।
  - নোট: tab-এ ফিরে এলে ring আবার animate হয় না (animateFloatAsState প্রথম composition-এ target থেকেই শুরু করে) — এটা ঠিক আছে।
- **Fix প্রস্তাব:** `val animated = animateFloatAsState(...)` state object রেখে `animated.value` শুধু Canvas draw lambda-র ভেতরে পড়ো — তখন প্রতি frame শুধু redraw, recompose নয়। Skeleton-এ `Modifier.graphicsLayer { alpha = ... }`।

### 10. [Medium] BarChart scrub: Canvas সস্তা, কিন্তু state পড়া জায়গায় পুরো chart recompose

- **জায়গা:** `MainActivity:1271–1422`।
- **Mechanism:**
  - Canvas draw নিজে সস্তা: ১৪/২৪টা round rect + line — এটা lag-এর কারণ নয়। Heatmap-ও (`:1615–1698`) ৪২টা Box, সস্তা।
  - সমস্যা state-এর জায়গায়: `selected` (`:1281`) পড়া হয় tooltip Box-এ (`:1291`), label row-তে (`:1406`) আর Canvas-এ — drag scrub-এ index বদলালেই পুরো BarChart recompose: ২৪টা label Box/Text, tooltip, peak হিসাব (`:1311 maxByOrNull`)। সঙ্গে প্রতি index-এ haptic (`:1327, 1340`)।
  - ছোট অপচয়: draw loop-এর ভেতরে প্রতি bar-এ `values.maxOrNull()` আবার হিসাব (`:1371`, O(n²) হলেও n=24 বলে তুচ্ছ); missing bar-এর জন্য প্রতি draw-তে নতুন `PathEffect.dashPathEffect` (`:1360, 1391`); `values`/`labels` list parent থেকে প্রতি recompose-এ নতুন (`:895–896, 1448–1451`) — equals একই হলে remember/pointerInput reset হয় না, কিন্তু allocation হয় আর BarChart unstable parameter-এর কারণে skippable নয়।
  - দুটো আলাদা `pointerInput(values)` (tap + drag, `:1321, 1332`) — একটায় মেলানো যায়, বড় বিষয় নয়।
- **Fix প্রস্তাব:** tooltip/label-এর selected-read আলাদা ছোট composable-এ নামাও বা label রঙ draw phase-এ; `peak`/`maxV` `remember(values)`; PathEffect `drawWithCache`-এ; parent-এ values/labels remember। অগ্রাধিকার কম — scrub lag মূলত finding 6-এর cascade থেকে আসে।

### 11. [Medium] Format/allocation গরম পথে: String.format, tnum, bn

- **জায়গা:** `Engine:842–866` (Fmt), `MainActivity:149–151` (tnum)।
- **Mechanism:** `Fmt.bytes/pct/num` প্রতিবার `String.format(Locale.US, pattern, v)` — pattern parse সহ Java-র সবচেয়ে ধীর format পথগুলোর একটা। Apps-এর ২০০ row recompose হলে একবারে ~৮০০ String.format + প্রতিটার ওপর `Fmt.bn` buildString। `tnum(...)` প্রতি StatCell/Text-এ নতুন TextStyle। এগুলো এককভাবে ছোট, কিন্তু finding 1/6/7-এর recompose বিস্ফোরণের গুণক হিসেবে কাজ করে।
- **Fix প্রস্তাব:** Fmt-এর জন্য হাতে লেখা formatter বা ThreadLocal DecimalFormat cache; tnum-এর ব্যবহৃত size/weight combo-গুলো constant val। Recompose কমালে (finding 1/6/7) এটার চাপ এমনিতেই কমবে — তাই ক্রমে পরে।

### 12. [Low–Medium] Home composition-এর ভেতরে হিসাব ও IPC

- **জায়গা:** `MainActivity:778–780` (`checkSelfPermission` composition-এ), `:893–902` (hourly values/labels list), `:910–917` (`Plan.insightText`, `Insights.appInsights` — সব app filter/map/sort, `Plan:226–253`), `:765–772` alert হিসাব।
- **Mechanism:** Home recompose মানেই insights আবার হিসাব (app সংখ্যার সমানুপাতিক), chart list নতুন, permission IPC। এককভাবে ছোট, cascade-এর সঙ্গে যোগ হয়।
- **Fix প্রস্তাব:** `remember(snapshot)` দিয়ে insights/values/labels; permission check snapshot/collect-এর সময় করে রাখা।

### 13. [Low] Drawer সবসময় composed; ছোট allocation

- **জায়গা:** `MainActivity:226–248, 437–532`।
- **Mechanism:** Material3 `ModalNavigationDrawer`-এর drawerContent বন্ধ অবস্থাতেও composition-এ থাকে — অর্থাৎ startup-এই AppDrawer compose হয়, নিজের app icon main thread-এ লোড হয় (`:454`), আর snapshot/loading বদলালে drawer-ও recompose হয়। বড় নয়, কিন্তু startup-এর বোঝা।
- **Fix প্রস্তাব:** icon cache (finding 1) হলে এটা তুচ্ছ হয়ে যাবে; চাইলে drawer content প্রথম খোলার পর থেকে compose করা যায়।

### 14. [Medium, শুধু root/dumpsys path] Parse-এ Regex compile প্রতি line-এ

- **জায়গা:** `Engine:212–218` (`identNetwork`), `:220–224` (`identSrc`), `:226–239` (`sectionOf`), `:241–300` (`parseNetstats`), `:302–327` (`collectDump`)।
- **Mechanism:** Usage access থাকলে auto mode-এ এই path চলেই না (`Store:218–224`)। কিন্তু permission না থাকলে বা sourceMode=Root হলে প্রতি collect-এ: `su -c dumpsys netstats detail` (সেকেন্ড-মাপের, timeout ৬০s), MB-মাপের text, তারপর parse-এ প্রতি ident line-এ **৩টা নতুন Regex compile** (`identNetwork`-এর ভেতরে literal `Regex(...)`), প্রতি ident-এ MD5 + আরেকটা Regex, আর `sectionOf` প্রতি line-এ পুরো line-এর `lowercase()` copy। হাজার হাজার line-এ এটা background thread-এ হলেও CPU-ভারী, spinner লম্বা করে।
- **Fix প্রস্তাব:** Regex-গুলো top-level val-এ তোলা (বাকিগুলো ইতিমধ্যে আছে, `:201–206`); `sectionOf`-এ `startsWith(..., ignoreCase = true)` দিয়ে lowercase copy এড়ানো; সম্ভব হলে stream parse।

### 15. [Low] Ledger IO প্রতি collect-এ পুরোটা; archive list-এ সব parse

- **জায়গা:** `LedgerStore:144–185`, `Store:196, 251`, `MainActivity:3238–3245` (ArchiveCard)।
- **Mechanism:** প্রতি collect-এ ledger পুরো read+parse (শুরুতে) আর পুরো serialize+write (শেষে) — app তালিকা বাড়লে line বাড়ে, তবে আকার এখনো ছোট (শত শত line)। Settings খুললে ArchiveCard সব ledger file পুরো parse করে শুধু নাম/মোট দেখানোর জন্য (background thread-এ, ঠিক আছে)। `loadSnapshot`-এর main-thread ব্যবহারটাই আসল সমস্যা (finding 5), IO নিজে নয়।
- **Fix প্রস্তাব:** এখনই দরকার নেই; collect কমলে (finding 3) এটাও কমবে।

### 16. [Low] Widget/alarm/thread ছোটখাটো

- **জায়গা:** `Widget:15–21, 24–65`, `Store:327–345`, `MainActivity:163, 197`।
- **Mechanism:** Widget `onUpdate` main thread-এ prefs পড়ে RemoteViews বানায় — ছোট। কিন্তু প্রতি widget update (৩০ মিনিট) পেছনে পুরো collect (finding 2-এর খরচ) + collect শেষে আবার `updateWidgets`। `schedulePeriodic` প্রতি `onCreate`-এ alarm reset করে। সব জায়গায় raw `thread {}` + `Handler(Looper.getMainLooper())` — thread বানানোর খরচ ছোট, কিন্তু single-flight/cancellation নেই বলেই finding 3-এর দ্বিতীয় thread সমস্যা।
- **Fix প্রস্তাব:** widget collect-এও freshness gate (finding 3-এর একই gate); একটা shared executor/coroutine scope।

---

## যা সমস্যা নয় (যাচাই করে বাদ দেওয়া)

- **Canvas draw (ring/bar/heatmap):** প্রতি frame-এ ২৪ bar / ২ arc / ৪২ box — আধুনিক ফোনে তুচ্ছ। Lag draw-তে নয়, recompose আর composition-এর পরিমাণে।
- **Engine/Plan math:** `summarize/reconcile/compute` সব O(দিন + app), ছোট constant — collect-এর খরচের তুলনায় নগণ্য। `completeSum`-এর linear search (`Engine:749–758`) ১৪ × দিন — তুচ্ছ।
- **Build type:** delivered APK `optimized` variant — R8 minify + shrink + `isDebuggable=false` (`app/build.gradle.kts:42–54`), debug build নয়। তবে app-নির্দিষ্ট Baseline Profile নেই (শুধু library-র default profile APK-তে আছে) — startup-এর জন্য পরে যোগ করা যায়, অগ্রাধিকার কম।
- **Collect/export/import/calibration/archive** background thread-এই চলে — main thread block করে না (ব্যতিক্রম finding 5-এর loadSnapshot গুলো)।
- **Tab switch-এ collect চলে না** — tab lag পুরোপুরি composition/animation/icon-এর।

## v3.1-এর জন্য প্রস্তাবিত ক্রম (কম ঝুঁকি → বেশি লাভ আগে)

1. **AnimatedContent ঠিক করো** (finding 4) — কয়েক line, tab switch-এর দ্বিগুণ compose বন্ধ।
2. **Apps `items(key=uid)` + icon cache/async** (finding 1) — সবচেয়ে বড় লাভ।
3. **Collect freshness gate + single-flight ঠিক করা** (finding 3) — resume-ঝাঁকুনি আর অকারণ collect বন্ধ।
4. **UID resolve memoization** (finding 2-এর PM অংশ) — semantics ছোঁয় না, নিরাপদ।
5. **Startup loadSnapshot background-এ** (finding 5) + বাকি তিন জায়গা।
6. **`@Immutable` + remember derived list + স্থির lambda** (finding 6, 7, 12)।
7. **Ring/skeleton animation draw phase-এ** (finding 9); Days `items()` + formatter constant (finding 8, 11)।
8. **Past-day query বাদ দেওয়া / details query** (finding 2-এর query অংশ) — সবচেয়ে বেশি সাশ্রয় কিন্তু data-semantics ছোঁয়; engine test সহ আলাদা ধাপে, V3-ENGINE spec মিলিয়ে।
9. Dumpsys regex hoist (finding 14) — root path ব্যবহার হলে।

## যাচাইয়ের প্রস্তাব (fix-এর পর, device-এ)

- Collect-এর সময় log করো (query সংখ্যা + ms) — আগে/পরে তুলনা; pack-এর দিন বাড়লে সময় বাড়ছে কিনা দেখো।
- Apps tab প্রথম খোলা, tab ফিরে আসা, search typing — frame drop চোখে + সম্ভব হলে `adb shell dumpsys gfxinfo com.primemonir.datatracker`।
- Cold start সময়: icon tap → প্রথম frame, ledger থাকা অবস্থায়।
- Resume পরীক্ষা: recents থেকে ফিরলে spinner/collect হচ্ছে কিনা (gate-এর পর হওয়ার কথা নয়, ৫–১০ মিনিটের মধ্যে)।

*এই audit-এ কোনো code বদলানো হয়নি।*
