# Changelog
## 1.0.0 (final public, versionCode 6) — 2026-12-31
- App Update System: dual-source updater — Prime Web (primemonir.netlify.app/api/app-updates) প্রথমে, GitHub prime-downloads mirror দ্বিতীয়, GitHub release শেষ fallback; announcement (একবার), maintenance lock, force/min-supported update, rollout; manual check-এ নতুন না থাকলে "App Already Up To Date — Latest Version"।
- Header-এ refresh button নেই — হিসাব update শুধু pull-to-refresh-এ (Prime-এর সিদ্ধান্ত)।
- R8 full-mode minify + resource shrink, master keystore signed; পুরনো 1.0.0 (code 5)-এর ওপরে সরাসরি update install হবে, হিসাব থাকবে।
## 1.0.0 (public, versionCode 5) — 2026-12-28
- V4 engine: query failure ≠ zero (Result status, FAILED দিন complete নয়, partial retry), CollectMode CACHED/REFRESH/RECONCILE, data quality persist, Double raw-bits prefs, import schema/range validation + today snapshot merge, ledger SHA-256 checksum + .bak recovery, cloud backup থেকে ledger বাদ, Pack UUID migration (legacy compatible)।
- Design: V4 tokens light/dark, 60dp header logo+refresh, drawer control center, hero ring 204dp, Days ৭/১৪/৩০ + budget dashed + missing=gap, Apps summary/shared UID/VPN note, Pack health + 2-step form, Settings ৮ বিভাগ + Diagnostics Center, Liquid Glass pill nav, reduced motion।
- Logo সব জায়গায় (adaptive icon safe zone, header/drawer/about/widget), About App + About Developer এক entry-তে।
- Auto-update: দিনে ১বার GitHub latest release check, popup + ২৪ঘণ্টা snooze, download progress/cancel, size+SHA-256+package/version/signer যাচাই।
- Insights/forecast confidence/anomaly, CSV/JSON/PDF export, first-run wizard।
## 3.1.0 — 2026-12-28
- Perf: tab switch-এ double compose বন্ধ; App/দিন তালিকা আসল lazy (items + key), app icon LruCache + background load।
- Perf: collect freshness gate (৫ মিনিট) + single-flight; pull-to-refresh force collect; UID→app নাম memoization।
- Perf: startup-এ ledger background thread-এ (আগে skeleton); @Immutable + remember derived list; ring/skeleton animation draw phase-এ; formatter constant; Fmt-তে String.format বাদ।
- Perf: finalized পুরনো দিনের query বাদ (আজ + আগের ২ দিন + অসম্পূর্ণ দিন; manual refresh-এ পুরো backfill) — ledger/device-total cross-check আগের মতোই।
- Design: Liquid Glass floating pill bottom nav (translucent, sliding indicator, scroll-এ hide/show); drawer-এ content scale/fade; slim header (refresh button নেই); সব tab-এ rubber-band pull-to-refresh।
- Signing: master keystore দিয়ে signed — আগের debug-signed build-এর ওপরে update হবে না, export করে uninstall করে install করতে হবে। পরের update একই key-তে in-place হবে।
## 2.0.0 — 2026-12-26
- Fix: header status-bar overlap, ভাঙা টাকার format, আংশিক দিনের ভুল গড়/লাল pace bar, bottom nav padding, ভুয়া সপ্তাহ-তুলনা।
- Prediction confidence + smart insight + top app (হোম), app sort/filter/detail, pack cancel + validation।
- Emerald premium design system, R8 minify + resource shrink, duplicate-collect lock।
- ৮ unit test, documentation।
## 1.0.0 — 2026-12-26
- প্রথম app release: ৪ tab, root netstats হিসাব, widget, সতর্কতা।
