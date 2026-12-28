# Prime Data Tracker v3.0.0 — Data Engine Spec

> Stream: হিসাব/engine। এই doc-ই v3 engine-এর একমাত্র সত্য (single source of truth)।
> UI নিজে কোনো formula বানাবে না — সব হিসাব এই spec-এর pure function থেকে আসবে।
> বর্তমান code (v2.0.0) পড়ে audit করা হয়েছে; এই spec-এ কোনো code change করা হয়নি।

## 0. Pack context (default config)

| বিষয় | মান |
|---|---|
| Pack | Robi ৳219, 50 GB FUP |
| শুরু | 2026-12-26 21:42 Asia/Dhaka (`startMs = 1798299720000`) |
| মেয়াদ শেষ | 2027-01-25 21:42 Asia/Dhaka (`expiryMs = 1800891720000`) |
| মোট মেয়াদ | ঠিক ৩০.০ দিন |
| একক | 1 GB = 1e9 byte (v2-এর মতোই; operator-এর internal গণনা ভিন্ন হলে §9.4 manual calibration দিয়ে মেলাতে হবে) |
| Timezone | সব দিন/ঘণ্টা হিসাব `Asia/Dhaka` fixed — device timezone নয় (§9.1) |

**OTT honest note (UI-তে সবসময় দেখাতে হবে):** pack-এ WhatsApp/Messenger/imo unlimited থাকলে
operator সেই অংশ FUP গণনা থেকে বাদ দিতে পারে, কিন্তু Android netstats তা বাদ দেয় না।
তাই app-এর "খরচ" operator-এর FUP খরচের চেয়ে বেশি হতে পারে, "বাকি" কম দেখাতে পারে —
অর্থাৎ হিসাবটা pessimistic (নিরাপদ দিকের ভুল)। §6.7-এ optional OTT-বাদ estimate আছে,
default OFF, চালু করলেও দুটো সংখ্যাই দেখাতে হবে, কখনো শুধু estimate নয়।

---

## 1. বর্তমান code audit — বাগ কোথায়

পড়া file: `Engine.kt` (360 line), `Store.kt`, `MainActivity.kt`, `Widget.kt`,
`AndroidManifest.xml`, `app/build.gradle.kts`, `gradle/libs.versions.toml`, `EngineTest.kt`।

### 1.1 জানা বাগ: 26–27 Dec-এর data হারানো

লক্ষণ: 27 Dec মোট ছিল 3.71 GB, 28 Dec মোট 2.46 GB — শুধু আজকেরটা। অর্থাৎ pack total
একদিনে **কমে** গেছে, যা বাস্তবে অসম্ভব।

Root cause-এর শ্রেণি (exact trigger device ছাড়া প্রমাণ করা যাবে না, কিন্তু code-এ
সুরক্ষা নেই বলেই লক্ষণটা সম্ভব হয়েছে):

1. **কোনো persistent daily record নেই।** প্রতিটি collect-এ হিসাব শূন্য থেকে
   `su -c dumpsys netstats detail` parse করে বানানো হয় (`Engine.collectDump` +
   `parseNetstats`)। Android netstats history চিরস্থায়ী নয় — bucket aging/merge,
   history rotation/prune, reboot, ident (subscriberId/metered) বদল, বা dump format-এর
   সামান্য বদলেই পুরনো bucket হারাতে বা filter-এ বাদ পড়তে পারে
   (`isMobileIdent`: subscriberId না থাকলে ও `type=0` না হলে বাদ;
   `isMeteredIdent == false` হলে বাদ)। তখন total নীরবে কমে যায়।
2. **Monotonic guard নেই।** আগের total-এর সঙ্গে তুলনা করে "কমে গেলে সতর্ক হও"
   এমন কোনো check নেই। `Store.saveCache` শুধু `cache_total` (Float!) overwrite করে —
   হারানো মানটাও সেখান থেকে মুছে যায়, ফেরত আনার পথ থাকে না।
3. **Float cache:** `cache_total`/`cache_today` Float (32-bit)। 50 GB-এর কাছে
   Float-এর ধাপ ~4 KB — বড় ভুল নয়, কিন্তু byte হিসাব Long হওয়া উচিত (§2.3)।

**v3 fix-এর মূলনীতি:** নিজের persistent daily ledger-ই source of truth (§4);
netstats শুধু নতুন data আনার উৎস। Ledger-এর কোনো দিনের মান কখনো নীরবে কমবে না।

### 1.2 জানা বাগ: গড়/projection ভুল optimistic

`Engine.compute`: `avgPerDay = total / elapsedDays`। Total হারালে (1.1) গড়ও
আনুপাতিকভাবে কমে যায় — 28 Dec-এ আসল গড় যেখানে ~3.09 GB/দিন হওয়ার কথা
(§6.8 worked example), app দেখিয়েছে ~1.23 GB/দিন। Projection
(`MainActivity.HomeTab`: `remaining / avgPerDay`) সেই ভুল গড় দিয়েই — তাই
"অনেক দিন চলবে" ধরনের optimistic মিথ্যা। এছাড়া:

- গড়ে আজকের আংশিক দিন মেশানো: দিনের শুরুতে গড় কম, শেষে বেশি — অস্থির।
- Projection একটাই সংখ্যা, কোনো range/confidence-এর ভিত্তি দুর্বল
  (`fullDaysOfData` গোনা হয় `perDayMap`-এর key দিয়ে — data হারালে সেটাও কমে)।
- `weekNow` = আজসহ শেষ ৭ দিন (আজ আংশিক) বনাম `weekPrev` = পূর্ণ ৭ দিন —
  তুলনাটা পক্ষপাতদুষ্ট (bias আজকের আংশিক দিনের দিকে)।

### 1.3 জানা বাগ: আজ বাজেট ছাড়ালেও "নিরাপদ"

`HomeTab` Smart insight ও `PaceBar` status ঠিক করে **শুধু** `avgPerDay > safePerDay`
দিয়ে। আজকের খরচ বাজেটের কত গুণ, তা status-এ ঢোকেই না। 28 Dec: আজ 2.46 GB,
নিরাপদ বাজেট ~1.57–1.70 GB/দিন — আজই বাজেটের ~1.5 গুণ খরচ, অথচ ভুল-কম গড়
(1.23) বাজেটের নিচে বলে app বলেছে "Pack ঠিক পথে আছে — গড় খরচ নিরাপদ বাজেটের মধ্যে।"
§6.4-এ status হবে সব signal-এর worst-case, আজ বাজেট ছাড়ালে কখনো SAFE নয়।

### 1.4 অন্যান্য ঘাটতি (v3-তে ঠিক হবে)

| # | ঘাটতি | কোথায় |
|---|---|---|
| A | WiFi হিসাব একদম নেই (filter-এ বাদ) — mobile+WiFi আলাদা ও মোট চাই | `parseNetstats` |
| B | Root (`su`) ছাড়া হিসাব হয় না; background collect-এ su prompt/fail ঝুঁকি | `collectDump` |
| C | `ZoneId.systemDefault()` — device timezone বদলালে দিনের সীমানা বদলে যায় | `compute`, `PackTab` |
| D | App-wise শুধু pack-total; আজকের app-wise নেই; unattributed দেখানো হয় না UI-তে | `Summary.apps` |
| E | Hourly শুধু আজ, ২-ঘণ্টা slot; pattern (কোন ঘণ্টায় সাধারণত বেশি) নেই | `hourlyToday` |
| F | Export শুধু text share; CSV/JSON নেই; import নেই | `PackTab` share |
| G | Alert শুধু warn/danger/limit GB; আজ-বাজেট/pace/stale alert নেই | `Store.notifyIfNeeded` |
| H | Pack edit-এ start বদলালে পুরনো হিসাবের কী হবে অনির্ধারিত; reset নেই | `PackTab`, `saveConfig` |
| I | `safeDailyBudget` formula `Calc`-এ থাকলেও UI নিজে আবার বানায় (duplicate) | `HomeTab` line ~284 |
| J | Bucket prorate-এ Double জমে; rounding/conservation নিয়ম নেই | `compute` |

---

## 2. Architecture ও নিয়ম

### 2.1 Layer

