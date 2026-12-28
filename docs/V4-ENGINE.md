# Prime Data Tracker V4 — Engine / Accuracy Spec

> Stream: accuracy/engine (audit + spec only, এই doc-এ কোনো code বদল হয়নি)।
> Baseline: v3.1.0, versionCode 4 (`app/build.gradle.kts`)।
> নিয়ম: প্রতিটা item-এ **এখনকার অবস্থা (file:line প্রমাণ) → V4-তে ঠিক কী বদল → regression test**।
> Path সব `app/src/main/java/com/primemonir/datatracker/`-এর relative, অন্যথা বলা না থাকলে।

## 0. সারসংক্ষেপ (P0/P1 রায়)

| # | Item | Priority | রায় |
|---|------|----------|------|
| 1 | Query failure ≠ zero | **P0** | এখন failure নীরবে zero হয়ে `complete=true` পর্যন্ত পৌঁছায় — সবচেয়ে বড় accuracy ঝুঁকি |
| 2 | Force refresh ≠ full reconciliation | **P0** | একটাই `force:Boolean` তিনটা অর্থ বহন করে |
| 3 | Data quality persist | **P0** | quality শুধু memory-তে; restart-এ STALE/PARTIAL মুছে OK হয়ে যায় |
| 4 | Double precision (Float prefs) | P1 | limit/warn/danger/price Float-এ round হয়, packId পর্যন্ত বদলায় |
| 5 | Import schema validation + today merge | **P0** | schema check নেই, range check নেই, today app snapshot merge হয় না |
| 6 | Ledger checksum/recovery + backup privacy + QUERY_ALL_PACKAGES | P1 | checksum নেই, অর্ধেক-corrupt ledger-ও "valid"; backup-এ সব file যায় |
| 7 | MainActivity decomposition + RefreshCoordinator + scheduler | P1 | 3962 line এক file; WorkManager offline cache-এ **নেই** → AlarmManager-ই পথ |
| 8 | Pack UUID identity | P1 | packId = `startMs-limitGb` derived; edit মানেই orphan/collision |

মূলনীতি (V4-তে অপরিবর্তনীয়): **ledger-ই source of truth, কোনো মান নীরবে কমবে না, আর "জানি না" কখনো "শূন্য" সেজে আসবে না।**

---

## 1. Query failure ≠ zero [P0]

### এখনকার অবস্থা (প্রমাণ)

**NetstatsSource.kt**
- `deviceWindow()` exception-এ `null` দেয় (L37–47) — ভালো। কিন্তু caller সেটা zero বানায়:
  - দিনের mobile/WiFi: `mobRx = mob?.get(0) ?: 0` (L133–134) — failure আর সত্যিকারের 0 একই।
  - hourly: `if (w == null) 0L else …` (L126) — ব্যর্থ ঘণ্টা 0।
  - `hasData` (L129–130): mobile সফল (>0) কিন্তু WiFi query ব্যর্থ হলে `hasData=true`, WiFi নীরবে 0। আজকের দিনে সব query ব্যর্থ হলেও `d == today` বলে `hasData=true`।
  - device total ঠিক আছে: nullable থাকে (L148–149) — এটাই সঠিক pattern-এর প্রমাণ।
- `appsWindow()` exception-এ `emptyList()` (L65–67) — "কোনো app নেই" আর "query ব্যর্থ" আলাদা করা যায় না। `stats.close()` finally-তে নেই (L64) — iteration-এর মাঝে exception হলে cursor leak।
- খালি window (`endMs <= startMs`) legitimately `longArrayOf(0,0)` (L40) — এটা failure নয়, আলাদা state হিসেবে চেনা দরকার।

**Engine.kt — reconcile()**
- নতুন দিন: `complete = !isToday` (L613) — `hasData=false` হলেও, বা আংশিক failure (WiFi zero-ভরা) হলেও অতীত দিন `complete=true`।
- পুরনো দিন: `complete = !isToday` নিঃশর্ত (L647), `updatedAtMs = nowMs` নিঃশর্ত — এমনকি `mobShrank` হয়ে কিছুই না নেওয়া হলেও।
- পরিণতি (poisoning): `daysToQuery()` finalized দিন বাদ দেয় যখন `complete && hasData && updatedAtMs >= dayEnd` (L548–549)। অর্থাৎ একবার ব্যর্থ/আংশিক query zero-ভরে complete হয়ে গেলে ওই দিন **আর কখনো re-query হবে না** (শুধু force-full-এ) — ভুলটা স্থায়ী।
- `summarize()`-এ `complete = d.isBefore(today)` (L771) — record-এর নিজের `complete` flag উপেক্ষিত; `completePts` শুধু `hasData` দিয়ে বাঁচে (L784)।

