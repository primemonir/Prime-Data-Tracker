# Prime Data Tracker v3.0.0 — Premium Design Spec

> Status: design spec only (code change নয়)। Implementation: Jetpack Compose + Material 3, offline, কোনো external chart/UI library নয় — সব chart Compose `Canvas` দিয়ে।
> ভিত্তি: v2.0.0-এর বর্তমান UI audit (MainActivity.kt, 1046 line) + UI/UX Pro Max skill + Prime-এর design law।

## ১. Industry / Audience / Job / Trust (এক লাইনে করে)

- **Industry:** Personal finance-ধাঁচের utility dashboard — data pack হলো টাকার মতো সীমিত সম্পদ, app-টা তার হিসাবরক্ষক।
- **Audience:** Prime নিজে (প্রথম user) + Robi prepaid pack ব্যবহারকারী; Tecno Spark 40, এক হাতে, দিনে ৫–১০ বার ৩ সেকেন্ডের জন্য খোলে।
- **Primary job:** খুললেই ৩ সেকেন্ডে উত্তর — "কত বাকি, আজ কত খরচ, এই গতিতে মেয়াদ পর্যন্ত চলবে কি না।"
- **Trust signal:** আসল netstats হিসাব, সৎ পূর্বাভাস (আস্থা % সহ), কোনো fake stat নয়, হিসাব ফোনেই থাকে — calm, dense, সংখ্যা-নির্ভর।

**Layout pattern (industry থেকে):** fintech dashboard — উপরে একটা hero balance (ring), তার নিচে stat grid, তারপর chart, তারপর list। Marketing hero, feature card grid, gradient wash — নিষেধ।

## ২. বর্তমান v2 UI-এর audit — যা রাখব, যা বদলাব

**রাখব (কাজ করে):** emerald identity, 4-tab bottom nav, Canvas ring/bar, real launcher icon, বাংলা অঙ্ক (Fmt.bn), hairline border card, light/dark দুটোই, search/sort/filter, share report, widget।

**বদলাব (v3-এর কাজ):**
1. Drawer নেই, settings আলাদা screen নেই — pack setting আর app setting গুলিয়ে আছে প্যাক tab-এ।
2. Theme শুধু system — user toggle নেই।
3. Chart static — touch/scrub নেই, গড়ের reference line নেই, ring-এ warn/danger threshold marker নেই।
4. Loading = spinner, empty state = এক লাইন text, notification permission denied হলে user কিছুই জানে না।
5. App detail = AlertDialog (ছোট, পুরনো ধাঁচ) — bottom sheet হওয়া উচিত।
6. Sort/filter = cycle TextButton (tap করে ঘোরে, কী আছে বোঝা যায় না) — chip হওয়া উচিত।
7. Top bar custom Row — scroll-এ collapse হয় না, menu button নেই।
8. সংখ্যার tabular alignment নেই — list-এ সংখ্যা নাচে।
9. Motion প্রায় নেই — tab বদল হঠাৎ, ring/bar animate হয় না।

## ৩. Palette — emerald identity রাখা হবে, যুক্তি সহ

**সিদ্ধান্ত: emerald থাকে।** যুক্তি: (১) finance-ধাঁচের app-এ সবুজ = বাকি/নিরাপদ/positive — অর্থ নিজেই বলে দেয়; (২) Robi-র brand লাল, emerald তার থেকে আলাদা — operator-এর app বলে ভুল হবে না; (৩) v2 থেকে user-এর চেনা identity, widget/launcher-এর সাথেও মিল; (৪) লাল/কমলা শুধু সতর্কতায় থাকলে সতর্কতার ওজন থাকে। বদল শুধু refinement: গভীরতর neutral, পরিষ্কার surface স্তর, warn/danger-এর নিজস্ব container রঙ।

### Light tokens