```
NetstatsSource   (impure, Android)  NetworkStatsManager query → RawWindow/RawBucket
DumpsysSource    (impure, fallback) su dumpsys parse (v2 parser, WiFi সহ বাড়ানো)
LedgerStore      (impure, file IO)  daily record পড়া/লেখা (atomic)
Engine           (pure)             merge/reconcile/aggregate — §4, §5
Plan             (pure)             budget/pace/projection/insight — §6
Alerts           (pure decision)    কোন alert এখন যাবে — §7; পাঠানো Store-এর কাজ
Export           (pure)             CSV/JSON string বানানো/parse — §8
Store            (impure)           collect orchestration, prefs, notification, alarm
UI               (Compose)          শুধু display; formula নয়
```

### 2.2 Pure function নিয়ম

- Engine/Plan/Alerts/Export-এর কোনো function Android API, file, clock ছোঁবে না।
  `nowMs: Long` ও `zone: ZoneId` parameter হিসেবে আসবে (default `Asia/Dhaka`)।
- সব pure function JVM unit test-যোগ্য (বর্তমান `EngineTest` ধাঁচে, JUnit 4)।
- UI-তে duplicate formula নিষেধ (ঘাটতি I): `HomeTab`-এর নিজস্ব `daysLeft/safePerDay`
  হিসাব মুছে `Plan` থেকে নিতে হবে।

### 2.3 সংখ্যার ধরন

- Byte সবসময় `Long` (storage, ledger, summary)। `Double` শুধু ratio/rate/projection-এ।
- Prorate করা ভগ্নাংশ byte: প্রতি segment `round()`; conservation — segment-গুলোর
  যোগ মূল bucket-এর সমান রাখতে অবশিষ্ট (residual) সবচেয়ে বড় segment-এ যোগ হবে।
- Rounding শুধু display-তে (`Fmt`, Locale.US — v2 নিয়ম বহাল)।

### 2.4 নতুন dependency: শূন্য

বর্তমান dependencies: coroutines, core-ktx, activity-compose, Compose BOM
(ui/material3/icons-core), lifecycle-runtime-ktx, JUnit (test)। Offline local-maven-এ
`androidx.work` **নেই** (যাচাই করা), DataStore catalog-এ আছে কিন্তু app-এ যোগ করা নেই।
v3 engine-এর জন্য কোনো নতুন dependency লাগবে না:

- NetworkStatsManager/AppOpsManager/AlarmManager/Notification — Android framework।
- JSON export/import — হাতে লেখা pure writer/parser (§8.2), যাতে JVM test-এ চলে
  (Android-এর `org.json` unit test-এ stub; catalog-এর org-json test dep হিসেবে
  যোগ করা যায়, কিন্তু দরকার নেই)।
- FileProvider — `androidx.core` (core-ktx দিয়ে ইতিমধ্যে আছে)।
- Ledger file format — নিজস্ব line format (§4.2), কোনো library নয়।

---

## 3. Data সংগ্রহ: mobile + WiFi, app-wise

### 3.1 Primary source: NetworkStatsManager (root লাগবে না)

`Context.getSystemService(NetworkStatsManager::class.java)` (API 23+; minSdk 26 — ঠিক আছে)।

| দরকার | API | Parameter |
|---|---|---|
| Device total (এক window) | `querySummaryForDevice(networkType, subscriberId, startMs, endMs)` → `NetworkStats.Bucket` | rx=`getRxBytes()`, tx=`getTxBytes()` |
| App-wise (এক window) | `querySummary(networkType, subscriberId, startMs, endMs)` → `NetworkStats` iterator | প্রতি bucket: `getUid()`, rx, tx, `getState()`, `getMetered()`, `getRoaming()` |
| Bucket detail (দরকার হলে) | `queryDetails(networkType, subscriberId, startMs, endMs)` | প্রতি bucket-এ `getStartTimeStamp()/getEndTimeStamp()` |

নিয়ম:

1. `networkType`: mobile = `ConnectivityManager.TYPE_MOBILE` (0),
   WiFi = `ConnectivityManager.TYPE_WIFI` (1)। দুটো আলাদা query; মোট = mobile + WiFi।
   **Pack/FUP হিসাব শুধু mobile দিয়ে**; WiFi শুধু তথ্যের জন্য, কখনো pack total-এ নয়।
2. `subscriberId = null` সবসময়। Android 10+ (API 29)-এ non-null subscriberId দিলে
   `READ_PRIVILEGED_PHONE_STATE` ছাড়া SecurityException/খালি ফল আসে।
   পরিণতি (honest note): dual-SIM হলে সব SIM-এর mobile একসঙ্গে গোনা হবে।
   Prime-এর ক্ষেত্রে Robi-ই data SIM ধরে নেওয়া হচ্ছে; অন্য SIM-এ data চললে
   হিসাব বেশি দেখাবে — UI-র footnote-এ লিখতে হবে। (Root dumpsys fallback-এ
   subscriberId filter সম্ভব, §3.5।)
3. `querySummary`-এর bucket UID অনুযায়ী **state/metered/roaming ভাগে একাধিক**
   হতে পারে (foreground/background, metered/unmetered, roaming)। একই UID-এর
   সব bucket যোগ করতে হবে — প্রথমটা নিয়ে থামা যাবে না। Metered ভাগটা আলাদা করে
   রাখা যাবে তথ্যের জন্য, কিন্তু pack total-এ metered+unmetered দুটোই যাবে
   (operator FUP metered flag দেখে না; v2-র `metered=false` বাদ দেওয়াই
   data-হারানোর একটা সম্ভাব্য পথ ছিল — v3-তে বাদ নয়)।
4. Window সীমানায় system নিজে bucket prorate করে (NetworkStatsHistory interpolation)।
   তাই দিনভিত্তিক হিসাবের জন্য প্রতি দিনের window ধরে query করলেই সীমানা ঠিক থাকে,
   নিজে prorate করতে হয় না। শুধু dumpsys fallback-এ নিজে prorate (§3.5)।
5. Query ব্যর্থ/খালি হলে (permission নেই, history নেই) exception ছোড়া যাবে না —
   `RawResult.Empty(reason)` ফেরত যাবে, ledger-এর পুরনো হিসাবই দেখাবে (§4.4)।

### 3.2 কোন window query হবে (প্রতি collect-এ)

Collect মানে: app খোলা / pull-refresh / ৬-ঘণ্টার alarm / widget update / boot।
প্রতি collect-এ নিচের query (সবই mobile ও WiFi দুটো type-এ, মোট ~২×(দিন+ঘণ্টা) query —
প্রতিটা সস্তা, পুরো collect ১ সেকেন্ডের মধ্যে শেষ হওয়ার কথা):

| # | Window | API | কাজ |
|---|---|---|---|
| Q1 | প্রতি calendar day: pack শুরুর দিন থেকে আজ পর্যন্ত (সর্বোচ্চ pack মেয়াদ+১ দিন; সাধারণত ≤৩১) | `querySummaryForDevice` | দিনভিত্তিক device total → ledger upsert |
| Q2 | `[packStart, now]` | `querySummaryForDevice` | Cross-check total (§4.4 reconciliation) |
| Q3 | `[packStart, now]` | `querySummary` | App-wise pack total |
| Q4 | `[todayStart, now]` | `querySummary` | App-wise আজ |
| Q5 | আজকের প্রতি ঘণ্টা (অতিবাহিত ঘণ্টা পর্যন্ত, ≤২৪ window) | `querySummaryForDevice` | Hourly today |
| Q6 | `[todayStart, now]` | `querySummaryForDevice` | আজকের device total (Q1-এর শেষ দিনের সঙ্গে মিলিয়ে দেখা) |

Q1-এর পুরনো দিনগুলো প্রতিবার query করার কারণ: netstats-এ থাকলে ledger-এর সঙ্গে
মেলানো (§4.4); না থাকলে (prune হয়ে গেলে) খালি/কম আসবে — তখন ledger-ই থাকবে।
খরচ কমাতে: ledger-এ `complete=true` ও netstats-এর সঙ্গে মিলে যাওয়া দিন
৭ দিনের পুরনো হলে আর query নয় (frozen)।

### 3.3 UID handling

