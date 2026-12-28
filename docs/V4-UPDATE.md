# Prime Data Tracker V4 — Auto-Update + GitHub Release Spec

তারিখ: 2026-12-28 · অবস্থা: **research/spec only — code edit হয়নি, push হয়নি, release তৈরি হয়নি।**
Repo: `primemonir/Prime-Data-Tracker` (public, default branch `main`) · Package: `com.primemonir.datatracker`

---

## ১. যাচাই করা তথ্য (2026-12-28)

| বিষয় | ফলাফল |
|---|---|
| Repo | PAT connector দিয়ে read করে যাচাই: `primemonir/Prime-Data-Tracker`, `private: false`, `main` |
| বর্তমান release | **একটাও নেই** — `GET /repos/primemonir/Prime-Data-Tracker/releases` → `[]`; `.../releases/latest` → **404 Not Found** |
| Local version | `app/build.gradle.kts`: `versionName 3.1.0`, `versionCode 4` |
| Manifest | `INTERNET` permission **নেই**; FileProvider আছে (`com.primemonir.datatracker.fileprovider`) কিন্তু `file_paths.xml`-এ শুধু `cache/exports/` |
| System GitHub connector | MCP catalog-এ `get_latest_release`, `list_releases`, `get_release_by_tag` আছে — কিন্তু তিনটাই `call-tool` (write) হিসেবে classified, অর্থাৎ **প্রতিবার approval card**। `create_release` / asset-upload tool **catalog-এ নেই** |
| Custom PAT connector | Classic PAT, scope `repo`+`delete_repo` (doc অনুযায়ী)। Helper `gh_pat.py`: শুধু `api.github.com`, শুধু JSON body, redirect বন্ধ |
| Unauthenticated rate limit | Public data-তে token ছাড়া চলবে; limit **60 request/hour/IP** (GitHub docs)। CGNAT/VPN-এ IP shared হতে পারে — তাই দিনে ১বার check-ই সঠিক মাত্রা |

### Release তৈরি + APK upload — কোন পথে?

1. **Release তৈরি:** PAT helper দিয়ে সম্ভব — `POST /repos/primemonir/Prime-Data-Tracker/releases` (JSON: `tag_name`, `name`, `body`, `draft`, `prerelease`)। `repo` scope-এ এটা covered। **Approval card লাগবে** (PAT doc: প্রতিটি write-এ card)।
2. **APK asset upload:** বর্তমান helper দিয়ে **সম্ভব নয়**। Upload endpoint আলাদা host — release response-এর `upload_url`: `https://uploads.github.com/repos/{owner}/{repo}/releases/{id}/assets{?name,label}`, body raw binary (`application/vnd.android.package-archive`), JSON নয়। Helper-এর `ALLOWED_HOSTS = ["api.github.com"]` এবং `--data` শুধু JSON।
   - পথ A (সুপারিশ): connector registration-এ `uploads.github.com` host যোগ করে binary-upload helper বানানো — reconnect/approval লাগতে পারে, তারপর একবার test upload দিয়ে যাচাই।
   - পথ B: Prime নিজে browser-এ GitHub release page থেকে APK upload করবেন (manual, নির্ভরযোগ্য)।
   - পথ C: GitHub Actions workflow — **এড়িয়ে চলা** (Actions minutes/billing ঝুঁকি; এই কাজের জন্য দরকার নেই)।
3. **ক্রম (atomicity):** প্রথমে `draft: true` release → APK upload → asset যাচাই (name/size/`browser_download_url`) → তারপর publish (`draft: false`)। Draft/prerelease unauthenticated user দেখতে পায় না এবং `releases/latest` শুধু সর্বশেষ published, non-prerelease release দেয় — তাই APK ছাড়া release কখনো user-এর কাছে যাবে না।

> App-এর ভেতরে **কোনো token/PAT কখনো বসানো যাবে না** — public repo বলে unauthenticated read-ই যথেষ্ট।

---

## ২. Update check design

### Endpoint ও request

```
GET https://api.github.com/repos/primemonir/Prime-Data-Tracker/releases/latest
Accept: application/vnd.github+json
X-GitHub-Api-Version: 2022-11-28
User-Agent: PrimeDataTracker/<versionName> (Android)
If-None-Match: <সংরক্ষিত ETag থাকলে>
```