| Token | Hex | ব্যবহার |
|---|---|---|
| background | `#F4F7F5` | page |
| surface | `#FFFFFF` | card |
| surfaceContainerLow | `#EEF3F0` | nested box, chip unselected, chart track |
| surfaceContainerHigh | `#E2EAE5` | pressed/selected fill, skeleton |
| onBackground / onSurface | `#122019` | primary text (contrast ~15:1) |
| onSurfaceVariant | `#55665D` | secondary text (~5.9:1) |
| outline | `#C4D2CA` | input border, strong divider |
| outlineVariant | `#DFE8E2` | card hairline, divider |
| primary | `#0E6E55` | ring, bar peak, button, selected nav (সাদার উপর ~5.6:1) |
| onPrimary | `#FFFFFF` | |
| primaryContainer | `#D9EFE5` | selected chip, nav indicator pill, insight box |
| onPrimaryContainer | `#0A4A39` | |
| secondary | `#3E7C66` | download bar, দ্বিতীয় series |
| tertiary (upload) | `#7FA8C9` | upload series — একমাত্র নীল, শুধু rx/tx জোড়ায় |
| warn | `#B45309` | সতর্কতা text/icon |
| warnContainer | `#FDF0DC` | সতর্কতা banner bg |
| danger / error | `#C2261B` | জরুরি |
| errorContainer | `#FBE7E4` | জরুরি banner bg |
| chartBar | primary @ 32% alpha | সাধারণ bar |
| chartGrid | outlineVariant | gridline (dashed) |

### Dark tokens (designed, inverted নয়)

| Token | Hex | ব্যবহার |
|---|---|---|
| background | `#0D1210` | page — সবুজ-ঘেঁষা কালো, pure black নয় |
| surface | `#161D1A` | card |
| surfaceContainerLow | `#1C2521` | nested |
| surfaceContainerHigh | `#27322D` | selected/pressed |
| onBackground / onSurface | `#E4EDE8` | (~14:1) |
| onSurfaceVariant | `#9DB0A6` | (~7:1) |
| outline | `#3A4A42` | |
| outlineVariant | `#26322C` | |
| primary | `#5FC3A2` | dark-এ হালকা emerald (bg-র উপর ~8:1) |
| onPrimary | `#06301F` | |
| primaryContainer | `#14402F` | |
| onPrimaryContainer | `#B9E8D4` | |
| secondary | `#8FC7AE` | |
| tertiary (upload) | `#9CC3E0` | |
| warn | `#F2B25C` | |
| warnContainer | `#3A2A12` | |
| danger / error | `#F08A80` | |
| errorContainer | `#3D1A16` | |

নিয়ম: gradient কোথাও নয় (ring/bar/banner/button — কোথাও না)। রঙের কাজ একটাই করে: emerald = স্বাভাবিক/বাকি, amber = সতর্কতা, লাল = জরুরি, নীল = শুধু upload। এর বাইরে রঙিন কিছু নেই — app icon-গুলোই পর্দার রঙ।

## ৪. Typography

Font: system font (Noto Sans Bengali fallback সহ) — offline APK-তে font bundle করে size বাড়ানো নয়; Bengali conjunct system font-এই সবচেয়ে নির্ভরযোগ্য। আলাদা display font নয় — premium আসবে scale/weight/spacing থেকে, font বদলে নয়।

| Style | Size/Line | Weight | ব্যবহার |
|---|---|---|---|
| displayNumber | 34sp / 38 | SemiBold | ring-এর মাঝের বাকি GB |
| headline | 22sp / 28 | SemiBold | screen title (top bar) |
| title | 16sp / 22 | SemiBold | card section title |
| statValue | 17sp / 22 | SemiBold | stat cell সংখ্যা |
| body | 14sp / 20 | Normal | insight, list নাম |
| bodySmall | 13sp / 18 | Normal | secondary বিবরণ |
| label | 12sp / 16 | Medium | chip, nav label, field label |
| caption | 11sp / 15 | Normal | meta, footnote, chart axis |

- **Tabular সংখ্যা:** সব সংখ্যায় `fontFeatureSettings = "tnum"`; বাংলা অঙ্কে tnum সব font-এ কাজ নাও করতে পারে, তাই list-এ সংখ্যার column ডান-সারিবদ্ধ (end-aligned) + নির্দিষ্ট min-width — দুটো মিলে সংখ্যা নাচবে না।
- সংখ্যা সবসময় বাংলা অঙ্কে (Fmt.bn), unit (GB/MB) সংখ্যার চেয়ে এক ধাপ ছোট ও muted — `AnnotatedString` দিয়ে, যেমন **৪২.৫** GB।
- ALL-CAPS eyebrow, italic headline word — নিষেধ।

