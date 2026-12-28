# Prime Data Tracker v3.0.0 — Implementation Report

তারিখ: 2026-12-28 · Stream: implementation · ভিত্তি: `V3-AUDIT.md`, `V3-DESIGN.md`, `V3-ENGINE.md`

Deliverable:
- APK: `~/workspace/Prime-Data-Tracker-v3.0.0.apk` (1,893,007 byte, sha256 `02d2bc3a707f7e2ca9c78ad82ff8a0fe4000543f99da9ffd446892382c6519bb`)
- Source ZIP: `~/workspace/Prime-Data-Tracker-v3.0.0-source.zip` (build output/keystore ছাড়া)
- এই report: `docs/V3-REPORT.md`

---

## ১. কী বাগ ছিল (root cause)

1. **ইতিহাস হারানো (মূল বাগ):** v2 নিজে কোনো ইতিহাস জমাত না। প্রতিবার root `dumpsys netstats detail` parse করে শূন্য থেকে হিসাব বানাত। Android netstats history থেকে 26–27 Dec-এর bucket সরে যেতেই মোট 3.71GB → 2.46GB (শুধু আজ) হয়ে গেছে, আর কমে যাওয়া ধরার কোনো guard ছিল না — cache নিঃশর্তে overwrite হতো।
2. **গড়/projection optimistic ভুল:** গড় = কাটা total ÷ পুরো elapsed দিন (1.24GB, আসল ≥3.11GB), projection সেই ভুল গড়ে 5 Feb (আসল গতি ~11–12 Jan)।
3. **Insight logic বাগ:** status ঠিক হতো শুধু গড় বনাম বাজেট দিয়ে; আজ 2.46GB > বাজেট 1.70GB হলেও "নিরাপদ বাজেটের মধ্যে" বলত।
4. WiFi হিসাব ছিল না, `PACKAGE_USAGE_STATS`/NetworkStatsManager ছিল না (root বাধ্যতামূলক), widget-এ আজ/বাজেট/stale ছিল না, alert শুধু 40/45/50GB threshold, যেকোনো setting Save-এ alert flag reset হতো, Float cache, device timezone-নির্ভর দিনের সীমানা।

## ২. কী fix হলো

- **Persistent daily ledger** (`filesDir/ledger-<packId>.tsv`, atomic tmp→rename + `.bak`): দিনভিত্তিক mobile/WiFi rx/tx, ২৪ ঘণ্টার hourly, app snapshot (pack + আজ, দুই network), adjustment তালিকা। **MAX-merge/monotonic guard:** কোনো দিনের মান নীরবে কমবে না; Android history থেকে কম এলে পুরনো মান + data-gap banner ("জমানো হিসাব দেখানো হচ্ছে")। Device total ledger-এর চেয়ে বেশি হলে excess BACKFILL adjustment (daily chart-এ ঢোকে না, দ্বিগুণ হয় না)।
- **Manual calibration:** সেটিংসে দুই পথ — (ক) হারানো পরিমাণ GB যোগ (26–27 Dec-এর 3.71GB বসানোর জন্য), (খ) operator-এর মোট খরচ বসালে delta adjustment। প্রতিটা adjustment তালিকায় দেখা যায়, মোছা যায়। অস্বাভাবিক বড় মান (>2× সীমা) হলে confirm।
- **গড়:** পূর্ণ দিনের coverage-ওজনযুক্ত গড় (আংশিক প্রথম সন্ধ্যা ও আজ বাদ), শেষ-৩-দিন গড় আলাদা। হারানো দিন (তথ্য নেই) গড়ে 0 ধরে ঢোকে না।
- **Projection:** weighted rate (শেষ ৩ দিন 0.5 + পূর্ণ গড় 0.3 + আজকের গতি 0.2), একটা তারিখ নয় — range (pessimistic–optimistic) + আস্থা স্তর; data-quality খারাপ/adjustment বড় হলে আস্থা কমে।
- **Insight/status:** আজ-বনাম-বাজেট সবার আগে। আজ > বাজেট হলে কখনো SAFE/WATCH নয়; আজ > 1.5× বাজেট বা ratio > 1.25 হলে DANGER। Worked example (used 6.17, আজ 2.46, বাজেট ~1.57) unit test-এ DANGER প্রমাণিত।
- **WiFi + mobile আলাদা ও মোট:** দিনভিত্তিক, আজ, মাস, app-wise (Mobile/WiFi/মোট × পুরো pack/আজ)। Pack হিসাব শুধু mobile দিয়ে।
- **Source:** NetworkStatsManager primary (root লাগবে না, `PACKAGE_USAGE_STATS` permission flow + সৎ banner — নীরব শূন্য নয়), root dumpsys fallback (WiFi সহ, metered=false আর বাদ নয়, VPN বাদ double-count রোধে)। সেটিংসে Auto/NetworkStats/Root বাছাই। Dual-SIM ও VPN সতর্কতা footnote-এ সৎভাবে লেখা।
- **Timezone:** সব দিনের সীমানা Asia/Dhaka fixed। Byte সবসময় Long।
- **Alerts:** warn/danger/limit + আজ বাজেট ৮০/১০০/১৫০% + pace DANGER + আগেই শেষ হবে + stale (>12h) + discrepancy + মেয়াদ-শেষের-আগে। Dedupe flag pack+type+দিন অনুযায়ী; এক collect-এ সবচেয়ে গুরুতর একটাই notification। AlarmManager ৬-ঘণ্টা inexact (WorkManager offline-এ নেই) — সীমাবদ্ধতা সেটিংসে লেখা। Alert flag reset শুধু pack বদলালে।
- **v2 migration:** v2 cache_total ledger sum-এর চেয়ে বড় হলে পার্থক্য MIGRATION adjustment (double-count যাচাইসহ)। Config হুবহু আসে — তবে নিচের signer সমস্যার কারণে update-over-install হবে না, দেখো §৫।