**Engine.kt — bucketsToRaw() (dumpsys পথ)**
- উপস্থিত সব দিনের `hasData = true` নিঃশর্ত (L450–457); অনুপস্থিত দিন raw-তে আসেই না (reconcile-এর missing-detection-এর উপর নির্ভর)।
- Window-এ expiry clamp নেই: `right = min(bucketEnd, nowSec)` — pack expiry-র পরের usage-ও ঢোকে, যেখানে NetstatsSource mobile-কে expiry-তে আটকায় (NetstatsSource L111)। দুই source-এর হিসাব মিলবে না।

**Store.kt — collectLocked()**
- Partial failure অদৃশ্য: `error` শুধু `raw == null` হলে (L312)। raw আংশিক ব্যর্থ হলেও quality OK, error null।
- sourceMode=2 (dumpsys) ব্যর্থ হলে `noPermission = raw == null && !permission` (L295) — permission থাকলে quality OK থেকে যায়, ব্যর্থতাই ধরা পড়ে না।
- প্রথম collect ব্যর্থ হলে `summary.collectedAtMs = nowMs` (Engine L864: `lastCollectMs>0 ? lastCollectMs : nowMs`), সেটাই `cache_at` হয় (Store L107) → `isFresh()` ৫ মিনিট "fresh" বলে, ব্যর্থ collect-এর পর retry আটকে যায়।

### V4-তে ঠিক কী বদল

**Result type (pure, Engine.kt-তে):**
```kotlin
enum class QueryStatus { OK, EMPTY_WINDOW, FAILED, NOT_QUERIED }
data class FieldResult(val rx: Long, val tx: Long, val status: QueryStatus)
data class RawDay(
    val date: LocalDate,
    val mobile: FieldResult,          // status FAILED হলে rx/tx অর্থহীন, পড়া যাবে না
    val wifi: FieldResult,
    val hourlyMobile: List<Long>?,    // null = ব্যর্থ/অজানা; List = সফল (0 থাকতে পারে)
    val hourlyStatus: QueryStatus
)
data class RawCollect(
    val source: String,
    val days: List<RawDay>,
    val deviceTotalMobile: FieldResult?,   // null = NOT_QUERIED
    val deviceTotalWifi: FieldResult?,
    val appsPackMobile: AppsResult,        // sealed: Ok(list) / Failed(kind)
    val appsPackWifi: AppsResult,
    val appsTodayMobile: AppsResult,
    val appsTodayWifi: AppsResult,
    val failures: List<QueryFailure>       // কোন window, কোন exception class — UI note-এর জন্য
)
```
- `hasData` derived হবে: `mobile.status == OK || mobile.status == EMPTY_WINDOW` (WiFi আলাদা flag `wifiKnown`)। আজ বলে জোর করে true নয়।
- NetstatsSource: কোনো `?: 0` নয়; `appsWindow` → `AppsResult.Failed`; `stats.close()` finally-তে।
- reconcile():
  - `complete=true` শুধু যখন দিন শেষ **এবং** mobile status OK/EMPTY_WINDOW **এবং** (WiFi OK বা WiFi-কে complete-এর শর্ত থেকে আনুষ্ঠানিকভাবে বাদ — সিদ্ধান্ত doc-এ লিখে)। FAILED দিন `complete=false` থাকবে → `daysToQuery` নিজে থেকেই আবার চাইবে।
  - `updatedAtMs` শুধু সফলভাবে নেওয়া field-এর জন্য বাড়বে; আলাদা `lastAttemptMs` (retry backoff-এর জন্য) আর `lastSuccessMs`।
  - FAILED field পুরনো মান ছোঁবে না, quality অন্তত `PARTIAL_HISTORY`-এর নতুন মান `QUERY_FAILED` (বা বিদ্যমান enum-এ mapping — §3)।
  - Shrink (STALE_SOURCE) আর failure আলাদা ঘটনা, আলাদা note।
- bucketsToRaw(): expiry clamp যোগ; অনুপস্থিত দিনের জন্য স্পষ্ট সিদ্ধান্ত — হয় NOT_QUERIED day পাঠাও, নয় reconcile-কে বলো কোন range cover হয়েছে (`coveredRange`)।
- Store: `cache_at` শুধু সফল (অন্তত আংশিক-সফল ও quality != FAILED) collect-এ; ব্যর্থতায় freshness gate প্রযোজ্য নয়।

### Regression test
- Fake source: এক দিনের mobile FAILED, WiFi OK → দিন `complete=false`, পুরনো mobile অপরিবর্তিত, quality FAILED/PARTIAL, পরের `daysToQuery`-তে দিনটা আবার আছে।
- আজকের সব query FAILED → `hasData=false`, today 0 দেখালেও "অজানা" state; ledger-এর আগের today মান কমে না।
- EMPTY_WINDOW (pack শুরুর আগের অংশ) → complete হতে পারে, failure নয়।
- Hourly এক ঘণ্টা FAILED → hourly null/partial flag, বাকি দিনের total অক্ষত।
- appsWindow FAILED → পুরনো app snapshot থাকে, empty দিয়ে replace হয় না (বর্তমান Engine L706-এর `isNotEmpty` guard-এর বদলে type-level)।
- dumpsys expiry-র পরের bucket → mobile-এ যোগ হয় না (NetstatsSource-এর সঙ্গে parity test)।
- প্রথম collect ব্যর্থ → `isFresh()==false`, সঙ্গে সঙ্গে retry সম্ভব।