- শুধু HTTPS; connect timeout 10s, read timeout 15s; response size cap (যেমন 256 KB) — এর বেশি হলে abort।
- নতুন dependency নয়: `HttpURLConnection` + `org.json` (Android built-in)।
- Manifest-এ যোগ হবে: `INTERNET`, `ACCESS_NETWORK_STATE` (check-এর আগে connectivity দেখতে), `REQUEST_INSTALL_PACKAGES` (§৫)। `android:usesCleartextTraffic="false"` explicit।

### কখন check হবে

- **Auto:** app foreground-এ এলে, শেষ সফল/চেষ্টা করা check-এর ২৪ ঘণ্টা পার হলে, UI স্থির হওয়ার ~৩ সেকেন্ড পর background (IO) thread-এ। দিনে সর্বোচ্চ ১বার।
- **Manual:** Settings → "আপডেট চেক করুন" (§৬) — ২৪ ঘণ্টা ও snooze দুটোই bypass, তবে ৩০ সেকেন্ড debounce (বারবার tap-এ rate limit না খায়)।
- **Fail-silent (auto):** network নেই / timeout / 404 (release নেই) / 403-429 (rate limit) / JSON ভাঙা — কোনো popup, কোনো toast নয়; শুধু `last_attempt` সময় update করে পরের দিন আবার। Manual check-এই শুধু error দেখাবে।

### Version তুলনা — কোনটা authoritative

Release body-র শেষে এক লাইন machine-readable metadata বাধ্যতামূলক:

```
<!-- prime-update versionCode=5 versionName=4.0.0 sha256=<APK-র SHA-256 hex> -->
```

- Parse regex (strict): `<!--\s*prime-update\s+versionCode=(\d+)\s+versionName=([\d.]+)\s+sha256=([0-9a-f]{64})\s*-->`
- **সিদ্ধান্ত শুধু `versionCode` দিয়ে:** remote `versionCode` > installed `versionCode` হলেই update আছে। সমান/কম হলে কখনো popup নয় (downgrade অসম্ভব)।
- Tag (`v4.0.0`) শুধু display/fallback যাচাই: tag-এর version আর body-র `versionName` না মিললে release-টা সন্দেহজনক ধরে auto-check চুপ থাকবে, manual-এ error দেখাবে।
- Metadata লাইন না থাকলে/parse না হলে: update ধরা হবে না (fail-silent)। Tag parse করে অনুমান করা হবে না — `versionName` reset/নাম বদল হলেও `versionCode`-ই সত্য।
- Popup-এ notes দেখানোর আগে metadata লাইন strip করতে হবে।

> ⚠️ **Version নামের সিদ্ধান্ত বাকি:** local এখন `3.1.0 (code 4)`। V4 release-এর tag যদি `v1.0.0` হয়, `versionName` পিছিয়ে যাবে — user বিভ্রান্ত হবে, যদিও `versionCode` (≥5) ঠিক থাকলে install চলবে। সুপারিশ: tag/versionName `4.0.0` রাখা। নিচের notes draft `v1.0.0` নামেই দেওয়া আছে (নির্দেশ অনুযায়ী) — publish-এর আগে coordinator/Prime নামটা নিশ্চিত করবেন। যাই হোক, **versionCode অবশ্যই 4-এর বেশি** হতে হবে।

### Asset বাছাই

- `assets[]` থেকে ঠিক **একটি** `.apk` asset, নাম pattern `Prime-Data-Tracker-v*.apk`, `state == "uploaded"`, `size` 0-এর বেশি ও sanity cap-এর (যেমন 100 MB) নিচে।
- Download URL = asset-এর `browser_download_url` (রূপ: `https://github.com/primemonir/Prime-Data-Tracker/releases/download/<tag>/<file>.apk`)। URL নিজে বানানো যাবে না — API যা দেয় তাই, তবে যাচাই: scheme `https`, host `github.com`।
- একাধিক APK / APK নেই / size অস্বাভাবিক → update বাতিল (auto silent, manual error)।

---

## ৩. Popup ও snooze

- Update পেলে Bengali dialog: "নতুন আপডেট আছে — v<versionName>", APK size (MB), release notes-এর সংক্ষিপ্ত অংশ (metadata লাইন বাদে, সর্বোচ্চ ~১০ লাইন, scrollable)।
- বোতাম: **[এখনই আপডেট]** · **[পরে (Later)]**।
- **Later = snooze:** ওই `versionCode`-এর জন্য ২৪ ঘণ্টা চুপ। সংরক্ষণ (SharedPreferences): `update_snoozed_version`, `update_snooze_until`। এর চেয়ে বড় নতুন version এলে snooze ভেঙে আবার popup। Manual check snooze মানে না।
- একই version-এর popup এক session-এ একবারই; dialog চলাকালীন rotation/process death-এ state হারালে পরের auto-check-এ আবার আসবে — ক্ষতি নেই।

