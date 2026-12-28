# Changelog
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
