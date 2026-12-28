# Prime Data Tracker V4 — Design / UI Spec

> Status: **spec only — code edit নয়।** ভিত্তি: v3.1.0 source (`MainActivity.kt` 3962 line, একটাই UI file), `docs/V3-DESIGN.md`, UI/UX Pro Max skill, Prime-এর design law (slim premium, bulky/cartoon নয়, gradient/emoji/rainbow নয়, light+dark, mobile-first, duplicate entry নয়, প্রতিটা control real), আর নতুন logo `~/workspace/user/files/12994_20_n6d0.png` (সবুজ P, SIM, signal bar, GB gauge, "PRIME DATA TRACKER" text; 1254×1254)।
> Implementation ধারণা: Jetpack Compose + Material 3, offline, chart Compose `Canvas`-এ, external chart/UI library নয়।

## ১. Industry / Audience / Job / Trust

- **Industry:** personal-finance ধাঁচের utility dashboard — data pack টাকার মতো সীমিত সম্পদ, app তার হিসাবরক্ষক।
- **Audience:** Prime নিজে + Robi prepaid pack user; এক হাতে, দিনে কয়েকবার, ৩ সেকেন্ডের জন্য খোলে।
- **Primary job:** খুললেই উত্তর — "কত বাকি, আজ কত খরচ, এই গতিতে মেয়াদ পর্যন্ত চলবে কি না।"
- **Trust signal:** আসল netstats হিসাব, confidence সহ সৎ prediction, missing data-কে missing বলা (fake 0 নয়), সব হিসাব ফোনে — calm, dense, সংখ্যা-নির্ভর।

Layout pattern: fintech dashboard — hero balance (ring) → quick stats → budget/prediction → chart → list। Marketing hero, তিনটা identical feature card, gradient wash — নিষেধ।

## ২. Design tokens

### ২.১ Color — light

| Token | Hex | ব্যবহার |
|---|---|---|
| `background` | `#F5F7F6` | page |
| `surface` | `#FFFFFF` | card, sheet, drawer, header |
| `surfaceContainerLow` | `#EDF2EF` | nested box, unselected chip, chart track, skeleton |
| `surfaceContainer` | `#E4ECE8` | input fill, segmented track |
| `surfaceContainerHigh` | `#D8E3DD` | selected/pressed fill, tooltip |
| `onBackground` / `onSurface` | `#14201B` | primary text |
| `onSurfaceVariant` | `#52645B` | secondary text |
| `outline` | `#B9C8C0` | input border, strong divider |
| `outlineVariant` | `#DCE6E0` | card hairline, divider, gridline |
| `primary` | `#167A61` | ring, bar peak, primary button, selected nav/drawer |
| `onPrimary` | `#FFFFFF` | primary-এর উপর text/icon |
| `primaryContainer` | `#D7EFE5` | selected chip, nav indicator, insight tint-এর ভিত্তি |
| `onPrimaryContainer` | `#0B4A3A` | primaryContainer-এর উপর text |
| `secondary` | `#3E7C66` | download series |
| `tertiary` | `#6E97B8` | upload series — একমাত্র নীল, শুধু download/upload জোড়ায় |
| `warn` | `#A85A08` | সতর্কতা text/icon |
| `warnContainer` | `#FBEDD7` | সতর্কতা banner bg |
| `onWarnContainer` | `#5C3803` | warnContainer-এর উপর text |
| `error` | `#BE2A20` | জরুরি/danger |
| `errorContainer` | `#FBE7E4` | জরুরি banner bg |
| `onErrorContainer` | `#7A130C` | errorContainer-এর উপর text |
| `chartBarMuted` | `primary @ 32%` | সাধারণ bar |
| `chartBarMid` | `primary @ 58%` | গড়ের বেশি bar |
| `scrim` | `#0B1512 @ 40%` | drawer/sheet-এর পেছনে |

### ২.২ Color — dark (designed, inverted নয়)

| Token | Hex | ব্যবহার |
|---|---|---|
| `background` | `#101513` | page — সবুজ-ঘেঁষা কালো, pure black নয় |
| `surface` | `#191F1C` | card, sheet, drawer, header |
| `surfaceContainerLow` | `#202824` | nested box, unselected chip, chart track, skeleton |
| `surfaceContainer` | `#27312C` | input fill, segmented track |
| `surfaceContainerHigh` | `#313D37` | selected/pressed fill, tooltip |
| `onBackground` / `onSurface` | `#E3ECE7` | primary text |
| `onSurfaceVariant` | `#9DB0A6` | secondary text |
| `outline` | `#3E4D45` | input border, strong divider |
| `outlineVariant` | `#2A352F` | card hairline, divider, gridline |
| `primary` | `#63B89A` | ring, bar peak, selected nav/drawer |
| `onPrimary` | `#06301F` | primary-এর উপর text/icon |
| `primaryContainer` | `#17402F` | selected chip, nav indicator |
| `onPrimaryContainer` | `#BEE9D6` | primaryContainer-এর উপর text |
| `secondary` | `#8FC7AE` | download series |
| `tertiary` | `#9CC3E0` | upload series |
| `warn` | `#F2B25C` | সতর্কতা text/icon |
| `warnContainer` | `#3A2A12` | সতর্কতা banner bg |
| `onWarnContainer` | `#F8DCB2` | warnContainer-এর উপর text |
| `error` | `#F08A80` | জরুরি/danger |
| `errorContainer` | `#3D1A16` | জরুরি banner bg |
| `onErrorContainer` | `#F5C6C0` | errorContainer-এর উপর text |
| `chartBarMuted` | `primary @ 34%` | সাধারণ bar |
| `chartBarMid` | `primary @ 60%` | গড়ের বেশি bar |
| `scrim` | `#000000 @ 55%` | drawer/sheet-এর পেছনে |

রঙের অর্থ একটাই করে: emerald = স্বাভাবিক/বাকি/positive, amber = সতর্কতা, লাল = জরুরি, নীল = শুধু upload। Gradient কোথাও নয় (ring/bar/button/banner — কোথাও না)। Logo-র সবুজ gradient শুধু logo asset-এর ভিতরেই থাকবে, UI-তে ছড়াবে না। Body text contrast দুই theme-এই ≥ 4.5:1 যাচাই করে token lock করতে হবে; কোনো token fail করলে hex বদলাবে, নিয়ম নয়।

### ২.৩ Typography

Font: system font (Noto Sans Bengali fallback সহ) — offline APK-তে font bundle করে size বাড়ানো নয়, Bengali conjunct system font-এই নির্ভরযোগ্য। Premium আসবে scale/weight/spacing থেকে।

| Token | Size / line-height | Weight | ব্যবহার |
|---|---|---|---|
| `displayNumber` | 36sp / 40sp | SemiBold | ring-এর মাঝে বাকি GB |
| `headline` | 22sp / 28sp | SemiBold | wizard title, sheet-এর বড় সংখ্যা |
| `screenTitle` | 17sp / 22sp | SemiBold | header title, settings বিভাগ title |
| `sectionTitle` | 15sp / 20sp | SemiBold | card section title |
| `statValue` | 17sp / 22sp | SemiBold | quick-stat সংখ্যা |
| `body` | 14sp / 20sp | Normal | insight, list নাম, drawer label |
| `bodyMedium` | 14sp / 20sp | Medium | list primary নাম, button label |
| `bodySmall` | 13sp / 18sp | Normal | secondary বিবরণ, helper text |
| `label` | 12sp / 16sp | Medium | chip, nav label, field label |
| `caption` | 11.5sp / 15sp | Normal | meta, footnote, chart axis, subtitle |

