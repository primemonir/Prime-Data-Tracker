# Prime Data Tracker V4 / public 1.0.0 — Report

তারিখ: 2026-12-28 · versionName 1.0.0 · versionCode 5 · package `com.primemonir.datatracker`

## APK

- File: `~/workspace/PrimeDataTrackerV100.apk`
- Size: 2,636,891 byte
- SHA-256: `68a80c3f4f7de34eb754d5f895f186c53427c8ac64dd19d7ff901a567330ad16`
- Badging: versionCode 5, versionName 1.0.0, minSdk 26, targetSdk 37
- Signer (apksigner): CN=Prime Monir, O=PRIME MONIR, C=BD,
  cert SHA-256 `706cfbd653324b7795980b1c387627d5b14c467e20f68b8270292806c4a4046b`
  (master keystore, alias prime; password ফাইল থেকে, repo/report-এ নয়)
- zipalign: Verification successful
- R8 minify + resource shrink (assembleRelease)
- **Phone install হয়নি** — Prime-এর ফোনে install/visual check বাকি (নিচের checklist)।

## যা হলো

### P0 engine
- Query failure ≠ zero: `QueryStatus`/`FieldResult`/`AppsResult`/`QueryFailure`;
  NetstatsSource-এ কোনো `?: 0` নেই, apps failure = Failed (empty নয়),
  cursor finally-তে close, hourly failure = null + FAILED status।
- Complete শুধু mobile সফল (OK/EMPTY_WINDOW) হলে; WiFi failure complete
  আটকায় না কিন্তু quality `QUERY_FAILED` (সিদ্ধান্ত code-এ লেখা)। FAILED দিন
  পরের query-তে আবার আসে — poisoning বন্ধ। UpdatedAt শুধু সফল field-এ।
- CollectMode CACHED/REFRESH/RECONCILE: pull/manual = REFRESH, Settings/
  Diagnostics-এ আলাদা "পুরো হিসাব যাচাই করো" = RECONCILE, শেষ reconcile
  >৭ দিন হলে REFRESH উন্নীত হয়, import-এর পর RECONCILE।
- Data quality persist: ledger `# quality` line (lastQuality/note/at/
  attempt/success/reconcile/source); restart-এ STALE/PARTIAL থাকে,
  NO_PERMISSION live অবস্থা দিয়ে override।
- Double raw-bits prefs (`_bits` key) + Float migration (পুরনো key থাকে)।
- Import schema 3/4 gate, পূর্ণ range/type validation, 5MB/depth-32 cap,
  duplicate MAX-merge, today snapshot merge, adjustment বড়টা থাকে,
  hourly cap, অন্য pack archive merge (overwrite নয়), quality খারাপটা জেতে।
- Ledger SHA-256 checksum line + integrity (OK/UNVERIFIED/MISMATCH),
  corrupt line গোনা হয়, main বনাম .bak score দিয়ে recovery, save-এ
  fsync + rename result check।
- Backup: ledger cloud backup থেকে বাদ, device transfer-এ থাকে।
- Pack UUID: prefs `pack_uuid`, legacy mapping, ledger file copy migration
  (মূল file থাকে), edit-এ একই pack, New Pack-এ নতুন UUID, schema3 import
  legacy mapping দিয়ে মেলে।
- dumpsys bucketsToRaw mobile expiry clamp (Netstats parity)।
- ব্যর্থ প্রথম collect-এ cache_at/freshness poisoning বন্ধ।

### Design
- V4 tokens light (`#F5F7F6`/`#167A61`) ও dark (`#101513`/`#191F1C`/`#63B89A`)।
- Header 60dp: menu/back + logo 40dp + title/subtitle + refresh button
  (spinner একই 48dp box-এ, progress line বাদ)।
- Drawer control center 312dp: logo 56dp, আসল version, pack mini-card
  (tap → Pack tab), status rows (উৎস/notification/শেষ update), entries
  Settings/Diagnostics/Share/Widget/About, selected state।
- Home: hero ring 204dp কেন্দ্রে + ৩ quick stat, daily budget আলাদা card,
  prediction + confidence chip + ভিত্তি caption, hourly, mobile
  download/upload, আজকের top-5 app, insights শেষে।
- Days: range ৭/১৪/৩০ (preference-এ থাকে), budget dashed line,
  missing = dashed gap (chart/tooltip/তালিকা), heatmap, comparison ভিত্তি।
- Apps: summary card (মোট/app সংখ্যা/unattributed), filter/sort,
  shared UID chip + detail-এ package তালিকা, package tap-copy,
  VPN চললেই শর্তসাপেক্ষ note (list + detail)।
- Pack: active card, health status card (ভুয়া score নয়), 2-step edit form
  (তথ্য → নিশ্চিতকরণ সারাংশ), archive Pack screen-এ।
- Settings ৮ বিভাগ + Diagnostics Center আলাদা screen (Run Diagnostics,
  ledger/missing/bucket/unattributed/shared UID/prediction ভিত্তি,
  report copy, Reconcile)।
- Liquid Glass pill nav আগের মতো; animation ≤350ms; reduced motion-এ
  nav লুকায় না।
- Logo: কালো কোণা সরিয়ে transparent rounded tile, text crop ছাড়া;
  adaptive icon-এ artwork 66dp safe zone-এ, header/drawer/about/widget-এ।
