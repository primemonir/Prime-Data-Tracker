# Prime Data Tracker

**বাংলা:** মোবাইল ডাটা প্যাকের হিসাব রাখার Android app — কত GB বাকি, আজ কত খরচ, নিরাপদ দৈনিক বাজেট কত, এই গতিতে প্যাক কতদিন যাবে। WiFi আর mobile data আলাদা ও মোট, app অনুযায়ী খরচ, দিনভিত্তিক ইতিহাস যা হারায় না।

**English:** An Android app that tracks your mobile data pack — remaining GB, today's usage, safe daily budget, and how long the pack will last at the current pace. WiFi and mobile data tracked separately and together, per-app usage, and a daily history ledger that never silently shrinks.

## Features / যা আছে

- Pack হিসাব: বাকি GB, মেয়াদ, নিরাপদ দৈনিক বাজেট, projection range ও আস্থা স্তর
- আজ বনাম বাজেট সতর্কতা — আজ বাজেট ছাড়ালে কখনো "নিরাপদ" বলবে না
- WiFi + mobile আলাদা ও মোট, app-wise (Mobile/WiFi/মোট × পুরো pack/আজ)
- Persistent daily ledger — Android history থেকে পুরনো দিন সরে গেলেও হিসাব হারায় না
- Manual calibration (হারানো খরচ যোগ / operator-এর মোটের সঙ্গে মেলানো)
- কোন app কমালে কতদিন বাড়বে — actionable plan
- Liquid Glass floating pill navigation, drawer, rubber-band pull-to-refresh
- Light/dark theme, Bengali UI, widget, threshold alerts
- Export CSV/JSON, import backup
- NetworkStatsManager primary (root লাগে না), root fallback

## Honest limits / সীমাবদ্ধতা

- Operator-এর FUP গণনায় OTT-unlimited অংশ বাদ যেতে পারে — app-এর হিসাব Android-এর netstats অনুযায়ী, operator-এর হিসাবের সঙ্গে হুবহু নাও মিলতে পারে।
- Dual-SIM হলে সব SIM-এর mobile একসঙ্গে গুনবে।
- Background alert সর্বোচ্চ ~৬ ঘণ্টা দেরি হতে পারে।

## Build

Android Studio দিয়ে project খুলুন, অথবা Gradle দিয়ে:

```bash
./gradlew :app:assembleOptimized
```

`optimized` build type-এ R8 minify + resource shrinking চালু। Signing keystore repo-তে নেই — নিজের keystore দিয়ে sign করতে হবে।

## License

MIT — দেখুন [LICENSE](LICENSE)।

Developed by **Prime Monir** (প্রাইম মনির), Bangladesh.