- সব সংখ্যায় `fontFeatureSettings = "tnum"`; বাংলা অঙ্কে tnum নাও মিলতে পারে, তাই list-এ সংখ্যার column end-aligned + নির্দিষ্ট min-width — সংখ্যা নাচবে না।
- Unit (GB/MB/৳) সংখ্যার চেয়ে এক ধাপ ছোট ও `onSurfaceVariant` — যেমন **৪২.৫** GB।
- ALL-CAPS eyebrow, italic/gradient headline word — নিষেধ। Font scale 1.3× পর্যন্ত layout ভাঙবে না (stat grid wrap, ring-এর ভিতরের text shrink নয় — ring বড় হবে, §৬)।

### ২.৪ Spacing / radius / elevation / touch

- **Spacing scale:** 4 / 8 / 12 / 16 / 20 / 24 / 32dp। Page horizontal padding 16dp, card padding 16–18dp, card gap 12dp, section-এর ভিতরে gap 8–12dp, list row horizontal padding 16dp।
- **Radius hierarchy:** chip/pill/nav indicator 999dp (full) · input/button/segmented 12dp · nested box/mini-card 14dp · card 18dp · bottom sheet 24dp (শুধু উপরের কোণ) · dialog 24dp · drawer ডান কোণ 24dp · app icon clip 12dp · logo clip: size-এর 24% (40dp logo → 10dp)।
- **Elevation:** shadow প্রায় নেই — 1dp hairline (`outlineVariant`) + surface স্তরই গভীরতা। একমাত্র shadow: Liquid Glass nav (§১২) আর bottom sheet-এ M3 default। Dark-এ elevation = surface হালকা হওয়া।
- **Touch target:** ≥48dp সব button/icon/chip/switch row; list row ≥56dp; chart scrub area পুরো chart height।
- **Ripple:** shape-aware clip সবসময় — square ripple defect।

## ৩. Logo ব্যবহার — asset নিয়ম ও size

Source logo-তে সাদা rounded-square পটভূমি আর "PRIME DATA TRACKER" text bake করা আছে, কোণায় কালো অংশ আছে (file-টা আসলে JPEG)। তাই asset prep বাধ্যতামূলক:

1. কালো কোণা সরিয়ে rounded-square-এর বাইরেটা transparent করতে হবে — কালো কোণাসহ কোনো জায়গায় বসানো যাবে না।
2. **Text crop করা যাবে না** — কোনো ব্যবহারেই logo-র text কেটে শুধু P রাখা নয়; পুরো artwork (P + SIM + gauge + text) একসঙ্গে scale হবে।
3. Logo-র নিজের সাদা পটভূমি থাকায় dark theme-এও logo সাদা tile হিসেবেই বসবে (hairline border সহ) — dark-এর জন্য আলাদা রঙ বদলানো নয়, invert নয়।
4. Logo-র উপর কোনো badge/dot/text overlay নয়।

| জায়গা | Size | রূপ |
|---|---|---|
| Launcher adaptive icon | 108dp layer-এর ভিতরে artwork **66dp safe zone-এর মধ্যে পুরোপুরি** (কেন্দ্রে, text সহ); background layer logo-র সাদা/সবুজ ধারের সঙ্গে মেলা solid (`#FFFFFF` বা গাঢ় সবুজ — mask-এ কোণা কাটলেও ধার মিলবে) | mask (circle/squircle) যাই হোক, text কাটবে না; ছোট size-এ text পড়া যাবে না — সেটা মেনে নেওয়া trade-off, crop করে "ঠিক" করা নয় |
| Header | 40×40dp, radius 10dp | পুরো logo tile; পাশে title text আলাদা (§৪) |
| Drawer header | 56×56dp, radius 14dp | পুরো logo tile + নাম/version |
| First-run wizard welcome | 96×96dp, radius 24dp | কেন্দ্রে, title-এর উপরে |
| About (drawer থেকে) | 112×112dp, radius 28dp | কেন্দ্রে + version + এক লাইন বিবরণ |
| Widget (4×2 ও বড়) | 28×28dp, radius 7dp | pack নামের বামে |
| Widget (2×2 ছোট) | logo নয় | জায়গা সংখ্যার জন্য; logo বসালে text অপাঠ্য ভিড় হবে |
| Share report header | 48×48dp | report-এর উপরে বামে |
| Notification small icon | logo নয় | আলাদা monochrome vector (signal bar) — Android নিয়ম, রঙিন logo small icon-এ চলে না |
| Splash (যদি থাকে) | 120dp, background token-এর উপর | system splash API; আলাদা splash screen বানানো নয় |

## ৪. Header (60dp) + refresh coordinator

- Height **60dp** (status bar padding বাদে), `surface` bg, নিচে hairline `outlineVariant`। Scroll-এ header collapse হয় না, লুকায় না — primary তথ্য সবসময় দৃশ্যমান।
- বাম থেকে ডানে: menu button (48dp target, 24dp icon) · **logo 40dp** · title block (weight 1) · refresh button (48dp target)।
- Title: "Prime Data Tracker" `screenTitle`, এক লাইন। Subtitle `caption`, এক লাইন ellipsis: `<pack নাম> · মেয়াদ <তারিখ> পর্যন্ত · update <সময়>`। হিসাব ৬ ঘণ্টার বেশি পুরনো হলে subtitle-এর আগে 7dp amber dot + শেষে "(পুরনো হিসাব)"।
- Settings/Diagnostics/About screen-এ একই 60dp header: menu-র জায়গায় back arrow, logo থাকে, title বদলে screen-এর নাম, subtitle নেই, refresh button থাকে না (ওই screen-এ refresh-এর কাজ নেই — dead button নয়)।

### Refresh — button ফিরবে, pull-refresh-ও থাকবে, একটাই coordinator

v3.1-এ refresh button সরানো হয়েছিল (শুধু pull-to-refresh); V4-এ **button ফিরবে** — pull gesture সবাই জানে না, আর list-এর মাঝখানে থাকলে pull করা যায় না। দুটো পথ, একটাই যন্ত্র:

- একটাই `RefreshCoordinator`: state `Idle / Refreshing(source) / Failed(message)`। Button tap আর pull — দুটোই `coordinator.refresh(force = true)` ডাকে। Single-flight: চলমান refresh থাকলে দ্বিতীয় ডাক ঢুকবে না (button disabled নয়, tap উপেক্ষা — spinner-ই অবস্থা বলে)।
- Refresh চললে: button-এর icon-এর জায়গায় 20dp spinner (একই 48dp box, layout shift নয়) + pull indicator থাকলে সেটাও ঘোরে — দুটো indicator একই state থেকে, আলাদা হিসাব নয়। v3.1-এর header-নিচের পাতলা progress line **বাদ** — একই কাজের তিনটা indicator duplicate।
- সফল হলে subtitle-এর update সময় বদলায়, snackbar নয় (প্রতিবার "update হয়েছে" বিরক্তিকর)। ব্যর্থ হলে পুরনো হিসাব থেকে যায় + snackbar "হিসাব update হয়নি — আবার চেষ্টা করো" + Retry action (একই coordinator)।
- Resume/auto refresh একই coordinator দিয়ে `force = false` (throttle engine-এর হাতে); UI-তে তার আলাদা indicator নেই, শুধু button spinner দেখায় যদি সত্যিই কাজ চলে।

