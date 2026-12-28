# Bug Tracker
| ID | Bug | Root cause | Fix | Test |
|---|---|---|---|---|
| B1 | Header status bar overlap | targetSdk 37 edge-to-edge, topBar-এ insets ছিল না | statusBarsPadding() | device check বাকি |
| B2 | 0.5% খরচে পুরো লাল pace bar | আংশিক দিনের গড় ৩.৬২GB/দিন → ratio>1.2 | ১ পূর্ণ দিনের আগে গড়/prediction নয়, neutral bar | partialFirstDayAvgNotExtrapolated |
| B3 | Pack-এ "৳%.২f" ভাঙা format | `"%." + digits + "f".format(v)` precedence — format string-ই ছাপা হতো | Fmt.num String.format(Locale.US) | fmtNumNotBroken |
| B4 | Bottom nav content ঢাকে | LazyColumn bottom padding কম | bottom 28dp / AppsTab 16dp | device check বাকি |
| B5 | দৈনিক গড় ভুল + prediction confidence নেই | elapsed ০.০৭৫ দিন দিয়ে ভাগ | hasReliableAvg + confidence (তথ্য নেই/কম/মাঝারি/উচ্চ) | avgAfterFullDays |
| B6 | সপ্তাহের তুলনায় ভুয়া ০ | আগের সপ্তাহের data না থাকলেও ০ দেখাত | weekPrevAvailable + unavailable state | avgAfterFullDays |
| B7 | Duplicate collect | refresh guard ছিল না | AtomicBoolean lock + UI guard | code review |
| B8 | Locale-এ দশমিক চিহ্ন ঝুঁকি | String.format default locale | Locale.US সর্বত্র | fmt tests |