## ৩. কী নতুন (tab/section/button inventory)

**Navigation:** bottom nav ৪ tab (হোম/দিন/App/প্যাক) + ☰ drawer (সেটিংস, হিসাব share, widget, notification অবস্থা, pack summary mini-card) + top bar (refresh/spinner, stale amber dot) + pull-to-refresh। Duplicate entry নেই: share শুধু drawer-এ, pack setting শুধু প্যাক tab-এ, app setting শুধু সেটিংসে।

**হোম:** permission banner, data-gap banner, threshold banner, notification-denied banner (dismiss-যোগ্য) · hero card: বাকি GB ring (warn/danger tick সহ, animate) + আজ/বাজেট/মেয়াদ stat + মোট/গড়/অবস্থা + আজকের বাজেট bar (বাজেট tick, অতিরিক্ত অংশ amber) + pace bar (১.০× marker) + projection range/আস্থা · Mobile/WiFi/মোট card (মোট+আজ, দুই network-এর download/upload bar) · ২৪-ঘণ্টার hourly chart (touch scrub/tooltip, চলতি ঘণ্টা dot) · Smart insight (আজ-প্রথম) + "কোন app কমালে কতদিন বাড়বে" + দিনে কত কমাতে হবে + top-3 app (tap → bottom sheet) · OTT/dual-SIM/VPN সৎ footnote।

**দিন:** ১৪ দিনের bar chart (scrub/tooltip, গড়ের dashed line, তথ্য-নেই দিনে ফাঁকা dashed bar) + সেরা/শান্ত দিন · সপ্তাহ তুলনা (পূর্ণ ৭ বনাম পূর্ণ ৭, আজ বাদ; তথ্য কম হলে empty state) + শেষ ৭ দিন (আজসহ)/মাসের হিসাব · ৭×৬ heatmap (tap tooltip, legend) · দিনভিত্তিক তালিকা (mobile mini bar + WiFi, তথ্য নেই চিহ্ন, adjustment নোট)।

**App:** search (clear button) · Mobile/WiFi/মোট chip + পুরো pack/আজ chip · সব/User/System filter chip + sort dropdown (খরচ/নাম/download/upload) · summary line (app সংখ্যা, মোট, হিসাবের বাইরে) · app list (real launcher icon, download/upload, %, mini bar) + unattributed row · app detail bottom sheet (মোট/%, download/upload box, share bar, VPN নোট, "App setting খুলো" — real intent) · empty/permission state।

**প্যাক:** হিসাব card (মোট/বাকি/%, মেয়াদ, প্রতি GB, নিরাপদ বাজেট, সময়-বনাম-data bar, টাকার হিসাব) · "নতুন pack কিনেছি" bottom sheet (বর্তমান সারাংশ + নাম/সীমা/দাম/মেয়াদ-দিন) · pack setting form (DatePicker + TimePicker, field validation, শুধু বদলালে Save enabled, বাতিল, pack-বদলের সতর্কতা)।

**সেটিংস (drawer থেকে):** theme System/Light/Dark · সংখ্যার ভাষা বাংলা/English · notification on/off + system permission অবস্থা · হিসাবের উৎস Auto/NetworkStats/Root + usage-access অবস্থা/button + background update অবস্থা/"এখনই update" · **calibration** (হারানো GB যোগ, operator মোট মেলানো, adjustment তালিকা/মোছা) · export দিনের CSV / app CSV / JSON backup (share sheet, FileProvider) + JSON import (preview confirm, merge-এ হিসাব কমে না) · widget pin · archive pack তালিকা (switch/মোছা) · reset ৩ স্তর (alert flag / বর্তমান pack archive-সহ / সব history দুই ধাপ confirm) · সম্পর্কে।

