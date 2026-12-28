# Architecture
UI (Compose, 4 tab: হোম/দিন/App/প্যাক) → Store (config SharedPreferences, cache, notification, 6h alarm, widget) → Engine (parser + compute, pure Kotlin, Android-মুক্ত — unit testযোগ্য)।
Calc object: সব formula এক জায়গায়। Fmt: format এক জায়গায়।
Collect: single-instance lock, background thread, UI-তে শুধু ফলাফল।
Root: `su -c dumpsys netstats detail` (argument-based ProcessBuilder, shell interpolation নেই)।