---

## 2. Force refresh vs full reconciliation আলাদা করা [P0]

### এখনকার অবস্থা (প্রমাণ)
- একটাই `Store.collect(ctx, force: Boolean)` (Store L213) তিনটা অর্থ বহন করে: freshness gate bypass (L216), UID/name cache clear (L217–220), আর `forceFull` = সব দিন re-query (L254–258)।
- MainActivity `refresh(true)` pull-to-refresh/manual/pack-save/new-pack সবখানেই (L363, L370–380) — অর্থাৎ সাধারণ pull-এও পুরো pack-এর সব দিন + ২৪ hourly + ৪ app window query হয় (v3.1 perf কাজটা pull-এই বাতিল)।
- `refresh(false)` resume/initial (L278–315); widget/receiver `collect()` non-force (Widget L22, L79) — কিন্তু freshness gate-এর কারণে widget update-এও ৫ মিনিটের মধ্যে হলে কিছুই হয় না।
- Full reconciliation-এর আলাদা trigger নেই: migration/empty-ledger ছাড়া (L254–255) পুরনো দিনের ভুল (§1 poisoning) ঠিক করার একমাত্র পথ pull-to-refresh, যেটা user জানে না।

### V4-তে ঠিক কী বদল
```kotlin
enum class CollectMode {
    CACHED,        // ledger snapshot only, কোনো query নয় (প্রথম paint)
    REFRESH,       // আজ + আগের ২ দিন + device total + today apps (pull/resume/widget)
    RECONCILE      // সব দিন + pack apps + device-total cross-check + backfill যাচাই
}
data class CollectRequest(val mode: CollectMode, val reason: String, val clearNameCache: Boolean = false)
```
- Pull-to-refresh / manual button = `REFRESH` (দ্রুত, ব্যাটারি-বান্ধব)। Settings-এ আলাদা "পুরো হিসাব যাচাই করো" = `RECONCILE`, সঙ্গে শেষ reconcile-এর সময় দেখানো।
- Auto-RECONCILE trigger: প্রথম collect, migration, import-এর পর, pack বদল, আর শেষ reconcile > ৭ দিন হলে পরের REFRESH-এর সঙ্গে (background-এ, UI আটকাবে না)।
- Name cache clear শুধু RECONCILE বা explicit কারণে (install/uninstall ধরা), প্রতি pull-এ নয়।
- Freshness gate mode-ভিত্তিক: REFRESH ৫ মিনিট, RECONCILE-এর নিজের `lastReconcileMs` persist (§3)।
- `daysToQuery(forceFull)` → `daysToQuery(mode)`; REFRESH-এও FAILED/incomplete দিন (§1) সবসময় অন্তর্ভুক্ত।

### Regression test
- REFRESH-এ query হওয়া দিনের set = আজ+২+incomplete গুলো, finalized complete দিন নয় (fake source দিয়ে গুনে)।
- RECONCILE-এ সব দিন; poisoned complete দিন ঠিক হয়।
- Pull পরপর দুবার → দ্বিতীয়টা freshness gate-এ CACHED/REFRESH-skip, RECONCILE চালু হয় না।
- Import-এর পর auto-RECONCILE একবারই schedule হয়।

---

## 3. Data quality persist [P0]

### এখনকার অবস্থা (প্রমাণ)
- `DataQuality` enum (Engine L111) শুধু `ReconcileResult`/`Summary`-তে থাকে; `Ledger`-এ quality field নেই (Engine L94–109), `LedgerFormat.serialize` লেখে না, Export JSON-এও নেই।
- Restart-এর পর `loadSnapshot()` ledger থাকলেই `quality = OK` (Store L192) — STALE_SOURCE/PARTIAL_HISTORY/CLOCK_SKEW/NO_PERMISSION সব মুছে যায়। Plan-এর confidence কমানো (Plan L133) আর alert (Plan L325) restart-এ হারায়।
- Quality note-ও persist হয় না; missing days summarize-এ আবার হিসাব হয় (ভালো) কিন্তু stale-এর কারণ হারিয়ে যায়।