| UID | অর্থ | v3 আচরণ |
|---|---|---|
| `-1` (`UID_ALL`) | Device total | শুধু Q1/Q2/Q5/Q6-এ; app তালিকায় নয় |
| `-5` (`UID_TETHERING`) | Hotspot/tethering দিয়ে যাওয়া data | App তালিকায় আলাদা সারি: "Hotspot (tethering)"; pack total-এ **ঢুকবে** (SIM দিয়েই গেছে) |
| `-4` (`UID_REMOVED`) | মুছে ফেলা app-এর পুরনো data | আলাদা সারি: "মুছে ফেলা app"; pack total-এ ঢুকবে |
| `0`–`9999` | System UID (1000=Android system, 1010=WiFi, 1016=VPN, 1001=radio ইত্যাদি) | "System" group-এ; expand করলে আলাদা সারি, নাম জানা থাকলে নাম (1016 → "VPN (system)"), নইলে "System (UID n)" |
| `>= 10000` | User app | `getPackagesForUid(uid)` → প্রথম package-এর label; shared UID হলে সব package-এর নাম comma দিয়ে, icon প্রথমটার |
| Package পাওয়া যায় না | Uninstalled/অজানা | "অজানা app (UID n)" — বাদ দেওয়া যাবে না |

VPN সতর্কতা (v2-র dialog note বহাল): VPN চললে অন্য app-এর data VPN app/UID 1016-এর
নামে জমতে পারে। Dark Tunnel ব্যবহারের সময় app-wise হিসাব এই কারণে বিকৃত হতে পারে —
device total ঠিক থাকে, app ভাগটা নয়। UI note-এ থাকবে।

**Unattributed:** `unattributed = deviceTotal − Σ(app UID bucket, -5/-4 সহ)`।
`max(unattributed, 0)` আলাদা সারিতে দেখাতে হবে ("হিসাবের বাইরে / system") —
কখনো app-গুলোর মধ্যে ভাগ করে দেওয়া যাবে না (v2 নিয়ম বহাল)। ঋণাত্মক হলে
(কদাচিৎ, bucket rounding) 0 ধরে dataQuality flag বসবে (§4.5)।

### 3.4 Permission flow (PACKAGE_USAGE_STATS)

1. Manifest-এ যোগ: `<uses-permission android:name="android.permission.PACKAGE_USAGE_STATS" tools:ignore="ProtectedPermissions"/>`
   (এটা special app-access; runtime dialog-এ আসে না।)
2. Check: `AppOpsManager.checkOpNoThrow(OPSTR_GET_USAGE_STATS, Process.myUid(), packageName) == MODE_ALLOWED`।
   Permission না থাকলে query নীরবে খালি/শূন্য ফেরত দেয় — তাই query-র **আগে** check বাধ্যতামূলক,
   নইলে "০ GB খরচ" মিথ্যা দেখাবে।
3. না থাকলে: Home-এ স্পষ্ট কার্ড — "হিসাব পড়ার অনুমতি লাগবে" + বাটন →
   `Settings.ACTION_USAGE_ACCESS_SETTINGS` (সম্ভব হলে নিজের package-এর পেজ:
   `ACTION_USAGE_ACCESS_SETTINGS` + data URI `package:<pkg>` কিছু OEM-এ কাজ করে;
   না হলে সাধারণ তালিকা)। ফিরে এলে (`onResume`) আবার check + collect।
4. Permission না থাকা অবস্থায়: ledger-এ পুরনো হিসাব থাকলে সেটাই "শেষ হিসাব (তারিখসহ)"
   বলে দেখাবে; না থাকলে শূন্য নয়, "অনুমতি দিলে হিসাব আসবে" empty state।
5. Root থাকলে permission ছাড়াও dumpsys fallback চলতে পারে (§3.5) — কিন্তু
   permission চাওয়াই primary পথ; root-কে বাধ্যতামূলক করা যাবে না।
6. `POST_NOTIFICATIONS` (API 33+) flow v2-র মতোই থাকবে (§7.3)।

### 3.5 Fallback source: root dumpsys (v2 parser, বাড়ানো)

কখন: usage-access permission নেই **এবং** root available; অথবা user setting-এ
"root দিয়ে পড়ো" বেছে নিলে (dual-SIM-এ subscriberId filter-এর জন্য)।

- v2 `parseNetstats` বাড়াতে হবে: WiFi ident (`type=1`) আলাদা bucket হিসেবে রাখা
  (বাদ নয়), `metered=false` বাদ নয় (flag হিসেবে রাখা), VPN/IMS ident বাদই থাকবে
  (double count রোধ — VPN bucket আসল interface-এর data-র প্রতিচ্ছবি)।
- Bucket prorate v2-র মতোই: `[max(st, start), min(st+dur, now)]` অনুপাতে,
  দিন/ঘণ্টা সীমানায় ভাগ, residual conservation (§2.3) যোগ হবে।
- Dedupe: একই `src+st`-তে বড়টা (v2 নিয়ম বহাল)।
- একই দিনের হিসাব দুই source থেকে এলে মেশানো যাবে না — §4.4 conflict নিয়ম।

### 3.6 Collect orchestration (Store)

```
collect():
  lock (AtomicBoolean, v2 বহাল — duplicate collect নয়)
  cfg = loadConfig(); ledger = LedgerStore.load(packId)
  raw = if (usageAccessGranted) NetstatsSource.queryAll(cfg, now)
        else if (rootAvailable) DumpsysSource.queryAll(cfg, now)
        else RawResult.Empty(NO_PERMISSION)
  merged = Engine.reconcile(cfg, ledger, raw, now, zone)   // pure
  LedgerStore.save(merged.ledger)                            // atomic
  summary = Engine.summarize(cfg, merged.ledger, raw.apps, now, zone)  // pure
  plan = Plan.compute(cfg, summary, now, zone)               // pure
  alerts = Alerts.decide(cfg, summary, plan, flags, now)     // pure
  notify(alerts); updateWidgets(); cache Long মান prefs-এ
```

Background thread-এ চলবে (v2-র `thread {}` ধাঁচ; coroutines আছে, চাইলে
`Dispatchers.IO` — বাধ্যতামূলক নয়)। Collect ব্যর্থ হলে পুরনো ledger summary-ই
দেখাবে + "শেষ update ব্যর্থ: কারণ" (v2 আচরণ বহাল), শূন্য দেখানো যাবে না।

---

## 4. History persistence — ledger

### 4.1 নীতি

- **Source of truth = নিজের ledger** (দিনভিত্তিক record)। Netstats হলো নতুন
  তথ্যের উৎস; netstats থেকে কিছু হারালে ledger থেকে হারাবে না।
- Pack total = Σ ledger-এর দিনগুলো (mobile) + adjustment (§4.6)।
  Device query total (Q2) শুধু cross-check।
- কোনো দিনের সংরক্ষিত মান **কখনো নীরবে কমবে না**। কমার প্রমাণ এলে flag + note,
  মান আগেরটাই থাকবে (§4.4)।

### 4.2 Storage

- File: `filesDir/ledger-<packId>.tsv` + লেখার সময় `*.tmp`-তে লিখে rename
  (atomic), আগেরটা `*.bak`। Corrupt হলে `.bak` থেকে পড়া, তাও না হলে খালি
  ledger + dataQuality flag (crash নয়)।
- SharedPreferences-এ ledger নয় (বড় string, partial write ঝুঁকি)। Prefs-এ শুধু:
  config, alert flag, cache (Long), packId তালিকা।
- Format (এক line = এক দিন; tab-separated; সংখ্যা Long byte):

```
# prime-data-ledger v3 pack=<packId>
2026-12-26	<mobRx>	<mobTx>	<wifiRx>	<wifiTx>	<source>	<complete 0/1>	<updatedAtMs>	<hourlyMobileCsv24>
2026-12-27	...
# apps 2026-12-27 mobile
<uid>	<pkg>	<name>	<rx>	<tx>
...
# adjustment
<id>	<date>	<bytesSigned>	<kind>	<note>
```

- App snapshot: প্রতি দিনের জন্য mobile ও WiFi আলাদা section; শুধু সেদিনের
  শেষ collect-এর snapshot থাকে (দিন শেষ হলে frozen)। আকার: দিনে ~১০০ app ×
  ~৬০ byte ≈ ৬ KB/দিন, ৩০ দিনে ~১৮০ KB — সমস্যা নয়। ৯০ দিনের পুরনো pack-এর
  app snapshot মুছে শুধু দিনের total রাখা যাবে (archive pack-এর ক্ষেত্রে)।