## ৪. Download

- `browser_download_url` থেকে `HttpURLConnection`, redirect manually follow (সর্বোচ্চ ৫): প্রতিটি hop-এ **HTTPS বাধ্যতামূলক**, host allowlist — `github.com`, `*.githubusercontent.com` (GitHub asset redirect সেখানেই যায়)। অন্য host/http হলে abort।
- গন্তব্য: `cacheDir/updates/Prime-Data-Tracker-v<version>.apk.part` → শেষ হলে `.apk` rename। আগের পুরনো update file download শুরুর আগে মুছে ফেলা।
- **Progress dialog:** শতাংশ + MB downloaded/total + progress bar; **[বাতিল (Cancel)]** বোতাম — cancel হলে connection বন্ধ, `.part` file মুছে ফেলা, কোনো অর্ধেক install নয়। Resume V4-তে নেই (আবার শুরু থেকে)।
- শেষে যাচাই: file size == asset `size` এবং SHA-256 == body metadata-র `sha256`। না মিললে file মুছে error (manual হলে দেখাবে, auto হলে silent) — installer কখনো launch হবে না।

## ৫. Install-এর আগে যাচাই + installer launch

Download করা APK-তে `PackageManager.getPackageArchiveInfo()` (`GET_SIGNING_CERTIFICATES`, API 28+; পুরনো API-তে `GET_SIGNATURES` fallback) দিয়ে:

1. **Package:** `com.primemonir.datatracker` হতে হবে।
2. **Version:** archive `versionCode` == metadata `versionCode` এবং > installed `versionCode`।
3. **Signer:** signing cert SHA-256 == pinned master cert `706cfbd6…046b` (**পূর্ণ 64-hex মান build-এর সময় `apksigner verify --print-certs` থেকে নিয়ে code-এ pin করতে হবে — এই spec-এ সংক্ষিপ্ত রূপই আছে, অনুমান করে পূর্ণ মান বসানো যাবে না**) এবং == বর্তমানে installed app-এর signer। Installed signer আলাদা হলে (পুরনো debug-signed build) update-over-install Android নিজেই আটকাবে — তখন স্পষ্ট Bengali বার্তা: পুরনো version uninstall করে নতুনটা install করতে হবে (data/config যাওয়ার সতর্কতাসহ), জোর করে installer খোলা নয়।
4. যেকোনো যাচাই fail → file মুছে ফেলা, installer launch নয়।

Installer launch:

- `file_paths.xml`-এ যোগ: `<cache-path name="updates" path="updates/" />` (বিদ্যমান FileProvider authority-ই ব্যবহার হবে)।
- Intent: `ACTION_VIEW`, data = FileProvider `content://` URI, type `application/vnd.android.package-archive`, flags `FLAG_GRANT_READ_URI_PERMISSION | FLAG_ACTIVITY_NEW_TASK`।
- `REQUEST_INSTALL_PACKAGES` permission manifest-এ; launch-এর আগে `packageManager.canRequestPackageInstalls()` — false হলে ব্যাখ্যাসহ Settings-এ পাঠানো (`Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES`, `package:com.primemonir.datatracker`), ফিরে এলে আবার check করে install prompt resume। User permission না দিলে চুপচাপ থামা, download করা file রেখে দেওয়া যাতে পরে আবার চেষ্টা করা যায়।

## ৬. Settings manual check

- Settings screen-এ row: **"আপডেট চেক করুন"** + নিচে বর্তমান version (`v<versionName> (<versionCode>)`) ও শেষ check-এর সময়।
- Tap → spinner → ফলাফল অনুযায়ী: (ক) update আছে → §৩-এর popup; (খ) নেই → "আপনি সর্বশেষ version-এ আছেন"; (গ) error → কারণভিত্তিক Bengali বার্তা + [আবার চেষ্টা]।

## ৭. Error handling সারসংক্ষেপ