### V4-তে ঠিক কী বদল
- Ledger meta-তে যোগ: `lastQuality`, `qualityNote`, `qualityAtMs`, `lastAttemptMs`, `lastSuccessMs`, `lastReconcileMs`, `lastSource`। LedgerFormat-এ নতুন `# quality\t…` line (পুরনো parser অজানা `#` line skip করে — LedgerStore L82 — তাই backward compatible)।
- `loadSnapshot()` persisted quality ব্যবহার করবে; তবে NO_PERMISSION/CLOCK_SKEW live অবস্থা দিয়ে override (permission এখন আছে কিনা, ঘড়ি এখন পেছনে কিনা) — persist করা মান শুধু তখনই, যখন live check সেটা খণ্ডন করে না।
- Quality কখনো নিজে থেকে OK-তে "সেরে" যাবে না: শুধু সফল RECONCILE/REFRESH যেটা সংশ্লিষ্ট সমস্যা দূর করেছে, সেটাই নামাবে। বয়স দেখাও ("৩ দিন আগের হিসাব") — `qualityAtMs` থেকে।
- Export schema 4-এ quality block (import-এ তথ্য হিসেবে, merge-এ খারাপটাই জেতে — §5)।

### Regression test
- STALE অবস্থায় save → process restart simulation (parse) → loadSnapshot quality STALE, note অক্ষত।
- v3.1 ledger file (quality line ছাড়া) parse হয়, quality = অজানা/OK-এর বদলে `PARTIAL_HISTORY` নয় — স্পষ্ট default সিদ্ধান্ত test-এ বাঁধা।
- Permission ফিরে এলে NO_PERMISSION নিজে সরে; STALE সরে না যতক্ষণ না সফল reconcile।

---

## 4. Double precision (Float → bits/String) [P1]

### এখনকার অবস্থা (প্রমাণ)
- Config prefs-এ Float: `putFloat("limit_gb", cfg.limitGb.toFloat())` ইত্যাদি (Store L63–66), পড়ার সময় `.toDouble()` (L50–53)। Float-এর ~৭ significant digit: `50.123456 GB`, দাম `219.99`-এর মতো মান round হয়ে ফেরে।
- সবচেয়ে খারাপ: `packId = "$startMs-${trimNumId(limitGb)}"` (Engine L38) — Float round-এর পর limit বদলালে packId বদলে যায়, ledger orphan (§8-এর সঙ্গে যুক্ত)।
- Ledger file আর Export JSON-এ Double `toString` দিয়ে লেখা (LedgerStore L19, Export L81–82) — এটা round-trip exact (Java Double.toString), সমস্যা শুধু prefs Float আর import parser-এ।
- Import `JsonParser.number()` সব সংখ্যা Double (Export L292–298): byte মান > 2^53 হলে exact থাকে না (বাস্তবে 50 GB-তে সমস্যা নেই, কিন্তু crafted file-এ), `1e999` → Infinity → `toLong()` = Long.MAX_VALUE নীরবে।

### V4-তে ঠিক কী বদল
- Prefs-এ Double-এর raw bits Long হিসেবে: `putLong("limit_gb_bits", cfg.limitGb.toRawBits())` (বা String `cfg.limitGb.toString()` — String debug-বান্ধব, bits ছোট; **bits বেছে নেওয়া হলো**, key suffix `_bits`)। একই warn/danger/price।
- Migration: `_bits` key না থাকলে পুরনো Float key পড়ে bits-এ লিখে দাও, পুরনো key মুছো না (downgrade safety) কিন্তু আর পড়ো না। একবারই।
- PackConfig-এ validation: limit/warn/danger/price finite, limit > 0, 0 ≤ warn ≤ danger ≤ limit (বা সতর্কতা দিয়ে allow — সিদ্ধান্ত UI stream-এর সঙ্গে), expiry > start।
- Import number: integer field (bytes/ms/uid) Long parser আলাদা — fraction/exponent/Infinity reject (§5)।

### Regression test
- `limitGb = 50.123456789` save→load exact bit-equal; price `219.99` exact।
- v3.1 prefs (শুধু Float key) থেকে migration: মান Float-এর মানই থাকে (আর খারাপ হয় না), দ্বিতীয় load bits থেকে।
- NaN/Infinity config save reject।

---

## 5. Import schema validation + today snapshot merge [P0]

### এখনকার অবস্থা (প্রমাণ)

**Validation ঘাটতি (Export.kt parseJson L94–166)**
- `schema:3` লেখা হয় (L78) কিন্তু পড়ার সময় check হয় না; শুধু `app == "PrimeDataTracker"` (L97)। ভবিষ্যৎ schema 99-এর file-ও ঢুকে যাবে, অর্ধেক পড়ে।
- `timezone` ignore করা হয় (L79) — অন্য timezone-এর backup নীরবে Dhaka ধরে নেওয়া হয়।
- `pack.packId` ignore; cfg থেকে recompute (L151) — file-এর packId আর হিসাব করা packId না মিললেও ধরা পড়ে না।
- Range check একটাও নেই: limit ≤ 0, expiry ≤ start, negative byte, pack range-এর বাইরের/future date, hourly negative — সব ঢোকে। Hourly size ≠ 24 হলে নীরবে zero-list (L124)।
- Duplicate date: map-এ শেষেরটা জেতে (L117), MAX নয় — ছোট মান বড়টাকে মুছতে পারে। Duplicate adjustment id merge-এ imported জেতে (L185 `associateBy` শেষেরটা) — বিদ্যমান MANUAL adjustment ছোট/বদলে যেতে পারে, "কমবে না" নীতি ভাঙে।
- `m["date"] as String` cast (L114, L141) — type ভুল হলে exception, পুরো import ব্যর্থ (আংশিক সাফল্যের report নেই)। File size/depth limit নেই: JsonParser recursion — বড়/nested file-এ stack overflow সম্ভব (MainActivity import read-এও cap দেখা যায়নি)।