## ৫. Spacing / Radius / Elevation

- **Spacing scale:** 4 / 8 / 12 / 16 / 20 / 24 / 32dp। Page horizontal padding 16dp, card padding 18dp, card-এর মধ্যে gap 14dp, section-এর ভিতরে gap 12dp।
- **Radius hierarchy:** chip/pill 999dp (full) < input/button 12dp < card 18dp < bottom sheet 24dp (শুধু উপরের কোণ) < dialog 24dp। একই radius সব জায়গায় নয়।
- **Elevation:** shadow প্রায় নেই — hairline border (outlineVariant, 1dp) + surface স্তরই গভীরতা। একমাত্র shadow: bottom nav-এর উপরে hairline, bottom sheet-এ M3 default। Dark-এ elevation = surface হালকা হওয়া, shadow নয়।
- **Touch target:** ≥48dp সব button/icon/chip; list row ≥56dp।
- **Ripple:** shape-aware (card-এর কোণ অনুযায়ী clip) — square ripple defect।

## ৬. Navigation কাঠামো — bottom nav + drawer, duplicate ছাড়া

প্রতিটা জিনিসের একটাই বাড়ি:

| জায়গা | কী থাকে |
|---|---|
| **Bottom nav (4 tab)** | হোম · দিন · App · প্যাক — প্রতিদিনের কাজ |
| **Drawer (☰ three-line)** | সেটিংস · হিসাব share · widget যোগ করার নির্দেশ · সতর্কতা/permission অবস্থা · সম্পর্কে (version) |
| **Top bar** | ☰ menu · title + pack subtitle · refresh |
| **সেটিংস (drawer থেকে)** | theme, notification, সংখ্যার ভাষা — app-এর আচরণ |
| **প্যাক tab** | pack-এর হিসাব + pack setting form — pack-এর তথ্য |

খেয়াল: share আগে প্যাক tab-এ ছিল, v3-তে শুধু drawer-এ (duplicate নয়)। Pack setting প্যাক tab-এই থাকে, সেটিংসে যায় না — দুটো আলাদা জিনিস, আলাদা বাড়ি।

### Top bar
- M3 `TopAppBar`, scroll-এ container রঙ background→surface (scroll behavior), height 64dp।
- বামে ☰ `IconButton` (drawer খোলে), মাঝে title "Prime Data Tracker" (headline 20sp) + নিচে caption: pack নাম · মেয়াদ · শেষ update সময়।
- ডানে refresh `IconButton`; loading হলে একই জায়গায় 22dp spinner (layout shift নয়)। Data ৬ ঘণ্টার বেশি পুরনো হলে subtitle-এর পাশে amber dot + "পুরনো হিসাব" caption।
- Pull-to-refresh-ও থাকবে (M3 `PullToRefreshBox`) — refresh button-এর বিকল্প নয়, বাড়তি পথ; দুটোই একই `refresh()` ডাকে।

### Bottom nav
- M3 `NavigationBar`, surface bg, উপরে hairline। Selected: primaryContainer pill indicator + primary icon/label; unselected: onSurfaceVariant। Icon filled (selected) / outlined (unselected) জোড়া — Home, DateRange/CalendarMonth, Apps/GridView, SimCard (প্যাকের জন্য Settings icon ভুল অর্থ দেয়, বদলাতে হবে)।
- Label সবসময় দেখা যায় (icon-only নয়), 12sp।
- Tab বদল: `AnimatedContent` fade + 8dp slide, 220ms — instant অনুভূতি, lag নয়। প্রতিটা tab-এর scroll position মনে থাকে (`rememberSaveable` / LazyListState per tab)।
- Back: অন্য tab থেকে back = হোম; হোম থেকে back = exit। Drawer খোলা থাকলে back = drawer বন্ধ।