- Hourly: দিনের ২৪ ঘণ্টার mobile total CSV (Long×24) — pattern হিসাবের জন্য (§5.3)।
  WiFi hourly রাখা হবে না (দরকার নেই, আকার বাঁচে)।

### 4.3 packId ও pack বদল

- `packId = startMs + "-" + limitGb` (যেমন `1798299720000-50`)। Start বা limit
  বদলালে নতুন packId, নতুন ledger file; পুরনো file archive হিসেবে থেকে যাবে
  (মুছবে না)।
- নতুন pack-এর ledger বানানোর সময়: netstats query নতুন range-এ; পাশাপাশি
  পুরনো ledger-এ একই তারিখের record থাকলে §4.4 নিয়মে merge (বড়টা/সম্পূর্ণটা)।
- শুধু নাম/দাম/warn/danger বদলালে packId বদলাবে না, ledger অক্ষত।

### 4.4 Reconcile নিয়ম (conflict হলে কী) — exact

প্রতি দিন `d`-এর জন্য: `L` = ledger মান (না থাকলে null), `N` = fresh netstats মান
(না থাকলে/খালি হলে null)। Tolerance: `tol = max(5_000_000, L × 0.02)` (৫ MB বা ২%)।

| অবস্থা | সিদ্ধান্ত |
|---|---|
| `L=null, N≠null` | `N` নেওয়া হবে, source=NETSTATS (বা DUMPSYS) |
| `L≠null, N=null` | `L` থাকবে (netstats prune হয়েছে ধরে নেওয়া হবে) |
| `d` আজকের দিন, `N ≥ L − tol` | `N` নেওয়া হবে (আজ এখনো চলছে, ছোট সংশোধন বৈধ) |
| `d` আজকের দিন, `N < L − tol` | `L` থাকবে, `dataQuality=STALE_SOURCE`, UI note: "Android history থেকে কম হিসাব আসছে — সংরক্ষিত হিসাব দেখানো হচ্ছে" |
| `d` অতীতের complete দিন, `N > L + tol` | `N` নেওয়া হবে, source=MERGED, পরিবর্তন log (ledger file-এ comment line) — আগে collect মিস হয়েছিল ধরে নেওয়া হবে |
| `d` অতীতের complete দিন, `N ≤ L + tol` | `L` থাকবে (কম হলে prune, কাছাকাছি হলে rounding) |
| Source বদলেছে (NETSTATS↔DUMPSYS) একই দিনে | উপরের নিয়মই; তবে source বদলের দিনে `tol` দ্বিগুণ (দুই পদ্ধতির prorate পার্থক্য) |

দিন `complete` হয় যখন: তারিখ < আজ (Dhaka) **এবং** শেষ collect ওই দিন শেষ হওয়ার
পরে হয়েছে। আজকের দিন সবসময় incomplete। Pack শুরুর দিন: `complete` হলেও
`coverageFraction < 1` (§5.1) — গড়ে ওজন অনুযায়ী ধরতে হবে।

**Cross-check (Q2):** `deviceTotal` বনাম `ledgerSum + adjustments`:
- `deviceTotal > ledgerSum + tol` → কোথাও gap আছে (collect মিস/আগের দিন হারানো)।
  Excess-টা §4.6 backfill adjustment হিসেবে যোগ হবে, তারিখ = প্রথম gap দিন
  (record নেই এমন দিন), না থাকলে pack শুরুর দিন। Daily chart-এ এই টাকা
  কোনো দিনে ঢুকবে না — আলাদা সারি "আগের হিসাব (backfill)"।
- `deviceTotal < ledgerSum − tol` → netstats history ছোট হয়ে গেছে (1.1 বাগের
  লক্ষণ)। Ledger-ই থাকবে, `dataQuality=STALE_SOURCE` flag + note। **Total কমবে না।**

### 4.5 Data quality flag

`Summary.dataQuality ∈ {OK, STALE_SOURCE, NO_PERMISSION, PARTIAL_HISTORY, CLOCK_SKEW}`।
UI-তে OK ছাড়া বাকিগুলোতে ছোট note বাধ্যতামূলক — নীরবে ভুল সংখ্যা দেখানো যাবে না।
`PARTIAL_HISTORY`: pack শুরুর আগের/শুরুর দিকের দিন netstats-এ নেই ও ledger-এও নেই
(যেমন v3 প্রথম install pack মাঝপথে) — তখন গড়/projection-এ confidence কম (§6.5)।

### 4.6 Adjustment (backfill ও manual calibration)

Adjustment = pack total-এ যোগ/বিয়োগ হওয়া স্বচ্ছ সংশোধন, দিনের chart-এর বাইরে:

| kind | কখন | মান |
|---|---|---|
| `BACKFILL` | §4.4 cross-check-এ excess পেলে | `+excess` |
| `MANUAL` | User operator-এর দেখানো খরচ (Robi app/USSD) বসালে | `enteredUsed − computedTotal(ওই মুহূর্তে)` (ধনাত্মক/ঋণাত্মক দুটোই হতে পারে) |
| `MIGRATION` | v2→v3 migration-এ (§4.7) | নিচে |

- Adjustment মুছা/বদলানো যাবে setting থেকে, প্রতিটা তালিকায় দেখা যাবে
  (তারিখ, পরিমাণ, কারণ) — লুকানো সংশোধন নয়।
- Manual calibration-ই 26–27 Dec হারানো হিসাব ফেরানোর বাস্তব পথ: Prime operator-এর
  সংখ্যা বসালে total ঠিক হয়ে যাবে, আর ledger এরপর থেকে নিজে ঠিক রাখবে।

### 4.7 Migration v2 → v3 ও reinstall

- প্রথম v3 চালুতে: v2 prefs-এর `cache_total` (Float→Long) পড়া হবে।
  Netstats থেকে বানানো ledger sum-এর চেয়ে cache বড় হলে পার্থক্যটা
  `MIGRATION` adjustment। Cache ছোট হলে উপেক্ষা (cache-ও হারানো মান হতে পারে)।
  Config (pack নাম/সীমা/তারিখ) v2 prefs থেকে হুবহু আসবে।
- **Update** (একই signing key, over-install): filesDir/prefs থাকে — ledger অক্ষত।
- **Reinstall / data clear:** ledger হারাবে, যদি না backup ফেরে। বর্তমান manifest-এ
  `allowBackup="true"` আছে; v3-তে যোগ করতে হবে:
  `android:dataExtractionRules` (API 31+) ও `android:fullBackupContent` (পুরনো)
  XML — ledger file + prefs Auto Backup-এ অন্তর্ভুক্ত। তবু Auto Backup
  নিশ্চিত নয় (device setting/Drive-এর ওপর নির্ভর) — নিশ্চিত পথ export/import (§8)।
  Reinstall-এর পর netstats history থাকলে ledger আবার বানানো যাবে (§3.2 Q1),
  না থাকলে manual calibration (§4.6)।
- App uninstall-এর আগে export মনে করিয়ে দেওয়া UI-র কাজ (setting-এ note)।

---

## 5. Aggregation: দিন / সপ্তাহ / মাস / ঘণ্টা

সব aggregation ledger থেকে (pure function), netstats থেকে সরাসরি নয়।
প্রতি aggregation-এ mobile ও WiFi আলাদা, আর মোট = mobile + WiFi।

### 5.1 দিন ও coverage

- দিন = Dhaka calendar day `[00:00, পরের 00:00)`।
- `coverageFraction(d) = pack-এর সঙ্গে ওই দিনের overlap / 86400000`
  (শুরুর দিন 26 Dec: 21:42 থেকে → 2.3/24 ≈ 0.096; মেয়াদ শেষের দিন 25 Jan: 21:42 পর্যন্ত → 0.904;
  মাঝের পূর্ণ দিন 1.0; আজকের দিনের coverage = আজ যতটা গেছে / 24h, তবে pack-সীমা মেনে)।
- `effectiveElapsedDays = (min(now, expiry) − start) / 86400000.0`, ঋণাত্মক হলে 0।
  (Coverage-গুলোর যোগফলই এটা — দুইভাবে হিসাব মিলিয়ে test করতে হবে।)