**Today snapshot merge ঘাটতি (mergeImport L169–192)**
- শুধু pack apps merge হয় (L189–190); `appsTodayMobile/Wifi` আর `appsTodayDate` একদম merge হয় না — আজকের app হিসাব import-এ হারায়, এমনকি current-এর today খালি হলেও।
- `lastCollectMs/createdAtMs/cfgSnapshot/quality` merge হয় না।
- Hourly per-slot MAX (L180–182) — slot যোগফল দিনের mobile-এর চেয়ে বেশি হতে পারে, heatmap/hourly chart total-এর সঙ্গে মিলবে না।
- `complete = old || rec` (L178) — imported অসম্পূর্ণ zero দিনও current-কে complete বানাতে পারে (§1-এর একই রোগ)।
- অন্য pack-এর import সরাসরি `LedgerFiles.save(data.ledger)` (MainActivity L3629–3634) — একই packId-র archive থাকলে merge ছাড়াই overwrite।

### V4-তে ঠিক কী বদল
- Schema gate: `schema` 3 বা 4 accept; তার বেশি হলে স্পষ্ট error ("নতুন version-এর backup, app update করো")। Schema 4-এ `packUuid` (§8), quality (§3), `exportedAtMs` বাধ্যতামূলক।
- পূর্ণ validation, একটাও fail হলে পুরো import reject + কোন field কেন, তার তালিকা (preview-তে দেখানো):
  - cfg: finite, limit > 0, expiry > start, start/expiry যুক্তিসংগত range (2020–2100)।
  - days: date pack range-এর ভেতরে (startDate..expiryDate+1 সহনীয়), byte ≥ 0 ও ≤ limit-এর যুক্তিসংগত গুণিতক cap, hourly ঠিক 24টা, প্রতিটা ≥ 0, যোগফল ≤ mobile + tolerance (নইলে hourly বাদ, দিন থাকে — warning সহ)।
  - apps: uid ≥ -100, rx/tx ≥ 0, একই uid duplicate হলে MAX-merge।
  - adjustments: id non-empty unique, kind whitelist (BACKFILL/MANUAL/MIGRATION), bytes-এর cap।
  - file size cap (যেমন 5 MB), parser depth cap (যেমন 32), মোট day/app সংখ্যার cap।
  - Duplicate date → MAX-merge (overwrite নয়)।
- Merge নিয়ম:
  - Today apps: দুই পক্ষের `appsTodayDate` আজ হলে MAX-merge; শুধু imported আজ হলে সেটাই নাও; imported পুরনো তারিখের হলে বাদ। `appsTodayDate` = max তারিখ যেটা আজের বেশি নয়।
  - Adjustment: একই id-তে বড় bytes-এরটা থাকে (কমবে না), note দুটোই থাকলে current-এরটা।
  - Hourly: যেই পক্ষের দিনের mobile বড়, তার hourly; সমান হলে per-slot MAX কিন্তু যোগফল mobile-এ cap (residual সবচেয়ে বড় slot থেকে কমাও)।
  - `complete`: দুই পক্ষই complete বা (এক পক্ষ complete এবং তার মান ≥ অন্য পক্ষের) হলেই true।
  - অন্য pack import-এও existing archive থাকলে merge, overwrite কখনো নয়।
  - Import-এর পর auto-RECONCILE schedule (§2), quality = দুই পক্ষের খারাপটা।

### Regression test
- schema 99 / app ভুল / timezone ভিন্ন → reject বা স্পষ্ট warning, ledger অপরিবর্তিত।
- Negative byte, future date, expiry ≤ start, `1e999`, hourly 23টা, duplicate date ছোট-পরে → প্রতিটা আলাদা test, হয় reject নয় MAX।
- Today merge: current today খালি + imported today ভরা → apps আসে; দুই পক্ষ ভরা → per-uid MAX; imported yesterday → আজেরটা বদলায় না।
- একই adjustment id ছোট imported → current থাকে।
- 10 MB / গভীর nested JSON → crash নয়, পরিষ্কার error।
- v3.1-এর আসল export file fixture হিসেবে import হয় (backward compat)।

---

## 6. Ledger checksum/recovery, backup privacy, QUERY_ALL_PACKAGES [P1]

