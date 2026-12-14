# Decisions

| Date | Question | Decision | Reason |
|---|---|---|---|
| 2026-12-14 | Prompt lists `:core:*`, `:domain`, `:feature:*`, `:service:*`; PLAN.md §1 lists four modules. Which? | PLAN.md: `:app`, `:engine`, `:data`, `:platform`. The prompt's `:domain` is `:engine`; core/feature/service splits are packages. | Prompt says to adjust when PLAN.md defines a different structure. Solo project, lower build overhead. Splitting later is mechanical. |
| 2026-12-14 | compileSdk / targetSdk? (PLAN A2 assumed 36) | 37 | Latest stable platform in the Android SDK repository. |
| 2026-12-14 | Kotlin 2.5.0 or 2.4.x? detekt 1.x or 2.0 alpha? | Kotlin 2.4.21, detekt 1.23.8 | Previous Kotlin line is better supported by Hilt/KSP/detekt; no alpha tooling. |
| 2026-12-14 | PLAN §0 includes Android modules when `ANDROID_HOME` is set; on the work PC it is set to a missing folder. | Include them only when `<sdk>/platforms` exists. | Otherwise the work PC build fails. |
| 2026-12-14 | How is "build must pass" checked without an Android SDK? | Work PC: `:engine` only (`assembleDebug` aliases `assemble` there). Android modules: at home. CI removed at the user's request. | No SDK on the work PC, by user choice. |
| 2026-12-14 | Phase 2 asks for a foreground service; PLAN §9 says none in Accessibility mode. | Foreground service only in the fallback (polling) mode. | Lower Play policy risk and battery use. |
| 2026-12-14 | Phase 6 has export/backup; PLAN §12 puts it in v2. | Follow the prompt's phase order (Phase 6). | Explicit instruction. |
| 2026-12-14 | Distribution and language? | Personal use (sideload), English only. No Play policy work unless that changes. | User's answers to PLAN §13 Q1, Q9. |