## ৫. Drawer — system control center

Drawer শুধু menu নয়, app-এর control center: খুললেই pack-এর অবস্থা, permission/alert-এর অবস্থা, আর tab-এর বাইরের সব গন্তব্য। Bottom nav-এর ৪ tab drawer-এ আবার থাকবে না (duplicate entry নিষেধ)।

- **Width:** `min(320dp, screenWidth × 86%)`, সর্বনিম্ন 300dp (ছোট screen-এ 86%-ই জিতবে)। `surface` bg, ডান কোণ 24dp radius, scrim §২ অনুযায়ী। খোলা/বন্ধ M3 default motion (§১২)।
- **Header block (padding 20dp):** logo 56dp + "Prime Data Tracker" (`sectionTitle`) + নিচে `caption` "সংস্করণ ৪.০.০" (version আসল `versionName` থেকে, hardcode নয়)।
- **Active pack mini card:** `surfaceContainerLow` bg, 14dp radius, padding 14dp। ভিতরে: pack নাম (`caption`, muted) · "বাকি **৪২.৫ GB**" (`statValue` বড়) · 6dp progress bar (primary, track `surfaceContainerHigh`) · এক লাইন `caption`: "আজ ১.২ GB · বাজেট ১.৬ GB/দিন · মেয়াদ ৯ দিন বাকি"। Card tap করলে প্যাক tab-এ যায় ও drawer বন্ধ হয় — এটা navigation shortcut, duplicate entry নয় (একই তথ্যের দ্বিতীয় বাড়ি নয়, একই বাড়ির দরজা; তবু card-এ কোনো edit control থাকবে না)।
- **Status block (mini card-এর নিচে, ৩টা status row, প্রতিটা 40dp):** icon 18dp + label `bodySmall` + ডানে অবস্থা chip (`label`, primaryContainer/warnContainer tint):
  1. হিসাবের উৎস — "NetworkStats / Root / Auto" যেটা সত্যিই চলছে।
  2. সতর্কতা notification — "চালু / বন্ধ / permission নেই"।
  3. শেষ update — সময়; ৬ ঘণ্টা পার হলে amber "পুরনো"।
  Status row নিজে button নয়; tap করলে সংশ্লিষ্ট Settings বিভাগে deep-link (উৎস → §১০.৩, notification → §১০.২) — অবস্থা দেখা আর বদলানো একই জায়গায়, drawer-এ আলাদা toggle নয় (দুই জায়গায় একই switch = duplicate control, নিষেধ)।
- **Entries (প্রতিটা 56dp row, icon 22dp + label `body` + প্রয়োজনে trailing `caption`):**
  1. সেটিংস
  2. Diagnostics Center
  3. হিসাব share করো
  4. হোম স্ক্রিনে widget যোগ করো
  5. সম্পর্কে (About)
- **Selected state:** Settings/Diagnostics/About খোলা থাকলে সেই entry-তে `primaryContainer` pill bg (999dp radius, horizontal margin 12dp) + primary icon/label SemiBold। কোনো tab screen-এ থাকলে কোনো entry selected নয় (tab-এর selected অবস্থা bottom nav-এই)। Share/widget action entry কখনো selected হয় না — ওগুলো action, গন্তব্য নয়।
- **Footer:** hairline-এর নিচে `caption` muted: "সব হিসাব ফোনেই থাকে, বাইরে যায় না।" — সাজানো কথা নয়, সত্যি তথ্য; এর বাইরে footer-এ কিছু নয়।
- Back press: drawer খোলা থাকলে আগে drawer বন্ধ, তারপর অন্য নিয়ম (§১২)।

## ৬. Home — ক্রম ও size

Scroll একটাই column, page padding 16dp, card gap 12dp, নিচে nav-এর জন্য 92dp clearance। ক্রম সিদ্ধান্তের ক্রমে — আগে "কত বাকি", তারপর "আজ", তারপর "ভবিষ্যৎ", তারপর বিস্তারিত:

1. **Alert banner (শর্তসাপেক্ষ, সর্বোচ্চ একটা):** warn/error container, 14dp radius, বামে icon 20dp, এক-দুই লাইন বার্তা `bodySmall`, ডানে action text button ("বিস্তারিত" → প্যাক tab, বা "চালু করো" → permission)। একাধিক সমস্যা থাকলে সবচেয়ে জরুরিটা (FUP/মেয়াদ শেষ > permission > পুরনো হিসাব)। স্বাভাবিক অবস্থায় banner নেই, খালি জায়গাও নয়।
2. **Hero card — hybrid ring:** card padding 18dp। উপরে কেন্দ্রে **ring 200dp** (screen width অনুযায়ী 190–220dp clamp: `min(220, max(190, screenWidth − 140))`; font scale বড় হলে 220-র দিকে)। Stroke 14dp, round cap, track `surfaceContainerLow`, শুরু −90° থেকে। Warn/danger সীমার জায়গায় বাইরের ধারে 2dp tick (amber/লাল)। Ring-এর মাঝে: `caption` "বাকি আছে" · `displayNumber` বাকি পরিমাণ (unit ছোট) · `caption` "৫০ GB-এর মধ্যে · ১৫% শেষ"। Ring-এর রঙ অবস্থা অনুযায়ী: স্বাভাবিক primary, warn সীমা পার হলে amber, danger/FUP/মেয়াদ শেষ হলে লাল।
   Hybrid অংশ: ring-এর নিচে hairline, তার নিচে **৩টা quick stat** এক row-তে (প্রতিটা weight 1, মাঝে vertical hairline): আজ খরচ · নিরাপদ বাজেট/দিন · মেয়াদ বাকি (দিন সংখ্যা + নিচে `caption` তারিখ)। Stat value `statValue`, label `caption` muted উপরে।