### এখনকার অবস্থা (প্রমাণ)
- **Checksum নেই**: serialize-এ header `# prime-data-ledger v3 pack=…` (LedgerStore L17), কোনো integrity মান নেই।
- **অর্ধেক-corrupt = valid**: parse প্রতিটা corrupt line skip করে (L118–121) আর বাকিটা দিয়ে Ledger ফেরত দেয়; `load()` parse non-null পেলেই সেটা নেয় (L150–154) — `.bak` শুধু তখনই চেষ্টা হয় যখন parse null/exception। অর্থাৎ অর্ধেক দিন হারানো file-ই "সফল" load, bak-এর পূর্ণ copy উপেক্ষিত।
- **Save atomicity ফাঁক**: tmp write-এ fsync নেই (L168); `bak.delete()` তারপর rename (L170–171) — মাঝে crash হলে bak নেই; `f.renameTo(bak)`-এর result check হয় না; fallback `copyTo` non-atomic (L174)। Directory fsync নেই।
- **Backup privacy**: `allowBackup="true"` (AndroidManifest L19), `backup_rules.xml` ও `data_extraction_rules.xml` দুটোতেই `file "."` + `sharedpref "."` সব include — ledger (কোন app কত data খেয়েছে, package নামসহ), `.bak`/`.tmp`/archived সব cloud backup ও device transfer-এ যায়। Exclude কিছুই নেই।
- **QUERY_ALL_PACKAGES** (Manifest L11–12): সব app-এর নাম/logo-র জন্য। আসল ব্যবহার: `getPackagesForUid` (Store L125), `getApplicationInfo`/label (L134–139), `getApplicationIcon` (MainActivity IconCache L2756)। সব জায়গায় exception ধরে fallback আছে ("" / অজানা app / letter icon) — অর্থাৎ permission না থাকলে app ভাঙে না, নাম কমে।

### V4-তে ঠিক কী বদল
- Serialize-এর শেষে `# sha256\t<hex>` line: তার আগের সব byte-এর SHA-256 (Engine-এ ইতিমধ্যে MessageDigest import আছে)। Parse: checksum মিললে `Integrity.OK`; না মিললে/না থাকলে (v3.1 file) `Integrity.UNVERIFIED` — load তখন `.bak`-ও পড়ে যেটার checksum ঠিক/দিন বেশি/মোট বেশি সেটা নেয়, quality-তে `PARTIAL_HISTORY` + note। Corrupt line সংখ্যা গুনে report — নীরব skip নয়।
- Save: tmp write → `fd.sync()` → rename main→bak (result check) → rename tmp→main → directory sync (সম্ভব হলে)। যেকোনো ধাপ fail হলে পুরনো main অক্ষত রেখে error quality-তে।
- Backup rules: সিদ্ধান্ত স্পষ্ট করে লেখা — **ledger cloud backup-এ যাবে না** (app-usage ইতিহাস সংবেদনশীল), device transfer-এ যাবে (নতুন ফোনে হিসাব বাঁচাতে)। অর্থাৎ `data_extraction_rules`-এ cloud-backup থেকে `file` exclude (বা শুধু prefs-এর নিরাপদ অংশ), device-transfer-এ include। `backup_rules.xml` (Android ≤11) একই নীতি। `.tmp` সবসময় exclude। বিকল্প (user চাইলে) Settings toggle — কিন্তু default privacy-পক্ষে।
- QUERY_ALL_PACKAGES: প্রথমে device-এ permission ছাড়া test — নাম/logo কতটা ভাঙে। ভাঙলে রাখো, কিন্তু manifest comment + Settings-এ কারণ লেখা ("app-এর নাম দেখাতে")। না ভাঙলে সরাও; `<queries>` দিয়ে নির্দিষ্ট package আগাম জানা যায় না (UID থেকে আসে), তাই বিকল্প শুধু degraded নাম। Sideload বিতরণে Play policy ঝুঁকি কম, তবু অপ্রয়োজনীয় broad permission রাখা নয়।

### Regression test
- এক byte বদলে checksum mismatch → bak থেকে recovery, quality note আসে, মোট কমে না।
- v3.1 file (checksum ছাড়া) load হয়, UNVERIFIED হিসেবে চিহ্নিত, পরের save-এ checksum যোগ হয়।
- Save মাঝপথে fail simulation (rename fail) → পুরনো ledger অক্ষত।
- Backup rules XML lint/parse test + কোন domain যাচ্ছে তার তালিকা doc-এ।
- QUERY_ALL_PACKAGES ছাড়া build-এ Apps tab crash করে না, fallback নাম দেখায় (device test)।

---

## 7. MainActivity decomposition, RefreshCoordinator, scheduler [P1]