| অবস্থা | Auto check | Manual check |
|---|---|---|
| Offline / DNS / timeout | silent | "ইন্টারনেট সংযোগ নেই / সার্ভারে পৌঁছানো যায়নি" |
| 404 (release নেই) | silent (= update নেই) | "এখনো কোনো release প্রকাশ হয়নি" |
| 403/429 rate limit | silent, পরের দিন | "GitHub-এর সীমা শেষ, কিছুক্ষণ পর চেষ্টা করুন" (`x-ratelimit-reset` থাকলে সময়) |
| JSON/metadata/asset invalid | silent | "Release তথ্য যাচাই করা যায়নি" |
| Download বাতিল/ভাঙা, size/SHA mismatch | file মুছে silent | file মুছে error + retry |
| Package/version/signer mismatch | file মুছে silent | file মুছে স্পষ্ট error, installer নয় |
| Install permission নেই | — | Settings-এ পাঠিয়ে ফিরে resume |

সব network কাজ background thread-এ; UI thread block নয়। কোনো analytics/telemetry নয় — request-এ শুধু User-Agent-এ app version যায়।

## ৮. Test checklist (implementation-এর পর)

- [ ] Release না থাকা অবস্থায় (404) auto silent, manual সঠিক বার্তা
- [ ] Draft release auto/manual কোনোটাতেই দেখা যায় না; publish-এর পর দেখা যায়
- [ ] সমান/কম versionCode → popup নেই; বেশি → popup, notes-এ metadata লাইন নেই
- [ ] Later → ২৪ ঘণ্টা popup নেই; manual check-এ তবু আসে; বড় version এলে snooze ভাঙে
- [ ] Download progress/cancel; cancel-এ `.part` মোছা; ভাঙা download-এ installer খোলে না
- [ ] SHA-256 বদলে দিলে / অন্য package-এর APK / অন্য signer → reject, file মোছা
- [ ] Install permission বন্ধ থাকলে Settings flow ও ফিরে resume
- [ ] একই signer-এ update-over-install-এ config/ledger অক্ষত
- [ ] Airplane mode-এ auto silent, crash নেই

---

## ৯. Release v1.0.0 — notes draft (publish-এর আগে versionCode/SHA বসাতে হবে)

```markdown
# Prime Data Tracker v1.0.0

## বাংলা
Prime Data Tracker-এর প্রথম GitHub release। এখন থেকে app নিজেই নতুন
version আছে কিনা যাচাই করবে (দিনে একবার) এবং update থাকলে জানাবে —
Settings থেকেও যেকোনো সময় manually check করা যাবে।

- Auto-update: GitHub release থেকে নিরাপদ download (HTTPS), install-এর
  আগে package, version ও signer যাচাই
- Download progress ও cancel
- "পরে" বেছে নিলে ২৪ ঘণ্টা আর বিরক্ত করবে না

Install: নিচের APK file download করে install করুন। পুরনো version
থাকলে তার উপরেই update হবে (একই signer হলে data থাকবে)।

## English
First GitHub release of Prime Data Tracker. The app now checks for a
new version once a day and notifies you when an update is available —
you can also check manually anytime from Settings.

- Auto-update: secure download from GitHub Releases (HTTPS) with
  package, version and signer verification before install
- Download progress with cancel
- Choosing "Later" snoozes the reminder for 24 hours

Install: download the APK below and install it. It updates over the
previous version (data is kept when the signer matches).

<!-- prime-update versionCode=<BUILD-এর সময়: 4-এর বেশি> versionName=1.0.0 sha256=<APK SHA-256> -->
```

> Asset নাম: `Prime-Data-Tracker-v1.0.0.apk`। Publish ক্রম: draft release → APK upload → asset যাচাই → publish (§১)।

---

## ১০. সিদ্ধান্ত/কাজ বাকি (coordinator/Prime)

1. Version নাম: tag `v1.0.0` নাকি `v4.0.0` (§২ সতর্কতা) — `versionCode` যাই হোক 4-এর বেশি।
2. Master cert-এর পূর্ণ SHA-256 (`706cfbd6…046b`) build-এর সময় যাচাই করে pin করা; keystore backup নিশ্চিত করা (হারালে update-over-install চিরতরে বন্ধ)।
3. Asset upload পথ: connector-এ `uploads.github.com` যোগ + binary helper (পথ A) নাকি Prime-এর manual browser upload (পথ B)।
4. Release create/upload — প্রতিটি write-এ approval card আসবে; Prime-এর tap লাগবে।