3. **Daily budget card:** title row "আজকের বাজেট" + ডানে `caption` "বাজেটের ৬২% শেষ"। 10dp bar: ভরা অংশ primary, বাজেট সীমার জায়গায় 2dp tick marker; বাজেট পার হলে পার-হওয়া অংশ amber (আলাদা segment, 2dp surface gap)। নিচে এক লাইন `bodySmall`: "আজ ১.০ GB খরচ · বাজেট ১.৬ GB — আরও ০.৬ GB নিরাপদ" (পার হলে সৎ ভাষায় অতিরিক্ত পরিমাণ)।
4. **Prediction + confidence card:** বামে বড় করে পূর্বাভাস তারিখ (`headline`): "এই গতিতে শেষ ২৩ জানু" + নিচে `caption` "মেয়াদ শেষ ২৫ জানু-এর ২ দিন আগে"। ডানে confidence chip: "আস্থা ৮৫%" (primaryContainer tint; আস্থা কম হলে warn tint)। নিচে pace bar 8dp: গড় গতি বনাম বাজেট, মাঝে ১.০× tick; ratio ≤১ primary, ১–১.২ amber, >১.২ লাল। Caption-এ হিসাবের ভিত্তি এক লাইনে: "শেষ ৭ দিনের গড় ১.৮ GB/দিন ধরে" — confidence কোথা থেকে এলো লুকানো নয়। তথ্য কম থাকলে (নতুন pack, <৩ দিনের হিসাব) prediction-এর জায়গায় সৎ empty: "পূর্বাভাসের জন্য আরও কয়েক দিনের হিসাব লাগবে" — ভুয়া তারিখ নয়।
5. **Hourly card:** title "আজ কোন সময়ে কত" + `caption` "ঘণ্টা অনুযায়ী mobile · bar-এ চাপ/টানো"। ১২টা ২-ঘণ্টার bar, chart height 120dp, bar width slot-এর 55%, উপরের কোণ 4dp radius, baseline hairline। Peak bar primary, বাকি `chartBarMuted`, চলতি slot-এর নিচে 4dp dot। X label প্রতি ২ slot-এ `caption`। Touch scrub: নির্বাচিত bar গাঢ় + tooltip (`surfaceContainerHigh`, 8dp radius, সময় + পরিমাণ SemiBold, x clamp)। Missing slot (হিসাব নেই) = bar নেই, baseline-এ ছোট gap marker — 0 ধরে bar আঁকা নয় (§৭-এর missing নিয়ম এখানেও)।
6. **Download / Upload card:** title "Mobile download / upload"। Stacked bar 10dp, radius 5dp, দুই অংশের মাঝে 2dp surface gap: download `secondary`, upload `tertiary`। নিচে দুই পাশে icon 16dp (ArrowDownward/ArrowUpward, emoji নয়) + পরিমাণ + শতাংশ। WiFi-র হিসাব এই card-এ নয় — WiFi তথ্য Days/Apps-এ যেখানে প্রাসঙ্গিক; Home-এ pack-এর হিসাবই প্রধান (v3.1-এর Mobile/WiFi জোড়া card Home থেকে সরবে)।
7. **Top apps card:** title "আজ সবচেয়ে বেশি খরচ" + ডানে "সব app দেখো" text button (App tab)। Top ৫ app, row 52dp: real launcher icon 36dp (12dp clip, hairline) · নাম `body` এক লাইন · ডানে পরিমাণ SemiBold + নিচে `caption` %। Row tap → App tab-এ সেই app-এর detail sheet। হিসাব না থাকলে empty line, fake app নয়।
8. **Insights card (সবার শেষে):** primaryContainer-এর হালকা tint (surface-এর উপর মেশানো), বামে icon 20dp, ২–৩ লাইন সৎ বাংলা বার্তা `body`। Insight-এর প্রতিটা দাবি আসল সংখ্যা থেকে — সংখ্যা ছাড়া সাধারণ উপদেশ নয়।
9. **Footnote:** `caption` muted — হিসাবের উৎস, OTT-unlimited সতর্কতা (প্রযোজ্য হলে)।

প্রথম loading-এ skeleton: hero + ২ card-এর আকারের `surfaceContainerLow` box, alpha pulse 0.5↔1, 900ms, shimmer gradient নয়। Error হলে আগের হিসাব + amber caption, খালি পর্দা নয়; আগের হিসাবই না থাকলে icon + কারণ + "আবার চেষ্টা" button (coordinator)।

## ৭. Days

ক্রম: range selector → chart → heatmap → comparison → তালিকা।

1. **Range selector:** segmented control (12dp radius track `surfaceContainer`, selected segment `surface` bg + SemiBold + hairline): **৭ দিন / ১৪ দিন / ৩০ দিন**। Default ১৪। বাছাই মনে থাকে (preference)। Range বদলালে chart/তালিকা/পরিসংখ্যান একসঙ্গে বদলায় — অর্ধেক পুরনো, অর্ধেক নতুন নয়।
2. **Bar chart card:** height 140dp। প্রতিদিন এক bar (৩০ দিনে bar সরু হবে, তবু tap target slot পুরোটা)। আজকের bar primary গাঢ় + নিচে "আজ" label; বাকি `chartBarMuted`, বাজেটের বেশি দিন `chartBarMid`। **Daily budget dashed line:** নিরাপদ বাজেটের উচ্চতায় dashed রেখা (`warn` @ 70%, dash 6dp/4dp) + ডান ধারে ছোট label "বাজেট ১.৬ GB" — গড়ের line নয়, বাজেটের line, কারণ সিদ্ধান্তটা বাজেট নিয়ে। (গড় সংখ্যাটা chart-এর নিচে stat হিসেবে থাকবে।) Scrub tooltip: তারিখ + পরিমাণ + বাজেটের তুলনায় ±।
   - **Missing = gap:** যেদিনের হিসাব নেই (app ছিল না, permission ছিল না, ledger-এ নেই) সেদিন bar আঁকা হবে না — baseline-এ 8dp চওড়া dashed-outline gap marker + tooltip-এ "হিসাব নেই"। Missing দিন গড়/তুলনায় ঢুকবে না, 0 ধরা হবে না। সত্যিকারের 0 খরচের দিনে baseline-এ 2dp-এর ছোট tick + tooltip "০ MB" — missing আর zero চোখে আলাদা।
3. **Heatmap card:** শেষ ৭ দিন × ৬টা ৪-ঘণ্টার slot, cell gap 4dp, radius 6dp, cell height 28dp। Alpha ধাপ ৫টা: 0 = `surfaceContainerLow`, তারপর primary 15/35/60/90%। Missing cell: dashed border, ভরা নয়। Row label দিন, column label সময় (`caption`)। Cell tap = tooltip (দিন, সময়, পরিমাণ / "হিসাব নেই")। নিচে legend "কম → বেশি" ৫টা ছোট box। তথ্য কম হলে dashed empty box + কারণ — fake pattern নয়।
4. **Comparison card:** "শেষ ৭ দিন বনাম আগের ৭ দিন" — দুটো horizontal bar (height 12dp, radius 6dp) + ডানে পরিবর্তন chip: খরচ বাড়লে amber tint, কমলে emerald tint (data বাড়া খারাপ — রঙের অর্থ ইচ্ছাকৃতভাবে finance-এর উল্টো)। দুই পাশেই missing দিন বাদ দিয়ে হিসাব, caption-এ "৫ দিনের হিসাব ধরে" জাতীয় ভিত্তি। তথ্য না থাকলে empty box + কারণ।
5. **দিনভিত্তিক তালিকা:** row 52dp — তারিখ (96dp) · mini bar (weight 1, height 6dp) · পরিমাণ end-aligned (min-width 76dp)। আজকের row-তে "আজ" chip। Missing দিনের row-তে bar-এর জায়গায় `caption` "হিসাব নেই", পরিমাণের জায়গায় "—"। Row tap: সেই দিনের hourly sheet (data থাকলে); data না থাকলে row non-clickable — dead tap নয়।

## ৮. Apps