**Widget:** বাকি GB hero + progress + ব্যবহৃত/সীমা/% + আজ/বাজেট + update সময়/stale চিহ্ন, light/dark layout আলাদা।

**Plan:** নিরাপদ দৈনিক বাজেট, কতদিন যাবে (range), কোন app কমালে কতদিন বাড়বে, OTT honest note — সব হোমে।

Design: emerald token (light/dark আলাদা designed), gradient/emoji/rainbow নেই, tabular সংখ্যা (`tnum` + ডান-সারি), radius hierarchy, hairline border, skeleton loading, প্রতিটা control real (dummy নেই)।

## ৪. কী verify হলো (সংখ্যাসহ)

- **Build:** `./build.sh :app:assembleOptimized` — BUILD SUCCESSFUL (R8 minify + shrink, offline Gradle)। APK 1,893,007 byte (~1.81MB; v2 ছিল 1,334,387)।
- **Badging (aapt2):** package `com.primemonir.datatracker`, **versionCode 3, versionName 3.0.0**, minSdk 26, targetSdk 37। Permission: POST_NOTIFICATIONS, RECEIVE_BOOT_COMPLETED, PACKAGE_USAGE_STATS, QUERY_ALL_PACKAGES।
- **Unit test: ২৬টা, সব pass** (EngineTest ৮ + V3Test ১৮)। Spec-এর regression সহ: `ledgerNeverShrinks` (26–27 হারালেও মোট 6.17GB থাকে + STALE_SOURCE), `todayOverBudgetNeverSafe` (DANGER), `reconcileBackfillGap`, `avgCompleteExcludesPartialFirstDay`, `projectionWeightedRange`, `appInsightDaysGained`, `weekCompareCompleteOnly`, `prorateConservation`, `uidSpecialBuckets`, `exportRoundTrip`, `ledgerFormatRoundTrip`, `edgeStates`, `alertDedupeAndPriority`, `dhakaDayBoundary`, `wifiSeparateAndTotal`, `calibrationAdjustment`, `missingDaysPartialHistory`, `importMergeNeverShrinks`।
  - **সৎ নোট:** Gradle-এর `:app:testDebugUnitTest` এই VM-এ test worker-এর localhost connection sandbox-এ আটকে ব্যর্থ হয় (`Peer did not prove it holds the expected connection token` — code-এর ব্যর্থতা নয়)। তাই একই compiled test class manual JUnitCore দিয়ে চালানো হয়েছে: `OK (26 tests)`, exit 0। Test compile Gradle দিয়েই হয়েছে (`compileDebugUnitTestKotlin` SUCCESS)।
- **Signer (apksigner):** v3 cert SHA-256 `5a7f05a4def16de3c67e8233a202d46cbd19753d5bdda64f364432cb210f713a` (CN=Android Debug) — **v2-এর `e02402e8…`-এর সঙ্গে মেলেনি**, কারণ দেখো §৫।

## ৫. কী হয়নি / ঝুঁকি (honest)

1. **Signer বদলে গেছে — v2-এর উপরে update install হবে না।** v2-এর debug keystore file কোথাও পাওয়া যায়নি (পুরো workspace-এর সব keystore/jks যাচাই করা হয়েছে; audit আগেই এই ঝুঁকি লিখেছিল — "keystore repo-তে নেই, ~/.android-ও নেই")। এই VM-এ AGP নতুন debug key তৈরি করেছে (`/root/.android/debug.keystore`, আজকের build-এ)। অর্থাৎ Prime-কে **v2 uninstall করে v3 install** করতে হবে; v2-এর config/cache যাবে (pack config default-ই বর্তমান pack, তাই ক্ষতি কম; netstats history ফোনে থাকলে v3 প্রথম collect-এ ledger আবার বানাবে, হারানো 26–27 calibration দিয়ে মেলাতে হবে)।
   - ভবিষ্যতের জন্য fix: বর্তমান keystore `prime-data-app/debug.keystore`-এ সংরক্ষণ করে `signingConfig`-এ বেঁধে দেওয়া হয়েছে (standard debug password)। Rebuild-এ cert একই (`5a7f05a4…`) যাচাই করা। **এই keystore file হারালে আবার একই সমস্যা** — Prime/coordinator-কে এর backup রাখতে হবে। Source ZIP-এ keystore দেওয়া হয়নি (নির্দেশ অনুযায়ী)।
