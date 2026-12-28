# Test Report — 2026-12-26
Unit test ৮টা, সব pass (JUnitCore সরাসরি চালানো; Gradle test executor VM-এর TCP restriction-এ মরে — আগের জানা সমস্যা, test code-এর দোষ নয়):
fmtNumNotBroken, fmtBytesAndPct, calcReconciles, partialFirstDayAvgNotExtrapolated, avgAfterFullDays, futureBucketExcludedAndBoundarySplit, parseMobileOnlyAndDedupe, safeBudget।
হয়নি: instrumented/UI test, আসল device test (root collect, insets, widget, notification) — Prime-এর ফোনে যাচাই বাকি।