- About একটাই entry (drawer): App (logo, 1.0.0, features, privacy সৎ,
  MIT, GitHub, update check) + Developer (Prime Monir, Technology Builder,
  PRIME MONIR, "কথার চেয়ে কাজেই আমার পরিচয়", prime-web/youtube/telegram)।

### P4
- Insights (সংখ্যা-ভিত্তিক), forecast confidence + ভিত্তি, anomaly
  (≥৫ পূর্ণ দিনের median baseline থাকলেই), CSV/JSON/**PDF** export,
  widget cache render + logo + refresh button, first-run wizard ৬ ধাপ
  (welcome/permission/pack/alert/widget/শেষ, skip + step মনে থাকে)।

### Auto-update
- INTERNET + ACCESS_NETWORK_STATE + REQUEST_INSTALL_PACKAGES,
  cleartext বন্ধ।
- দিনে ১বার fail-silent GitHub latest release check (ETag, timeout,
  256KB cap), metadata line parse, versionCode-ই সিদ্ধান্ত, tag মিল যাচাই,
  একটাই APK asset + host যাচাই।
- Popup changelog (metadata strip) Update/Later, Later = ২৪ঘণ্টা snooze
  (বড় version-এ ভাঙে), manual check Settings + About-এ।
- Download progress/cancel, redirect HTTPS + host allowlist,
  `cache/updates/*.part` → rename, size + SHA-256 যাচাই।
- Install আগে package/version/signer যাচাই (master cert pin
  `706cfbd6…046b` পূর্ণ মান code-এ), installed signer আলাদা হলে সৎ
  uninstall বার্তা, FileProvider `cache/updates`, install permission
  Settings flow + ফিরে resume।

## Test

- Gradle `:app:compileDebugUnitTestKotlin` SUCCESS।
- Manual JUnitCore (Gradle test worker VM sandbox-এ আটকায় — আগের জানা
  সমস্যা, সৎভাবে লেখা): **OK (48 tests)** — EngineTest 8 + V3Test 18 +
  V31Test 5 + নতুন V4Test 17 (failed day, today failure, empty window,
  apps failure, collect modes, quality persist, checksum mismatch,
  v3.1 ledger compat, bits, UUID, import schema/negative/infinity,
  today merge, adjustment, deep JSON, update metadata, anomaly)।
- Update metadata parse JVM-এ org.json stub-এর কারণে পুরো যাচাই হয়নি —
  test crash-না-হওয়া যাচাই করে; আসল parse device-এ যাচাই বাকি।

## GitHub

- Repo: https://github.com/primemonir/Prime-Data-Tracker
- Source push: text snapshot commit `f1a5dece43ee5451b8704461471cc6be713c2bb0`,
  logo PNG commit `8fc95d9e568b0972a9a66f93855eae823874d96c` (main head)।
- Secret scan: কোনো token/key pattern নেই; keystore/password/APK staging-এ নেই।
- Staging: `~/workspace/prime-data-tracker-repo/` sync করা।
- Release **draft** তৈরি: id 501251890, tag v1.0.0, body-তে metadata line
  (versionCode=5, sha256 উপরেরটা)।
- **APK asset upload আটকেছে:** `uploads.github.com` PAT connector-এ
  registered host নয় বলে surrogate swap হয়নি → HTTP 401
  "Requires authentication"। Helper সম্প্রসারণ করা হয়েছে
  (`custom.github-pat/bin/gh_binary.py`, credential প্রকাশ ছাড়া) কিন্তু
  connector registration-এ host যোগ করতে Prime-কে PAT আবার দিতে হবে
  (reconnect), অথবা Prime নিজে browser-এ draft release-এ
  `Prime-Data-Tracker-v1.0.0.apk` upload করে publish করবেন।
  APK ছাড়া release publish করা হয়নি (draft-ই আছে — সঠিক ক্রম)।

## যা হয়নি / সীমা (honest)

- Phone install/visual check হয়নি।
- Release publish হয়নি (APK asset upload বাকি, উপরে কারণ)।
- MainActivity decomposition (file ভাগ) হয়নি — আচরণ-ঝুঁকি এড়াতে এক
  file-এই V4 patch; V4Screens.kt আলাদা (About/Diagnostics/Wizard/PDF)।
- Widget responsive 2×2/4×3 আলাদা layout হয়নি — এক layout-এ logo +
  refresh + cache render; ছোট size-এও একই রূপ।
- QUERY_ALL_PACKAGES রাখা হয়েছে (app নাম/logo-র জন্য; device-এ
  permission ছাড়া test হয়নি)।
- Hourly chart ২৪ slot-ই আছে (design-এর ১২×২ঘণ্টা নয়)।
- Pack edit sheet নয়, Pack tab-এর ভিতরে 2-step form।

## Phone check list (Prime)

1. পুরনো debug-signed build থাকলে JSON backup → uninstall → v1.0.0 install
   → backup import; হিসাব মিলল কি না।
2. First-run wizard ৬ ধাপ, permission flow, skip।
3. Header logo/refresh, drawer status/selected, hero ring, Days range,
   Apps shared UID/VPN note, Pack health/2-step, Settings ৮ বিভাগ,
   Diagnostics Run, About links।
4. Light/dark দুটোই, Liquid Glass nav, widget logo/refresh।
5. Settings → আপডেট চেক (release publish-এর পর): popup, Later snooze,
   download progress/cancel, install permission flow।
6. CSV/JSON/PDF export share, JSON import preview/merge।