2. **Phone install হয়নি।** কোনো device-এ চালানো হয়নি — permission flow, NetworkStats-এর আসল মান, widget, alarm, drawer/chart-এর চোখে দেখা premium ভাব — কিছুই device-এ প্রমাণিত নয়। "Premium হয়ে গেছে" দাবি করা হচ্ছে না; Prime-এর চোখের verdict বাকি।
3. **Spec থেকে বাস্তবসম্মত বিচ্যুতি:**
   - App snapshot per-day ইতিহাস নয় — pack-মোট + আজকের snapshot জমে; app insight-এর দৈনিক হার elapsed দিন দিয়ে (শেষ-৩-দিন app গড় নয়)।
   - OTT-বাদ estimate toggle করা হয়নি (engine spec-এ open decision ছিল); OTT honest note সবসময় দেখা যায়।
   - Unused dependency (coroutines/lifecycle) সরানো যায়নি — সরালে offline version resolution ভাঙে (lifecycle 2.6.1 cache-এ নেই, যাচাই করা)। Direct ব্যবহার নেই, কিন্তু version force-এর জন্য লাগে।
   - Hourly pattern derived stat (peak hour/night share) আলাদা করে দেখানো হয়নি; heatmap-এ pattern চোখে পড়ে।
   - Export "Save করো" (SAF create document) আলাদা button নেই; share sheet দিয়ে file পাঠানো/সেভ করা যায়। Import আছে।
4. NetworkStatsManager-এ subscriberId null — dual-SIM হলে সব SIM-এর mobile একসঙ্গে গুনবে (footnote-এ লেখা)। Root mode-এ dumpsys subscriberId-ওয়ালা ident ধরে, তবে SIM আলাদা করা হয় না।
5. Background alert ৬-ঘণ্টা cadence-এ সীমাবদ্ধ (inexact alarm, Doze-এ দেরি সম্ভব) — সেটিংসে লেখা আছে।

## ৬. Prime-এর phone check list

1. **Install:** v2 uninstall করো (signer বদলেছে বলে update হবে না), তারপর `Prime-Data-Tracker-v3.0.0.apk` install করো। Pack config default-এই Robi 50GB, 26 Dec–25 Jan থাকবে; প্যাক tab-এ মিলিয়ে দেখো।
2. **Permission:** app খুললে "হিসাব পড়ার অনুমতি লাগবে" banner আসবে → "অনুমতি দাও" → তালিকা থেকে Prime Data Tracker → Usage access চালু → ফিরে এসো (নিজে refresh হবে)। Notification permission-ও দাও।
3. **মোট মেলাও:** হোমে মোট খরচ দেখো। Android history-তে 26–27 Dec থাকলে মোটে সেটা থাকবে; না থাকলে data-gap banner + "তথ্য নেই" দিন দেখাবে।
4. **Calibration (3.71GB):** মোটে 26–27 Dec-এর হিসাব **না থাকলে** — ☰ → সেটিংস → হিসাব সংশোধন → "হারানো খরচ (GB)" ঘরে **3.71** বসিয়ে "যোগ করো"। মোট তখন আজকের খরচ + 3.71 হবে (28 Dec-এর হিসেবে ~6.17GB)। মোটে আগে থেকেই থাকলে যোগ কোরো না (দুইবার হবে)। ভুল হলে একই জায়গার তালিকা থেকে মুছতে পারবে।
5. **আজ বনাম বাজেট:** হোমে আজকের বাজেট bar আর insight দেখো — আজ বাজেট ছাড়ালে insight-এ সেটাই আগে বলবে, "নিরাপদ" বলবে না।
6. **WiFi:** হোমের Mobile/WiFi card আর App tab-এর WiFi chip-এ WiFi খরচ আসছে কিনা; Settings → Data usage-এর সঙ্গে আজকের mobile/WiFi মিলিয়ে দেখো।
7. **App tab:** Mobile/WiFi/মোট, পুরো pack/আজ, search, sort বদলে দেখো; একটা app-এ চাপ দিয়ে bottom sheet।
8. **দিন tab:** chart bar-এ চাপ/টেনে tooltip, heatmap cell-এ চাপ।
9. **Drawer/settings:** ☰ থেকে সেটিংস — theme Light/Dark বদল, সংখ্যার ভাষা English করে দেখো, export JSON share করে file আসে কিনা।
10. **Widget:** হোম স্ক্রিনে widget যোগ করে বাকি/আজ/বাজেট/update সময় দেখো; dark mode-এ রং মেলে কিনা।
11. **Pack form:** প্যাক tab-এ তারিখে চাপ দিলে DatePicker, সময়ে চাপ দিলে TimePicker আসে কিনা (Save না করে বাতিল করে বের হও)।
12. Screenshot পাঠাও — বিশেষ করে হোম, calibration-এর পরের মোট, আর কোথাও bulky/ভাঙা লাগলে সেটা।