### 5.2 সপ্তাহ / মাস

| Metric | সংজ্ঞা |
|---|---|
| শেষ ৭ দিন (rolling) | আজসহ শেষ ৭ calendar day-এর যোগ; আজ আংশিক বলে label-এ "(আজসহ)" |
| সপ্তাহ তুলনা | শেষ **পূর্ণ** ৭ দিন বনাম তার আগের পূর্ণ ৭ দিন (আজ বাদ) — v2-র bias fix। দুই পাশেই ৭টা complete দিন না থাকলে "তুলনা এখনো নয়" (ভুয়া ০ নয়, v2 B6 নিয়ম বহাল) |
| পরিবর্তন % | `(now7 − prev7) / prev7 × 100`; `prev7 = 0` হলে null ("—") |
| Calendar মাস | চলতি মাসের ১ তারিখ থেকে আজ পর্যন্ত যোগ (pack-এর বাইরের দিন ledger-এ নেই বলে স্বাভাবিকভাবেই বাদ) |
| Pack-to-date | Σ সব দিন + adjustments (§4.1) |
| সেরা/শান্ত দিন | Complete দিনগুলোর মধ্যে max/min (আংশিক প্রথম দিন বাদ — coverage < 0.5 হলে বাদ) |

### 5.3 Hourly pattern

- আজকের hourly: Q5 থেকে ২৪টা মান (mobile), ledger-এ আজকের record-এ সংরক্ষিত।
- Pattern: complete দিনগুলোর hourly গড় প্রতি ঘণ্টায়:
  `pattern[h] = Σ day.hourly[h] / completeDayCount` (coverage<0.5 দিন বাদ)।
- Derived: peak hour (`argmax pattern`), রাতের অংশ
  `nightShare = Σ pattern[0..5] / Σ pattern`, ব্যস্ততম ৩ ঘণ্টার অংশ।
- Complete দিন < ৩ হলে pattern-এর বদলে শুধু আজকের hourly + "pattern জমছে" note।
- UI chart ২৪ slot (v2-র ১২ slot-এর বদলে); label প্রতি ৩ ঘণ্টায়।

---

## 6. Pack plan math

সব formula pure function `Plan.compute(cfg, summary, nowMs, zone) → PlanResult`।
নিচে `used` = pack-to-date mobile (§5.2), `limit = limitGb × 1e9`।

### 6.1 মৌলিক

```
remaining      = max(limit − used, 0)
overage        = max(used − limit, 0)              // FUP পার হলে কতটা বেশি
pctUsed        = limit > 0 ? used / limit × 100 : 0
daysLeftExact  = max((expiryMs − nowMs) / 86400000.0, 0)
daysLeftCal    = আজসহ মেয়াদ শেষের দিন পর্যন্ত calendar দিন সংখ্যা (display-র জন্য)
elapsedExact   = max((min(nowMs, expiryMs) − startMs) / 86400000.0, 0)
```

### 6.2 নিরাপদ দৈনিক বাজেট

```
safePerDay = daysLeftExact > 0 ? remaining / daysLeftExact : 0
```

- এটা "এখন থেকে প্রতিদিন গড়ে এত খরচ করলে ঠিক মেয়াদে শেষ হবে" — প্রতিদিন
  নিজে নিজে সংশোধিত হয় (আজ বেশি খরচ হলে কাল বাজেট কমে)।
- আজকের জন্য আলাদা করে: `todayBudget = safePerDay` (আজকের বাকি অংশসহ ধরা,
  কারণ remaining-এ আজকের খরচ ইতিমধ্যে বাদ গেছে — তাই তুলনা হবে
  `todayUsed` বনাম `todayBudget + todayUsed` নয়, §6.4-এর pace দিয়ে)।
  Display-তে "নিরাপদ বাজেট X/দিন" বলতে `safePerDay`-ই বোঝাবে।
- Pack শুরুর মুহূর্তে: 50 GB / 30 দিন = **1.67 GB/দিন**।

### 6.3 গড় খরচ (তিনটা, আলাদা label-এ)

```
completeDays   = coverage ≥ 0.5 ও complete=true দিনগুলো (আজ বাদ)
avgComplete    = Σ completeDays.used / Σ completeDays.coverage   // coverage-ওজনযুক্ত
avgLast3       = শেষ ≤৩টা complete দিনে একই formula (দিন <৩ হলে যতটা আছে)
avgElapsed     = elapsedExact ≥ 1 ? used / elapsedExact : null   // v2-র গড়, শুধু তথ্য
projectedToday = todayUsed / max(todayCoverage, ε)               // আজ এই গতিতে গেলে দিন শেষে কত
                 শুধু todayCoverage ≥ 0.25 (৬ ঘণ্টা) হলে বৈধ, নইলে null
```

- Primary "দৈনিক গড়" display = `avgComplete` (complete দিন ≥১ হলে);
  না হলে "হিসাব জমছে" (v2 B2/B5 নিয়ম বহাল — আংশিক দিন extrapolate করে
  ভুয়া গড় নয়)। `avgElapsed` কখনো status/projection-এ ব্যবহার হবে না।
- শুরুর আংশিক দিন (26 Dec, coverage 0.096) complete হলেও coverage<0.5 বলে
  গড়ে ঢুকবে না — 2.3 ঘণ্টার খরচকে পূর্ণ দিন ধরা যাবে না।

### 6.4 Pace status — "নিরাপদ" বাগের fix (exact threshold)

```
ratioAvg   = avgComplete / safePerDay        (avgComplete বা safePerDay না থাকলে null)
ratioToday = projectedToday / safePerDay     (projectedToday null হলে todayUsed / safePerDay
                                              শুধু todayCoverage ≥ 0.75 হলে, নইলে null)
ratio      = max(ratioAvg, ratioToday)       // worst signal জিতবে
```

| অবস্থা | শর্ত | UI কথা (নমুনা) |
|---|---|---|
| `EXPIRED` | `now ≥ expiry` | "Pack-এর মেয়াদ শেষ" |
| `EXHAUSTED` | `used ≥ limit` | "FUP সীমা পার — speed কমে যাবে" |
| `DANGER` | `ratio > 1.25` **অথবা** `todayUsed > 1.5 × safePerDay` | "গতি অনেক বেশি — এভাবে চললে মেয়াদের আগেই শেষ" |
| `OVER` | `1.0 < ratio ≤ 1.25` **অথবা** `todayUsed > safePerDay` | "আজ বাজেট ছাড়িয়েছে / গড় বাজেটের বেশি" |
| `WATCH` | `0.85 < ratio ≤ 1.0` | "বাজেটের কাছাকাছি — একটু সাবধানে" |
| `SAFE` | `ratio ≤ 0.85` | "গতি নিরাপদ বাজেটের মধ্যে" |
| `UNKNOWN` | ratio-র কোনো signal-ই নেই (প্রথম দিন সকাল) | "হিসাব জমছে — বাজেট X/দিনের মধ্যে থাকো" |

কঠোর নিয়ম: **আজকের খরচ নিরাপদ বাজেট ছাড়ালে status কখনো SAFE/WATCH হবে না**,
গড় যাই হোক। `safePerDay = 0` (মেয়াদ শেষ/remaining 0) হলে ভাগ নয় —
EXPIRED/EXHAUSTED আগেই ধরা পড়বে।

### 6.5 Projection (কোন গতিতে শেষ হবে)

```
rateProj = weighted:
  উপাদান ও ওজন: avgLast3 → 0.5, avgComplete → 0.3, projectedToday → 0.2
  যেটা null তার ওজন বাকিদের মধ্যে আনুপাতিক ভাগ (renormalize)
  কোনোটাই না থাকলে rateProj = null ("তথ্য জমছে")
rateOptimistic  = avgComplete (না থাকলে rateProj)
ratePessimistic = max(avgLast3, projectedToday) (যেটা আছে; না থাকলে rateProj)

exhaustionMs(rate) = rate > 0 ? nowMs + remaining / rate × 86400000 : null
projectedSurplus   = remaining − rateProj × daysLeftExact   // ধনাত্মক = মেয়াদে বেঁচে যাবে
cutPerDay          = max(rateProj − safePerDay, 0)
cutPct             = rateProj > 0 ? cutPerDay / rateProj × 100 : 0
```