### Drawer
- M3 `ModalNavigationDrawer`, width 300dp, surface bg, ডান কোণ 24dp radius।
- Header: app icon (launcher logo, 44dp, 12dp radius) + "Prime Data Tracker" + version caption; নিচে pack summary mini-card (বাকি GB + ছোট progress bar) — drawer খুললেই মূল সংখ্যা।
- Item (56dp row, icon + label + প্রয়োজনে trailing caption): সেটিংস · হিসাব share করো · হোম স্ক্রিনে widget · সতর্কতা notification (trailing: চালু/বন্ধ অবস্থা) · সম্পর্কে।
- প্রতিটা item real কাজ করে — dummy item নয়। "Widget" item system widget-picker-এর নির্দেশ bottom sheet খোলে (সরাসরি pin করা গেলে `requestPinAppWidget`, না গেলে ধাপে ধাপে নির্দেশ)।

## ৭. Screen অনুযায়ী layout

### ৭.১ হোম (primary job-এর screen — সব উত্তর scroll ছাড়াই প্রথম card-এ)

1. **Alert banner (শর্তসাপেক্ষ):** warn/danger container bg, 14dp radius, বামে icon, এক লাইন বার্তা + ডানে "বিস্তারিত" text button (প্যাক tab-এ নেয়)। FUP পার হলে danger, warn সীমা পার হলে amber। স্বাভাবিক অবস্থায় banner নেই — খালি জায়গাও নয়।
2. **Hero card (ring card):**
   - বামে **UsageRing** 156dp: stroke 12dp, round cap, track surfaceContainerLow। Ring-এ warn ও danger সীমার জায়গায় ছোট tick marker (2dp রেখা, amber/লাল) — কতদূর গেলে সতর্কতা, চোখে দেখা যায়। মাঝখানে: caption "বাকি আছে", displayNumber-এ বাকি (যেমন ৪২.৫ GB), caption "৫০ GB-এর মধ্যে · ১৫% শেষ"। *(v2-তে মাঝে ছিল মোট খরচ — v3-তে বাকি, কারণ user-এর প্রশ্ন সেটাই।)*
   - ডানে ৩টা stat row (divider সহ): আজ খরচ · নিরাপদ দৈনিক বাজেট · মেয়াদ বাকি (দিন + তারিখ)।
   - নিচে **আজকের বাজেট bar (নতুন):** আজ খরচ বনাম নিরাপদ বাজেট — 8dp bar, বাজেটের জায়গায় tick; বাজেট পার হলে amber। Caption: "আজকের বাজেটের ৬২% শেষ"।
   - তার নিচে **Pace bar:** গড় গতি বনাম বাজেট, মাঝখানে ১.০× marker; caption-এ পূর্বাভাস তারিখ + আস্থা ("এই গতিতে শেষ ২৩ জানু · আস্থা ৮৫%")।
3. **আজ কোন সময়ে কত (hourly chart card):** ১২টা ২-ঘণ্টার bar, touch scrub (নিচে chart spec)। সবচেয়ে ব্যস্ত slot গাঢ় primary, বাকি 32% alpha, চলতি slot-এর নিচে dot marker।
4. **Smart insight card:** primaryContainer-এর হালকা tint bg (surface-এর উপর 40% মেশানো), বামে ছোট icon, ২–৩ লাইন সৎ বাংলা বার্তা (v2-এর logic-ই, ভাষা পরিষ্কার)। নিচে divider, তারপর top-3 app (real icon 36dp, নাম, সংখ্যা ডান-সারি, %) — row tap করলে App tab-এ সেই app-এর detail sheet খোলে।
5. **Download/Upload card:** একটা stacked bar (download secondary emerald, upload tertiary নীল, 10dp height, 5dp radius), নিচে দুই পাশে icon+সংখ্যা+শতাংশ। ⬇⬆ emoji-চিহ্ন বদলে M3 icon (ArrowDownward/ArrowUpward 16dp)।
6. **Footnote:** হিসাবের উৎস, bucket সংখ্যা, OTT-unlimited সতর্কতা — caption, muted।

### ৭.২ দিন