### এখনকার অবস্থা (প্রমাণ)
- MainActivity.kt **3962 line** এক file-এ: theme, AppRoot state/refresh logic (L240–512), nav/drawer/topbar (L513–882), Home (L1066–1865), Days (L1866–2209), Apps + icon cache (L2210–2807), Pack form (L2808–3243), Settings + import + calibration + archive (L3244–3962)।
- Refresh logic AppRoot-এর ভেতরে closure: `refresh(force)` (L278), initial load LaunchedEffect (L303), resume callback (L327) — loading flag, thread, Handler post সব UI-তে বাঁধা। Store-এর collectLock-এর সঙ্গে UI-র `loading` guard দ্বৈত single-flight, কিন্তু widget/receiver UI guard-এর বাইরে।
- **WorkManager offline dependency নেই — যাচাই করা**: `gradle/libs.versions.toml`-এ work নেই; `~/workspace/local-maven/androidx/`-তে `work` directory নেই (activity/arch/compose/core/datastore/lifecycle… আছে, work নেই); `~/.gradle/caches/modules-2`-তেও work artifact পাওয়া যায়নি। Offline build-এ WorkManager যোগ করা এখন সম্ভব নয়।
- AlarmManager ইতিমধ্যে আছে: `Store.schedulePeriodic` (Store L374–386) `setInexactRepeating(RTC_WAKEUP, +6h, 6h)`, CollectReceiver BOOT_COMPLETED-এ reschedule + collect (Widget L72–82)। Exact alarm permission লাগে না (inexact)।

### V4-তে ঠিক কী বদল

**Decomposition map** (আচরণ না বদলে, শুধু file ভাগ — প্রতিটা ধাপে compile + test):
| নতুন file | যাবে যা | বর্তমান range |
|---|---|---|
| `ui/Theme.kt` | color scheme, warn color, tnum | L128–183 |
| `ui/AppRoot.kt` | AppRoot, nav state, drawer/topbar wiring | L240–512, L647–823 |
| `ui/Nav.kt` | GlassBottomNav, GlassTabItem, NavScrollConnection | L204–238, L513–646 |
| `ui/components.kt` | CardBox, SectionTitle, StatCell, Banner, Skeleton, EmptyBox, Refreshable | L883–1065 |
| `ui/HomeTab.kt` | HomeTab, ring/bars/chart | L1066–1865 |
| `ui/DaysTab.kt` | DaysTab, DayRow, WeekBar, Heatmap | L1866–2209 |
| `ui/AppsTab.kt` | AppsTab, AppRow, detail sheet, IconCache, AppIcon | L2210–2807 |
| `ui/PackTab.kt` | PackTab, PackForm, DateTimeField, NewPackSheet | L2808–3243 |
| `ui/SettingsScreen.kt` | Settings, SegmentedRow, CalibrationCard, ArchiveCard, import dialog | L3244–3962 |
| `MainActivity.kt` | শুধু Activity + setContent | L184–203 |

**RefreshCoordinator** (UI-র বাইরে, testable):
```kotlin
class RefreshCoordinator(private val store: StoreGateway, private val scope: CoroutineScope) {
    val state: StateFlow<Snapshot?>       // শেষ snapshot
    val refreshing: StateFlow<CollectMode?> // null = idle
    fun request(mode: CollectMode, reason: String)  // single-flight, mode upgrade: REFRESH চলাকালে RECONCILE এলে queue-তে একটা
    fun onResume()                        // freshness + permission বদল check করে REFRESH বা কিছু না
}
```
- AppRoot শুধু state collect করে; thread/Handler closure মুছে যায়। Widget/receiver একই coordinator পথে (process-ভেদে Store lock-ই শেষ রক্ষা)।
- Error snapshot বানানো (`fallback()`, MainActivity L265) coordinator-এ, যাতে সব caller একই আচরণ পায়।

**Scheduler: AlarmManager-ই থাকবে** (WorkManager নয়):
- 6h inexact repeating রাখো; সঙ্গে **মধ্যরাতের কাছাকাছি** একটা inexact alarm (দিন বদলের পর yesterday finalize করার জন্য — §1-এর complete সঠিক সময়ে বসে)।
- BOOT_COMPLETED + app start দুটোতেই schedule (idempotent PendingIntent, ইতিমধ্যে আছে); timezone বদল (`TIMEZONE_CHANGED`) ও ঘড়ি বদল (`TIME_SET`) receiver যোগ — Dhaka fixed হলেও alarm সময় ঠিক রাখতে।
- Collect ব্যর্থ হলে পরের alarm-ই retry; exponential backoff দরকার নেই এই cadence-এ।

### Regression test
- Coordinator: পরপর REFRESH+REFRESH → একটা collect; REFRESH চলাকালে RECONCILE → শেষে একটা RECONCILE; error-এ state আগের snapshot + error field।
- Decomposition-এর প্রতিটা ধাপে existing 31টা unit test (EngineTest 8 + V3Test 18 + V31Test 5) green, UI screenshot তুলনা (আচরণ বদল নয়)।
- Alarm: boot-এর পর schedule আছে (device test), মধ্যরাত alarm দিন বদলের পর yesterday complete করে।

---

## 8. Pack UUID identity migration [P1]