1. **Summary card (সবার উপরে):** ৩টা stat এক row-তে: মোট খরচ (pack সময়ে) · app সংখ্যা · হিসাবের বাইরে (unattributed) পরিমাণ। Unattributed থাকলে লুকানো নয় — সৎ হিসাবই trust। নিচে `caption`: হিসাবের সময়সীমা ("pack শুরুর পর থেকে")।
2. **Search:** filled field, `surfaceContainerLow` bg, 999dp pill, search icon, লেখা থাকলে clear (×)। Placeholder "App খুঁজো"। Height 48dp।
3. **Filter + sort chip row (এক লাইন, horizontally scrollable):** filter chip — সব / User / System (`FilterChip`, selected-এ primaryContainer + check icon)। Sort chip একটা, tap-এ dropdown: খরচ বেশি আগে / নাম / Download / Upload, বর্তমানে tick। Cycle-button নয় — কী বাছা আছে সবসময় দেখা যায়।
4. **App list:** row 64dp — real launcher icon 42dp (12dp clip, hairline) · নাম `bodyMedium` এক লাইন + নিচে `caption` download/upload (icon সহ, package নাম নয় — সেটা detail-এ) · ডানে পরিমাণ SemiBold + `caption` %। Row-এর নিচে পুরো width mini bar 4dp (সবচেয়ে বড় app-এর তুলনায়, primary @ 70%, track `surfaceContainerLow`)। Divider inset (icon-এর পর থেকে)। **Shared UID:** এক UID-তে একাধিক package থাকলে একটাই row — প্রধান app-এর icon/নাম, নামের পাশে `caption` chip "+২ app একসঙ্গে" — একই খরচ দুইবার গোনা বা ভাগ করে দেখানো নয় (ভাগ করা যায় না, মিথ্যা ভাগ নয়)।
5. **Detail sheet (bottom sheet, 24dp top radius, drag handle):** icon 52dp + নাম + package `caption` (tap-এ copy, snackbar "package নাম copy হয়েছে")। বড় সংখ্যা মোট + share %। Download/upload দুটো stat box পাশাপাশি। Share-of-total bar। Shared UID হলে ভিতরে package তালিকা (icon 28dp + নাম + package) + এক লাইন ব্যাখ্যা "এরা একই UID ব্যবহার করে, খরচ আলাদা করা যায় না"। **VPN note:** VPN app হলে বা VPN চলমান থাকলে sheet-এ warn-tint note: "VPN চললে অন্য app-এর খরচ VPN app-এর নামে জমতে পারে" — শুধু প্রাসঙ্গিক হলে, সব sheet-এ নয়। নিচে "App setting খুলো" primary button (system app-info intent — সেখান থেকে data restrict করা যায়, real কাজ)।
6. **List-এর শেষে VPN note (এক লাইন, `caption`, icon সহ):** "VPN চালু থাকলে app-ভিত্তিক হিসাব বদলে যেতে পারে" — শুধু VPN শনাক্ত হলেই দেখাবে, স্থায়ী সতর্কবাণী নয়।
7. Empty state: search-এ কিছু না মিললে caption + "Search মুছো" button।

## ৯. Pack

1. **Active pack card:** pack নাম `sectionTitle` + মেয়াদ `caption` (শুরু–শেষ তারিখ)। Stat grid ৩×২: মোট / বাকি / ব্যবহার % · মেয়াদ গেছে (দিন) / মোট মেয়াদ / প্রতি GB দাম। নিচে টাকার হিসাব দুটো stat: খরচ হওয়া data-র দাম · বাকি data-র দাম। তার নিচে **সময় বনাম data** দুটো bar (height 8dp): সময় bar muted (`onSurfaceVariant` @ 50%), data bar primary — data এগিয়ে থাকলে চোখেই ধরা পড়ে, caption-এ শতাংশ দুটো।
2. **Pack health card:** ভুয়া health score % নয় — যাচাইযোগ্য status row-এর তালিকা (প্রতিটা 44dp: icon + label + ডানে অবস্থা chip):
   - গতি বনাম বাজেট — "নিরাপদ / ঝুঁকিতে / বেশি" (pace ratio থেকে)
   - মেয়াদ — "৯ দিন বাকি" / মেয়াদ শেষ হলে লাল
   - হিসাবের সতেজতা — শেষ update সময়, পুরনো হলে amber
   - Calibration — "মিলানো আছে / মিলানো নেই" (operator balance-এর সঙ্গে)
   - Permission — usage access আছে কি না
   উপরে এক লাইন সামগ্রিক অবস্থা ("Pack ঠিক পথে আছে" / "মনোযোগ দরকার") — row-গুলোর নিয়ম থেকে derived, আলাদা হিসাব নয়। সমস্যার row tap → ঠিক করার জায়গায় (permission → system setting, calibration → §১০.৩, পুরনো হিসাব → refresh coordinator)।
3. **Actions (এক row-তে দুটো button, প্রতিটা 52dp):** "Pack সম্পাদনা" (outlined) · "নতুন pack কিনেছি" (primary)। এর বাইরে Pack screen-এ share/reset button নয় — share drawer-এ, reset Settings-এ (§১০.৮), archive নিচে। এক কাজের এক বাড়ি।
4. **Edit / New pack — 2-step form (bottom sheet, প্রায় full-height):**
   - **Step ১ — তথ্য:** pack নাম, মোট data (GB suffix, numeric keyboard), দাম (৳ suffix), শুরুর তারিখ-সময় (date/time picker, text নয়), মেয়াদ (দিন সংখ্যা — শেষ তারিখ app হিসাব করে দেখায়), warn সীমা, danger সীমা (helper text: "এই পরিমাণ বাকি থাকলে notification আসবে")। Field M3 outlined, 12dp radius; validation error field-এর নিচে লাল `caption` + border লাল। নিচে "পরের ধাপ" primary button — সব field বৈধ না হলে disabled, কোন field-এ সমস্যা তা দেখিয়ে।
   - **Step ২ — নিশ্চিতকরণ:** সারাংশ card (নাম, মোট, দাম, প্রতি GB, শুরু–শেষ, নিরাপদ বাজেট/দিন, warn/danger সীমা) — হিসাব করে দেখানো, user যা দিল তার পরিণতি। New pack হলে উপরে বর্তমান pack-এর বিদায়-সারাংশ (কত খরচ, কত বাকি ছিল, archive-এ যাবে)। "ফিরে যাও" text button + "Pack শুরু করো" / "Save করো" primary button। সফল হলে sheet বন্ধ + snackbar + refresh coordinator দিয়ে হিসাব নতুন।
   - Step indicator: উপরে দুটো dot/segment (১/২) — progress বোঝা যায়, সাজ নয়।
5. **Archive history (Pack screen-এর শেষে):** পুরনো pack-এর তালিকা, row 56dp: নাম + সময়সীমা `caption` · ডানে খরচ/মোট + ব্যবহার %। Row tap → archive detail sheet (শুধু পড়া, edit নয়)। Archive খালি থাকলে section-টাই নেই। (v3.1-এ archive Settings-এ ছিল — pack-এর ইতিহাস pack-এর বাড়িতেই, §১৫।)

## ১০. Settings — ৮ বিভাগ + Diagnostics Center

Settings screen: header §৪ অনুযায়ী (back + logo + "সেটিংস"), bottom nav নেই। উপরে বিভাগ-তালিকা নয় — একটাই scroll, প্রতিটা বিভাগ card, বিভাগের title `sectionTitle` + প্রয়োজনে এক লাইন `caption` ব্যাখ্যা। Drawer/status deep-link নির্দিষ্ট বিভাগে scroll করে ও 600ms-এর জন্য হালকা highlight (primaryContainer tint fade) দেয়।

