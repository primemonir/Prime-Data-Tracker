# Prime Data Tracker — Android App v1.0.0 (public)

Robi pack-এর data হিসাব এখন সরাসরি app-এ। ঢুকলেই সব দেখা যাবে —
Termux/dashboard file খোলার ঝামেলা শেষ।

## v1.0.0-তে নতুন (V4)
- অনেক কম lag: App তালিকা lazy + icon cache, tab বদল instant,
  অকারণ collect বন্ধ (৫ মিনিটের মধ্যে আবার নয়)।
- Liquid Glass floating pill navigation — scroll করলে লুকায়,
  ওপরে scroll করলে ফিরে আসে। সব tab-এ টেনে refresh।
- হিসাবের নিয়ম আগের মতোই: ledger-ই source of truth, মোট কমে না।

## Install

1. `PrimeDataTrackerV31.apk` install করো।
   **আগের version (v3.0 বা তার আগের) থাকলে:** v3.1.0 master key দিয়ে
   signed, আগেরটা debug key — সরাসরি update হবে না। আগে app-এর
   সেটিংস থেকে **JSON backup export** করে, পুরনোটা uninstall করে,
   তারপর v3.1.0 install করে backup import করো। এরপরের সব update
   একই key-তে সরাসরি হবে, uninstall লাগবে না।
2. **KernelSU Next → Superuser**-এ গিয়ে **Prime Data Tracker**-কে Allow করো।
   (KernelSU Next-এ popup আসে না, নিজে Allow করতে হয় — root ছাড়া
   netstats পড়া যায় না।)
3. App খোলো। Notification permission চাইলে Allow দাও (সতর্কতার জন্য)।

## যা যা আছে

- **হোম tab** — ring-এ মোট খরচ/৫০GB, বাকি, নিরাপদ দৈনিক বাজেট,
  মেয়াদ, আজ খরচ, দৈনিক গড়, এই গতিতে কবে শেষ, গতির bar,
  আজ কোন সময়ে কত (২-ঘণ্টার slot chart), download/upload আলাদা।
- **দিন tab** — শেষ ১৪ দিনের chart, সবচেয়ে বেশি/কম দিন,
  সপ্তাহের তুলনা, দিনভিত্তিক পুরো তালিকা।
- **App tab** — কোন app-এ কত গেল, **ফোনের আসল app logo** সহ,
  download/upload আলাদা, search ও sort।
- **প্যাক tab** — pack-এর পুরো হিসাব (প্রতি GB খরচ, বাকি data-র দাম),
  হিসাব share, আর **pack setting** — নতুন pack কিনলে নাম/সীমা/দাম/
  তারিখ এখান থেকে বদলে দিলেই হবে।
- **Widget** — home screen-এ বসালে খরচ/বাকি সবসময় চোখে পড়বে।
- **সতর্কতা notification** — ৪০GB ও ৪৫GB পার হলে নিজে জানাবে।
- হিসাব প্রতি ৬ ঘণ্টায় নিজে update হয়। Dark/light system অনুযায়ী।

## হিসাব কতটা সৎ

- উৎস Android-এর নিজের netstats history (root দিয়ে পড়া) —
  শুধু mobile data, WiFi/VPN/IMS বাদ।
- Bucket দিন/pack সীমানা পার হলে আনুপাতিক ভাগ হয়; ভবিষ্যতের
  bucket হিসাবে ঢোকে না (v2 engineering fixগুলো app-এও আছে)।
- Operator OTT-unlimited অংশ (WhatsApp/imo ইত্যাদি) FUP গণনা থেকে
  বাদ দিতে পারে, ফোন সব byte গোনে — তাই সামান্য পার্থক্য স্বাভাবিক।
- সব হিসাব ফোনেই থাকে, কোথাও পাঠানো হয় না।

## সৎ নোট

- APK master key দিয়ে signed, R8 optimized build।
- ফোনে install-এর পরেই আসল proof — root Allow না দিলে app
  পরিষ্কার করে বলে দেবে কী করতে হবে।