1. **১৪ দিনের bar chart card:** bar + দৈনিক গড়ের dashed reference line + আজকের bar amber নয়, primary গাঢ় + "আজ" label (amber মানে সতর্কতা, আজ মানেই সতর্কতা নয় — রঙের অর্থ ঠিক রাখা)। Touch scrub-এ তারিখ + পরিমাণ tooltip। নিচে stat জোড়া: সবচেয়ে বেশি দিন · সবচেয়ে কম দিন।
2. **সপ্তাহের তুলনা card:** শেষ ৭ দিন বনাম আগের ৭ দিন — দুটো horizontal bar (তুলনা চোখে), পরিবর্তন % chip (বাড়লে amber tint, কমলে emerald tint — data খরচ বাড়া খারাপ, তাই রঙ উল্টো finance-এর চেয়ে; এটা ইচ্ছাকৃত)। তথ্য না থাকলে empty state (নিচে)।
3. **Heatmap card (নতুন — data hook লাগবে, §১০):** শেষ ৭ দিন × ৬টা ৪-ঘণ্টার slot = ৪২টা cell, 10dp rounded rect, alpha scale (0 = surfaceContainerLow, সর্বোচ্চ = primary)। Row label দিন, column label সময়। Cell tap = tooltip। কোন সময়ে data পোড়ে — এক নজরে।
4. **দিনভিত্তিক তালিকা card:** প্রতিটা row: তারিখ (110dp) · mini bar · সংখ্যা ডান-সারি। আজকের row-তে "আজ" chip। Row tap = সেই দিনের hourly (data থাকলে) নইলে কিছু নয় — dead tap নয়, তাই data hook ছাড়া row non-clickable।

### ৭.৩ App

1. **Search field:** M3 filled text field, surfaceContainerLow bg, 999dp pill radius, search icon, লেখা থাকলে clear (×) button। Placeholder "App খুঁজো"।
2. **Filter/sort chip row (cycle button বদলে):** filter chip জোড়া — সব / User / System (`FilterChip`, selected-এ primaryContainer + check icon); ডানে sort chip একটা, tap করলে dropdown menu (খরচ/নাম/Download/Upload, বর্তমানে tick)। Chip row horizontally scrollable, এক লাইনে।
3. **Summary line:** "৮৭টা app · মোট ৭.৫ GB · হিসাবের বাইরে ০.৩ GB" (unattributed থাকলে — সৎ হিসাব)।
4. **App list card:** row 64dp — real launcher icon 42dp (12dp radius clip, hairline border), নাম body Medium + নিচে caption (⬇/⬆ icon সহ download/upload, package নাম নয় — package detail sheet-এ), ডানে সংখ্যা SemiBold + % caption, নিচে পুরো width mini bar (সবচেয়ে বড় app-এর তুলনায়)। Divider inset (icon-এর পর থেকে)। Rank ১–৩-এ সংখ্যার পাশে ছোট rank caption নয় — বাড়তি সাজ নয়।
5. **App detail bottom sheet (AlertDialog বদলে):** drag handle, icon 52dp + নাম + package caption, বড় সংখ্যা মোট + %, download/upload দুটো stat box, share-of-total bar, VPN সতর্কতা caption, "App setting খুলো" button (system app info intent — real কাজ: সেখান থেকে data restrict করা যায়)।

### ৭.৪ প্যাক

1. **Pack হিসাব card:** উপরে pack নাম title + মেয়াদ caption; stat grid ৩×২ (মোট খরচ/বাকি/ব্যবহার% · মেয়াদ গেছে/মোট মেয়াদ/প্রতি GB দাম); নিচে টাকার হিসাব দুটো stat (খরচ হওয়া data-র দাম · বাকি data-র দাম) + মেয়াদের progress bar (সময় কতটা গেছে বনাম data কতটা গেছে — দুটো bar পাশাপাশি তুলনা: সময় bar muted, data bar primary; data এগিয়ে থাকলে চোখেই ধরা পড়ে)।
2. **Pack setting card (form):** field-গুলো M3 outlined, 12dp radius, label উপরে ভাসে। তারিখের field text নয় — tap করলে M3 `DatePickerDialog` (ভুল format-এর error-ই থাকবে না)। সংখ্যার field-এ numeric keyboard + suffix (GB / ৳)। Warn/danger field-এর নিচে helper text: "এই পরিমাণ পার হলে notification আসবে"। Validation error field-এর নিচে লাল caption + field border লাল (শুধু নিচে একটা message নয়)। Save button full-width primary, 52dp, শুধু কিছু বদলালে enabled; বদল থাকলে "বাতিল" text button পাশে। Save সফল হলে snackbar "Pack setting save হয়েছে" + হিসাব refresh।
3. **নতুন pack শুরু (নতুন section):** "নতুন pack কিনেছি" outlined button — tap করলে confirm sheet: বর্তমান pack-এর সারাংশ (কত খরচ, কত বাকি ছিল) দেখিয়ে, নতুন pack-এর form (নাম/সীমা/দাম/মেয়াদ দিন সংখ্যায় — তারিখ হিসাব app করে) — এক tap-এ reset। এটাই pack বদলের আসল মুহূর্ত, form ঘাঁটাঘাঁটি নয়।