- Display: একটা তারিখ নয়, **range**: "এই গতিতে শেষ: <pessimistic তারিখ> – <optimistic তারিখ>"
  (দুটো একই দিন হলে একটা)। Range মেয়াদের পরে গেলে: "মেয়াদ পর্যন্ত চলবে,
  আনুমানিক X GB বেঁচে যাবে"।
- কেন weighted: শুধু সর্বকালের গড় (v2) সাম্প্রতিক বদল ধরতে পারে না;
  শুধু আজকের গতি অস্থির (সকালে download, বিকেলে শান্ত)। শেষ ৩ দিন সবচেয়ে
  বেশি ওজন, আজ সীমিত (0.2) — একটা ভারী দিন projection উল্টে দেবে না,
  কিন্তু টানা ভারী দিন ধরবে।
- Confidence: complete দিন ≥৭ → উচ্চ; ৩–৬ → মাঝারি; ১–২ → কম; ০ → নেই।
  `dataQuality ≠ OK` হলে এক ধাপ নামবে। Confidence UI-তে দেখাতে হবে।

### 6.6 Actionable insight: "কোন app কমালে কতদিন বাড়বে"

প্রতি app-এর (mobile, pack-to-date) জন্য:

```
appDailyRate = appUsed / max(elapsedExact, 1)         // ledger-এ app snapshot থাকলে
                                                      // শেষ ৩ complete দিনের গড় অগ্রাধিকার
saving(f)    = f × appDailyRate                       // f = কমানোর অংশ (0.5 বা 1.0)
newRate      = rateProj − saving(f)
daysGained(f)= remaining/newRate − remaining/rateProj  // newRate ≤ 0 হলে remaining/newRate = ∞ ধরা হবে
// মেয়াদের পরে বাড়তি দিনের মূল্য নেই — gain মেয়াদ পর্যন্তই গোনা হবে:
effectiveGain= min(remaining/newRate, daysLeftExact) − min(remaining/rateProj, daysLeftExact)
```

- দেখানোর শর্ত: `appDailyRate ≥ 50 MB/দিন` এবং `effectiveGain(0.5) ≥ 0.5 দিন`।
  সর্বোচ্চ ৩টা app, `effectiveGain` অনুযায়ী সাজানো।
- বাক্য: "<App> অর্ধেক কমালে pack প্রায় <X> দিন বেশি চলবে; পুরো বন্ধ করলে <Y> দিন।"
- `cutPerDay > 0` হলে আরও: "মেয়াদ পর্যন্ত টানতে দিনে <cutPerDay> কমাতে হবে —
  সবচেয়ে বড় app <App>-এর দৈনিক খরচের <cutPerDay/appDailyRate×100>% কমালেই হবে"
  (শতাংশ ১০০ ছাড়ালে শীর্ষ ২ app মিলিয়ে হিসাব)।
- Tethering (-5) ও system group insight-এ আসবে না (কমানোর সিদ্ধান্ত user-এর
  app নিয়ে); তবে তাদের অংশ বড় হলে আলাদা note।

### 6.7 OTT-বাদ estimate (optional, default OFF)

- Setting-এ user OTT package বেছে নেবে (default প্রস্তাব: WhatsApp, Messenger, imo —
  package নাম hardcode নয়, installed app তালিকা থেকে বাছাই; প্রস্তাব শুধু নাম মিলিয়ে)।
- ON হলে: `usedFupEstimate = used − Σ(OTT app mobile)`, একই formula-য়
  remaining/budget/status-এর estimate সংস্করণ — কিন্তু UI-তে দুটোই পাশাপাশি,
  estimate-এর গায়ে "আনুমানিক — operator বাদ দিলে" label। Alert estimate দিয়ে
  যাবে না, আসল `used` দিয়েই যাবে (নিরাপদ দিক)।

### 6.8 Worked example: 28 Dec-এর বাগ সংখ্যা দিয়ে

ধরা যাক 28 Dec সন্ধ্যায়: আসল অবস্থা — 26 Dec সন্ধ্যা + 27 Dec মিলিয়ে 3.71 GB
(27 Dec-এর মোট), 28 Dec আজ 2.46 GB। আসল `used = 6.17 GB`, বাকি দিন ~28।

| হিসাব | v2 (ভুল) | v3 (এই spec) |
|---|---|---|
| used | 2.46 GB (26–27 হারানো) | 6.17 GB (ledger; হারালেও backfill/manual) |
| remaining | 47.54 GB | 43.83 GB |
| safePerDay | 47.54/28 ≈ 1.70 GB | 43.83/28 ≈ 1.57 GB |
| গড় | 2.46/2 ≈ 1.23 GB/দিন | avgComplete ≈ 3.71/1.1 ≈ 3.4 GB/দিন* |
| ratio | 1.23/1.70 = 0.72 → "নিরাপদ" ✗ | ratioAvg ≈ 2.2, আজ 2.46 > 1.57 → **DANGER** ✓ |
| Projection | 47.54/1.23 ≈ 39 দিন (মেয়াদের পরে!) ✗ | 43.83/rateProj(≈3.2) ≈ 14 দিন → মেয়াদের ~১৪ দিন আগেই শেষ ⚠ |

\* 26 Dec coverage 0.096 বাদ, 27 Dec পূর্ণ দিন — সরলীকরণে ~3.4; exact মান
ledger-এর দিনভাগের ওপর নির্ভর করবে। মূল কথা: v3-তে এই অবস্থায় "নিরাপদ" আসা অসম্ভব।

---

## 7. Alerts ও scheduling

### 7.1 Alert তালিকা (pure decision: `Alerts.decide`)

| Alert | শর্ত | Dedupe |
|---|---|---|
| Warn / Danger / Limit | `used ≥ warnGb/dangerGb/limitGb` (v2 বহাল) | প্রতি pack-এ একবার করে |
| আজ বাজেট ৮০% | `todayUsed ≥ 0.8 × safePerDay` | প্রতি দিনে একবার |
| আজ বাজেট পার | `todayUsed ≥ safePerDay` | প্রতি দিনে একবার |
| আজ বাজেট ১৫০% | `todayUsed ≥ 1.5 × safePerDay` | প্রতি দিনে একবার |
| Pace DANGER | status প্রথমবার DANGER (ওই দিনে) | প্রতি দিনে একবার |
| আগেই শেষ হবে | `exhaustionMs(rateProj) < expiry − 3 দিন` ও confidence ≥ কম | প্রতি দিনে একবার |
| হিসাব stale | শেষ সফল collect > ১২ ঘণ্টা আগে (app খুললেই বোঝা যাবে) | প্রতি দিনে একবার |
| Data discrepancy | `dataQuality` STALE_SOURCE/PARTIAL_HISTORY নতুন করে | প্রতি pack-এ একবার |
| মেয়াদ শেষের আগে | expiry-র ২ দিন আগে ও remaining > 20% | একবার |

- Dedupe flag prefs-এ: key = `alert:<packId>:<type>:<dateOrOnce>`।
  Pack বদলালে flag reset (v2 `notify_pack_start` ধাঁচের সম্প্রসারণ)।
- এক collect-এ একাধিক alert হলে সবচেয়ে গুরুতর একটাই notification
  (Limit > Danger > ১৫০% > বাজেট পার > Pace > Warn > ৮০% > বাকি),
  বাকিগুলো flag বসিয়ে চুপ (notification বন্যা নয়)। Notification ID আলাদা
  গুরুত্ব অনুযায়ী (v2-র একটাই 1001-এর বদলে: critical 1001, daily 1002, info 1003)।
- Notification-এর লেখায় সংখ্যা থাকবে: খরচ, বাকি, বাজেট — শুধু "সতর্কতা" নয়।

### 7.2 Scheduling বাস্তবতা (offline dependency সীমা)

- **WorkManager ব্যবহার করা যাবে না** — `androidx.work` offline local-maven-এ নেই
  (যাচাই করা, §2.4), আর নতুন dependency download-এর ওপর নির্ভর করা যাবে না।
- ব্যবহার হবে v2-র পথই: `AlarmManager.setInexactRepeating(RTC_WAKEUP, +6h, 6h)`
  + `BOOT_COMPLETED` receiver-এ পুনরায় schedule + widget update + app খুললে collect।