1. **চেহারা ও সংখ্যা:** থিম segmented (System / Light / Dark, সঙ্গে সঙ্গে প্রয়োগ) · সংখ্যার ভাষা segmented (বাংলা অঙ্ক / English digits) · Reduced motion অবস্থা — system setting-এর প্রতিফলন caption হিসেবে (app-এর নিজের toggle নয়, §১২; system বদলালে app মানে)।
2. **সতর্কতা:** Alert notification switch · warn/danger সীমার বর্তমান মান caption + "বদলাও" → Pack edit sheet (সীমার বাড়ি Pack form, এখানে দ্বিতীয় form নয়) · notification permission না থাকলে amber caption + "Permission দাও" button (app settings intent)।
3. **হিসাবের উৎস ও calibration:** উৎস segmented (Auto / NetworkStats / Root) + বর্তমানে কোনটা চলছে caption · usage access permission অবস্থা + দরকার হলে button · calibration: operator-এর দেখানো বাকি balance বসানোর field + "মিলাও" button + শেষ calibration-এর তারিখ/পার্থক্য caption। Calibration না থাকলে সেটা বলা হবে, ভুয়া "মিলানো আছে" নয়।
4. **Background ও refresh:** বর্তমান অবস্থা caption ("প্রতি ৬ ঘণ্টায় নিজে update হয়" — engine যা সত্যিই করে) · "এখনই update করো" button (একই coordinator, spinner button-এই) · শেষ update সময়। Interval বদলের control শুধু engine support করলেই — না হলে control-ই থাকবে না (dummy নয়)।
5. **Widget:** "হোম স্ক্রিনে widget যোগ করো" button (pin request, না হলে ধাপে ধাপে নির্দেশ sheet) · কোন size-এ কী দেখায় এক লাইন caption। (Drawer-এর widget entry-ও একই কাজ করে — এটা action-এর দ্বিতীয় দরজা; দুটোই একই flow ডাকে। Settings-এ রাখা কারণ user এখানেই খুঁজবে, drawer-এ রাখা কারণ control center। এর বাইরে তৃতীয় জায়গা নয়।)
6. **Export / Import:** দিনের CSV · App CSV · JSON backup · JSON import — প্রতিটা button-এর নিচে `caption` কী যাবে/আসবে। Import-এ আগে preview sheet (কী merge হবে) তারপর নিশ্চিতকরণ — সরাসরি overwrite নয়। Caption: "Uninstall-এর আগে export করে রাখো"।
7. **Privacy ও permission:** এক লাইন সত্যি কথা — হিসাব ফোনেই, কোনো server নয় · permission তালিকা (usage access, notification) প্রতিটার অবস্থা chip + tap-এ সংশ্লিষ্ট system setting · "কোনো data বাইরে যায় না" দাবি শুধু সত্যি হলেই থাকবে।
8. **Reset (danger zone):** error-tint hairline card। Alert flag reset · বর্তমান pack reset (archive-এ যাবে) · সব history মুছো। প্রতিটা destructive কাজে confirm dialog: কী মুছবে, ফেরত আসবে কি না, স্পষ্ট ভাষায়। "সব history মুছো"-তে বাড়তি ধাপ — button লাল, dialog-এও লাল confirm।

**Diagnostics Center (আলাদা screen, drawer থেকে — ৯ম বিভাগ নয়):** header-এ back + "Diagnostics Center"। উদ্দেশ্য: হিসাব নিয়ে সন্দেহ হলে নিজে যাচাই। সব মান আসল, কোনো সাজানো সংখ্যা নয়:
- হিসাবের উৎস ও শেষ সফল/ব্যর্থ collection-এর সময়, ব্যর্থ হলে কারণ এক লাইন।
- Ledger অবস্থা: কত দিনের হিসাব আছে, missing দিন কয়টা, প্রথম/শেষ তারিখ।
- Bucket সংখ্যা, unattributed পরিমাণ, shared UID সংখ্যা।
- Calibration পার্থক্য (থাকলে), prediction-এর ভিত্তি (কত দিনের গড়, confidence কীভাবে)।
- App version, Android version, device model — support-এর জন্য।
- "Diagnostic report copy করো" button — উপরের তথ্য text হিসেবে clipboard-এ (কোনো ব্যক্তিগত তথ্য নয়, pack নাম বাদ)। Copy হলে snackbar।
- Diagnostics-এ কোনো toggle/setting নেই — শুধু পড়া আর copy। বদলানোর কাজ Settings/Pack-এ।

## ১১. First-run wizard

শর্ত: প্রথমবার খোলা **অথবা** কোনো pack setup নেই। একবার শেষ/skip হলে আর আসবে না (preference flag); মাঝপথে app বন্ধ হলে যেখানে ছিল সেখান থেকে আবার (step মনে থাকে)। Wizard চলাকালে bottom nav/drawer নেই, header-এ শুধু logo 40dp + step indicator (segment)। প্রতিটা step-এ "পরে করব" skip (permission/pack ছাড়া বাকিগুলোতে) — জোর করে আটকে রাখা নয়।

1. **Welcome:** logo 96dp কেন্দ্রে, title "Prime Data Tracker", দুই লাইন: কী করে, হিসাব ফোনেই থাকে। "শুরু করো" primary button।
2. **Usage access permission:** কেন লাগবে এক লাইনে সৎ ব্যাখ্যা ("কোন app কত data খরচ করেছে জানতে") + "Permission দাও" button (system setting) + ফিরে এলে অবস্থা নিজে যাচাই। Permission না দিলে এগোনো যাবে, কিন্তু পরিণতি স্পষ্ট caption-এ: "permission ছাড়া app-ভিত্তিক হিসাব দেখা যাবে না"।
3. **Pack setup:** §৯-এর 2-step form-এরই step ১+২ (একই component, wizard-এর ভিতরে) — আলাদা দ্বিতীয় form নয়। Robi pack-এর সাধারণ মান placeholder হিসেবে (আগে থেকে বসানো মান নয়)।
4. **সতর্কতা notification:** কী alert আসবে উদাহরণসহ এক লাইন + switch (default চালু) + permission চাওয়া শুধু switch চালু থাকলেই।
5. **Widget offer:** widget-এর ছোট preview (আসল layout-এর নমুনা, fake সংখ্যা ছাড়া — pack-এর আসল বাকি দিয়ে) + "Widget যোগ করো" / "পরে"।
6. **শেষ:** "হিসাব শুরু হয়েছে" + প্রথম হিসাবের সারাংশ (বাকি, বাজেট/দিন) + "হোমে যাও" button → Home, wizard flag save।

## ১২. Liquid Glass pill nav + motion

v3.1-এর Liquid Glass floating pill nav **থাকবে** — এটা app-এর চেনা পরিচয়:

- Floating pill: height 64dp, horizontal margin 20dp, bottom margin 12dp + navigation bar padding, radius 32dp। Bg `surface` @ 84% (light) / 80% (dark), hairline border `outline` @ 35%, soft shadow (elevation 20dp, কালো @ ~20%)। আসল backdrop blur নয় — translucent surface-ই glass ভাব, content pill-এর নিচ দিয়ে scroll হয়।
- ৪ tab: হোম · দিন · App · প্যাক। Icon 22dp + label 11sp, label সবসময় দৃশ্যমান। Selected: sliding indicator pill (radius 26dp, primaryContainer @ 90% light / 55% dark, primary @ 18% hairline) + primary icon/label SemiBold; unselected `onSurfaceVariant`। Press-এ tab scale 0.92।
- Scroll down-এ pill নিচে সরে লুকায় (touch-সহ composition থেকে বাদ), scroll up / tab বদল / resume-এ ফিরে আসে। Content-এর নিচে 92dp clearance যাতে শেষ card pill-এর আড়ালে না থাকে।
- Back নিয়ম: drawer খোলা → drawer বন্ধ; Settings/Diagnostics/About → আগের screen; অন্য tab → হোম; হোম → exit।

### Motion — সব 100–350ms-এর মধ্যে

| ঘটনা | Duration | Curve / ধরন |
|---|---|---|
| Tab বদল (content) | 220ms | fade + 8dp slide, FastOutSlowIn |
| Nav indicator slide | ~300ms | spring (damping 0.8) — overshoot হালকা |
| Nav লুকানো/ফেরা | ~300ms | spring (damping 0.85), translationY + alpha |
| Drawer খোলা/বন্ধ | M3 default (~250ms) | বাড়তি animation নয় |
| Bottom sheet | M3 default | বাড়তি নয় |
| Ring sweep (প্রথম দেখা) | 350ms | tween; refresh-এ শুধু বদলটুকু 250ms |
| Bar chart grow | 300ms, bar প্রতি 15ms stagger (সর্বোচ্চ মোট 350ms) | screen-এ প্রথমবার এলেই একবার, scroll-এ বারবার নয় |
| Settings deep-link highlight | 600ms fade | একমাত্র ব্যতিক্রম — চোখ টানার জন্য, layout নড়ে না |
| Snackbar | M3 default | nav pill-এর উপরে |

- **Reduced motion:** system animator scale 0 / reduced-motion চালু থাকলে সব tween/spring তাৎক্ষণিক (duration 0), nav লুকানো বন্ধ (pill সবসময় দৃশ্যমান — লুকানো nav reduced-motion user-এর জন্য বিভ্রান্তিকর), skeleton pulse বন্ধ (স্থির box)। Compose system setting নিজে মানে কি না যাচাই করে প্রয়োজনে নিজে পড়তে হবে — "মানে নিশ্চয়ই" ধরে নেওয়া নয়।
- নিষেধ: প্রতিটা card-এ fade-slide-up, looping animation, parallax, layout shift করা animation, 350ms-এর বেশি navigation transition (lag মনে হয়)।
- Haptic: chart scrub-এ bar/cell বদলালে হালকা tick, save সফলে confirm haptic। এর বেশি নয়।

## ১৩. Widget (উন্নত)

- **Size অনুযায়ী রূপ (responsive):**
  - **2×2 (ছোট):** "বাকি" caption + বড় সংখ্যা + 6dp progress bar + আজকের খরচ এক লাইন। Logo নয়।
  - **4×2 (মাঝারি, default):** উপরে logo 28dp + pack নাম + ডানে refresh icon-button (আসল কাজ: coordinator-এর background পথে হিসাব update, তারপর widget redraw) · বাকি বড় সংখ্যা · progress bar · নিচে এক লাইন: "আজ ১.০ GB · বাজেট ১.৬ GB · ৯ দিন বাকি"।
  - **4×3 (বড়):** মাঝারির সব + daily budget mini bar + prediction এক লাইন ("এই গতিতে শেষ ২৩ জানু")।
- **রঙ:** §২ token-এর widget সংস্করণ light/dark দুটোই (`values` / `values-night`), bg `surface`, radius 24dp, hairline border। Hardcode করা পুরনো hex (v3.1 widget-এ `#0E6E55` ইত্যাদি) V4 token-এ বদলাবে।
- **Tap:** পুরো widget tap → Home; refresh button আলাদা tap target (48dp)। অন্য কোনো tap action নয়।
- **অবস্থা:** হিসাব পুরনো (>৬ ঘণ্টা) হলে update সময় amber-এ; মেয়াদ শেষ/FUP হলে সংখ্যা লাল + এক লাইন বার্তা; pack setup না থাকলে "Pack setup করো" + tap-এ wizard। Fake সংখ্যা কখনো নয় — হিসাব না থাকলে "—"।
- Update: background collection-এর পরপরই redraw + system period; widget নিজে ভারী হিসাব করবে না, সংরক্ষিত snapshot পড়বে।

## ১৪. Empty / error / permission state (সারসংক্ষেপ)

| অবস্থা | Design |
|---|---|
| প্রথম loading | Skeleton (§৬), spinner শুধু refresh button-এ |
| হিসাব আনা যায়নি | আগের হিসাব + amber caption; আগেরটাও না থাকলে icon + কারণ + Retry |
| দিনের হিসাব জমেনি | Dashed empty box + কারণ, fake bar নয় |
| Missing দিন/slot/cell | Gap marker (§৭) — 0 নয় |
| Prediction-এর তথ্য কম | সৎ empty (§৬.৪), ভুয়া তারিখ নয় |
| Search-এ app নেই | Caption + "Search মুছো" |
| Notification permission নেই | Home-এ dismiss-যোগ্য banner একবার; অবস্থা Settings §১০.২ ও drawer status-এ |
| Usage access নেই | Home banner + Apps/Days-এ সংশ্লিষ্ট অংশে empty + permission button |
| Pack মেয়াদ শেষ | Ring লাল + banner + "নতুন pack শুরু করো" action |
| FUP/সীমা পার | Danger banner + ring লাল + insight-এ সৎ বার্তা |

## ১৫. v3.1 → V4: কী বদলাবে