### ৭.৫ সেটিংস (drawer থেকে, নতুন screen)

প্রতিটা control real, প্রতিটার পেছনে কাজ করা hook (§১০-তে তালিকা):

1. **থিম:** segmented control — System / Light / Dark (M3 `SingleChoiceSegmentedButtonRow`)। সঙ্গে সঙ্গে প্রয়োগ, preference save।
2. **সতর্কতা notification:** switch; বন্ধ থাকলে warn/danger notification আসবে না। System permission denied থাকলে switch-এর নিচে amber caption + "Permission দাও" button (app settings intent)।
3. **সংখ্যার ভাষা:** segmented — বাংলা অঙ্ক / English digits (Fmt hook)।
4. **Background update:** caption-এ বর্তমান অবস্থা ("প্রতি ৬ ঘণ্টায় নিজে update হয়") + "এখনই update করো" button। Interval বদলের control নয় যতক্ষণ engine তা support না করে — dummy control নিষেধ।
5. **Widget:** "হোম স্ক্রিনে widget যোগ করো" row → pin request / নির্দেশ sheet।
6. **সম্পর্কে:** version, "সব হিসাব ফোনেই থাকে, বাইরে যায় না", হিসাবের উৎস এক লাইন।

Settings screen-এ bottom nav থাকে না (drawer-এর ভিতরের screen), top bar-এ back arrow + "সেটিংস" title।

## ৮. Chart visualization spec (সব Compose Canvas, external lib নয়)

সাধারণ নিয়ম: chart-এ gradient নয়, 3D নয়, pie নয়। Gridline থাকলে dashed outlineVariant, সর্বোচ্চ ৩টা। Axis label caption 11sp muted। সব chart-এ touch scrub: `pointerInput` + `detectDragGestures`/`detectTapGestures` → নির্বাচিত bar/cell গাঢ় + উপরে tooltip box (surfaceContainerHigh bg, 8dp radius, তারিখ/সময় + পরিমাণ SemiBold)। Tooltip screen-এর কিনারা ছাড়িয়ে যাবে না (x clamp)। Scrub শেষে tooltip থেকে যায় যতক্ষণ না অন্য জায়গায় tap — পড়ার সময় দিতে হবে।

| Chart | গঠন | মাপ | রঙ/নিয়ম |
|---|---|---|---|
| **UsageRing** | arc, -90° থেকে, round cap; warn/danger tick marker বাইরের ধারে; মাঝে বাকি GB | 156dp, stroke 12dp | স্বাভাবিক primary, warn পার হলে amber, danger পার হলে লাল; track surfaceContainerLow |
| **Hourly bar** | ১২ bar (২-ঘণ্টা slot), উপরের কোণ 4dp radius, baseline hairline | height 120dp, bar width slot-এর 55% | peak primary, বাকি primary@32%, চলতি slot-এ নিচে 4dp dot; label প্রতি ২ slot-এ (০,৪,৮…) ভিড় নয় |
| **১৪ দিনের bar** | ১৪ bar + গড়ের dashed line + "গড়" ছোট label ডান ধারে | height 132dp | আজ primary গাঢ় + label, বাকি 32%; গড়ের বেশি দিন 55% alpha |
| **Heatmap** | ৭×৬ cell grid, gap 4dp, cell radius 6dp | cell ~40×28dp | alpha scale: 0→surfaceContainerLow, তারপর primary 15/35/60/90% (৫ ধাপ, continuous নয় — ধাপ চোখে পড়ে); legend নিচে "কম → বেশি" ৫টা ছোট box |
| **Pace bar** | horizontal bar + ১.০× marker tick | height 8dp | ratio ≤১ primary, ১–১.২ amber, >১.২ লাল |
| **আজকের বাজেট bar** | horizontal bar + বাজেট tick | height 8dp | বাজেটের ভিতরে primary, পার হলে amber অংশ আলাদা |
| **Rx/Tx stacked** | দুই অংশ এক bar-এ, মাঝে 2dp surface gap | height 10dp | download secondary, upload tertiary |
| **Mini bar (list)** | row-এর নিচে পাতলা bar | height 4dp | primary@70%, track surfaceContainerLow |