- সৎ সীমাবদ্ধতা (UI note-এ লিখতে হবে): inexact alarm Doze-এ দেরি হতে পারে;
  ৬-ঘণ্টা cadence মানে threshold alert সর্বোচ্চ ~৬ ঘণ্টা দেরিতে আসতে পারে।
  Exact alarm (`SCHEDULE_EXACT_ALARM`, API 31+ special permission) চাওয়া হবে না —
  data tracker-এর জন্য অতিরিক্ত permission-এর ঝামেলা মূল্য নয়।
- মধ্যরাতের date-change collect: আলাদা alarm নয়; ৬-ঘণ্টা collect-এর যেকোনোটা
  নতুন দিনে পড়লেই ledger-এ নতুন দিনের record তৈরি হবে, আগের দিন complete হবে।
  App খোলা থাকলে UI প্রতি মিনিটে তারিখ check করে দিন বদলালে refresh করবে।
- Background collect NetworkStatsManager দিয়ে হবে (root prompt নেই) —
  dumpsys fallback background-এ ব্যর্থ হলে নীরবে পরের বারের জন্য অপেক্ষা (v2 আচরণ)।

### 7.3 Notification permission

API 33+ `POST_NOTIFICATIONS` runtime permission (v2-তে আছে)। Denied হলে
alert সিদ্ধান্ত হবে কিন্তু notification যাবে না, flag-ও বসবে না (পরে permission
দিলে আসবে — v2-র SecurityException আচরণ বহাল)। Home-এ ছোট note + setting link।

---

## 8. Export / import / reset / pack edit

### 8.1 Export

Pure builder: `Export.toCsv(ledger, cfg): String`, `Export.toJson(ledger, cfg, exportedAtMs): String`।

**CSV** (দুই file বা এক file-এ দুই section — share-এর সুবিধায় দুই file):

```csv
date,mobile_rx_bytes,mobile_tx_bytes,mobile_total_bytes,wifi_rx_bytes,wifi_tx_bytes,wifi_total_bytes,source,complete
2026-12-26,...
```
```csv
date,network,uid,package,name,rx_bytes,tx_bytes,total_bytes
2026-12-27,mobile,10234,com.example,Example,...
```

- Byte raw Long (GB decimal নয় — হিসাব মেলানোর জন্য exact); header English
  (spreadsheet-বান্ধব), মানের ভেতরে বাংলা সংখ্যা নয় (ASCII digit)।
- নামে comma/quote থাকলে RFC 4180 quoting (`"..."`, ভেতরের `"` দ্বিগুণ)।

**JSON** (import-যোগ্য পূর্ণ backup):

```json
{
  "schema": 3,
  "app": "PrimeDataTracker",
  "exportedAtMs": 0,
  "timezone": "Asia/Dhaka",
  "pack": {"packId": "...", "name": "...", "limitGb": 50, "warnGb": 40,
           "dangerGb": 45, "price": 219, "startMs": 0, "expiryMs": 0},
  "days": [{"date": "2026-12-26", "mobileRx": 0, "mobileTx": 0,
            "wifiRx": 0, "wifiTx": 0, "source": "NETSTATS", "complete": true,
            "hourlyMobile": [0, "... 24টা"],
            "appsMobile": [{"uid": 0, "pkg": "...", "name": "...", "rx": 0, "tx": 0}],
            "appsWifi": []}],
  "adjustments": [{"id": "...", "date": "...", "bytes": 0, "kind": "MANUAL", "note": "..."}]
}
```

**Share/save পথ:**
- File লিখে `cacheDir/exports/`-এ, `FileProvider` (authority
  `com.primemonir.datatracker.fileprovider`, `res/xml/file_paths.xml`-এ শুধু
  cache exports path) দিয়ে `ACTION_SEND` / `ACTION_SEND_MULTIPLE`।
  Manifest-এ provider যোগ করতে হবে (`exported=false`, `grantUriPermissions=true`)।
- "Save করো" = Storage Access Framework `ACTION_CREATE_DOCUMENT` (permission লাগে না)।
- Text summary share (v2) থাকবে, তবে সংখ্যা Plan থেকে আসবে।

### 8.2 Import

- JSON file বেছে নিলে parse (pure parser; ভুল format হলে স্পষ্ট error, crash নয়)।
- Merge নিয়ম: packId মিললে দিন অনুযায়ী §4.4-এর মতোই (complete দিনে বড়টা,
  আজকের দিনে বড়টা) — import করে হিসাব **কমানো যাবে না**। packId না মিললে
  archive হিসেবে রাখা হবে, বর্তমান pack বদলাবে না; user চাইলে ওই pack-এ switch।
- Import-এর আগে summary দেখিয়ে confirm: "X দিনের হিসাব, মোট Y GB — merge করবে?"

### 8.3 Reset

তিন স্তর, প্রতিটা confirm dialog-সহ, কোনোটাই নীরবে নয়:

| Reset | কী হবে |
|---|---|
| Alert flag reset | সব dedupe flag মুছবে (alert আবার আসতে পারবে) |
| বর্তমান pack reset | Ledger archive-এ যাবে, নতুন খালি ledger একই packId-তে; netstats থেকে আবার বানানো হবে। Export-এর প্রস্তাব আগে |
| সব history মুছো | সব pack-এর ledger + prefs মুছবে (config default-এ ফিরবে)। দুই ধাপ confirm + export প্রস্তাব |

### 8.4 Pack edit

- Validation (v2 বহাল + বাড়তি): `limit > 0`, `0 ≤ warn < danger ≤ limit`,
  `price ≥ 0`, `expiry > start`, মেয়াদ ≤ 366 দিন, start ভবিষ্যতে হলে সতর্কতা
  (নিষেধ নয় — আগাম pack বসানো বৈধ, §9.2)।
- Start/limit বদল = নতুন packId (§4.3): পুরনো ledger archive, নতুন ledger
  netstats + পুরনো একই-তারিখ record merge করে বানানো। UI-তে আগেই বলতে হবে:
  "শুরু/সীমা বদলালে নতুন pack হিসেবে হিসাব শুরু হবে, পুরনোটা archive-এ থাকবে।"
- তারিখ বাছাই: text field-এর (v2) বদলে date picker; সময় (ঘণ্টা:মিনিট) আলাদা
  field — v2-র "আগের ঘণ্টা ধরে রাখা" লুকানো আচরণ বাদ, যা দেখাবে তাই হবে।
- Archive pack তালিকা setting-এ: দেখা/export/switch/মুছা।

---

## 9. Edge case

### 9.1 তারিখ বদল ও timezone

- সব দিনের সীমানা `Asia/Dhaka` (UTC+6, DST নেই)। Device timezone বদলালেও
  (ভ্রমণ) pack-এর দিন বদলাবে না। Display-র সময়ও Dhaka-তে, label-এ প্রয়োজনে
  "(ঢাকার সময়)"।
- মধ্যরাত পার হলে: আজকের record complete, নতুন দিনের record 0 থেকে শুরু;
  app খোলা থাকলে auto-refresh (§7.2)। Collect ঠিক মধ্যরাতে হলে window
  `[todayStart, now]` খালি হতে পারে — 0 বৈধ, error নয়।
- Clock পেছনে গেলে (`now < lastCollectMs`): ledger অপরিবর্তিত, `CLOCK_SKEW`
  flag, নতুন query-র কম মান গ্রহণ নয়। Clock এগিয়ে গেলে gap দিনগুলো
  record-হীন থাকবে — cross-check backfill (§4.4) ধরবে।

### 9.2 Pack শুরু হয়নি / মেয়াদ শেষ / data শেষ

| অবস্থা | আচরণ |
|---|---|
| `now < start` | Countdown ("pack শুরু হতে X দিন"), used=0, budget = limit/মোট মেয়াদ, status UNKNOWN, alert নয় |
| `now ≥ expiry` | Ledger freeze (নতুন collect pack total বাড়াবে না), final summary: মোট খরচ, গড়, বেঁচে যাওয়া/overage। Status EXPIRED। নতুন pack বসানোর প্রস্তাব |
| `used ≥ limit`, মেয়াদ বাকি | Status EXHAUSTED, remaining=0, overage দেখাবে, safePerDay=0, projection তারিখ নয় "FUP পার"। Ledger তবু জমতে থাকবে (কতটা বেশি গেল জানা দরকার) |
| Expiry-র দিন | daysLeftExact ছোট ভগ্নাংশ → safePerDay বড় হতে পারে; display-তে "আজ শেষ দিন, বাকি X" আলাদা করে বলতে হবে, বাজেট সংখ্যা দিয়ে বিভ্রান্ত নয় |