### এখনকার অবস্থা (প্রমাণ)
- `packId = "$startMs-${trimNumId(limitGb)}"` (Engine L38) — derived identity। পরিণতি:
  - Limit বা start edit = নতুন packId = নতুন খালি ledger, পুরনোটা archive-এ orphan (user বোঝে না কেন হিসাব শূন্য)।
  - একই start+limit-এর দুটো আলাদা pack = একই ledger-এ merge/collision।
  - Expiry/price/name edit-এ id একই থাকে — expiry বদলালে পুরনো দিনের coverage নীরবে নতুন অর্থ পায়।
  - Float rounding (§4) id বদলে দিতে পারে নিজে থেকেই।
- packId ছড়িয়ে আছে: ledger file নাম (LedgerStore L141–142), header (L17), adjustment id `backfill-<packId>`/`migration-<packId>` (Engine L672, Store L158), alert flag/key (Store L70–71, Plan L279), export JSON (Export L80), import match (MainActivity L3619, L3629), archive filter (L3882)।

### V4-তে ঠিক কী বদল
- `PackConfig.packUuid: String` (UUID, pack তৈরির সময় একবার); `packId` derived হিসেবে শুধু legacy match-এর জন্য থাকে, identity নয়।
- Persist: prefs-এ `pack_uuid`, ledger header-এ `# prime-data-ledger v4 pack=<uuid> legacy=<oldPackId>`, file নাম `ledger-<uuid>.tsv`। Export schema 4-এ `packUuid` + `legacyPackId` দুটোই।
- **Migration (প্রথম V4 launch, একবার, idempotent):**
  1. Current cfg-র legacy packId বের করো; prefs-এ uuid না থাকলে নতুন UUID বানাও, save করো।
  2. `ledger-<legacy>.tsv` থাকলে copy করে `ledger-<uuid>.tsv` (মূল file মোছো না — এক version পর্যন্ত backup), header-এ legacy লেখা থাকে।
  3. Mapping persist: `legacy_pack_map` (legacy → uuid) prefs/file-এ, যাতে পুরনো backup import মিলতে পারে।
  4. Archive গুলো lazy: listAll-এ uuid-ছাড়া file দেখলে তখনই uuid assign + rename-copy; একসঙ্গে সব নয়।
  5. মাঝপথে crash হলে পরের launch-এ আবার — uuid prefs-এ আগেই save বলে duplicate তৈরি হয় না।
- **v3.1 backup compatibility:** schema 3 import-এ packUuid নেই → legacyPackId হিসাব করে mapping-এ খোঁজো; মিললে সেই pack-এ merge (§5 নিয়মে), না মিললে নতুন UUID দিয়ে archive pack তৈরি + mapping-এ লেখো। Schema 4 import-এ uuid মিললে merge, না মিললে নতুন archive (uuid সংরক্ষিত, যাতে একই backup আবার import করলে duplicate pack না হয়)।
- Adjustment id: নতুনগুলো `backfill-<uuid>`; পুরনো id string হিসেবেই থাকে (merge-এ id match-ই যথেষ্ট, parse করা হয় না)।
- Limit/start edit এখন একই pack-এর config বদল (ledger থাকে); "নতুন pack" শুধু explicit New Pack flow-তে নতুন UUID। Expiry edit-এ সতর্কতা note (coverage বদলাবে) — UI stream-এর সঙ্গে।

### Regression test
- v3.1 অবস্থা fixture (prefs + ledger file) → migration → হিসাব হুবহু একই, uuid স্থির, দ্বিতীয় launch-এ বদলায় না।
- Limit edit → একই ledger, মোট থাকে। New Pack → নতুন uuid, পুরনো archive-এ।
- Schema 3 backup import দুবার → একটাই pack, দ্বিতীয়বার merge (duplicate নয়)।
- Schema 4 backup অন্য device-এ (uuid অজানা) → archive তৈরি; আবার import → একই archive-এ merge।
- Migration মাঝপথে kill simulation → পরের launch-এ সম্পূর্ণ, data loss নেই।

---

## 9. বাস্তবায়নের ক্রম (engine stream-এর প্রস্তাব)

1. §1 Result type + reconcile complete/updatedAt নিয়ম (P0, সবকিছুর ভিত্তি)
2. §3 quality persist + §2 CollectMode (একসঙ্গে — mode ছাড়া quality-র অর্থ অর্ধেক)
3. §5 import validation + today merge
4. §4 Float→bits + §8 UUID (একই migration ধাপে, prefs ছোঁয়া একবারই)
5. §6 checksum/recovery + backup rules
6. §7 decomposition + RefreshCoordinator (আচরণ-নিরপেক্ষ, যেকোনো সময়; অন্য stream-এর UI কাজের সঙ্গে conflict এড়াতে শেষে বা আলাদা branch-এ)

প্রতিটা ধাপে: existing 31 test green + ওই section-এর নতুন test। কোনো ধাপেই ledger format এমনভাবে বদলাবে না যাতে v3.1 file পড়া বন্ধ হয় (header/line যোগ করা যায়, পুরনো line-এর অর্থ বদলানো যাবে না)।