| # | v3.1-এ এখন | V4-এ |
|---|---|---|
| 1 | Palette: bg `#F4F7F5`, primary `#0E6E55`; dark bg `#0D1210`, primary `#5FC3A2` | নতুন token: light bg `#F5F7F6`, primary `#167A61`; dark bg `#101513`, surface `#191F1C`, primary `#63B89A` (§২ পুরো table) |
| 2 | Header 54dp, logo নেই, refresh button নেই (শুধু pull), নিচে progress line | Header **60dp**, logo 40dp, **refresh button ফিরবে**, pull-refresh থাকবে, দুটোই এক coordinator, progress line বাদ (§৪) |
| 3 | Drawer 300dp fixed, icon 44dp (launcher icon), pack mini-card, ৪ entry, selected state নেই, status নেই | Width 300–320dp responsive, logo 56dp, version আসল মান থেকে, mini-card-এ মেয়াদসহ, **status block** (উৎস/notification/update), ৫ entry (Diagnostics + About যোগ), **selected state**, notification entry-র duplicate পথ বাদ (§৫) |
| 4 | Home: ring 156dp বামে + পাশে stat, budget+pace এক card-এ, Mobile/WiFi card, hourly, insight+top app একসঙ্গে | **Hybrid ring 190–220dp** কেন্দ্রে + নিচে ৩ quick stat, daily budget আলাদা card, **prediction+confidence আলাদা card**, hourly, download/upload (শুধু mobile), top-৫ apps আলাদা, insights সবার শেষে (§৬) |
| 5 | Days: ১৪ দিন fixed, গড়ের reference line, missing দিন 0-এর মতো | **Range selector ৭/১৪/৩০**, **budget dashed line**, **missing = gap** (chart/heatmap/তালিকা/তুলনা সবখানে), comparison-এ ভিত্তি caption (§৭) |
| 6 | Apps: summary line, chip filter, detail sheet আছে; shared UID নীরবে merge, VPN note শুধু sheet-এ | Summary **card**, shared UID chip + sheet-এ package তালিকা ও ব্যাখ্যা, VPN note শর্তসাপেক্ষে list-এর শেষেও, package copy (§৮) |
| 7 | Pack: হিসাব card + setting form এক পর্দায়, new pack এক ধাপের sheet, archive Settings-এ | Active card + **health status card** + actions row, edit/new **2-step form** (তথ্য → নিশ্চিতকরণ সারাংশ), **archive Pack screen-এ** (§৯) |
| 8 | Settings: থিম/সংখ্যা/notification/উৎস/export/widget/reset/সম্পর্কে — একটানা, calibration ও archive ভিতরে | **৮ বিভাগ** সাজানো (§১০), calibration উৎসের সঙ্গে, archive বেরিয়ে Pack-এ, সম্পর্কে বেরিয়ে drawer About-এ, deep-link highlight |
| 9 | Diagnostics নেই | **Diagnostics Center** আলাদা screen — ledger/missing/bucket/calibration/prediction ভিত্তি + report copy (§১০) |
| 10 | First-run wizard নেই | **৬-step wizard** — welcome/permission/pack/alert/widget/শেষ, skip ও resume সহ (§১১) |
| 11 | Launcher icon: vector signal-bar, logo asset ব্যবহার হয় না | **নতুন logo** adaptive icon-এ (safe zone-এ পুরো artwork, text crop নয়) + header/drawer/wizard/about/widget/share-এ নির্দিষ্ট size (§৩) |
| 12 | Widget: একটাই রূপ, পুরনো hex, refresh button নেই, logo নেই | **Responsive ২×২/৪×২/৪×৩**, V4 token light/dark, logo 28dp (মাঝারি+), আসল refresh button, পুরনো/মেয়াদ-শেষ অবস্থা (§১৩) |
| 13 | Liquid Glass pill nav আছে | **থাকবে**, একই রূপ; motion duration 100–350ms-এ বাঁধা, reduced-motion-এ nav লুকানো বন্ধ (§১২) |
| 14 | Ring sweep 700ms, bar grow 450ms+stagger (V3 spec) | সব animation **≤350ms** (§১২ table) |

**যা বদলাবে না:** emerald identity, ৪ tab, Canvas chart (external lib নয়), বাংলা অঙ্ক default, hairline card, light/dark দুটোই, search/sort/filter, share report, widget থাকা, offline ও হিসাব ফোনে থাকা।

## ১৬. Duplicate নয় + প্রতিটা control real — নিয়ম

- প্রতিটা কাজের **একটাই বাড়ি**: pack তথ্য/edit/archive → প্যাক tab; app আচরণ → Settings; অবস্থা দেখা → drawer status (বদলানো নয়); share → drawer; diagnostics → drawer থেকে আলাদা screen; about → drawer। ব্যতিক্রম শুধু widget যোগ করা (drawer + Settings §১০.৫, একই flow) আর pack mini-card/status deep-link (দরজা, দ্বিতীয় বাড়ি নয়) — এর বাইরে নতুন duplicate entry যোগ করা যাবে না।
- কোনো control তখনই UI-তে আসবে যখন তার পেছনে কাজ করা hook আছে। Hook না থাকলে control-ই থাকবে না (disabled dummy toggle নয়)। এই spec-এর জন্য engine/store hook লাগবে:
  1. RefreshCoordinator (single-flight, source, failure) — button/pull/resume/widget এক পথে।
  2. Range preference (৭/১৪/৩০) + range অনুযায়ী day series, **missing দিন `null` হিসেবে** (0 নয়) — chart/heatmap/comparison/today-hourly সবখানে।
  3. Prediction confidence ও তার ভিত্তি (কত দিনের গড়) UI-তে দেওয়া; তথ্য কম হলে `null`।
  4. Shared UID-র package তালিকা ও VPN চলমান কি না শনাক্তকরণ।
  5. Pack health-এর প্রতিটা status-এর আসল মান (pace, freshness, calibration অবস্থা, permission)।
  6. Wizard flag + step সংরক্ষণ; Diagnostics-এর সব মান (ledger দিন/missing, bucket, unattributed, shared UID সংখ্যা)।
  7. Widget snapshot-এ বাকি/আজ/বাজেট/মেয়াদ/prediction + stale অবস্থা; widget refresh-এর background পথ।
  8. Logo asset prep (transparent কোণা, adaptive icon layer) — §৩ অনুযায়ী।
- সংখ্যা কখনো সাজানো নয়: confidence, health, comparison — সবের ভিত্তি caption-এ বা Diagnostics-এ যাচাইযোগ্য।

## ১৭. Anti-generic checklist

- [x] Purple/violet gradient — নেই, gradient-ই নেই (logo asset ছাড়া)।
- [x] Centered hero + badge pill + দুই button — নেই; hero আসল সংখ্যার ring।
- [x] তিনটা identical feature card — নেই; প্রতিটা card আলাদা কাজের, আলাদা গঠন।
- [x] একই radius/shadow সবখানে — radius hierarchy, shadow শুধু nav/sheet।
- [x] Default font বিনা সিদ্ধান্তে — system font ইচ্ছাকৃত (Bengali conjunct + offline size)।
- [x] Fake stat — একটাও নয়; missing = gap, confidence-এর ভিত্তি দেখানো।
- [x] Stock photo/emoji decoration — নেই; real logo, real app icon, M3 icon।
- [x] আগের project-এর মতো layout — fintech dashboard; PM Unlock-এর teal/navy tool-list থেকে আলাদা।
- [x] Dark/light afterthought — দুটোই আলাদা token table (§২)।
- [x] Mobile-এ squeezed desktop — mobile-first, pill nav + drawer, 48dp target, উত্তর scroll ছাড়া প্রথম card-এ।

---

**সারাংশ:** V4 = v3.1-এর emerald identity আর Liquid Glass nav রেখে — নতুন token (light `#F5F7F6`/`#167A61`, dark `#101513`/`#191F1C`/`#63B89A`), 60dp header-এ logo 40dp + refresh button ফিরে এক coordinator-এ, drawer system control center (status + selected state, 300–320dp), Home-এ hybrid ring 190–220dp থেকে insights পর্যন্ত সিদ্ধান্তের ক্রম, Days-এ range selector + budget dashed line + missing=gap, Apps-এ summary/shared UID/VPN note, Pack-এ health + 2-step form, Settings ৮ বিভাগ + Diagnostics Center, logo সব জায়গায় নির্দিষ্ট size-এ text crop ছাড়া, first-run wizard, responsive widget, animation 100–350ms ও reduced motion। Duplicate entry নয়, প্রতিটা control-এর পেছনে real hook (§১৬)।