### 9.3 Zero / negative / অস্বাভাবিক মান

- সব ভাগের আগে denominator check; `limit=0` config validation-এই আটকাবে,
  তবু pure function-এ guard (0 ফেরত, NaN/Infinity কখনো UI-তে নয়)।
- Bucket-এ ঋণাত্মক rx/tx এলে ওই bucket বাদ + flag (netstats-এ হওয়ার কথা নয়)।
- `used` ঋণাত্মক হতে পারে না: adjustment যোগের পরেও `max(used, 0)`; manual
  calibration-এ entered মান ঋণাত্মক/অস্বাভাবিক বড় (> 2×limit) হলে confirm চাইবে।
- Rate 0 (কেউ data ব্যবহার করছে না): projection "মেয়াদ পর্যন্ত চলবে" — অসীম দিন নয়।

### 9.4 Operator হিসাবের সঙ্গে অমিল

- App-এর used operator-এর চেয়ে বেশি হওয়া স্বাভাবিক (OTT বাদ, §0; rounding;
  GB সংজ্ঞা)। কম হওয়া অস্বাভাবিক (অন্য SIM/device-এ একই pack? hotspot অন্য
  ফোনে SIM বদলে?) — manual calibration (§4.6) দিয়ে মেলানো যাবে, note-সহ।
- Calibration-এর পরেও ledger দিনভাগ আগের মতোই থাকবে; শুধু total সংশোধিত —
  গড়/projection সংশোধিত total দিয়েই হবে, কিন্তু confidence এক ধাপ কমবে
  (adjustment মোটের ১০%-এর বেশি হলে)।

---

## 10. Pure function তালিকা ও test

### 10.1 Function signature (প্রস্তাবিত)

```kotlin
// Engine.kt (pure অংশ)
fun reconcile(cfg: PackConfig, ledger: Ledger, raw: RawCollect, nowMs: Long, zone: ZoneId): ReconcileResult
fun summarize(cfg: PackConfig, ledger: Ledger, nowMs: Long, zone: ZoneId): Summary
fun prorateBucket(bucket: Bucket, windowStartMs: Long, windowEndMs: Long, zone: ZoneId): List<DaySegment>
fun aggregateWeek(days: List<DayRecord>, today: LocalDate): WeekStats
fun hourlyPattern(days: List<DayRecord>): HourlyPattern?

// Plan.kt
fun plan(cfg: PackConfig, s: Summary, nowMs: Long, zone: ZoneId): PlanResult
fun paceStatus(...): PaceStatus
fun projection(...): Projection
fun appInsights(apps: List<AppUsage>, plan: PlanResult, elapsedDays: Double): List<AppInsight>

// Alerts.kt
fun decideAlerts(cfg: PackConfig, s: Summary, p: PlanResult, flags: Set<String>, nowMs: Long, zone: ZoneId): List<Alert>

// Export.kt
fun toCsvDays(ledger: Ledger): String
fun toCsvApps(ledger: Ledger): String
fun toJson(cfg: PackConfig, ledger: Ledger, exportedAtMs: Long): String
fun parseJson(text: String): ImportData   // ব্যর্থ হলে Result.failure, exception নয়

// Ledger.kt (format pure, IO আলাদা)
fun serializeLedger(ledger: Ledger): String
fun parseLedger(text: String): Ledger?
```

`Summary` v3-তে বাড়বে: mobile/wifi আলাদা total/today/perDay, app-wise আজ ও
pack দুটোই, hourly ২৪, dataQuality, unattributed, adjustment total।
`Double` byte field-গুলো `Long` হবে (UI-র `Fmt.bytes(Double)`-এ Long overload)।

### 10.2 বাধ্যতামূলক unit test (নতুন)

| Test | প্রমাণ করবে |
|---|---|
| `ledgerNeverShrinks` | netstats কম মান দিলে ledger total কমে না, flag বসে (26–27 Dec বাগ regression) |
| `reconcileBackfillGap` | deviceTotal > ledgerSum হলে backfill adjustment, daily chart অপরিবর্তিত |
| `todayOverBudgetNeverSafe` | §6.8 সংখ্যা: আজ 2.46, বাজেট 1.57 → status DANGER, SAFE নয় |
| `avgCompleteExcludesPartialFirstDay` | coverage 0.096 দিন গড়ে ঢোকে না |
| `projectionWeightedRange` | শেষ ৩ দিন ভারী হলে pessimistic তারিখ optimistic-এর আগে; rate 0 হলে null |
| `appInsightDaysGained` | অর্ধেক কমালে gain formula; মেয়াদ cap |
| `weekCompareCompleteOnly` | আজ আংশিক দিন তুলনায় ঢোকে না; data কম হলে unavailable |
| `prorateConservation` | segment যোগ = bucket total (residual সহ), মধ্যরাত/ঘণ্টা সীমানা |
| `uidSpecialBuckets` | -5/-4 আলাদা সারি, unattributed ≥ 0, system group |
| `exportRoundTrip` | ledger → JSON → parse → একই ledger; CSV quoting (comma-ওয়ালা নাম) |
| `ledgerFormatRoundTrip` | serialize → parse হুবহু; corrupt line-এ crash নয় |
| `edgeStates` | pack শুরু হয়নি / expired / exhausted / limit 0 guard / clock skew |
| `alertDedupeAndPriority` | এক collect-এ এক notification, গুরুত্বের ক্রম, দিনে একবার |
| `dhakaDayBoundary` | UTC 18:30 = Dhaka পরের দিন 00:30 — দিন ঠিকমতো ভাগ |

বর্তমান `EngineTest`-এর test-গুলো (Fmt, Calc, partial-day avg, boundary split,
parse dedupe, safe budget) v3-তেও পাস করতে হবে — API বদলালে test মানিয়ে নেওয়া
যাবে, কিন্তু আচরণের প্রতিশ্রুতি (B2/B3/B5/B6 fix) বদলানো যাবে না।

---

## 11. Implementation ক্রম (engine stream-এর জন্য)

1. `Ledger.kt` — model + format + atomic store + migration (§4)।
2. `NetstatsSource.kt` — permission check + Q1–Q6 query (§3.1–3.4);
   dumpsys parser-এ WiFi/metered বাড়ানো (§3.5)।
3. `Engine.kt` — reconcile/summarize/aggregate pure (§4.4, §5)।
4. `Plan.kt` — budget/pace/projection/insight (§6); UI-র duplicate formula মুছা।
5. `Alerts.kt` + Store orchestration + notification (§7)।
6. `Export.kt` + FileProvider + import/reset/pack-edit logic (§8)।
7. Manifest: `PACKAGE_USAGE_STATS`, FileProvider, backup rules (§3.4, §4.7, §8.1)।
8. Unit test (§10.2) — প্রতিটি ধাপে সঙ্গে সঙ্গে, শেষে নয়।
9. Device proof (Prime-এর ফোনে): permission flow, আজকের mobile/WiFi মিলিয়ে
   দেখা (Settings → Data usage-এর সঙ্গে), 26–27 Dec manual calibration,
   widget/alarm, export share। **Device proof ছাড়া "হয়ে গেছে" বলা যাবে না।**

## 12. খোলা সিদ্ধান্ত (Prime-এর জন্য)

1. OTT-বাদ estimate (§6.7) v3.0.0-তেই থাকবে, নাকি পরে? (Engine-এ খরচ কম, UI-তে জায়গা লাগে।)
2. Manual calibration-এর সংখ্যা কোথা থেকে নেবে — Robi app, নাকি USSD/dial code?
   (UI-র নির্দেশনা সেভাবে লিখতে হবে।)
3. Dual-SIM: অন্য SIM-এ data চলে কিনা — চললে root dumpsys mode default করার কথা ভাবতে হবে।