সংখ্যা label chart-এর ভিতরে নয় (tooltip-এ) — শুধু peak bar-এর উপরে ছোট label থাকতে পারে। Y-axis সংখ্যা নয় — tooltip + peak label-ই যথেষ্ট, dashboard পরিষ্কার থাকে।

## ৯. Motion rules

- **Tab বদল:** fade + slide 220ms, `FastOutSlowIn`। Navigation instant মনে হতে হবে — 300ms-এর বেশি নয়।
- **Ring:** প্রথম দেখায় sweep animate 700ms (`animateFloatAsState`, tween); refresh-এ শুধু বদলটুকু animate।
- **Bar chart:** height grow 450ms, bar অনুযায়ী 20ms stagger (সর্বোচ্চ ১৪ bar = 280ms বাড়তি)। Scroll-এ বারবার নয় — screen-এ প্রথমবার এলে একবার।
- **Bottom sheet / drawer:** M3 default motion, বাড়তি নয়।
- **Snackbar:** save/share-এর পর নিচে, bottom nav-এর উপরে।
- **নিষেধ:** প্রতিটা card-এ fade-slide-up (generic tell), looping animation, parallax, layout shift করা animation। Reduced-motion (system animator scale 0) থাকলে সব tween তাৎক্ষণিক — Compose তা নিজে মানে।
- **Haptic:** scrub-এ bar বদলালে হালকা tick (`HapticFeedbackType.TextHandleMove`), save সফলে confirm haptic। এর বেশি নয়।

## ১০. Empty / Error / Permission state

| অবস্থা | Design |
|---|---|
| **প্রথম loading** | Skeleton: hero card + ২টা card-এর আকারের surfaceContainerLow box, alpha pulse 0.5↔1 (900ms, কোনো shimmer gradient নয়)। Spinner শুধু refresh button-এ। |
| **হিসাব আনা যায়নি (error)** | মাঝখানে icon (CloudOff নয় — SignalCellularOff), title "হিসাব আনা যায়নি", কারণ এক লাইন, "আবার চেষ্টা" primary button। আগের হিসাব থাকলে তা দেখাও + উপরে amber caption "শেষ update ব্যর্থ — পুরনো হিসাব দেখাচ্ছে" (খালি পর্দা নয়)। |
| **দিনের হিসাব জমেনি** | Chart-এর জায়গায় dashed border box, caption "হিসাব জমছে — কাল থেকে দিনের chart দেখা যাবে"। Fake bar নয়। |
| **সপ্তাহ তুলনা নেই** | একই dashed box pattern, কারণ সহ। |
| **Search-এ app নেই** | List-এর জায়গায় caption + "Search মুছো" text button। |
| **Notification permission denied** | হোমে dismiss-যোগ্য amber banner একবার: "সতর্কতা notification বন্ধ আছে" + "চালু করো" button (settings intent)। Dismiss করলে আর নয়, অবস্থা সেটিংসে দেখা যায়। |
| **Pack মেয়াদ শেষ** | Hero card-এ ring লাল, বার্তা "মেয়াদ শেষ — নতুন pack শুরু করো" + button (প্যাক tab-এর নতুন pack flow)। |
| **Data সীমা পার (FUP)** | Danger banner + ring লাল + insight-এ সৎ বার্তা। |

## ১১. Implementation hook — design-এর জন্য engine/store-এ যা লাগবে

