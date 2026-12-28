# Data Calculation Spec
- Total = pack period-এ mobile+metered dev bucket-এর rx+tx; dev না থাকলে app bucket যোগ। WiFi/VPN/IMS বাদ, duplicate bucket (একই src+st) বড়টা।
- Bucket সীমানা (pack start / মধ্যরাত / ২-ঘণ্টা slot) পার হলে আনুপাতিক ভাগ। ভবিষ্যতের অংশ বাদ।
- Remaining = max(0, limit − used); % = used/limit×100 (limit 0 হলে 0)।
- নিরাপদ বাজেট = remaining / বাকি দিন। দৈনিক গড় = used / elapsed দিন, শুধু elapsed ≥ ১ দিন হলে; নইলে "হিসাব জমছে"।
- Prediction: remaining/গড়; আস্থা পূর্ণ দিনের সংখ্যায় (<১ তথ্য নেই, ১ কম, ২–৬ মাঝারি, ≥৭ উচ্চ)।
- প্রতি GB = দাম/limitGB; খরচের দাম + বাকির দাম = pack দাম (test-এ প্রমাণিত)।
- একক: 1 GB = 1e9 byte (operator-এর হিসাবের সঙ্গে মিলিয়ে)। Rounding শুধু display-তে।
- App % denominator = মোট mobile খরচ; unattributed আলাদা (ভাগ করে দেওয়া হয় না)।
