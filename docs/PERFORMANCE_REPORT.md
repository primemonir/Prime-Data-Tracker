# Performance Report
- R8 full mode + resource shrinking (optimized/release): APK 13.2MB debug থেকে কমেছে (final size release note-এ)।
- Collect UI thread-এর বাইরে; duplicate refresh lock; LazyColumn app list (key=uid)।
- Icon bitmap remember(pkg) cache।
- মাপা হয়নি: আসল device-এ frame time / 60Hz — দাবি করা হচ্ছে না। Device test বাকি।