Spec-এর প্রতিটা control real রাখতে এই hook-গুলো লাগবে (design stream-এর দাবি, engine stream বানাবে):

1. Theme preference (system/light/dark) save + পড়া — Store pref।
2. Notification on/off pref + `notifyIfNeeded`-এ সম্মান।
3. সংখ্যার ভাষা pref + Fmt-এ switch।
4. Heatmap-এর জন্য `Summary.hourlyMatrix`: শেষ ৭ দিন × ৬ slot (৪-ঘণ্টা) — netstats bucket থেকে aggregation।
5. আজকের বাজেট bar-এর জন্য আজ খরচ + নিরাপদ বাজেট — আছে (today, remaining/daysLeft)।
6. নতুন pack flow: বর্তমান সারাংশ + config reset — আছে (PackConfig copy), শুধু UI।
7. Widget pin: `AppWidgetManager.requestPinAppWidget` (API 26+, minSdk 26 — চলবে)।

যা hook ছাড়া বানানো যাবে না তা spec-এ control হিসেবে নেই (যেমন update interval বদল) — dummy toggle নিষেধ।

## ১২. Anti-generic checklist — pass প্রমাণ

- [x] Purple/violet gradient — নেই, gradient-ই নেই কোথাও।
- [x] Centered hero + badge pill + দুই button — নেই; hero হলো আসল সংখ্যার ring।
- [x] তিনটা identical feature card icon-in-rounded-square — নেই; প্রতিটা card আলাদা কাজের, আলাদা গঠন।
- [x] একই radius/shadow সব জায়গায় — radius hierarchy (999/12/18/24), shadow প্রায় নেই, hairline border।
- [x] Default font বিনা সিদ্ধান্তে — system font ইচ্ছাকৃত সিদ্ধান্ত (Bengali conjunct + offline size), scale/weight দিয়ে premium।
- [x] Fake stat — একটাও নয়; সব সংখ্যা netstats থেকে, আস্থা % সহ সৎ পূর্বাভাস।
- [x] Stock photo/emoji decoration — নেই; real launcher icon, M3 icon, emoji চিহ্ন (⬇⬆) সরানো।
- [x] আগের project-এর মতো layout — fintech dashboard pattern, PM Unlock-এর tool-list থেকে আলাদা; emerald বনাম PM Unlock-এর teal/navy।
- [x] Dark/light একটা afterthought — দুটোই আলাদা করে designed token table (§৩)।
- [x] Mobile-এ squeezed desktop — mobile-first, bottom nav + drawer, 48dp target, primary উত্তর scroll ছাড়া।

## ১৩. Component inventory (implementation-এর জন্য)

`Theme.kt` (token table §৩ + typography §৪) · `TopBar` · `AppDrawer` · `BottomNav` · `CardBox` · `SectionTitle` · `StatCell` (tabular, unit ছোট) · `UsageRing` · `PaceBar` · `BudgetBar` · `BarChart` (scrub + reference line সহ, hourly/দিন দুটোতেই) · `Heatmap` · `RxTxBar` · `MiniBar` · `AppRow` · `AppDetailSheet` · `AlertBanner` · `EmptyBox` (dashed) · `SkeletonCard` · `SettingRow` · `DateField` (DatePicker) · `NewPackSheet`।

File ভাগ: `ui/theme/`, `ui/components/`, `ui/screens/` (Home/Days/Apps/Pack/Settings) — MainActivity শুধু navigation ধরে রাখবে।

---

**সারাংশ:** v3 = একই emerald identity, কিন্তু fintech-dashboard শৃঙ্খলায় — বাকি GB hero ring-এ (warn/danger tick সহ), আজকের বাজেট bar, touch-scrub chart + গড়ের line, ৭×৬ heatmap, bottom nav + drawer (duplicate ছাড়া), আলাদা সেটিংস screen (theme/notification/সংখ্যার ভাষা — সব real control), app detail bottom sheet, chip filter/sort, skeleton/empty/permission state, tabular সংখ্যা, light/dark দুটোই designed token। সব Compose Material 3 + Canvas, offline, external lib ছাড়া। Engine hook লাগবে ৪টা pref + heatmap aggregation (§১১)।
