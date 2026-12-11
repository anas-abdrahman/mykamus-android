# Sprint 4 plan: integration readiness and application stability (with the UI Foundation proposal)

**Status of this document: a plan and an audit. Nothing described as PROPOSED or NOT STARTED has been built.** No code was changed, no commit was made, nothing was pushed, merged,
rebased, reset or squashed while preparing it. The audit date is 2026-11-29. It was written against `feature/mykamus-2-sprint3` at `dd6f582`.

**Revision 2 (2026-11-29, after the owner's review).** The owner's decisions D1 to D12 are recorded in section 12 and applied wherever they matter: section 2 (the merge is decided; the full integration
checklist is 2.8), C1, C2, C3 and C7 in section 6, the test infrastructure (4.2), the real-phone QA gap (5.1, 5.3), the working color tokens (8.2), the Arabic typeface deferral (8.3), the risks (9) and the
acceptance criteria (10). Only this document changed in this revision: no source code, no branch created, no commit, no push, no merge, no rebase, no reset.

**Revision 3 (2026-11-29, after the owner's answers to Q1 to Q8 and one mandatory correction to C1).** The answers are recorded in section 12. **C1 (6.1) was rewritten**: `SQLiteCantOpenDatabaseException` is no
longer treated as corruption; the state of the file and the cause of the exception are examined **before** any recovery; a missing database is recovered from the verified asset, while a permission error, a full disk, a read-only
storage or an I/O failure give the error state and **never** an automatic replacement; every connection and handle must be closed (and this is checked) before the replacement; the atomic replacement method was **verified on API 24 and API 36**
(6.1.5) and is `android.system.Os.rename`, not `File.renameTo`; and the tests of 6.1.7 cover missing, corrupt, permission and storage failures and concurrent recovery. The acceptance criteria of C1 (10.3) follow. Only this
document changed. No source code, branch, commit, push, merge, rebase or reset was made. The replacement experiment used throwaway code outside the repository on the two emulators (section 11).

**Revision 4 (2026-11-29, after the owner's review of revision 3).** Three changes and nothing else. **(1) C1, sidecar handling and crash safety (6.1.3, 6.1.8):** revision 3 deleted `-journal`, `-wal` and `-shm` *before* `Os.rename`, so a failed rename could
leave the old database changed; the order is reversed (nothing of the old file is touched until the rename has succeeded), the handling of a crash in every step of the recovery is described, and tests for a failed rename, the sidecar state and process death are added (C1-T28 to C1-T38).
**(2) C1, a mandatory API contract gate (6.1.9):** C1-T24 must pass inside the app's own `databases/` directory on API 24 **and** API 36 before the recovery implementation may be used; if any check fails, implementation stops and the result is reported to the owner; the
`/data/local/tmp` experiment is preliminary evidence only. **(3) A new workstream F, Google Play compliance and release readiness (section 14):** the two Policy Issues are **pending investigation** (their type and cause are not known; nothing is assumed), the Trader Status Declaration is due before
**2027-02-01**, the Data Safety form, permissions, SDKs, AdMob and Firebase are to be reviewed from a verified inventory, and a compliance **release gate** precedes any Production release. Only this document changed: no source code, database, branch, commit, push, merge, rebase, reset or squash, and the staged index was not touched.

**Revision 5 (2026-11-29, after the owner's instruction to build the recovery core, the debug hook and C1-T37).** This is the first revision that **changed source code**: the recovery core (6.1.2 to 6.1.8), the error state with Retry, the first-run failure dialog and the debug-only crash-point hook were written **in the working tree, uncommitted**; the plan itself changed in three ways: **(1)** the contradiction about a leftover `.tmp` is resolved (it is **deleted at the start of each install, never overwritten, never reused**: 6.1.3 step 5, 6.1.7 C1-T38, 6.1.8); **(2)** section 6.1.12 records what was built and what was run; **(3)** a finding about real process death is recorded (Android relaunches the top activity of a killed foreground app at once). **Not finished:** C1-T37 on API 24, the proof that `qa` and `release` do not contain the hook, the mutation checks and the final regression (6.1.12 lists each). No commit, push, merge, rebase, reset or new branch was made, and the staged index was not touched.

## 0. How to read this document

Every item carries one of four labels. They extend the labels already used in [README.md](README.md).

| Label | Meaning here |
|---|---|
| **EXISTING** | Present in the app at `dd6f582` and verified in this audit, by reading the code (the file is named) or by running the app (marked *observed*). It includes the inherited app and the work of phases 1 to 6. |
| **IMPLEMENTED** | Added in Sprints 0 to 3, committed, and covered by a test that was run (the test is named). |
| **PROPOSED** | Designed in this plan (what, how, how it is accepted). Nothing is built. It needs the owner's approval. |
| **NOT STARTED** | In scope, but it cannot be designed yet because it needs an owner decision or an input that is not in the repository, or it is deliberately left for a later sprint. |

*Observed* means: seen on the API 36 emulator with the R8 `qa` build (or, where stated, the debug build) during this audit. The screenshots were kept only in the session's scratch
directory, so the steps are written down so that anyone can repeat them (section 11).

## 1. Summary of what the audit found

| # | Finding | Evidence | Matters because |
|---|---|---|---|
| 1 | **No pull request exists** for any of the 10 branches (0 open, 0 closed). | `git ls-remote` lists no `refs/pull/*`; GitHub's public pull request list shows "Open 0, Closed 0". | The earlier belief that a PR had been opened by hand was wrong. Ten PRs have to be opened (section 2). |
| 2 | All 10 pull requests would merge **without conflict**, and the whole stack merges into `main` cleanly. `main` is an ancestor of Sprint 3, so nothing in `main` is missing from the stack. | `git merge-tree` simulation of every PR and of `main` + Sprint 3. | The risk is order, not conflicts. |
| 3 | `refactor/phase5-architecture` on GitHub is **one commit behind** the local branch (`1dc3539` against `4b00e7e`). The missing commit adds four `.idea` files (five are tracked in all) and would appear inside the phase 6 pull request. | `git ls-remote` against `git rev-parse`. | **Decided (D2):** fast-forward accepted in principle; **the push is on hold** until the final review (section 12). |
| 4 | There is **no CI**, no PR template, no CODEOWNERS (`.github/` does not exist). | `ls`, `git ls-files`. | Nothing checks a pull request before it merges. |
| 5 | **A dictionary failure looks like "no result".** With a corrupted device copy of the dictionary the app shows "No result found" and a "Did you mean" list that even contains the searched word. No error is shown and the damaged file is never replaced. | *Observed*, debug build; `DatabaseHelper.queryKamus` catches every exception and returns an empty list. | The worst kind of failure for a dictionary: silent and misleading (C1). |
| 6 | **A killed process loses the search.** The tab is restored, the typed word and the results are not. | *Observed* (`am kill`); `KamusViewModel` keeps the state in memory only. | Back after the system reclaims the app: the user starts over. **Decided (D4):** restore the tab and the last query (C2). |
| 7 | **Offline works.** First run, intro, dictionary copy and search all work with no network. There is no offline indicator and no network-state code. | *Observed* (wifi and data off, fresh install); search for `ConnectivityManager` finds nothing. | The dictionary needs no network; only ads and consent do (C4). |
| 8 | **A blank search is not guarded**: Enter on an empty box calls the search with an empty word. | Code (`FragmentHome.sendData`, `KamusViewModel.search`, `KamusSql.search`), `LIKE '%%'` matches all 79,016 English rows. *Not run on a device.* | **Decided (D11):** a blank query is ignored (C7). |
| 9 | The UI is **XML views on Material 3 (DayNight)**: no Compose; **no `Button`, `TextInputLayout`, `Chip` or bottom sheet** in any layout; nine different text sizes and sixteen spacing values; four near-duplicate result row layouts; the search bar is a 2,046-line vendored Java class. | Section 7. | This shapes the component library (section 8). |
| 10 | Test baseline: **175 unit tests** (2 opt-in), **36 instrumented tests**, of which **9 are UI tests, all on the search screen**. History, Bookmarks, Settings, Navigation have none. | `@Test` counts; `SearchScreenSmokeTest`. | The guardrail for any UI work is thin (section 4). |

## 2. Git and pull request integration

### 2.1 What could and could not be verified

| Method | Result |
|---|---|
| GitHub CLI `gh` | **Not installed** on this machine. |
| GitHub REST API with `curl` | **Not usable**: `curl` fails locally with a TLS error (`cert already in hash table`). That is a fault of the local tool, not an answer from GitHub, and it was not worked around (no TLS check was disabled, no stored token was used). |
| `git ls-remote` (all refs) | Works. Lists 11 branches, the `release` tag and **no `refs/pull/*`**. GitHub advertises `refs/pull/<n>/head` for every pull request of a repository, open or closed. |
| GitHub public pull request page, fetched logged out | The repository is public (the page loads logged out). It shows **"Open 0, Closed 0", "No pull requests matched your search"**. |
| What was **not** verified | Branch protection rules, allowed merge methods, required checks, repository permissions: they are visible only in the repository settings. |

So the status "no pull request exists" rests on two independent signals. It was not read from the API.

### 2.2 Branch table (local against GitHub, and what each pull request would contain)

All tips are identical locally and on GitHub except where marked. "Conflict" is from `git merge-tree --write-tree` between the branch and its proposed base (a simulation that
changes no ref, no working tree and no index; it writes unreferenced objects into `.git`).

| # | Branch (head) | Proposed base | Tip | Commits | Files, +, - | Conflict | PR on GitHub |
|---|---|---|---|---|---|---|---|
| 1 | `chore/upgrade-2026` | `main` | `4f9efe4` | 1 | 53, +1312, -1153 | none | none |
| 2 | `perf/phase2-data-layer` | `chore/upgrade-2026` | `606b493` | 1 | 11, +574, -247 | none | none |
| 3 | `feat/phase3-ui` | `perf/phase2-data-layer` | `c9480c8` | 1 | 79, +434, -283 | none | none |
| 4 | `chore/phase4-release-prep` | `feat/phase3-ui` | `0470dad` | 1 | 41, +435, -267 | none | none |
| 5 | `refactor/phase5-architecture` | `chore/phase4-release-prep` | GitHub `1dc3539`, **local `4b00e7e`** | 1 (GitHub) | 27, +811, -547 | none | none |
| 6 | `refactor/phase6-saved-screens` | `refactor/phase5-architecture` | `4c46295` | 2 against GitHub's phase 5 (the `.idea` commit and phase 6) | 32, +1196, -710 | none | none |
| 7 | `feature/mykamus-2-foundation` (Sprint 0) | `refactor/phase6-saved-screens` | `b6e5f58` | 1 | 31, +3430 | none | none |
| 8 | `feature/mykamus-2-sprint1` | `feature/mykamus-2-foundation` | `431a705` | 1 | 15, +1388, -11 | none | none |
| 9 | `feature/mykamus-2-sprint2` | `feature/mykamus-2-sprint1` | `34f957e` | 1 | 12, +865, -23 | none | none |
| 10 | `feature/mykamus-2-sprint3` | `feature/mykamus-2-sprint2` | `dd6f582` | 3 (`8719a35`, `2925798`, `dd6f582`) | 28, +1739, -39 | none | none |

Other facts:
- After D2 (the push of `4b00e7e` to GitHub's phase 5 branch), PR 5 gains that commit (2 commits) and PR 6 has 1 commit; their file counts change by the four `.idea` files.
- `main` (`a0f5b56`, "Update README.md") is the common base of the whole stack. It is **six commits ahead of the `release` tag** (`1e11d64`, 2022-02-09) and is an ancestor of Sprint 3.
- Whole stack: `git merge-tree` of `main` with the Sprint 3 tip is **clean**. `main` could even be fast-forwarded to Sprint 3 (not proposed: it skips review).
- Each tip's **build and tests were verified when its phase or sprint was delivered** (Sprints 0 to 3: per their reports; phases 1 to 6: per the earlier session notes, not re-checked here); this audit re-verified only
  Sprint 3's tip (175 unit tests, 36 instrumented tests, three builds, lint). Building every tip again before its PR is merged is PROPOSED in 2.5.

### 2.3 Merge dependencies

The stack is linear, so each pull request depends on the one before it:

```
main <- 1 upgrade-2026 <- 2 phase2 <- 3 phase3 <- 4 phase4 <- 5 phase5 <- 6 phase6 <- 7 sprint0 <- 8 sprint1 <- 9 sprint2 <- 10 sprint3
```

Sprint 1 to 3 also depend on Sprint 0 by code (section 2 of [SPRINT_3_INTEGRATION_REVIEW.md](SPRINT_3_INTEGRATION_REVIEW.md)). A pull request opened against `main` instead of its parent
would show the whole stack below it, and its checks would not mean much.

### 2.4 Anomalies and the owner's decisions

| Item | Detail | Decision |
|---|---|---|
| **Phase 5 lags on GitHub** | Local `refactor/phase5-architecture` is `4b00e7e` ("chore: add IDE configuration files for Android project setup": four `.idea` files). GitHub's branch is `1dc3539`. The commit **is** on GitHub, but only through phase 6 and later branches. | **D2:** fast-forwarding GitHub's branch (`1dc3539` to `4b00e7e`) is accepted in principle. **No push until the final review.** It is step 1.4 of the checklist (2.8), marked HOLD. History is not rewritten. |
| **Tracked IDE files** | Five `.idea` files are tracked (`AndroidProjectSystem.xml`, `codeStyles/Project.xml`, `markdown.xml`, `misc.xml`, `runConfigurations.xml`); the rest of `.idea` is ignored. | **D3:** keep them for now; the history is not changed. Any later removal would be a normal new commit. |
| **No CI** | Nothing runs the 175 unit tests on a pull request. | **D10:** add CI (2.6), after the integration. |
| **Settings not visible** | Merge methods and branch protection could not be read. | The owner reads them in checklist step 1.1 and records them in the table of 2.8.1. |

### 2.5 Merge sequence (decided: D1)

**D1:** every old branch is integrated into `main` **from the bottom up, with merge commits**. **Sprint 4 starts from `main` only after all the integration is done and verified**; the Sprint 3
branch is **not** an automatic fallback: if the integration is blocked, Sprint 4 waits, and the blockage is reported.

In short (the full, checkable procedure is the checklist in 2.8):
1. The ten pull requests are opened with the bases of section 2.2, so that each shows only its own commits.
2. They are merged one at a time, from pull request 1 up to 10, each with **"Create a merge commit"**, never squash and never rebase. Before each merge the pull request's base is `main` (retarget it by hand
   if GitHub has not done so; GitHub retargets a pull request when its base branch is deleted after a merge, which was not tested here). **No branch is deleted during the integration.**
3. After each merge `main` is checked; at the end the content of `main` must equal the content of the Sprint 3 tip, and the verification gates of 2.8 must all pass.
4. Only then does Sprint 4 begin, on a branch created from `main`.

Not chosen: one pull request from Sprint 3 to `main` (it loses the ten review points); squash or rebase merges (they duplicate commits in the branches above); a fast-forward of `main` by hand (it skips review).

### 2.6 CI (decided: D10; not started)

**D10:** CI is added for **unit tests, builds and lint**. **Instrumented tests stay out of CI** until an emulator runner is decided. CI comes **after** the integration, as one of the first changes on a branch created from
`main` (before the other Sprint 4 work, so that Sprint 4's own pull requests are checked).

Planned content of the workflow (a new file, `.github/workflows/…`; **NOT STARTED**):
- Triggers: pull requests to `main` and pushes to `main`.
- Steps: `./gradlew :app:testDebugUnitTest`, then `:app:assembleDebug :app:assembleQa :app:assembleRelease`, then `:app:lintDebug` **as its own step** (lint fails when combined with the qa assemble in one
  invocation, see section 6.4 of the integration review).
- Permissions: read-only (`contents: read`). No secrets are needed: `google-services.json` is tracked and the release build is unsigned.
- To be checked when it is built, not assumed now: the JDK that AGP 9.5.3 requires (the local builds use Android Studio's bundled JDK 21), whether the runner has Android SDK platform 37 or must install it, Gradle
  caching, and the exact versions of any action used (pinned after checking them).
- **Decided (Q5):** the check may become a **required** status check on `main` once it has been stable and green for a period; the length of that period is agreed when CI exists.

### 2.7 URLs and manual steps (because `gh` and the API are not available)

Check the current state:
- Pull requests (all states): https://github.com/anas-abdrahman/mykamus-android/pulls?q=is%3Apr
- Branches and their status: https://github.com/anas-abdrahman/mykamus-android/branches
- Merge methods allowed and default branch: https://github.com/anas-abdrahman/mykamus-android/settings (General, "Pull Requests": is "Allow merge commits" ticked?)
- Branch protection: https://github.com/anas-abdrahman/mykamus-android/settings/branches
- Actions (whether any workflow exists): https://github.com/anas-abdrahman/mykamus-android/actions

Open each pull request (the base is the left side, the head the right side; the page opens the "create pull request" form):
1. https://github.com/anas-abdrahman/mykamus-android/compare/main...chore/upgrade-2026?expand=1
2. https://github.com/anas-abdrahman/mykamus-android/compare/chore/upgrade-2026...perf/phase2-data-layer?expand=1
3. https://github.com/anas-abdrahman/mykamus-android/compare/perf/phase2-data-layer...feat/phase3-ui?expand=1
4. https://github.com/anas-abdrahman/mykamus-android/compare/feat/phase3-ui...chore/phase4-release-prep?expand=1
5. https://github.com/anas-abdrahman/mykamus-android/compare/chore/phase4-release-prep...refactor/phase5-architecture?expand=1
6. https://github.com/anas-abdrahman/mykamus-android/compare/refactor/phase5-architecture...refactor/phase6-saved-screens?expand=1
7. https://github.com/anas-abdrahman/mykamus-android/compare/refactor/phase6-saved-screens...feature/mykamus-2-foundation?expand=1
8. https://github.com/anas-abdrahman/mykamus-android/compare/feature/mykamus-2-foundation...feature/mykamus-2-sprint1?expand=1
9. https://github.com/anas-abdrahman/mykamus-android/compare/feature/mykamus-2-sprint1...feature/mykamus-2-sprint2?expand=1
10. https://github.com/anas-abdrahman/mykamus-android/compare/feature/mykamus-2-sprint2...feature/mykamus-2-sprint3?expand=1

Optional: `brew install gh` and `gh auth login` would let the pull requests and their state be handled from the terminal. It needs the owner's own sign-in; nothing was installed.

### 2.8 Branch integration checklist (D1, D2, D3)

Rules for the whole checklist:
- **Merge commits only, bottom-up, one pull request at a time.** No squash, no rebase, no reset, no force-push, no amend.
- **No branch is deleted**: all the old branches are kept after the merge (**Q4**), and none is deleted without the owner's word.
- The GitHub actions (open, retarget, merge) are done by the owner in the web interface (there is no `gh`). The local checks are done by Claude and reported. A push by Claude happens only when the owner
  says so for that push.
- **Stop conditions:** a conflict banner, a pull request that shows files or commits other than the expected ones, a failed gate, or a commit on `main` that nobody planned. Stop, report, wait. A fix is
  always a **new commit on a new branch created from `main`**, never a rewrite.
- `SPRINT_4_PLAN.md` is an uncommitted file in the working tree and is **not part of any of the ten branches**; it is committed later on the first Sprint 4 branch, created from `main`, after the integration is complete and the owner approves (**Q6**).

**Step 0: approval**
- [ ] 0.1 The owner gives the final approval of this plan (revision 2).
- [ ] 0.2 The owner confirms that no other commit will be added to `main` or to the ten branches during the integration (for example README edits made on GitHub). If one is, gate G-3 below must account for it.

**Step 1: pre-flight**
- [ ] 1.1 Owner: read and record the repository settings (table 2.8.1): default branch is `main`; "Allow merge commits" is **on**; "Automatically delete head branches" is **off** (if it is on, turn it off for the integration); branch protection on `main` (none expected; tell Claude if there is);
      no workflow in Actions.
- [ ] 1.2 Claude: confirm local and GitHub tips against section 2.2 (`git ls-remote` and `git rev-parse`). The only expected difference is phase 5. Record the result.
- [ ] 1.3 Claude: confirm the working tree has no tracked change and that `docs/.DS_Store` and `SPRINT_4_PLAN.md` stay out of every branch. *Found at revision 3:* both files were **already staged in the index**: the **owner staged them on purpose, to see what changed**, so Claude left the index untouched. `docs/.DS_Store` was staged as part of that view and must be unstaged before any commit is made, and no commit may be made with `git commit` on a pre-filled index: commits name their paths explicitly.
- [ ] 1.4 **HOLD (D2):** push the local `refactor/phase5-architecture` (`4b00e7e`) to GitHub as a fast-forward of `1dc3539`, **without force**. Done only after the owner's explicit go-ahead following the final review. Then check that `git ls-remote` shows `4b00e7e`
      and that `1dc3539` is an ancestor of it.
- [ ] 1.5 Optional, the owner's call: a rollback marker, a tag `pre-integration-main` on `a0f5b56` (a push of a tag). It names the state of `main` before the integration.
- [ ] 1.6 Claude: **verify each tip before its pull request is merged**, in a throwaway worktree on a detached HEAD (no branch is created; `local.properties` is copied in; the worktree is removed afterwards).
      At all ten tips: `:app:testDebugUnitTest --rerun` and `:app:assembleDebug`. At tips 4, 6 and 10 also `:app:assembleQa`, `:app:assembleRelease` and `:app:lintDebug` on its own (R8 starts at tip 4). At tip 10 also the instrumented suite
      (36 tests) on API 24 and API 36. Record in table 2.8.1. (Only tip 10 was verified in this audit; the others rest on the earlier reports.)

**Step 2: open the ten pull requests (owner)**
- [ ] 2.1 to 2.10: open pull request k from the compare URLs of 2.7, with the base and head of 2.2. Title: the commit title or "Phase n: …" / "Sprint n: …". Body: the template below. Record the number in table 2.8.1.
- [ ] 2.11 For each, check the page: no conflict banner; the number of commits and files equals section 2.2 (adjusted by the phase 5 push, note in 2.2). Any difference: stop.

Body template: *Summary (one paragraph). Base: `<base>`; depends on #`<previous>`. Verification: link to the sprint report or the step 1.6 result. Merge: use "Create a merge commit"; do not squash; do not delete this branch.*

**Step 3: merge, from the bottom up (owner), for k = 1 to 10**
- [ ] 3.k.a **Before:** tip k is verified (1.6); pull request k's base is `main` (for k of 2 or more, retarget it after pull request k-1 is merged; GitHub's "Edit" button next to the title); the page shows only pull request k's own commits and files;
      it is mergeable.
- [ ] 3.k.b **Merge** with **"Create a merge commit"**. Do not delete the branch.
- [ ] 3.k.c **After:** Claude runs `git fetch` (it only updates the remote-tracking references) and checks that `origin/main` moved by exactly one merge commit, records its hash in table 2.8.1, and checks that the pull request's head is an
      ancestor of `origin/main` (`git merge-base --is-ancestor`).

**Step 4: verification gates (Claude, then the owner confirms). Sprint 4 cannot start until all pass.**
- [ ] G-1 All ten pull requests are shown as **merged**; none is open; none was closed without merging.
- [ ] G-2 Every tip is an ancestor of `origin/main`: the ten of 2.2, and `4b00e7e` if D2 was done.
- [ ] G-3 **The content of `main` equals the Sprint 3 tip**: `git diff --stat origin/main dd6f582` is empty. If `main` received other commits, the difference must be exactly those commits, listed.
- [ ] G-4 **History intact:** the old hashes (`4f9efe4`, `606b493`, `c9480c8`, `0470dad`, `1dc3539`, `4b00e7e`, `4c46295`, `b6e5f58`, `431a705`, `34f957e`, `8719a35`, `2925798`, `dd6f582`) are reachable from `main` unchanged;
      the first-parent chain of `main` shows the ten merge commits in order.
- [ ] G-5 On `main`: `:app:testDebugUnitTest --rerun` gives **175 tests, 0 failures, 2 skipped**.
- [ ] G-6 On `main`: debug, `qa`, release and the test APK build; `:app:lintDebug` alone gives **0 errors and not more than 120 warnings**.
- [ ] G-7 Instrumented tests on `main`: **36 tests pass on API 24 and on API 36, twice each**.
- [ ] G-8 `qa` smoke test on API 24 and API 36 (section 11), including 60 Enter presses with none lost.
- [ ] G-9 **Dictionary:** SHA-256 `e3f2b38b8b8a29ef…` in the source and inside the debug, `qa` and release APKs; the dictionary object in `main` before the integration (`5801851835e2…`) is the same as after it (checked in this audit: it is identical on `a0f5b56` and on `dd6f582`).
- [ ] G-10 **No secret in the stack:** the lines added by `a0f5b56..main` are scanned. In this audit the scan of `a0f5b56..dd6f582` matched 8 lines, all of them Google's public sample ad-unit ids in `src/debug` and `src/qa` (`ads.xml`); none is a credential. Repeat it.
- [ ] G-11 No temporary file or build artifact in `main`; `.DS_Store` is not in `main`.
- [ ] G-12 **The owner confirms "integration verified" in writing.**

**Step 5: start Sprint 4 (only after G-12)**
- [ ] 5.1 Claude brings the local `main` up to date with `git switch main` and `git pull --ff-only` (a fast-forward only).
- [ ] 5.2 Sprint 4 branches are created **from `main`**, in this order: CI (2.6), `.gitignore` (section 7), the dependency compatibility review (4.2.1), then the workstreams (section 13). Their pull requests are based on `main`.
- [ ] 5.3 `SPRINT_4_PLAN.md` is committed on the first of these branches, after the integration is complete and the owner approves (**Q6**).

#### 2.8.1 Record (to be filled during the integration)

| PR | Head to base | PR number and date | Tip verified (1.6) | Merge commit on `main` | Post-merge check (3.k.c) |
|---|---|---|---|---|---|
| 1 | `chore/upgrade-2026` to `main` | | | | |
| 2 | `perf/phase2-data-layer` to `main` (after 1) | | | | |
| 3 | `feat/phase3-ui` to `main` (after 2) | | | | |
| 4 | `chore/phase4-release-prep` to `main` (after 3) | | | | |
| 5 | `refactor/phase5-architecture` to `main` (after 4) | | | | |
| 6 | `refactor/phase6-saved-screens` to `main` (after 5) | | | | |
| 7 | `feature/mykamus-2-foundation` to `main` (after 6) | | | | |
| 8 | `feature/mykamus-2-sprint1` to `main` (after 7) | | | | |
| 9 | `feature/mykamus-2-sprint2` to `main` (after 8) | | | | |
| 10 | `feature/mykamus-2-sprint3` to `main` (after 9) | | | | |

Settings read in step 1.1: merge commits allowed: ___; auto-delete of head branches: ___; branch protection on `main`: ___; Actions: ___.

## 3. Sprint 4 scope in one view

| Workstream | What | Label | Size (relative) |
|---|---|---|---|
| **0** Integration (before Sprint 4) | Merge all ten branches into `main`, bottom-up, with merge commits (checklist 2.8); Sprint 4 starts from `main` afterwards | PROPOSED (decided by the owner, D1; **NOT STARTED**) | M |
| **A** UI regression tests | History, Bookmarks, Settings, Navigation, Search and autocomplete, Arabic input | PROPOSED (9 search UI tests EXISTING / IMPLEMENTED) | L |
| **B** Android compatibility | Keep API 24 minimum; add API 26, 31, 35; real phone and Samsung Keyboard checklist | PROPOSED | M (L if images must be downloaded) |
| **C** Application stability | Error state, state restoration, first-run failure, offline, lifecycle, large screens, blank query | PROPOSED | M |
| **D** Repository housekeeping | `.gitignore`, no stray files, nothing unrelated | PROPOSED (one small item verified done: no build artifacts tracked) | S |
| **E** UI Foundation proposal | Audit and proposal only; **no implementation, no redesign** in Sprint 4 | PROPOSED | (this document) |
| **F** Google Play compliance and release readiness | Two Policy Issues, the Trader Status Declaration (before 2027-02-01), Data Safety, permissions, SDKs, AdMob, Firebase and the other Play Console declarations; a compliance release gate before any Production release (section 14) | PROPOSED; **pending investigation** (needs the owner's Policy overview screenshot) | M, unknown until the issues are known |

Guardrails held for all of them: the original dictionary and its ids are not touched (its SHA-256 `e3f2b38b8b8a29ef…` was re-checked repeatedly in this audit, including after a read-only
`sqlite3` query); no linguistic data is added or invented (no Sarf, Nahwu or I'rab content); the old behavior changes only where a test and a reason are given; the application id
`com.mynasmah.mykamus` and the package root stay.

## 4. A. UI regression testing

### 4.1 Baseline (EXISTING / IMPLEMENTED)

| Item | Label |
|---|---|
| 9 whole-screen tests in `SearchScreenSmokeTest`, on API 24 and API 36: English search, vocalized Arabic search through the fallback, a late autocomplete list over the results, the keyboard's search button, an Enter that arrives as an UP only, no-result page, star and unstar of a result, opening a result and Back, the search bar after returning | **IMPLEMENTED** (Sprints 3 and its follow-up) |
| `SearchInputViewKeyInstrumentedTest` (5), `SearchKeyPressesTest` (8), `HomeViewModelTest` (8), `KamusViewModelTest` (8), `SavedScreensViewModelTest` (10), repository tests for bookmarks and history (9 and 9) | **IMPLEMENTED** / the older ones EXISTING with tests added in phases 5 and 6 |
| Debug-only `consent_debug=no_ads` extra so an ad WebView cannot stall the UI thread in tests; a failure screenshot helper | **IMPLEMENTED** |
| `ArchitectureBoundariesTest` (4 rules) | **IMPLEMENTED** |

### 4.2 Test infrastructure (decided: D5, D9)

| Topic | Fact | Decision or proposal |
|---|---|---|
| **Shared singletons** | `BookmarkRepository` and `HistoryRepository` are Hilt singletons that hold their state in memory and in the `KAMUS_APP` preferences, so one test can leave data for the next. Today the bookmark test restores what it changed. | **Decided (D5): AndroidX Test Orchestrator with `clearPackageData`.** Each test runs in a fresh process with the app's data cleared. Costs, accepted: the dictionary is copied before each test (about 10 MB), the first-run intro can appear again (the tests keep starting the activity after `ensureDatabase()`, as today), and the run is slower. It is added only after the compatibility review of 4.2.1 (D9). `hilt-android-testing` is not used. |
| **Process death** | Instrumentation runs inside the app's process, so a test cannot kill its own app. | **PROPOSED:** `ActivityScenario.recreate()` for configuration-change style restoration; a **scripted adb procedure** (section 11) for real process death on API 24 and 36. |
| **Intents** | The share button and the website entry start other apps. | **PROPOSED:** `espresso-intents` (test-only) to assert the intent without leaving the app; allowed by D9 after the review. |
| **Failure evidence** | The failure screenshot helper lives inside one test class. | **PROPOSED:** move it to a shared test utility. |
| **Ads and consent** | Ads are off through `no_ads` in debug; the EEA consent form is reachable with `consent_debug=eea`. | **EXISTING** mechanism, reused; under the Orchestrator each test still passes the extra in its own intent. |
| **Test seams for C1** | The dictionary file is opened and replaced inside `DatabaseHelper`; a test cannot make the source serve wrong bytes, make the storage full or read-only, or make a rename fail. | **PROPOSED:** four small interfaces with production implementations on `android.system.Os`, `StatFs` and the assets: the dictionary **source** (the asset stream), the **storage state** (free bytes, read-only mount, directory writable), the **file replacer** (write, `fsync`, rename, directory `fsync`) and the **diagnosis input** (file state and header). No change in behavior. |

#### 4.2.1 Dependency compatibility review (a gate, D9)

**D9:** test-only dependencies are allowed **after a compatibility review**. This plan adds none. Before any is added, the review checks and records:
1. **Versions** against the project's: AGP 9.5.3, Gradle 9.8.1, Kotlin 2.4.21, compileSdk 37, targetSdk 36, minSdk 24, and the AndroidX test versions in `gradle/libs.versions.toml` (runner 1.7.0, ext junit 1.3.0,
   core 1.7.0, Espresso 3.7.0). Libraries of one family (Orchestrator, test services, Espresso intents) are taken at versions that work together; the exact versions are pinned and written down.
2. **Orchestrator:** the Gradle execution setting, the `androidTestUtil` entry, the `clearPackageData` runner argument, and that they work with the AGP 9 DSL. And that **the repository's lightweight device flow keeps working**: it
   runs `adb shell am instrument` directly ([README.md](README.md)), which does **not** go through the Orchestrator. The review writes the equivalent command (through the test services shell executor), or states which tests run in
   which mode, and measures the run time on API 24 and 36.
3. **Test-only scope:** each new dependency is `androidTestImplementation` or `androidTestUtil`; the debug, `qa` and release APKs do not change (checked by comparing their file lists before and after).
4. **Licenses** of the new artifacts are checked and recorded.
5. The result goes into the Sprint 4 report (or the pull request) **before** the dependency is used. If the review finds a problem, work stops and the owner is asked; otherwise no further approval is needed.

### 4.3 Test cases (PROPOSED unless marked)

Screen ids are real ids from the layouts. "UI" means an Espresso test on the real screen, "JVM" a plain unit test.

| ID | Area | Scenario | Level | Notes |
|---|---|---|---|---|
| UI-HIS-01 | History | A word searched on a page appears in History (drawer entry `nav_history`), with the right count in `txt_title_history` | UI | needs a clean history (D5) |
| UI-HIS-02 | History | Tapping a row's magnifier returns the word and the home screen searches it again, on the right language tab (`historyLauncher`) | UI | the activity-result path of `FragmentHome` |
| UI-HIS-03 | History | Remove one row: the Snackbar offers Undo; Undo restores it | UI | `showUndo` |
| UI-HIS-04 | History | "Remove all" (`txt_remove_all`) empties the list and shows `no_history`; Undo brings it back | UI | |
| UI-HIS-05 | History | An empty history shows `no_history` and hides the list | UI | |
| UI-BKM-01 | Bookmarks | An empty screen shows `no_bookmarks`; the title has no count | UI | |
| UI-BKM-02 | Bookmarks | A word starred on the results page is listed on the Bookmarks screen (entry `nav_fav` or `txt_quick_bookmark`), with the count in `txt_fav` | UI | |
| UI-BKM-03 | Bookmarks | Turning a star off removes the row; Undo restores it; the home results page shows the star state afterwards | UI | `viewModel.remove`, `undo` |
| UI-BKM-04 | Bookmarks | Rows are not tappable (the adapter has no `onOpen` on this screen); the share button works | UI | characterizes **existing** behavior |
| UI-DET-01 | Details | The star on Details changes the star in the results; the font buttons (`iv_font_up`, `iv_font_down`) change the text size and keep it after `recreate()` | UI | `DetailsViewModel` keeps it in `SavedStateHandle` |
| UI-DET-02 | Details | Tapping a line copies it and shows "copied" | UI | clipboard |
| UI-DET-03 | Details | The share button starts a send intent with the expected text | UI | needs `espresso-intents` |
| UI-SET-01 | Settings | Changing the theme to dark recreates the screen with dark colors and the choice survives a restart | UI | `ThemeMode.apply` |
| UI-SET-02 | Settings | The font size preference changes the Details text size | UI | key `font_size` |
| UI-SET-03 | Settings | The Sarf switch (`saraf_enable`) changes a result that depends on it | UI + JVM | pick the word from the existing `KamusSqlTest` cases; do not add linguistic claims |
| UI-SET-04 | Settings | The privacy entry is hidden normally and visible with `consent_debug=eea` | UI | `AdConsent.privacyOptionsRequired` |
| UI-NAV-01 | Navigation | The hamburger opens the drawer; each entry opens its screen (`nav_fav`, `nav_history`, `nav_setting`, `nav_about`); Back returns | UI | `nav_web` (external browser) only through an intent assertion |
| UI-NAV-02 | Navigation | Back on the home screen asks "Really Exit?"; No stays, Yes finishes; with the drawer open Back closes the drawer first | UI | `MainActivity.confirmExit`, `closeDrawerOnBack` |
| UI-NAV-03 | Navigation | Tab tap and swipe change the page; the search bar shows that page's last word and hint (`showPage`) | UI | |
| UI-NAV-04 | Navigation | Overflow menu: `menu_setting` and `menu_about` (the about dialog) | UI | |
| UI-NAV-05 | Navigation | The first-run intro appears once and not again | UI | needs a fresh install (Orchestrator) |
| UI-SRCH-01 | Search | The same search on the Malay and Arabic pages (the English page is covered) | UI | |
| UI-SRCH-02 | Search | An apostrophe query (`bidah`, `gentlemen's agreement`) end to end | UI | Sprint 3 feature, covered by JVM and device data-layer tests, not yet by a screen test |
| UI-SRCH-03 | Search | The clear control on the results header (`txt_result`) returns to the start page | UI | `viewModel.clear()` |
| UI-SRCH-04 | Search | A "Did you mean" suggestion (`list_suggest`) searches that word and puts it in the bar | UI | needs the spell index ready; wait with the existing `eventually` helper |
| UI-SRCH-05 | Search | One- and two-letter queries (page size 10) | UI/JVM | |
| UI-SRCH-06 | Search | A blank query (empty, spaces, a tab) starts no search: the results stay, no history item is added, no event is sent (D11, C7) | JVM + UI | decided |
| UI-AC-01 | Autocomplete | Typing shows the list after the pause; tapping an item searches it and closes the list | UI | `typeText` for Latin |
| UI-AC-02 | Autocomplete | Typing again replaces the list; Back closes the list but not the app; the list is gone after a search | UI | late list case exists |
| UI-AC-03 | Autocomplete | The Arabic page suggests for vocalized input (`autocompleteAlsoUnderstandsVocalizedInput` exists at the data layer) | UI | |
| UI-AR-01 | Arabic input | Text committed through the input connection (`commitText`) on the search field, as an Arabic keyboard does | UI | **recommended method**: `typeText` and `adb input text` cannot type Arabic |
| UI-AR-02 | Arabic input | Composing text with harakat (`setComposingText`, then `finishComposingText`) before Enter | UI | |
| UI-AR-03 | Arabic input | Pasted text with tatweel (U+0640) and bidi marks (U+200E, U+200F) | UI | uses the existing normalizer; no new rules |
| UI-AR-04 | Arabic input | Right-to-left layout of the results row and the hint; cursor movement in mixed Arabic and Latin text | UI/manual | |
| MAN-AR-05 | Arabic input | A real Arabic keyboard layout (Gboard, Samsung) on a real phone | manual | section 6 |
| UI-REC-01 | Lifecycle | `recreate()` of the home screen with results, with the drawer open, with the keyboard open | UI | see C5 |
| UI-REC-02 | Lifecycle | Scripted process death with results on screen: the same tab, the last query and the results come back, and no history item is added (D4, C2) | script + JVM | section 11 |
| UI-REC-03 | Lifecycle | "Don't keep activities": open Details from the results and come back (C2) | manual + script | |
| UI-ERR-01 | Errors | A **recoverable** failure (database missing, or damaged) heals without any message and the search then succeeds: C1-T01 to C1-T07 of 6.1.7 | instrumented | the test app's own copy only; the repository file is never touched |
| UI-ERR-02 | Errors | For every **non-recoverable** verdict (permission, I/O, storage full, read-only, open failed, stale sidecar that cannot be removed) the error state shows its cause and Retry, hides "Did you mean", writes no history and replaces nothing: C1-T08 to C1-T16, C1-T26 and C1-T28 to C1-T32 of 6.1.7 | UI + JVM | needs the test seams of 4.2 |

Target: all the High rows (History, Bookmarks, Navigation, Settings 01 and 04, Search 02 to 04, Autocomplete, Arabic 01 and 02) at **API 24 and API 36**, then the full set on the added versions of
section 6. The existing 36 instrumented tests must pass unchanged.

### 4.4 Acceptance criteria for A

- Every test above that is marked UI or JVM exists, passes on API 24 and API 36, and is repeated at least three times in a row without a failure or a retry.
- Tests run under the Orchestrator with `clearPackageData` (D5, after the review of 4.2.1). Each test also restores what it changes wherever the UI allows it, so that a run without the Orchestrator stays meaningful.
- A **mutation check** for each new screen test: break the behavior it guards, see the test fail, restore the source (compared with `cmp`).
- No test is skipped or retried to make it pass; a test that fails is investigated and reported.
- No application code changes in workstream A except what C approves; if a test needs a view id or a testing hook, that is listed and approved first.

## 5. B. Android compatibility

### 5.1 Matrix (PROPOSED unless marked)

| API | Android | Image today | Why it is in the matrix | Depth | Label |
|---|---|---|---|---|---|
| **24** | 7.0 | `android-24/default` (AOSP, `w3a_api24`) | The minimum. The launch crash of Sprint 3 was found here. AOSP keyboard. | unit, full instrumented, `qa` smoke | **EXISTING** (verified: 36 tests twice, qa smoke) |
| **26** | 8.0 | not installed | The `drawable-v26` boundary of the splash fix; adaptive icons; background limits. Next to API 24, the cheapest place to catch a resource split error. | full instrumented, `qa` smoke | PROPOSED |
| 28 | 9 | not installed | Older platform SQLite (3.22). Optional if 26 and 31 pass. | data-layer instrumented | PROPOSED (optional) |
| **31** | 12 | not installed | System splash screen API and Android 12 behavior changes; the app uses `core-splashscreen`. | full instrumented, `qa` smoke | PROPOSED |
| 34 | 14 | not installed | Optional: predictive back and the changes ahead of target 36. | UI tests | PROPOSED (optional) |
| **35** | 15 | not installed | Edge-to-edge is enforced; the app calls `setupEdgeToEdge()` and pads system bars by hand, so a layout bug would show here. | full instrumented, `qa` smoke | PROPOSED |
| **36** | 16 | `android-36/google_apis` (`w3a_api36`, Gboard) | The target. | unit, full instrumented, `qa` smoke | **EXISTING** (verified) |
| 36, tablet | 16 | not installed | All activities are `screenOrientation="portrait"`; the app targets 36, where the platform is expected to stop honoring that on large screens (a platform change noted during the 2026 modernisation; **not confirmed** on a tablet image yet), so rotation and resizing may start to happen. `limitContentWidth()` and `values-w640dp` (`content_max_width` 640dp) exist. | UI tests, rotation, split screen | PROPOSED |
| Real phone | any | none | Real timing, real keyboards (section 5.2). | manual script | **NOT STARTED: recorded as QA gap QG-1** (D12: not confirmed, no device available; recorded until a device is available) |

Environment constraints (facts): only two system images are installed (24 AOSP, 36 Google APIs); the Mac has 16 GB of memory, so **one emulator at a time** and Gradle stopped while it runs
(see [README.md](README.md)); about 24 GiB of disk are free, so each added image and its AVD must be small; whether the SDK downloads work here was **not tested**. Use `google_apis`
images for 26 to 35 so that Gboard is present, as on the API 36 image.

### 5.2 Real phone and Samsung Keyboard checklist (PROPOSED, manual)

Install the `qa` build (debug-signed, release R8, test ads) with `adb install`. Run this on at least one Samsung phone with Samsung Keyboard and, if possible, one with Gboard:

1. First run **offline** (airplane mode): intro, dictionary copy, a search.
2. **Enter and search key:** type with the on-screen keyboard and press the search key; repeat 20 times quickly after tapping the field (the Sprint 3 bug appeared right after the tap).
3. **Hardware or Bluetooth keyboard:** Enter key (the path through the input method that lost the DOWN on the emulator).
4. **Arabic keyboard layout** of that keyboard: type a word with harakat; copy-paste a vocalized word; swipe typing and predictive text with the field's `textNoSuggestions` input type.
5. Autocomplete while typing fast; a search straight after the last key.
6. **Dark mode** on and off; **font size** at 130% and 200%; display size at the largest.
7. Back gesture (gesture navigation and 3-button): from results, from Details, from the drawer, from the home screen.
8. Developer option **Don't keep activities**: open Details from results and come back (C2).
9. Multi-window (split screen), and a foldable or tablet if available.
10. Share and copy from Details; open the website entry.
11. Install **over the previous version** (the Play version) and check that bookmarks, history and settings survive.
12. TalkBack: focus order of the search bar, a result row, the star and the share button.
13. Note the time a search takes (also for the apostrophe fallback, which makes a miss about four times slower than before; measured on an emulator only).

Record device, Android version, keyboard app and result for each step in the sprint report.

### 5.3 Acceptance criteria for B

- API 24 stays `minSdk` and keeps passing everything it passes today.
- For each added API level: the full instrumented suite passes (36 tests, plus the Sprint 4 UI tests) and the `qa` smoke test of section 11 passes, with failures reported, not retried away.
- **QA gap QG-1 (D12):** real phone and Samsung Keyboard testing is **not required** for Sprint 4 acceptance, because no device is available. Every report states "QG-1: real phone and Samsung Keyboard not tested" until one is; nothing may be reported as verified on a real device before then. The checklist of 5.2 stays ready to run.

## 6. C. Application stability

Items marked *observed* were run on the API 36 `qa` build offline, or on the debug build (the corrupted copy).

| ID | Topic | What is true now | Label | Proposal and acceptance |
|---|---|---|---|---|
| **C1** | **Error state for a dictionary failure, with one diagnosed and verified recovery attempt** | Facts: `DatabaseHelper.queryKamus` catches every `Exception`, logs "Dictionary lookup failed" and returns an empty list, so the UI cannot tell a failure from "no result". *Observed:* with the device copy overwritten with random bytes (`SQLITE_NOTADB`, no crash) a search for "water" shows **"No result found"** and a **"Did you mean" list that includes "Water"**. The damaged copy is never replaced because `databaseExists()` is true. | **EXISTING** (a gap) | **PROPOSED, revision 4 (details in 6.1):** the file state and the cause of the exception are **diagnosed first**; only a **missing** or **damaged** dictionary is replaced, **once per incident**, from a **verified** source, through a **temporary file** and `Os.rename`, with **every handle closed first**. **Nothing of the old file or its sidecars is touched before the rename succeeds**, and a crash at any step leaves a working dictionary or the error state (6.1.8). A permission error, a full disk, a read-only storage, an I/O failure or an open failure of unknown cause gives the **error state with Retry and no replacement**. **A mandatory gate comes first: C1-T24 must pass in the app's own `databases/` directory on API 24 and API 36 before the recovery can be used (6.1.9).** The dictionary in the repository and its ids are never touched. |
| **C2** | **State after process death** | *Observed:* with results on screen, Home, `am kill`, relaunch: the **English tab is restored**, but the box shows the hint and the results are gone (back to the start page). `KamusViewModel` takes `SavedStateHandle` but only reads the language argument; the state lives in memory. A configuration change is handled by the ViewModel (code reading); a device test of `recreate()` does not exist yet (UI-REC-01). | **EXISTING** (partial) | **PROPOSED, decided by D4:** restore the active tab (already done by the pager) **and the last query** of each page, and **run the search again from the database**. The restore writes **no history entry** and sends **no analytics event** (the normal search does both). Details and tests in 6.2. |
| **C3** | **First-run copy failure** | `HomeViewModel` copies the dictionary with `runCatching { dictionary.ensureDatabase() }`: a failure (for example no storage left) is swallowed; the user then sees the home page and every search says "no result". The copy itself writes to a temp file and renames, so a half copy is never mistaken for a dictionary (`DatabaseHelper.copyDatabase`). | **EXISTING** (a gap) | **PROPOSED:** the first-run copy uses the **same verified-copy routine as the C1 recovery** (steps 3 to 6 of 6.1) and, if it fails, shows the C1 error state with Retry. *Acceptance:* a `HomeViewModelTest` case with a failing `Dictionary`; a device test through the source seam of 4.2. |
| **C4** | **Offline behavior** | *Observed offline, fresh install:* intro, copy, home and search all work; no ad area is visible (the container is `wrap_content` and stays empty); no crash. Code: the app declares `INTERNET` and `ACCESS_NETWORK_STATE`, has **no** network-state or offline code, and `loadAdaptiveBanner` waits for `AdConsent.canRequestAds` and has no ad-failure listener; consent failures are only logged. The website entry (`nav_web`) opens the browser. | **EXISTING** (works) | **PROPOSED:** keep the dictionary free of any offline banner (it needs no network). Show an offline notice only where a feature needs the network (the website entry, an ad or consent failure the user can act on); the component is in section 8 (13). Test: offline start and offline search stay green on API 24 and 36. |
| **C5** | **Lifecycle** | Every collector in the screens uses `repeatOnLifecycle(STARTED)` (`FragmentKamus`, `FragmentHome`, `ActivityHistory`, `ActivityBookmarks`, `ActivityDetails`), and views are released in `onDestroyView`. `FragmentKamus.render` skips an unchanged state so the list and scroll position survive a stop and start. `KamusViewModel.search` cancels the running search; `HomeViewModel` uses `transformLatest` for autocomplete. Read again in this audit and, for the autocomplete, in the Sprint 3 integration review; no defect found by reading. A device test of `recreate()` does not exist yet. | **EXISTING** (reviewed) | **PROPOSED:** UI-REC-01 (`recreate()` of each screen in several states) and the "Don't keep activities" run on a device. *Acceptance:* tests pass; no leak report from `StrictMode` in debug (see C9). |
| **C6** | **Large screens and orientation** | All five activities declare `screenOrientation="portrait"`; the app targets SDK 36. Nothing has been tried on a tablet or foldable. | **EXISTING** (untested) | **PROPOSED:** tablet image and the rotation and split-screen cases of section 5; decision whether to lift the portrait lock later (not part of Sprint 4 implementation). |
| **C7** | **Blank query** | `FragmentHome.sendData` and `KamusViewModel.search` do not guard an empty word; `KamusSql.search("")` builds a `LIKE '%%'` condition (a read-only query shows `english LIKE '%%'` matches all 79,016 rows), with `LIMIT 10`. Only the apostrophe variant returns null for an empty query. *Not run on a device.* | **EXISTING** (a gap) | **PROPOSED, decided by D11:** an empty or whitespace-only query **starts no search**: no state change, no history entry, no event, the results stay. Details and tests in 6.2. |
| **C8** | **Hard-coded user-facing strings** | Three in code: the exit dialog ("Really Exit?", "Are you sure you want to exit?") in `MainActivity`, "Close" in the about dialog in `FragmentHome`; two in `preferences.xml` (`dialogTitle` "Theme", "Select size"). Layouts have none. | **EXISTING** (gap) | **PROPOSED:** move them to `strings.xml` as part of the dialog component (section 8, item 7); no behavior change. |
| **C9** | **Main-thread work and ads** | Sprint 3 saw an ad WebView block the main thread for seconds on an emulator. Real-device impact is unknown. The app has no `StrictMode` setup. | **NOT STARTED** | **PROPOSED:** `StrictMode` (debug builds only) to log disk and network on the main thread; measure on a real phone (section 5.2). |
| **C10** | **Backup and restore** | `allowBackup="true"`; the database is excluded in `backup_rules.xml` and `data_extraction_rules.xml`; bookmarks, history and settings (preferences) are included. | **EXISTING** (read, not run) | **PROPOSED:** one manual `bmgr` restore test (section 11). |
| **C11** | **Regression guard for the old behavior** | `queriesThatAlreadyFindRowsAreUnchangedInContentAndOrder` (device, real data layer) and the unit tests on the real dictionary protect the result lists; `SearchLabTest` is an opt-in lab. | **IMPLEMENTED (tested)** | **PROPOSED:** a golden list (the ids of the first results for about 200 words per language) recorded at the Sprint 3 tip and compared in later sprints; any difference must be explained. |

Not changed by any C item: the dictionary file, its ids, the ranking, the Arabic rules, the data schema.

*Acceptance criteria for C:* section 10.3 lists them per item. Each proposed item has its test or scripted check; C1 and C3 are verified with a corrupted target, a wrong source and a failing source; the observed behaviors of C2 and C4 are repeated
on API 24 as well as API 36 (only API 36 was observed in this audit); nothing in `docs` is claimed that was not run.

### 6.1 C1 in detail (revision 3)

**What the owner required (revision 2):** verify the dictionary source before recovering; use a temporary file and an atomic replacement; limit automatic recovery to one attempt per incident; if recovery fails, show the error state and Retry; never
change the dictionary in the repository or the dictionary ids. **Confirmed on 2026-11-29 (Q1, Q2):** the definition of an incident (6.1.3, step 2) and the SHA-256 constant tied to the asset by a unit test (6.1.3, step 5).

**The mandatory correction of revision 3 and where each point is handled:**

| # | Owner's point | Handled in |
|---|---|---|
| 1 | Do not treat every `SQLiteCantOpenDatabaseException` as corruption. | 6.1.2: it is "missing" only when `stat` says the file is missing; otherwise it is "open failed, cause unknown" and gives an error, not a replacement. Test C1-T08, C1-T15. |
| 2 | Examine the file state and the cause of the exception before recovery. | 6.1.2 (inputs and decision table). |
| 3 | A missing database may be recovered from the verified asset. | Verdict MISSING in 6.1.2. Test C1-T01. |
| 4 | Permission error, disk full, read-only storage and I/O failure give the error state, never an automatic replacement. | Verdicts PERMISSION, I/O ERROR, STORAGE FULL, READ-ONLY in 6.1.2. Tests C1-T08 to C1-T16. |
| 5 | Close every SQLite connection and file handle before the atomic replacement. | 6.1.4: read/write lock, closed connection, and a check of the process's open descriptors. Tests C1-T20, C1-T23. |
| 6 | State the atomic replacement method really supported on API 24 and API 36; do not rely on `File.renameTo` without confirming what it does when the target exists. | 6.1.5: **verified on both**; the method is `android.system.Os.rename`. Test C1-T24. |
| 7 | Tests for permission and storage failure, missing database, corruption and concurrent recovery. | 6.1.7. |

**Revision 4 (the owner's review of revision 3), C1 only:**

| # | Owner's point | Handled in |
|---|---|---|
| R4-1 | Re-check the deletion of `-journal`, `-wal` and `-shm` before `Os.rename`. | Revision 3 was wrong: a failed rename after the deletion would have changed the old database. The deletion now happens **after** a successful rename (6.1.3 steps 7 and 8; 6.1.8). |
| R4-2 | A failed rename must not leave the old database changed unsafely. | **Nothing of the old file, its sidecars or its directory is modified before the rename succeeds** (6.1.8). Test C1-T28. |
| R4-3 | How a crash in the middle of recovery is handled, and how rollback or a later recovery works. | 6.1.8: a crash-point table; the recovery keeps **no state between processes** and is **idempotent**, so there is nothing to roll back and a later recovery is the same procedure again. |
| R4-4 | Tests for a failed rename and the sidecar state, including after process death where testable. | C1-T28 to C1-T38 (6.1.7), including a **scripted real process death** (C1-T37). |
| R4-5 | A mandatory API contract gate. | 6.1.9: C1-T24 in the app's own `databases/` on API 24 and API 36, before the recovery may be used; failure means stop and report. The `/data/local/tmp` experiment is **not** the final verification. |

#### 6.1.1 Facts about the current code (verified by reading it)

- **One place opens the dictionary:** `DatabaseHelper.database()` opens the file with `SQLiteDatabase.openDatabase(..., OPEN_READONLY)` and keeps one shared connection. `SuggestionIndex` reads word lists from the assets, not from the database; `LinguisticDatabaseHelper`
  opens a different file (`mykamus_linguistic.db`) and nothing at runtime uses it.
- The copy routine (`DatabaseHelper.copyDatabase`) already writes `mykamus_6_0.db.tmp` next to the target, closes the shared connection first, and renames the temp file at the end with `File.renameTo`; it throws when `renameTo` returns false and says nothing about the cause.
- The original dictionary is **9,916,416 bytes**, 4,096-byte pages, **rollback-journal mode** (not WAL), header "SQLite format 3". The app opens it read-only, so it should leave no `-journal`, `-wal` or `-shm` file; a stale one can still exist next to a damaged copy (6.1.5, T7).

#### 6.1.2 Diagnose before any recovery

Nothing is replaced or deleted until the diagnosis says a replacement is the right action. The inputs are read-only and cheap:

| Input | How |
|---|---|
| File state | `Os.stat(path)`: does it exist, is it a regular file, its size; and the **errno** when `stat` fails (ENOENT, EACCES, EIO). |
| Readability and header | Open the file for reading and read the first bytes: does the open work, does the read work, is the size zero, is the header the 16 bytes "SQLite format 3" followed by a zero byte. |
| Directory and mount state | `Os.access(directory, W_OK)`; `Os.statvfs`: is the mount read-only (`ST_RDONLY`), and how many bytes are free. |
| The exception | Its **class**: `SQLiteDatabaseCorruptException`, `SQLiteCantOpenDatabaseException`, `SQLiteDiskIOException`, `SQLiteFullException`, `SQLiteReadOnlyDatabaseException`, `SQLiteAccessPermException`, or another `SQLiteException`. The message text is **not parsed** (it differs between Android versions). All these classes exist since API 11 or earlier; to be confirmed at implementation. |
| Structural probe | Only for "another `SQLiteException`" with a good header: a separate read-only open and the sanity query (the row count of `kamus`). |
| Sidecar files | `Os.stat` of `<file>-journal`, `<file>-wal` and `<file>-shm`: which exist, and their sizes. Used only in this diagnosis, after a failed lookup; **the normal lookup path is unchanged**. |

**Decision table** (the first matching row wins). **The order matters:** the facts about the file and the file system are checked first, then the damage rows, and only then the rows that depend on the exception class alone.

| Verdict | Evidence | Automatic replacement? | Result |
|---|---|---|---|
| NOT A FILE | The path exists but is not a regular file (for example a directory). | **No** | Error state, cause "unexpected object". |
| MISSING | `stat` fails with **ENOENT**. The exception is usually `SQLiteCantOpenDatabaseException`, but **the file state decides**, not the exception. | **Yes** | Recovered from the verified asset. |
| PERMISSION (file) | `stat` or the read of the file fails with **EACCES**. | **No** | Error state, cause "permission". |
| I/O ERROR (file) | The read of the file fails with **EIO**. | **No** | Error state, cause "I/O". |
| READ-ONLY (file system) | The mount is read-only, or the directory is not writable: **nothing can be cleaned or replaced**. | **No** | Error state, cause "storage read-only". |
| STALE SIDECARS | The file reads, the header is good, and a **non-empty** `-journal`, `-wal` or `-shm` exists next to it. The app never writes the dictionary (6.1.8), so such a file is not produced by the app. **This row comes before every row that depends on the exception class alone**, because SQLite is expected to report a hot journal on a read-only connection as a read-only error (`SQLITE_READONLY_ROLLBACK`), and the exception class by itself would then wrongly say "read-only" (expected from SQLite's behavior; characterized by C1-T30 and by the point-4 run of C1-T37). | **No replacement.** | **Not an error state:** the sidecars are deleted and **the lookup is run again** (6.1.3 step 1). The error state shows only if the deletion fails (permission or read-only) or, after a second diagnosis, no verdict leads to a fix. Done at most once per incident; it does **not** use up the one replacement an incident allows. |
| DAMAGED (corrupt) | The file reads, and it is **empty**, or its header is **not** the SQLite header, or the exception is `SQLiteDatabaseCorruptException` (this covers `SQLITE_NOTADB`, the case observed, and a malformed image). | **Yes** | Recovered from the verified asset. |
| DAMAGED (structure) | The header is good, the exception is another `SQLiteException`, and the structural probe fails (for example "no such table"). | **Yes** | Recovered from the verified asset. |
| PERMISSION (exception) | The exception is `SQLiteAccessPermException` and none of the rows above matched. | **No** | Error state, cause "permission". |
| I/O ERROR (exception) | `SQLiteDiskIOException`, and none of the rows above matched. | **No** | Error state, cause "I/O". |
| STORAGE FULL | `SQLiteFullException`, or **ENOSPC / EDQUOT** anywhere. | **No** | Error state, cause "storage full". |
| READ-ONLY (exception) | `SQLiteReadOnlyDatabaseException`, there is **no** non-empty sidecar, and the file system is writable. | **No** | Error state, cause "storage read-only". |
| OPEN FAILED, cause unknown | **`SQLiteCantOpenDatabaseException` while the file exists, can be read and has a good header** (for example too many open files, EMFILE, or a path problem). | **No** | Error state, cause "cannot open"; the detail is logged. |
| UNKNOWN | Anything else. | **No** | Error state, cause "unknown"; the detail is logged. |

**`SQLiteCantOpenDatabaseException` is never corruption by itself.** It leads to a replacement only when the file is **missing**.

**Preconditions for any replacement**, checked before the first byte is written: the directory is writable, the mount is not read-only, and the free space is at least the size of the asset plus a margin (the asset is 9,916,416 bytes; the margin is to be tuned).
If one fails the error state shows the cause and **nothing is written or deleted**.

#### 6.1.3 The recovery flow (PROPOSED)

| Step | What happens | Why |
|---|---|---|
| 1 Diagnose | 6.1.2. **Three outcomes, not one.** (a) A verdict that allows a replacement (**MISSING**, **DAMAGED**): continue with step 2. (b) **STALE SIDECARS**: **not an error state and not a replacement.** Delete the stale sidecars (a safe, idempotent cleanup of files the app never writes) and **run the lookup again**. The error state shows only if the deletion fails (cause permission or read-only) or if the retried lookup fails and the **second diagnosis** gives no verdict that can fix it; if the second diagnosis says DAMAGED, the flow continues at step 2. (c) **Every other verdict** ends here with the **error state** (cause and Retry), and the existing file, its directory and every sidecar are left exactly as they were. | Replace only when replacing is the right action; clean up only what is stale by the invariant of 6.1.8. |
| 2 Guard | **At most one automatic recovery per incident** (**confirmed, Q1**). An incident starts at the first failure that leads to a recovery and ends when a lookup succeeds (the guard then resets). Failures at the same time share one recovery. The STALE SIDECARS cleanup is not a replacement and does not use up the one replacement an incident allows. A recovery that does not fix the problem does not loop: the retried lookup fails and the user sees the error state. The user's **Retry** is a new, explicit action: it runs the search again and starts a new incident. | Bounded work: no loop, no repeated heavy copying. |
| 3 Lock | Take the **write lock** (6.1.4): wait for the lookups in flight, hold back new ones. | No reader can hold the old file during the replacement. |
| 4 Close | Close the shared connection and clear the reference (6.1.4). | A connection opened before the replacement keeps reading the **old** file (6.1.5, T7). |
| 5 Copy and verify the source | Stream the bundled asset into a **new, uniquely named** temporary file (`mykamus_6_0.db.<8 hex>.tmp`, created exclusively with `O_EXCL` through `Os.open`, so an old leftover is never reused; **before the copy, every leftover `.tmp` of this dictionary is deleted**, under the write lock, so no old temporary file is installed, overwritten or left behind: revision 5) **in the same directory** as the target while computing its **SHA-256**; the value must equal the **constant** in the code (**confirmed, Q2**: the constant is public, not a secret, and **a unit test asserts it equals the SHA-256 of `app/src/main/assets/mykamus_6_0.db`**, so the two cannot drift). Write through `Os.write` in a loop that **completes partial writes** and retries `EINTR`; count the bytes written; `Os.fsync` and `Os.close` before the rename. Any failure closes the descriptor, deletes the temporary file and leaves the target and its sidecars untouched. A source that fails the check is never installed. | Verify the source before recovery; the temporary file shares the file system with the target, which the atomic rename needs. |
| 6 Check the copy | Open the temporary file read-only, run the sanity query (the row count of `kamus`), close it. A deeper `PRAGMA quick_check` is added only if its cost, **measured on API 24**, is acceptable. | The new file must be a working dictionary before it replaces anything. |
| 7 Replace | `Os.rename(temp, target)` (6.1.5). **Up to this step nothing belonging to the old file has been modified**: not the database, not its sidecars, not its directory entries. On an `ErrnoException`, classify by **errno**: ENOSPC or EDQUOT = storage full; EACCES or EPERM = permission; EROFS = read-only; EIO = I/O; anything else = unknown. Delete the temporary file (best effort) and show the **error state**; **the old database and its sidecars are exactly as they were found** (6.1.8). | Atomic: a reader sees the old or the new file, never a mix; a failure changes nothing. |
| 8 Sidecars after the replacement | Only **after a successful rename**: delete a stale `-journal`, `-wal` and `-shm` next to the target (a missing file is fine). The step is idempotent. If it fails, or the process dies here, the new file is already complete and the diagnosis of 6.1.2 (verdict STALE SIDECARS) finishes the job at the next failed lookup. | A rename does **not** replace sidecars (6.1.5, T7); a stale one would otherwise sit beside the new file. They are deleted only once the old file can no longer need them. |
| 9 Directory sync | `Os.fsync` on the directory, best effort (a failure is logged, not fatal). | Makes the rename durable after a crash. |
| 10 Release | Bump the generation counter (6.1.4); release the write lock. | |
| 11 Retry once | The lookup that failed runs again. Success: the results (a short delay, no message). Failure: the error state. | |
| 12 Error state | `SearchUi.Error(cause)` with **Retry**. "Did you mean" is **not** shown; **no history entry**; **no "not found" event**. | A failure must not look like "no result" (observed in this audit). |

#### 6.1.4 Closing every connection and handle before the replacement

- **Which handles can point at the dictionary:** the shared read-only connection in `DatabaseHelper`; the cursors and statements of lookups in flight; the asset stream and the temporary file's output stream of the copy; the streams of the diagnosis. Nothing else opens the file (6.1.1).
- **Why closing is mandatory (observed, T7):** a connection opened before the replacement keeps reading the **old** file; only a connection opened after it sees the new one. Replacing the file without closing the shared connection would leave every lookup on the damaged file.
- **Mechanism (PROPOSED):**
  1. A `ReentrantReadWriteLock`. Every lookup holds the **read lock** from the moment it takes the connection until its cursor is closed. The recovery takes the **write lock**, so it waits for the lookups in flight and holds back the new ones.
  2. With the write lock held, the shared connection is closed and the reference is cleared. The next lookup opens a new connection lazily, on the new file.
  3. A **generation counter**: a lookup remembers the generation when it started. A lookup that fails after a recovery completed in the meantime is retried **once** on the new connection and does **not** start another recovery.
  4. Every stream of the copy and of the diagnosis is used with `use {}` and closed before the rename.
- **Verification, not only intent:** immediately before the rename the code reads `/proc/self/fd` and checks that **no open descriptor of the process points at the dictionary path or at the temporary file's path**. The check was tried on both emulators: one link is seen while a connection is open and none after it is closed (6.1.5, T9). If a descriptor is still
  open, **the replacement is not done** and the error state shows, so a defect cannot be silent. The same check runs inside the replacer in test C1-T23.

#### 6.1.5 The atomic replacement method, verified on API 24 and API 36

**Experiment** (throwaway code outside the repository, run on the API 24 and API 36 emulators as the `shell` user, uid 2000, in `/data/local/tmp`; the target file **already exists** in every row):

| # | Check | API 24 | API 36 |
|---|---|---|---|
| T1 | `File.renameTo(target)` over an existing regular file | **Replaces it** (returned true, new content, new inode) | Same |
| T2 | `android.system.Os.rename(temp, target)` over an existing file | **Replaces it** (new content, new inode) | Same |
| T3 | `java.nio.file.Files.move(temp, target, ATOMIC_MOVE)` | **Not available** (`ClassNotFoundException`) | Works (replaces it) |
| T4 | A stream opened on the old file before the replacement | Still reads the old content; a new open reads the new | Same |
| T5 | Cross file system (temp on `/data`, target on shared storage) | `renameTo`: **false, no reason**; `Os.rename`: **EXDEV** | Same |
| T6 | Read-only directory | `renameTo`: **false, no reason**; `Os.rename`: **EACCES** | Same |
| T7 | A SQLite connection opened before the rename | Still reads the **old** database; one opened after reads the new | Same |
| T7b | Sidecar files after the rename | The replaced file's `-journal` **stayed** beside the new file (the test's own writable database made it; the real dictionary is opened read-only) | Same |
| T8 | `fsync` of the temporary file and of the directory | Works | Works |
| T9 | `/proc/self/fd` shows the open handles on a file | 1 while a connection is open, 0 after it is closed | Same |

**Method (PROPOSED):** `android.system.Os.rename(temp, target)`, available since API 21 (so on the minimum, API 24), with both files in the **same directory** (the same file system), `FileOutputStream.getFD().sync()` before it and a best-effort directory `Os.fsync` after it.
- **Why `Os.rename`:** it replaces an existing target on both versions (T2) and it is the only candidate available on API 24 that **reports why it failed** (an errno: EXDEV, EACCES, and by the same mechanism ENOSPC, EROFS, EIO), which the error state needs to tell a permission error from a full disk (T5, T6).
- **Why not `File.renameTo`:** in this experiment it did replace an existing target on both versions (T1), so it would work, but on failure it returns only `false` (T5, T6): the cause is lost, and the error state could not separate the cases of 6.1.2. The current copy routine uses it and reports nothing about the cause.
- **Why not `Files.move(ATOMIC_MOVE)`:** it does not exist on API 24 (T3) and `minSdk` is 24.
- **What "atomic" rests on:** `rename(2)` replaces the directory entry in one step, so a reader sees the old file or the new file and never a mix. That is the documented behavior of `rename(2)`; **the experiment verified the replacement and the failure reports, not a crash in the middle of a rename** (that cannot be tested from user space).
- **Limits of the experiment, stated:** it ran in `/data/local/tmp`, not inside an app's own `databases/` directory; ENOSPC, EROFS and EIO were **not** provoked (only EXDEV and EACCES were); the experiment code is not kept in the repository. The same checks therefore become the **on-device contract test C1-T24**, run inside the app's own `databases/` directory on API 24 and API 36,
  **before** anything depends on the behavior. This is a **mandatory gate** (6.1.9), and the `/data/local/tmp` experiment is preliminary evidence only, **not** the final verification for the app's own directory.

#### 6.1.6 Never changed

The dictionary in the repository, the dictionary inside the APK assets, and the dictionary ids. The recovery only **reads** the assets. The device copy is **replaced, never edited**.

#### 6.1.7 Tests (PROPOSED)

"Device" means an instrumented test on the test app's **own** copy of the dictionary (never the repository file); a test that changes permissions restores them in `finally`, and the Orchestrator's `clearPackageData` (D5) removes anything left. "JVM" means a unit test through the seams of 4.2.

| ID | Group | Scenario | Level | Expected |
|---|---|---|---|---|
| C1-T01 | Missing | The database file is missing (no connection open) | device | MISSING: recovered from the verified asset, results equal the golden list, **no error state** |
| C1-T02 | Missing | The file is missing at app start (the first-run path, C3) | device + JVM | The same routine restores it |
| C1-T03 | Corruption | Random bytes (the observed `SQLITE_NOTADB` case) | device | DAMAGED: recovered **once**, results equal the golden list |
| C1-T04 | Corruption | A truncated file (the first 64 KB) | device | Recovered once |
| C1-T05 | Corruption | A valid header and garbage pages | device | Recovered once |
| C1-T06 | Corruption | An empty file (0 bytes) | device | Recovered once |
| C1-T07 | Corruption | A valid SQLite file without the table `Kamus` | device | DAMAGED (structure): recovered once |
| C1-T08 | Permission | The target exists but is unreadable (`chmod 000` on the test's own copy) | device | PERMISSION: **error state with Retry; the file is unchanged** (same SHA-256 and modification time); no temporary file; nothing deleted |
| C1-T09 | Permission | The directory is not writable (`chmod 555` on the app's `databases/`) | device | READ-ONLY or permission: error state; nothing written or deleted |
| C1-T10 | Storage | A read-only mount | JVM (storage fake) | READ-ONLY: error state; **no write attempted** |
| C1-T11 | Storage | Not enough free space (the pre-check) | JVM | Storage error; nothing written |
| C1-T12 | Storage | The disk fills while the temporary file is written (ENOSPC after N bytes) | JVM (failing sink) | STORAGE FULL: temporary file deleted; **the old file intact**; error state |
| C1-T13 | I/O | An I/O error reading the target (EIO) | JVM (diagnosis fake) | I/O ERROR: no replacement; error state |
| C1-T14 | I/O | An I/O error reading the asset in the middle of the copy | JVM (source fake) | Error state; temporary file deleted; old file intact |
| C1-T15 | Not corruption | `SQLiteCantOpenDatabaseException` on a file that exists, is readable and has a good header (for example EMFILE) | JVM | OPEN FAILED: **no replacement**; error state; the cause is logged |
| C1-T16 | Replacement failure | The rename fails with EACCES, EROFS, ENOSPC or EIO | JVM (replacer fake) | The error state shows the cause; temporary file deleted; **old file and its sidecars intact** |
| C1-T17 | Source | The source serves wrong bytes (hash mismatch) | JVM (source fake) | **Rejected**: target untouched, no temporary file left, error state |
| C1-T18 | Source | The constant equals the SHA-256 of the repository asset | JVM | Passes; **fails if the asset ever changes** (drift guard) |
| C1-T19 | Concurrency | Eight lookups fail at the same moment on a corrupted copy | device and JVM | **Exactly one recovery** (counter = 1); all eight end with results |
| C1-T20 | Concurrency | A lookup is in flight when the recovery starts | JVM (latch) | The recovery **waits** for it; at the moment of the rename no descriptor is open on the dictionary |
| C1-T21 | Guard | A recovery that does not fix the problem (the replacer installs a bad file) | JVM | One automatic attempt, then the error state; **Retry** is a new incident and tries once more |
| C1-T22 | Guard | A lookup fails after a recovery has completed (generation advanced) | JVM | Retried once on the new connection; **no second recovery** |
| C1-T23 | Handles | At the moment of the rename the process has no open descriptor on the dictionary or the temporary file (read `/proc/self/fd` inside the replacer) | device | Passes; the same check blocks the replacement if one is open |
| C1-T24 | Replacement contract (**mandatory gate**, 6.1.9) | In the app's own `databases/` directory on **API 24 and API 36**: `Os.rename` replaces an existing target; a stream and a connection opened before keep the old content; `EACCES` is reported with its errno; `fsync` of the file and of the directory works; `/proc/self/fd` shows and releases a connection; a non-empty `-journal` next to the target **stays** after the rename; (`Files.move` is absent on 24 and present on 36, recorded) | device | Passes on both; **no recovery code is used before this passes** |
| C1-T25 | Regression | A normal "no result" is unchanged; the golden list and `queriesThatAlreadyFindRowsAreUnchangedInContentAndOrder` pass | device + existing | Pass |
| C1-T26 | UI | For each non-recoverable verdict the error state shows its cause and Retry, hides "Did you mean", writes no history | UI + JVM | Pass |
| C1-T27 | Repository | The SHA-256 of the repository dictionary and of the asset inside the APK is the same before and after the whole suite; no id changed | JVM + build | `e3f2b38b8b8a29ef…` unchanged |
| C1-T28 | Sidecars | The rename fails (EACCES, EROFS, ENOSPC, EIO) while a damaged target and **non-empty `-journal`, `-wal` and `-shm` files** exist | JVM (replacer fake) and device (EACCES) | The target and **every sidecar are byte-identical and keep their modification times**; the temporary file is gone; error state with the cause. **Fails if the sidecars are deleted before the rename** |
| C1-T29 | Sidecars | A recovery succeeds with non-empty stale `-journal`, `-wal` and `-shm` next to a damaged target | device | A healthy new target; **all three sidecars deleted after the rename**; the lookup works; results equal the golden list |
| C1-T30 | Sidecars | A **healthy** dictionary with a non-empty stale `-journal` next to it: (a) a journal copied from a real open write transaction on a scratch database, (b) random bytes | device | **Characterizes what SQLite does** (recorded in the report). The diagnosis deletes the sidecar, the lookup works, **no replacement happens** (the dictionary's SHA-256 is unchanged) |
| C1-T31 | Sidecars | A zero-length `-journal` next to a healthy dictionary | device | Harmless: the lookup works; no replacement, no verdict |
| C1-T32 | Sidecars | The stale sidecar cannot be deleted (permission) | device and JVM | The error state with the cause "permission"; nothing else is touched |
| C1-T33 | Crash | **Crash point 1** (during the copy of `.tmp`): the attempt is abandoned and a **new** helper instance starts, with no memory of the old one (as a new process) | device (crash hook in a test seam) | The target and its sidecars are unchanged by the abandoned attempt; the next recovery succeeds; the partial `.tmp` is never installed |
| C1-T34 | Crash | **Crash point 2** (verified `.tmp`, before the rename) | device (crash hook) | The target untouched; the next attempt copies again and succeeds |
| C1-T35 | Crash | **Crash point 4** (after the rename, before the sidecars are deleted) | device (crash hook) | The new target is complete; the diagnosis deletes the sidecars; lookups work; no second replacement |
| C1-T36 | Crash | **Crash point 5 as a power loss**: the old file is put back over the new one | device | The recovery runs again and succeeds (idempotent) |
| C1-T37 | Process death | **Real process death** at crash points 1, 2 and 4, on API 24 and API 36: a **debug-only** crash-point extra (honored only in debug builds, like `consent_debug`; absent from `qa` and release, checked by comparing the APKs) kills the process at the named point; a script restarts the app and checks | script | After the restart: a lookup works, no temporary file is left, the sidecars are gone, results equal the golden list. **The hook is new code and needs the owner's approval; it is not part of any approved change yet** |
| C1-T38 | Temporary file | A leftover `.tmp` from an earlier crash: complete, partial, and a valid-looking dictionary of the **wrong** content | device | **Never installed, never reused**: every leftover `<target>.<8 hex>.tmp` is **deleted** at the start of the next install (under the write lock, so an install in progress is never disturbed), and the new copy goes to a **new, unique** `O_EXCL` file; only a file that was written and verified in this attempt can be renamed. None is left after a successful recovery |

**Mutation checks** (break the behavior, see the named tests fail, restore, compare with `cmp`): treat every `SQLiteCantOpenDatabaseException` as corruption (C1-T08 and C1-T15 must fail); remove the guard (C1-T19 and C1-T21 must fail); skip closing the connection (C1-T23 must fail); install without verifying the hash (C1-T17 must fail); **delete the sidecars before the rename** (C1-T28 must fail); reuse a leftover `.tmp` without verifying it (C1-T38 must fail).

#### 6.1.8 Sidecars, a failed rename and a crash in the middle of the recovery (revision 4)

**Why the order of revision 3 was wrong.** Revision 3 deleted the sidecar files (`-journal`, `-wal`, `-shm`) *before* `Os.rename`. If the rename then failed, the old database would have been left **changed**: its sidecars would be gone, and a journal can be the only record that brings a half-written
database back to a consistent state. **The order is now reversed: nothing that belongs to the old file is touched until the rename has succeeded.**

**The invariant that makes sidecars safe to handle.** The app never writes the dictionary: the only place that opens it is `DatabaseHelper.database()`, with `OPEN_READONLY`, and the only code that writes that path is the copy routine, which writes the temporary file. So a **non-empty** `-journal`, `-wal` or `-shm` next to the dictionary is
**not produced by the app**: it can only come from an interrupted recovery (below) or from outside the app. A zero-length journal is harmless (SQLite's own rule is that a "hot" journal is a non-empty one: documented behavior, **not tested here**). What SQLite does with a foreign non-empty journal next to a good database (it would try to roll it back, and the app's connection is read-only) is
what the documentation leads one to expect; **it is characterized by test C1-T30 before the routine relies on it.** The check runs only in the diagnosis after a failed lookup, so the normal path is unchanged.

**The order of operations and what each failure leaves behind:**

| Step | What is modified | If it fails, or the process dies, here |
|---|---|---|
| Diagnose | Nothing | Nothing to undo. |
| Copy to `.tmp` | Only the temporary file | The target and its sidecars are untouched. The partial `.tmp` is never installed (only a verified file is renamed) and is **deleted (swept) at the start of the next install**; it is never overwritten and never reused. |
| Verify, sync, open `.tmp` as a check | Nothing but `.tmp` | The same. |
| `Os.rename(.tmp, target)` | The target is replaced **atomically, in one step** | **A failed rename changes nothing:** the target, its sidecars and its directory are as found; `.tmp` is deleted (best effort). A process death **during** the rename leaves the target old or new, **never mixed**. |
| Delete stale sidecars | Only files that belong to the **old** target and that the app never writes | Idempotent. If it fails, or the process dies, the new target is already complete; the diagnosis (STALE SIDECARS) finishes the job at the next failed lookup. |
| `fsync` of the directory | Nothing | After a **power loss** (not a process death) the rename may be undone: the target is then the old file and the recovery runs again. |

**No recovery state is kept between processes.** Every step is read-only, writes only the temporary file, is the one atomic rename, or deletes files that are stale by the invariant above. So there is **nothing to roll back**: before the rename the old state is untouched; after the rename the new file is complete and verified. A later recovery
is the same procedure again (idempotent). No marker file and no saved state are needed.

**Crash points** (each has a test in 6.1.7):

| # | Crash point | On disk afterwards | At the next start |
|---|---|---|---|
| 1 | During the copy to `.tmp` | Target and sidecars as before; a partial `.tmp` | The target is diagnosed as before; the recovery runs again when a lookup needs it; the old `.tmp` is **deleted** at the start of that install (never reused). (C1-T33, C1-T37) |
| 2 | After the copy is verified, before the rename | Target and sidecars as before; a complete `.tmp` | The same. The leftover is **deleted, never reused**: a new file is copied and verified again. (C1-T34, C1-T37, C1-T38) |
| 3 | During the rename | The target is old or new (atomic) | Old: as 1 or 2. New: as 4. |
| 4 | After the rename, before the sidecars are deleted | The new target; stale sidecars possible | The first failed lookup runs the diagnosis; STALE SIDECARS deletes them; lookups work. (C1-T35, C1-T37) |
| 5 | After the sidecars are deleted, before the directory sync | The new target | Nothing to do after a process death. After a **power loss** the rename may be undone: the old target, and the recovery runs again. (C1-T36) |

**Repeated attempts across restarts.** The recovery starts only on demand: a failing lookup, or the first-run copy when the file is missing. It never starts by itself in a loop. A crash during the recovery costs one more attempt at the next failing lookup, and the guard (6.1.3, step 2) still limits each process to one automatic
replacement per incident. *Whether a counter must also survive a process restart, to stop a crash that happens every time during the recovery, is **not decided here**: the crash-point tests (C1-T33 to C1-T37) will show whether such a loop can happen, and if one does, it comes back to the owner.*

**What this does not cover:** storage that lies about `fsync`, and a power loss before the temporary file is synced (the file is verified and synced **before** it can be renamed, so it is never installed incomplete). Neither can be tested from the app.

#### 6.1.9 Mandatory API contract gate (revision 4)

- **The rule.** The on-device contract test **C1-T24** must pass **inside the app's own `databases/` directory, on API 24 and on API 36, before the recovery implementation may be used.** "Used" means: no build with the recovery path enabled is merged, installed on a device for acceptance, or shipped until both runs have passed.
- **The order of work for C1:** (1) write the production file replacer (`Os.rename`, `fsync`) and C1-T24 first, and nothing else of the recovery; (2) run C1-T24 on API 24 and on API 36, in the app's own `databases/`; (3) put the raw output of both runs in the Sprint 4 report; (4) **only if both pass**, implement and enable the rest of the recovery.
- **If any check of C1-T24 fails on either API level:** the C1 recovery implementation **stops**, and the failing check, the API level and the output are reported to the owner for approval. **No workaround is adopted without the owner's approval** (for example switching to `File.renameTo`, copying over the file in place, or skipping the verification).
- **The `/data/local/tmp` experiment of 6.1.5 is not the final verification** for the app's directory: it ran as the `shell` user outside the app's sandbox. It is evidence that the design is plausible, and nothing more.
- **What C1-T24 checks, in the app's `databases/` directory:** (a) `Os.rename` replaces an existing target; (b) a stream and a SQLite connection opened before the replacement keep the old content; (c) `Os.rename` inside a directory made read-only reports **EACCES** with its errno (permissions restored in `finally`); (d) `fsync` of the file and of the directory works; (e) `/proc/self/fd` shows a connection's descriptor and no longer shows it after the connection is closed;
  (f) a non-empty `-journal` created next to the target is **still there** after the rename (sidecars belong to the path, not the file); (g) the presence of `Files.move` is recorded (expected absent on API 24, present on API 36). ENOSPC, EROFS and EIO cannot be provoked inside the app's sandbox; those paths are covered by the seam tests C1-T12 and C1-T16, and that limit is stated in the report.
- **Every check must pass on both API levels.** A pass on one level does not release the gate.

#### 6.1.10 Execution record: the contract gate C1-T24 (2026-11-29)

**Status of the FIRST run (history; the result after Option A is in 6.1.11): the gate was NOT released.** C1-T24 **failed on API 24 (1 of 8 checks)** and **passed on API 36 (8 of 8)**, in the app's own `databases/` directory, with the same debug and test APKs on both emulators. As 6.1.9 requires, **the recovery code was not written, the debug crash-point hook was not written, and C1-T37 was not run.**
The owner decides how to proceed.

What was written for the gate (new files only, **untracked, not staged, not committed**): `app/src/main/java/com/mynasmah/mykamus/data/recovery/FileReplacer.kt` (the `OsFileReplacer`), `app/src/main/java/com/mynasmah/mykamus/data/recovery/OpenDescriptors.kt`, and
`app/src/androidTest/java/com/mynasmah/mykamus/data/recovery/C1ReplacementContractInstrumentedTest.kt`. Nothing else was changed. The test touches only scratch files named `c1_contract_*`; after every test it checks that the dictionary file itself is unchanged.

| Check | What it verifies | API 24 | API 36 |
|---|---|---|---|
| 0 | The directory is the app's own `databases/` (`/data/data/com.mynasmah.mykamus/databases`) | PASS | PASS |
| a | `Os.rename` replaces an existing target; the target takes the temporary file's inode; `writeTemp` counts the bytes and its SHA-256 is right | PASS | PASS |
| b | A stream and a SQLite connection opened before the rename keep the old content; a connection opened after it reads the new database | PASS | PASS |
| c | In a read-only directory the **rename** fails with `PERMISSION` and errno EACCES, and the **write** of a temporary file fails with `PERMISSION` and errno EACCES; nothing changes | **FAIL** (the rename part passed; the **write** part gave `UNKNOWN`) | PASS |
| d | `fsync` of the file and of the directory works | PASS | PASS |
| e | `/proc/self/fd` shows a connection's descriptor (1) and no longer shows it after close (0) | PASS | PASS |
| f | A non-empty `-journal` is still there after the rename | PASS | PASS |
| g | `java.nio.file.Files` present? (recorded) | PASS (absent) | PASS (present) |

The failure on API 24, verbatim: `AssertionError: the reason of a failed write is read from the errno too expected:<PERMISSION> but was:<UNKNOWN>`.

**Finding F1 (the cause).** A throwaway probe outside the repository, run on both emulators, shows the exact shape of the exception from a failed open in a read-only directory:

| API | Exception | Message | Cause chain |
|---|---|---|---|
| 24 | `java.io.FileNotFoundException` | `.../x (Permission denied)` | **none** |
| 36 | `java.io.FileNotFoundException` | `.../x: open failed: EACCES (Permission denied)` | `android.system.ErrnoException (errno=13)` |

So **on API 24 the errno of a failed write or open cannot be read from the exception**, while on API 36 it can. `Os.rename` reports the errno on both (check c, rename part, and T6 of 6.1.5). The write phase of the copy (6.1.3 step 5) therefore cannot be classified from the `IOException` on API 24.
The ENOSPC write path on API 24 could not be examined: the probe could not open `/dev/full` for writing as the `shell` user.

**A note on the gate's wording.** The failing assertion goes a little beyond the literal text of 6.1.9 (c), which names only `Os.rename`: it asserts that the **write** phase is also classified by errno, because the design needs it (a full disk while copying must give the cause "storage full"). The gate was **not relaxed** to make it pass.

**Options put to the owner (the owner chose A; see 6.1.11):** (A) write the temporary file through `Os.open`, `Os.write`, `Os.fsync` and `Os.close` (API 21) so the errno is exact on every API level, then run C1-T24 again on both; (B) a fallback on the text of the message (brittle); (C) accept `UNKNOWN` for write-phase failures on API 24, relying on the pre-checks of 6.1.2 (writable directory, mount, free space) and on the fact that any failure of the copy aborts without touching the old file.

#### 6.1.11 Option A and the re-run of the gate (2026-11-29)

**Status: the contract gate PASSED on API 24 and on API 36.** (At the time of this record the recovery core, the debug crash-point hook and C1-T37 were not built; revision 5 built them: see 6.1.12.)

**Decision (owner): Option A.** The temporary file is written through `android.system.Os` so that the errno is exact on every API level. The change is limited to `OsFileReplacer` in `data/recovery/FileReplacer.kt`:
1. `Os.open` with `O_WRONLY | O_CREAT | O_EXCL | O_CLOEXEC`, mode 0600, `Os.write`, `Os.fsync`, `Os.close`.
2. **Partial writes** are completed in a loop (a write may take fewer bytes than asked); `EINTR` is retried a bounded number of times; a write that returns no bytes is a failure after a bounded number of tries, not an endless loop. Every failure is classified by **errno**, never by the text of a message.
3. **A new unique temporary file** every time: `<target>.<8 hex>.tmp`, created with `O_EXCL`; a taken name is skipped (bounded attempts); an old `.tmp` is never reused. The caller no longer chooses the temporary name (`writeTemp(source, target)` returns the file in the result).
4. The temporary file is created **in the directory of the target**; `replace()` refuses a temporary file from another directory, so `Os.rename` stays atomic.
5. A failure **before the rename** closes the descriptor, deletes the temporary file, and leaves the old database and its sidecars exactly as they were.
6. The system calls sit behind a small `internal` interface (`OsOps`) only so that a test can make a write return fewer bytes or fail with an errno; production uses the real `Os` calls.

**Results** (the same APKs on both emulators; raw output below):

| Test class | API 24 | API 36 |
|---|---|---|
| **C1-T24** `C1ReplacementContractInstrumentedTest` (the gate, 8 checks, assertions unchanged; only the call `writeTemp(source, target)` was adapted) | **8 of 8 PASS** (check c now passes) | **8 of 8 PASS** |
| `OsFileReplacerWritePathInstrumentedTest` (9 new checks of the write path, W1 to W9) | **9 of 9 PASS** | **9 of 9 PASS** |
| Both classes in one process | not run | 17 of 17 PASS |

The write-path checks: W1 partial writes (300,000 bytes through 302 writes of at most 1,000 bytes: content and SHA-256 right); W2 a write returning 0 bytes fails after a bounded number of tries; W3 ENOSPC in the middle of the copy gives STORAGE_FULL, the old database and its three sidecars stay byte-identical with unchanged times, the temporary file is deleted and no descriptor is left open; W4 seven errnos classified by number;
W5 EINTR is retried; W6 a source that fails in the middle leaves the old database and sidecars untouched; W7 a fresh unique name each time, an old `.tmp` is never reused, a taken name is skipped, and a bounded failure when every name is taken; W8 a temporary file in another directory is refused; W9 a rename failing with EACCES, EROFS, ENOSPC, EIO and EXDEV leaves the old database and all three sidecars byte-identical with unchanged times.

**Finding F2 (found while running W4).** W4 first failed on API 24 with a descriptor count that rose by 2. The descriptors were **not** the replacer's: they were `google_app_measurement.db-journal`, `google_app_measurement_local.db-journal` and the `databases/` directory itself, opened by **Google's measurement SDK (Firebase) in the app's own `databases/` directory, at the same time as the test**. The assertion was narrowed to what the replacer can leak: a descriptor on **a file of the test**, which includes a deleted temporary file (it shows as `<path> (deleted)`); other descriptors are logged and not counted.
This does not affect the plan's `/proc/self/fd` check (6.1.4), which looks only at the dictionary's and the temporary file's paths.

**Mutation checks** (API 24, write-path class; the source was restored and compared identical with `cmp`): **M1**, the descriptor is not closed when the copy fails, makes W2, W3, W4 and W6 fail, each naming the leaked file (`….tmp (deleted)`); **M2**, the temporary file is not deleted when the copy fails, makes W2, W3, W4 and W6 fail on "no temporary file". The mutants were not run on API 36.

**What was not tested.** A real ENOSPC, EROFS or EIO on a real file system cannot be provoked inside the app's sandbox: those paths are covered by the fakes of W3, W4 and W9. A crash in the middle of a rename (6.1.8) cannot be tested from user space.

Raw output, API 24 (`C1T24` is the gate, `C1W` the write path; `?` is a descriptor that was closed while it was being read):

```
C1T24 sdk=24 check=c PASS in a read-only directory both the rename and the write failed with PERMISSION and errno EACCES (13); nothing was changed
C1T24 sdk=24 check=a PASS Os.rename replaced an existing target (new inode 98856, old inode 98855); writeTemp counted 11 bytes and its SHA-256 matches
C1T24 sdk=24 check=0 PASS dir=/data/data/com.mynasmah.mykamus/databases uid=10062 package=com.mynasmah.mykamus dictionary=absent
C1T24 sdk=24 check=f PASS a non-empty -journal (512 bytes) was still there after the rename
C1T24 sdk=24 check=d PASS fsync of the file (inside writeTemp) and of the directory worked
C1T24 sdk=24 check=g PASS java.nio.file.Files available=false
C1T24 sdk=24 check=b PASS a connection and a stream opened before the rename kept the old content; a connection opened after it read the new database
C1T24 sdk=24 check=e PASS /proc/self/fd links to the database file: while a connection is open=1, after close=0
C1W   sdk=24 W1..W9 PASS (W1 302 partial writes; W3 ENOSPC after 131072 bytes -> STORAGE_FULL errno 28; W4 7 errnos classified)
```

Raw output, API 36:

```
C1T24 sdk=36 check=c PASS in a read-only directory both the rename and the write failed with PERMISSION and errno EACCES (13); nothing was changed
C1T24 sdk=36 check=a PASS Os.rename replaced an existing target (new inode 370762, old inode 370756); writeTemp counted 11 bytes and its SHA-256 matches
C1T24 sdk=36 check=0 PASS dir=/data/data/com.mynasmah.mykamus/databases uid=10213 package=com.mynasmah.mykamus dictionary=absent
C1T24 sdk=36 check=f PASS a non-empty -journal (512 bytes) was still there after the rename
C1T24 sdk=36 check=d PASS fsync of the file (inside writeTemp) and of the directory worked
C1T24 sdk=36 check=g PASS java.nio.file.Files available=true
C1T24 sdk=36 check=b PASS a connection and a stream opened before the rename kept the old content; a connection opened after it read the new database
C1T24 sdk=36 check=e PASS /proc/self/fd links to the database file: while a connection is open=1, after close=0
C1W   sdk=36 W1..W9 PASS (W1 302 partial writes; W3 ENOSPC after 131072 bytes -> STORAGE_FULL errno 28; W4 7 errnos classified)
```

**Files of this work (all untracked, not staged, not committed):** `app/src/main/java/com/mynasmah/mykamus/data/recovery/FileReplacer.kt`, `app/src/main/java/com/mynasmah/mykamus/data/recovery/OpenDescriptors.kt`, `app/src/androidTest/java/com/mynasmah/mykamus/data/recovery/C1ReplacementContractInstrumentedTest.kt` and, new in this step, `app/src/androidTest/java/com/mynasmah/mykamus/data/recovery/OsFileReplacerWritePathInstrumentedTest.kt`.

#### 6.1.12 Revision 5: the recovery core, the debug hook and C1-T37 (2026-11-29). Status: PARTIAL

**What was built** (working tree, uncommitted; labels as in section 0): **IMPLEMENTED (not committed):** `data/recovery/` (`DictionaryIntegrity` with the SHA-256 and size constants, `RecoveryProbe`, `FailureKind`, `DictionaryDiagnosis`, `DictionaryRecovery`, on top of the gate files `FileReplacer` and `OpenDescriptors`), `data/LookupResult` (`Found`, `NotFound`, `Failed(kind)`), a rewritten `DatabaseHelper` (read/write lock, one replacement lock, a generation counter and a per-lookup `Incident` that allows one cleanup and one replacement), the error state of the search screen (`layout_error`, cause text, Retry) and the first-run failure dialog (cause, Retry, Close). **The debug hook** lives only in `app/src/debug` (`C1CrashHook`, `C1CrashHookInitializer`, `DebugRecoveryProbeModule`, a debug manifest with one non-exported provider): it is armed only by the launch extra `c1_crash_point` = `during_copy`, `after_verify` or `after_rename`, and then ends the process with `Process.killProcess` (SIGKILL). `src/main` knows only the `RecoveryProbe` interface, a no-op default and an optional Dagger binding (`@BindsOptionalOf`); the choice is made by the build type's source set, **not** by a runtime check of the build name.

**Decision: the leftover `.tmp` (resolves the contradiction of revision 4).** Revision 4 said both "a leftover `.tmp` is overwritten" and "every copy uses a new unique `O_EXCL` file". Both cannot hold. **Decided:** at the start of every install, **under the write lock**, every file named `<target>.<8 hex>.tmp` is **deleted** (so an install in progress is never disturbed, because it holds the same lock); the new copy goes to a **new unique** `O_EXCL` file; only a file written and verified in this attempt can be renamed. A leftover is therefore never installed, never reused, never overwritten, and none is left after a recovery (C1-T38, and C1-T37 for each crash point).

**Finding: Android relaunches a killed foreground app.** When the hook kills the foreground process, the ActivityManager logs `Process ... has died: fg TOP` and **starts a new process for the top activity within about 10 ms**. In the one diagnostic run that watched it (pid 19664 died, pid 19706 started for the Intro activity) the new process was **not armed**; in two earlier runs of an older version of the script an `armed` log line was seen after the restart, and **the cause was not separated** (that script version raced the relaunch). The relaunched process is not part of the test: the final script stops it and then inspects the files. This matters for the report: a real kill of a foreground app is followed by an automatic restart, so a recovery that crashes every time could be restarted by the system. **No crash loop was observed in any run** (each armed run ended in exactly one kill); the question of a counter that survives a restart (6.1.8) therefore stays **open and undecided**, with no evidence for a change.

**Characterization of SQLite (C1-T30), observed:** on API 36 a 512-byte non-SQLite `-journal` next to a healthy dictionary made the lookup fail with **`SQLiteReadOnlyDatabaseException`**, which the diagnosis classified **STALE_SIDECARS** (not "read-only"); the sidecars were deleted, the lookup was run again and answered, **with no replacement**. On API 24 the same journal behaved the same way in the instrumented test; a **real** rollback journal copied from another scratch database (12,824 bytes) was **tolerated** by SQLite on API 24 (the lookup answered, the file stayed). Both end with a working dictionary and no replacement.

**Test results so far:**

| Check | API 24 | API 36 |
|---|---|---|
| Unit tests (JVM; includes C1-T18 hash vs asset, the hook-source scan, the error state in both ViewModels) | 184 run, 0 failed, 2 skipped (the existing report generators) | same run |
| Recovery instrumented tests (23: C1-T01 to T09, T17, T19 to T23, T25, T28 to T36, T38) | **23 of 23 PASS** | **23 of 23 PASS** |
| Whole instrumented suite (all classes except the error-screen test) | **85 of 85 PASS** | all passed except one flake of `SearchScreenSmokeTest` (below) |
| Error screen (C1-T26: damage + read-only directory shows the error state, Retry works) | **PASS** (own `am instrument` call) | **PASS** (own call) |
| **C1-T37 real process death**, variant "lookup" (damaged dictionary + three stale sidecars, one search kills the process) at points 1, 2 and 4 | **NOT RUN** | **PASS 3 of 3** |
| **C1-T37**, variant "first run" (no dictionary, the first-run copy is killed) at points 1, 2 and 4 | **NOT RUN** | **PASS 3 of 3** |

**C1-T37, what each passing run checked** (API 36; raw output in the report): the hook log line names the point (`DURING_COPY detail=1048576`, `AFTER_VERIFY`, `AFTER_RENAME`) and ActivityManager logs the death; **point 1:** a partial `.tmp` of exactly 1,048,576 bytes is left and the damaged dictionary and its three sidecars are byte-identical to before; **point 2:** a complete `.tmp` (9,916,416 bytes) is left, the same; **point 4:** the new dictionary is already complete (SHA-256 `e3f2b38b8b8a29ef...`) and the three stale sidecars are still there. After a restart without the extra: the process is not armed; a lookup shows the **same 34 texts in the same order** as a healthy first run ("Total searches (30) : water"); the dictionary has the **original SHA-256**; **no `.tmp` and no sidecar is left**; points 1 and 2 show exactly one replacing diagnosis in the new process; **point 4 shows zero replacing diagnoses (one `STALE_SIDECARS`) and the same inode, size and modification time as right after the death**, so no second replacement; a second lookup in the same process does not replace again; the process that died wrote **no history entry** and the restarted one exactly one. **Limit:** this Firebase SDK does not print event names, so the analytics event itself is not observed on the device; the history entry is written by the same branch of `KamusViewModel` as the event, and the unit tests assert that a `Failed` lookup records neither.

**The flake.** `SearchScreenSmokeTest.showPage` (a tap on the ENGLISH tab is lost, the ARAB tab stays selected for the whole 45 s wait) failed 3 times in about 41 runs of the working tree on API 36 (once in a full run right after the emulator booted, twice in two batches of 5 and 10), then **0 of 25** in a later controlled loop; the unmodified `dd6f582` build ran 17 of 17 before the owner stopped the comparison. The failing step does not touch the dictionary, but **the cause is not proven and the baseline is not conclusive**.

**Not done in revision 5 (each must be run before C1 can be accepted):** C1-T37 on API 24 (the scripts are ready); the build of `qa` and `release` and the scan of their dex and manifest for `c1_crash_point`, `C1CrashHook` and `DebugRecoveryProbeModule` (expected absent; present in debug); the mutation checks (every `SQLiteCantOpenDatabaseException` treated as corruption, no recovery guard, no closing of the connection, no source hash check, sidecars deleted before the rename, an unverified leftover `.tmp` reused); lint and the final regression; the final report. **Limits that stay:** a real ENOSPC, EROFS or EIO cannot be provoked in the sandbox (the seam tests cover those paths); `fsync` honesty and power loss cannot be tested from the app; autocomplete still returns an empty list on a failure and shows no error state (a decision to confirm).

### 6.2 C2 and C7 in detail

**C2, after D4 (restore the tab and the last query, search again from the database):**
- **Saved:** only the last **non-blank** query of each language page, in that page's `SavedStateHandle` (each page has its own ViewModel). It is cleared when the page returns to the start page (`clear()`). The results are **not** saved (they are
  queried again), so nothing large goes into the saved state.
- **Restored:** the ViewModel starts in `Searching(query)` at once, so the search bar shows the word through the existing `showPage` logic, then runs the lookup again from the database.
- **A restore is not a search made by the user:** it must **not** write a history entry and must **not** send the search event. `KamusViewModel.search` does both today, so the restore needs its own path.
- The active tab is already restored (observed). A failed lookup on restore gives the C1 error state.
- **Not restored:** a swipe-away from Recents or Force Stop (the system discards the saved state; expected).
- **Tests:** JVM: restore from `SavedStateHandle` with a fake `Dictionary`: the state goes `Searching` then `Results`, no `recordHistory`, a blank saved value is ignored. Script: process death on API 24 and 36 shows the same tab, query
  and results (UI-REC-02). "Don't keep activities" run (UI-REC-03).

**C7, after D11 (a blank query is ignored):**
- **Blank** means empty or only white space (Kotlin `isBlank()`: spaces, tabs, line breaks, Unicode spaces). No search, no state change, no history entry, no event; the results on screen stay.
- The guard sits in `KamusViewModel.search` (testable). `FragmentHome.sendData` still clears a pending autocomplete list.
- Today the search bar shows what was typed after Enter. After an ignored blank Enter the bar should return to the page's last query so that the bar and the results agree, as `showPage` does. **Confirmed (Q7).**
- A query made only of **invisible** characters (bidi marks, zero-width joiners) is not white space for `isBlank()`. It is characterized in UI-AR-03; no decision is made here.
- **Tests:** JVM: "", " ", a tab and a line break start no search and add no history; a normal query still searches. UI-SRCH-06.

## 7. D. Repository housekeeping

| ID | Item | State now | Label | Proposal |
|---|---|---|---|---|
| H1 | `.DS_Store` | Not ignored; `docs/.DS_Store` is untracked right now (created by macOS). | **EXISTING** (gap) | **PROPOSED:** add `.DS_Store` to `.gitignore`, **in its own commit on its own branch**, with nothing else in it. |
| H2 | `.kotlin/` | Not ignored; the directory exists with empty subfolders (`.kotlin/sessions`); the Kotlin compiler writes session files there. | **EXISTING** (gap) | **PROPOSED:** add `.kotlin/` in the same commit as H1. |
| H3 | Branch for H1 and H2 | The stack will be merged first (D1). | PROPOSED | After the integration is verified: a branch `chore/gitignore-housekeeping` created **from `main`**, one commit, its own pull request against `main`. Nothing of it starts before then. |
| H4 | Build artifacts and temporary files | A scan of tracked files for `.apk`, `.aab`, `build/`, `local.properties`, `.gradle/`, `*.iml`, `captures/`, logs, keystores found **none** (only the five `.idea` files above). The only untracked file is `docs/.DS_Store`. | **EXISTING** (verified) | Repeat the scan at the end of Sprint 4. |
| H5 | Tracked `.idea` files | Five files (section 2.4). | **EXISTING**, decided | **D3:** keep them for now; the history is not touched. |
| H6 | `google-services.json` | Tracked since the first commit; the `.gitignore` line for it is commented out. It holds a Firebase client key (not a server secret). | **EXISTING** | Restrict the key to the package name and signing certificate in the Google Cloud console; old keys removed from the code in phase 1 remain in `main`'s history and should be rotated if they are live. (Outside the repository; no code change.) |
| H7 | Unrelated changes | None are pending. | — | Every Sprint 4 commit lists its files explicitly (`git add <paths>`, never `git add .`); `docs/.DS_Store` stays out. |

## 8. UI architecture audit (facts) and the UI Foundation proposal

**No redesign is started or approved by this section.** It records the current UI so that the proposal is based on facts.

### 8.1 What the UI is made of today (all EXISTING, verified in code)

| Aspect | Fact |
|---|---|
| Toolkit | **XML layouts, Fragments, Activities, ViewBinding.** No Compose: no Compose dependency in any build file and no `@Composable` in the sources. (Compose is **not** proposed.) |
| Application id and package | `com.mynasmah.mykamus`; `namespace "com.mynasmah.mykamus"`. They stay. |
| Theme | One theme, `AppTheme`, on `Theme.Material3.DayNight.NoActionBar` (`values/styles.xml`), with roles mapped to color resources (`md_primary` and others); `Theme.App.Starting` for the system splash screen. Dark mode is done by overriding the **same color names** in `values-night/colors.xml`. A user choice (system, light, dark) is applied by `ThemeMode` (Settings, `theme` key). |
| Current brand colors | `md_primary` and `header_blue` = `#117CEE` (light), `#0B5BB8` header and `#A8C8FF` primary (dark); page background `#ECF2F4`; text `#5A6978`. Raw legacy colors remain (`colorWhite`, `color_green_6`, `colorBlue`, and so on) because the vendored search bar reads colors by name. |
| Typography | **No type scale and no custom font** (`res/font` does not exist): the system font. One text appearance is defined (`TabTextAppearance`). Layouts use **nine** different literal text sizes (10, 11, 12, 13, 14, 15, 16, 18, 30 sp), 39 occurrences. |
| Spacing and shape | `dimens.xml` has 4 spacing names (8dp), a few search-bar sizes and `content_max_width` (0dp; 640dp in `values-w640dp`). Layouts have **168 literal margin or padding values** with **sixteen distinct sizes** (0 to 50dp). Ten hand-written shape drawables (mostly `radius_*`). |
| Hard-coded colors in layouts and drawables | 3 in layouts, 9 in drawables (the rest use color resources). |
| Strings | Layouts: no literal text or hints. Code and preferences: five literals (C8). |
| Icons | Mixed: 22 vector drawables, 10 shape drawables and 10 PNGs in the base folder (`ic_close`, `ic_noresult`, `ic_search`, `ic_share`, `logo`, `logo_dashboard`, intro art `screen0` to `screen3`); five icons are also copied as PNGs in four densities (for the vendored search bar). |
| Widgets in the 27 layouts | 74 `TextView`, 47 `LinearLayout`, 17 `ImageView`, 10 `ShineButton` (a third-party star and share button), 4 `RecyclerView`, 2 `FloatingSearchView` (vendored), 2 `CardView` (inside the vendored search view), 1 `TabLayout`, 1 `NavigationView`, 1 `DrawerLayout`, 1 `ViewPager2`, 1 `ConstraintLayout`, 1 `ListView` (the "Did you mean" list). **There is no `Button`, `MaterialButton`, `TextInputLayout`, `Chip`, bottom sheet or dialog layout** except the about dialog. Buttons are clickable `TextView`s with shape backgrounds. |
| Result rows | **Four near-identical layouts** (`listview_kamus_ar`, `_en`, `_my`, `_favourite`; 161 to 164 lines each, the same view ids) plus `listview_kamus_history` (68) and `listview_kamus_suggestion` (19), all driven by `KamusAdapter` / `HistoryAdapter` / `SuggestAdapter`. |
| Binding | ViewBinding in the three secondary activities; `findViewById` in `FragmentHome`, `FragmentKamus`, the adapters and `ActivitySetting`. |
| Search bar | Vendored `FloatingSearchView` (2,046 lines of Java) and its helper classes (about 1,600 more lines); it also draws the drawer button and the overflow menu. It is the most complex screen element and is guarded by the Sprint 3 UI tests. |
| Motion | **None outside the vendored search bar** (no `res/anim`, no transitions, no `overridePendingTransition`, no Material motion API). The Material components dependency (1.14.0) is present. |
| Feedback and dialogs | `Snackbar` in 5 places, no `Toast`, `AlertDialog.Builder` in 2 places (exit, about). |
| Architecture around the UI | `ui/{adapter, view/{activity, home, intro, setting}}`, ViewModels with `StateFlow`, Hilt, repositories in `data`, `core/text`, `domain`. `MODULE_BOUNDARIES.md` and `ArchitectureBoundariesTest` enforce the layer rules for `core`, `domain` and `data/linguistic`; **no enforced rule constrains what `ui` may import** (R1 is PROPOSED for future `feature` packages). |
| Edge to edge, large screens | `setupEdgeToEdge`, `addSystemBarPadding`, `limitContentWidth` in `utils`. |
| RTL | `supportsRtl="true"`; Arabic rows use `gravity="end"`; **no `textDirection`, no `layoutDirection`, no Arabic-specific typeface or line spacing.** |

### 8.2 Direction chosen by the owner (recorded; not yet implemented)

Clean Premium, Minimal Modern, a search-first home screen, **Royal Blue and Navy from the identity of the chosen MyKamus logo**, white and soft-blue backgrounds, clean typography,
smooth animation, light and dark mode. XML views, ViewBinding, Fragments and Activities stay; **Compose is not used and is not proposed** (a migration would need its own justification and approval).

**Working design tokens (D6, 2026-11-29).** The owner gave these as **working values, subject to the final logo review**. They are recorded here only: **no resource file, theme or layout has been changed.**

| Token (working name) | Value | Suggested role | Contrast, computed in this review (WCAG 2.x) |
|---|---|---|---|
| Royal Blue | `#0878E8` | Primary: buttons, active tab, large text, icons | **4.32:1** on Surface; 4.13:1 on Background |
| Navy | `#102F56` | Strong text and headers, containers, text on Cyan | 13.44:1 on Surface; 12.83:1 on Background; **5.93:1 as text on Cyan** |
| Cyan | `#35B9E9` | Accent, highlight, decoration | **2.27:1** on Surface; 2.16:1 on Background |
| Background | `#F7FAFE` | Page background (today `bg_light` `#ECF2F4`) | |
| Surface | `#FFFFFF` | Cards, sheets, fields (today `surface_card` `#FFFFFF`) | |

What the numbers say (criteria: WCAG 2.x AA, 4.5:1 for normal text, 3:1 for large text and icons):
- **Royal Blue on white is 4.32:1, just under AA for normal-size text.** White text on a Royal Blue button has the same ratio. It passes for large text and icons. The current app blue (`#117CEE`) is 4.08:1, so the new value is a little
  better than today but is not AA for small text. A **darker Royal Blue for small text and links** is probably needed. **No value is proposed here**: it is chosen with the mockup.
- **Cyan must not be used as text or as an icon on Surface or Background** (2.27:1). It can carry Navy text (5.93:1) and decoration.
- **Navy is safe for all text** on Surface and Background. Navy on Royal Blue is 3.11:1 (large text and icons only).

**NOT STARTED (no values were given, none is invented):** the dark-mode counterpart of each token; the four alert roles (success, error, warning, info); the Royal Blue variant for small text; the neutral text, outline and divider colors.
Every pair is checked at 4.5:1 for text and 3:1 for large text and icons before it is used.

### 8.3 Proposed foundation (PROPOSED)

**Principle:** tokens first, then components, then screens, one screen per change, each guarded by the Sprint 4 UI tests. The first step changes no layout.

| Step | Content | Guard |
|---|---|---|
| F1 Tokens | Semantic color roles for light and dark (primary, on-primary, surface, surface-variant, outline, and the four alert roles: success, error, warning, info); a type scale (Material 3 roles mapped to the nine sizes in use, plus an Arabic variant); a spacing scale (4, 8, 12, 16, 24, 32) and shape scale; motion tokens (durations and easing) that respect the system "remove animations" setting. Implemented as theme attributes and styles in `res/values`, not as hard-coded values. | Existing UI tests; screenshot check of light and dark |
| F2 Components | The library of section 8.4, built in `ui/design`, each with states and a debug-only **component catalog screen** (a gallery activity in `src/debug`, not shipped). | Per-component tests; catalog used for review |
| F3 Screen migration | Settings, then History, Bookmarks, Details, last the Home and the search bar. The vendored `FloatingSearchView` is first only **re-skinned** through the tokens; replacing it is a separate decision after its tests exist. | The Sprint 4 UI tests must pass unchanged before and after |

Typeface: **deferred to the UI Foundation Sprint (D8)**; nothing is chosen now. When it is, the font is bundled in `res/font` (downloadable fonts need the network and the app is offline-first), and its license and APK-size cost
are checked then.

### 8.4 Reusable component library (14 items)

Each item: what exists (EXISTING, with evidence), then the proposal. Component names are working names.

| # | Component | EXISTING today | PROPOSED |
|---|---|---|---|
| 1 | **Buttons** | No `Button` or `MaterialButton` anywhere. Clickable `TextView`s with shape backgrounds (`txt_quick_history`, `txt_quick_bookmark`, `txt_remove_all`), 2 `ImageButton`, 10 `ShineButton` (star and share; `KamusAdapter` needs the Activity context to inflate it). | Styles on `Widget.Material3.Button` (filled, tonal, outlined, text, icon) driven by tokens; no custom view. The `ShineButton` star stays until a replacement is approved. |
| 2 | **Text and search fields** | Vendored `FloatingSearchView` and `SearchInputView`; preference dialogs. No `TextInputLayout`. | `SearchField`: a Kotlin component that first **wraps and re-skins** the vendored view, keeping its behavior (and `SearchKeyPresses`); `TextField` on `TextInputLayout` only if a form appears (none today). |
| 3 | **Dropdown and language selector** | The language is chosen by three tabs (`TabLayout` with `ViewPager2`); settings use `ListPreference` dialogs. | **D7: the three language tabs stay for now.** `LanguageSelector` (segmented, `MaterialButtonToggleGroup`) and an exposed dropdown style are **NOT STARTED**; they are re-evaluated after the UI mockups exist. |
| 4 | **Cards and list items** | Four near-duplicate result rows (161 to 164 lines), a history row, a suggestion row; `CardView` only inside the vendored search view; shape drawables `radius_*`. | `ResultCard` (one layout, language as a variant) on `MaterialCardView`; `ListItem`; the existing adapters keep their diffing and star logic. |
| 5 | **Tabs and navigation** | `TabLayout` (`TabTextAppearance`), `NavigationView` drawer with `menu_drawer` (6 entries), `DrawerLayout`, the hamburger inside the search bar. | Tokenized tab and drawer styles; no new navigation pattern proposed. |
| 6 | **Badges and chips** | Pill-shaped `TextView`s: the language label and "Did you mean :" (`radius_blue`). | `Chip` styles (assist, suggestion) for the language label and suggestions; `BadgeDrawable` for counts such as the history count. |
| 7 | **Dialog and confirmation modal** | `AlertDialog.Builder` in 2 places (exit confirmation; about with `dialog_about`); `ListPreference` dialogs; hard-coded strings (C8). | `Dialog` helper over `MaterialAlertDialogBuilder`: themed shape and type, strings from resources, one confirm pattern (title, message, positive, negative). |
| 8 | **Bottom sheets** | None. | `ModalBottomSheet` (`BottomSheetDialogFragment`), for example word actions (copy, share, bookmark). **NOT STARTED** until a design needs it. |
| 9 | **Toast and snackbar** | `Snackbar` in 5 places, no `Toast`; undo actions in History and Bookmarks. | `Feedback` wrapper (one place for style, duration, the undo action, and anchoring above the ad banner and the keyboard). |
| 10 | **Success, error, warning, info alerts** | None as a component; `ic_warning.xml` and `ic_info*.xml` exist. | `InlineAlert` with four semantic variants (tokens), a live region for accessibility, an optional action. |
| 11 | **Loading skeleton** | A `ProgressBar` on the start page while `Searching`, and a progress indicator inside the search bar. No skeleton. | `SkeletonResultCard` (a shimmer drawable; Material has none), disabled when the system removes animations. |
| 12 | **Empty and error states** | Start page (`Idle`), no-result page (`img_noResult`, "No result found"), `no_history`, `no_bookmarks`. **No error state** (C1). | `StateView` with variants Empty, NoResult, Error, Offline and an optional action (retry). |
| 13 | **Offline banner** | None; the app works offline (C4). | `OfflineBanner` driven by a connectivity callback; **mounted only where a feature needs the network**. |
| 14 | **Arabic-specific components** | Arabic text in result rows (`gravity="end"`, system font); `ArabicNormalizer` (`core/text`, **IMPLEMENTED (tested)**, with MINIMAL and SEARCH levels); `supportsRtl`. No direction or typeface attributes. | `ArabicTextView` (typeface, line spacing so that harakat are not clipped, `textDirection="rtl"`, optional auto-size), `ArabicResultRow` (a slot in `ResultCard`), `HarakatToggle` (show or hide diacritics **using only the existing MINIMAL normalizer**; a display preference, no new linguistic data), `ArabicSearchField` (input type, IME options, RTL cursor), `LanguageBadge` (AR, MY, EN). **No Sarf, Nahwu or I'rab component and no linguistic content is proposed here.** |

### 8.5 Package structure and integration with the current architecture (PROPOSED)

```
com.mynasmah.mykamus.ui.design                 pure UI building blocks: no data, no domain, no di
├── token/        Kotlin helpers that read the theme tokens (for example motion durations)
├── component/
│   ├── button/   field/   selector/   card/   navigation/   badge/
│   ├── dialog/   sheet/   feedback/   alert/   state/   offline/
│   └── arabic/   ArabicTextView, HarakatToggle, ArabicSearchField, LanguageBadge
└── (debug only, src/debug)  catalog/  gallery activity for review

res/values/        design_tokens.xml  (colors, type scale, spacing, shape, motion as attributes)
                   styles_components.xml  (one style per component and variant)
res/values-night/  token overrides only (same names, as today)
res/layout/        component layouts: view_<component>.xml
```

How it fits what exists:
- **Layering:** `ui/design` depends only on Android and Material; screens (`ui/view/...`) depend on it; ViewModels, `data`, `domain`, `di` do not. **PROPOSED:** a new rule R11 in `MODULE_BOUNDARIES.md` and a test next to `ArchitectureBoundariesTest` ("`ui.design` imports no `data`, `domain`, `di` or `ui.view`").
- **State to UI:** components are stateless: a screen passes a value (for example `SearchUi`) and the component draws it. The ViewModels and the `StateFlow` collection under `repeatOnLifecycle(STARTED)` do not change.
- **Binding:** component layouts use ViewBinding; screens that still use `findViewById` are moved to ViewBinding only when they are migrated.
- **Package root and id** stay as they are; `ui/design` is a new package under the existing root. The old `utils/searchView` stays in place and is re-skinned, not moved.
- **Theme:** `AppTheme` keeps its parent (`Theme.Material3.DayNight.NoActionBar`) and adds the token attributes; existing color names are kept as aliases until the last screen is migrated, so a half-migrated app still builds and runs.
- **Dark mode:** by token overrides in `values-night`, as today; every component has a light and a dark screenshot in the catalog.
- **Animation:** Material motion for transitions between screens and states (fade through, shared axis, container transform) and small state transitions; none exists today; all durations come from tokens and respect the "remove animations" setting.

### 8.6 UI Foundation Sprint proposal (a separate sprint after Sprint 4 is accepted)

| Part | Content | Label |
|---|---|---|
| UF-1 | F1: tokens and theme, light and dark, no layout change, starting from the working tokens of 8.2 | PROPOSED |
| UF-2 | F2: components 1, 4, 5, 6, 7, 9, 10, 12 (the ones the existing screens need) with the debug catalog | PROPOSED |
| UF-3 | Components 2 and 14 (the search and Arabic components), re-skinning the search bar | PROPOSED |
| UF-4 | Components 3, 8, 11, 13 (selector, bottom sheet, skeleton, offline banner): only the ones a design needs | NOT STARTED |
| UF-5 | Screen migration: Settings, History, Bookmarks, Details, Home (order by risk) | PROPOSED |
| UF-6 | Final palette values after the logo review (dark mode, alert roles, the small-text blue); the Arabic typeface (deferred, D8) | NOT STARTED |

Dependencies: Sprint 4 workstream A must be finished first (the UI tests are the safety net), and C1 (the error state) first, because the `StateView` needs it.

## 9. Risks and dependencies

| # | Risk or dependency | Likelihood | Impact | Mitigation |
|---|---|---|---|---|
| 1 | Merging the stack out of order, or by squash, leaves later branches with duplicate commits | Medium | Confusing reviews, conflicts | Section 2.5: bottom-up, merge commits |
| 2 | An eleventh stacked branch for Sprint 4 | None | None | **Closed by D1:** Sprint 4 starts from `main` after the integration is verified (2.8); there is no automatic fallback to the Sprint 3 branch |
| 3 | Phase 5 on GitHub lags the local branch | Certain until D2 is done | The `.idea` commit appears in PR 6 | **D2:** fast-forward accepted in principle, push on hold until the final review (checklist step 1.4) |
| 4 | No CI | Certain | A bad merge is not caught | 2.6 |
| 5 | Singleton state leaks between UI tests | High without isolation | Flaky or order-dependent tests | **D5:** Orchestrator with `clearPackageData`, after the compatibility review (4.2.1) |
| 6 | UI tests depend on emulator timing (keyboard activation, ads) | Medium | The Sprint 3 Enter bug showed how timing hides real defects | No retries; mutation checks; stress loops for key paths |
| 7 | Added system images do not fit the disk or cannot be downloaded | Medium | Matrix reduced to 24, 36 | Create small AVDs; fall back to Firebase Test Lab or a real phone |
| 8 | C1 changes the data layer's contract (empty versus failure) | Medium | Regression in search | JVM tests first; the golden list (C11); no change to SQL or ranking |
| 9 | C2 changes what the user sees after a restart | Low | A product change | D4 |
| 10 | A new test library (Orchestrator, test services, `espresso-intents`) changes the build | Low | A larger test APK; the lightweight adb flow no longer matches | **D9:** allowed after the compatibility review (4.2.1); test-only scope checked by comparing APK file lists |
| 11 | The palette is a working set, subject to the final logo review; Royal Blue on white is 4.32:1 (below AA for small text) and Cyan on white is 2.27:1 | Certain | Small text and links in Royal Blue fail AA; Cyan is unusable as text | Working tokens and their computed contrast are recorded in 8.2; a darker small-text blue and the dark-mode values are chosen with the mockup |
| 12 | The Arabic typeface is not chosen | Certain | Arabic components use the system font until then | **D8:** deferred to the UI Foundation Sprint |
| 13 | The API 24 `qa` build cannot be driven by the normal test APK (R8 removes classes it expects) | Certain | `qa` smoke tests stay semi-manual | Black-box probe (section 11); or configure the test build type for `qa` (investigate) |
| 14 | Old keys in `main`'s history, tracked `google-services.json` | Known | Abuse if live | H6 of section 7 |
| 15 | `versionCode 70` / `7.0` not checked against Play Console | Low | Upload rejected | Check before a release |
| 16 | The C1 recovery replaces a file that was not damaged, replaces a good file, or loops | Low | Needless replacement, data loss, repeated heavy copying, a hidden real cause | Diagnosis before recovery and **`SQLiteCantOpenDatabaseException` is never corruption by itself** (6.1.2); verified source, temporary file, atomic rename, one automatic attempt per incident, error state otherwise (6.1.3); mutation checks (6.1.7) |
| 17 | The Orchestrator changes how the device tests are run on a 16 GB Mac | Medium | Longer runs; the documented adb flow becomes outdated | The compatibility review measures it and updates [README.md](README.md) (4.2.1) |
| 18 | CI differs from the local setup (JDK, SDK platform 37, caching) | Medium | A red CI that is not a code problem | Checked when the workflow is built (2.6); lint in its own step |
| 19 | Human error in the manual GitHub steps of the integration | Medium | A wrong base, a squash, a deleted branch | The checklist with its gates (2.8), the stop conditions, no branch deletion |
| 20 | Real-device behavior is unknown (QA gap QG-1) | Certain until a device is available | Keyboard and timing problems seen only on phones | D12: stated as a gap in every report; the checklist of 5.2 stays ready |
| 21 | The rename behavior was verified in a shell directory only, not inside the app's `databases/` directory | Medium until the gate is run | A difference inside the app (for example SELinux or the mount) | **Mandatory gate (6.1.9):** C1-T24 must pass in the app's own directory on API 24 and API 36 before the recovery is used; a failure stops the implementation and is reported |
| 22 | A reader keeps an old connection after the replacement, or a handle stays open | Medium without the lock | Lookups keep failing on the damaged file | Read/write lock, generation counter, and the `/proc/self/fd` check that blocks the replacement (6.1.4); C1-T20, C1-T22, C1-T23 |
| 23 | Stale sidecar files (`-journal`, `-wal`, `-shm`) next to the replaced file, or deleted too early | Low | A stale journal beside the new file, or an old database changed by a failed rename | Sidecars are deleted only **after** a successful rename and, for a healthy file, only in the diagnosis after a failed lookup (6.1.3, 6.1.8); C1-T28 to C1-T32 |
| 24 | A crash in the middle of the recovery leaves a half-changed state | Low | A broken or half-installed dictionary | Stateless, idempotent recovery; the single atomic rename; a verified and synced temporary file; the crash-point table of 6.1.8; C1-T33 to C1-T38 |
| 25 | The contract gate fails on one API level | Unknown until it is run | C1 cannot be implemented as designed | Stop, report to the owner, no workaround without approval (6.1.9) |
| 26 | The two Google Play Policy Issues are unknown (type and cause not known) | Certain until the owner gives the screenshot | The release may be blocked; the work needed cannot be sized | Workstream F (section 14): pending investigation; nothing is assumed; the compliance release gate |
| 27 | The Trader Status Declaration is not completed before **2027-02-01** | Medium | An account or listing consequence that the Play Console states (not assumed here) | Owner action with a proposed internal target of 2027-01-15; recorded in the report |
| 28 | What the app sends to Analytics and Ads does not match the Data Safety form or the consent flow | Unknown | A Play policy finding or a wrong declaration | Review from the verified inventory (14.3), including that each search sends the typed text to Firebase Analytics and that no code gates Analytics on consent |

## 10. Acceptance criteria

### 10.1 Entry gate for Sprint 4: the integration (D1)

Sprint 4 starts, **from `main`**, only when **all of G-1 to G-12 of 2.8 hold and the owner has confirmed "integration verified" in writing**. In short: the ten pull requests are merged with merge commits, bottom-up; every tip is an
ancestor of `main`; the content of `main` equals the Sprint 3 tip; the old hashes are intact; 175 unit tests pass; the builds and lint pass; 36 instrumented tests pass on API 24 and API 36; the `qa` smoke test passes; the
dictionary hash is unchanged; there is no secret and no stray file.

If a gate fails, Sprint 4 does not start, the failure is reported, and **there is no fallback to the Sprint 3 branch**.

### 10.2 Sprint 4 as a whole

1. **Branches:** every Sprint 4 branch is created from `main`; each change has its own branch and its own pull request based on `main`; every commit names its files explicitly; nothing unrelated is included; nothing is committed or
   pushed without the owner's word.
2. **Unit tests:** all pass, none skipped except the two opt-in lab runs.
3. **Instrumented tests:** all pass on API 24 and API 36 and on every added level (26, 31, 35 when the environment allows), under the Orchestrator with `clearPackageData` once D5 and the D9 review are done. The existing 36 pass unchanged.
4. **Builds:** debug, `qa`, release and the test APK build. `:app:lintDebug`, run alone, gives 0 errors and not more than 120 warnings.
5. **`qa` smoke test** (section 11) passes on API 24, API 36 and each added level, with 60 Enter presses and none lost.
6. **Dictionary:** SHA-256 `e3f2b38b8b8a29ef…` unchanged in the source and inside every APK; no dictionary id changed; no linguistic data added.
7. **Hygiene:** no new secret; no tracked build artifact; no `.DS_Store` or `.kotlin/` in any commit.
8. **Honesty of results:** no test is skipped or retried to make it pass; a failure is investigated and reported; every new guarding test has a mutation check (break the behavior, see it fail, restore, compare with `cmp`).
9. **Report:** a Sprint 4 report with every result and every failure, in the style of the earlier sprint reports, including **QA gap QG-1** (real phone and Samsung Keyboard not tested).
10. **CI** is green on Sprint 4's own pull requests once it exists.
11. **Release gate (workstream F):** no Production release before the compliance release gate of 14.5 is green and the owner has signed it off.

### 10.3 By workstream

**C1: the diagnosed error state and the verified recovery (revision 4).** All of these hold:
0. **The contract gate comes first.** C1-T24 passes **inside the app's own `databases/` directory on API 24 and on API 36** before the recovery is used, and its raw output is in the report. If any check fails on either level, the implementation stops and the result is reported to the owner; no workaround is adopted without approval. The `/data/local/tmp` experiment is not accepted as the final verification (6.1.9).
1. **Diagnosis first:** the file state, readability, header, directory and mount state, the sidecar files and the **class** of the exception are examined before any recovery. **`SQLiteCantOpenDatabaseException` is never treated as corruption by itself**: it leads to a replacement only when the file is missing (C1-T08, C1-T15).
2. **Missing** database: recovered from the verified asset, with no error state (C1-T01, C1-T02). **Damaged** database (random bytes, truncated, garbage pages, empty, no table): recovered, and the results equal the golden list (C1-T03 to C1-T07).
3. **Permission error, I/O failure, full disk, read-only storage, an open failure of unknown cause, or an unexpected object** give the **error state with the cause and Retry and no automatic replacement**: the existing file, its directory and its sidecar files are unchanged, and no temporary file is left (C1-T08 to C1-T16).
4. **The source is verified before use:** the streamed SHA-256 equals the constant in the code; a unit test ties that constant to the SHA-256 of the repository asset (C1-T18); a source that serves wrong bytes is **rejected** with the target untouched (C1-T17). The temporary file is in the same directory, its size is checked, it is synced, and it is opened as a sanity check. A leftover `.tmp` is never installed (C1-T38).
5. **Atomic replacement by `android.system.Os.rename`** in the same directory; neither `File.renameTo` nor `Files.move` is used for the replacement.
6. **Every connection and handle is closed before the replacement:** read/write lock, the shared connection closed, no open descriptor on the dictionary or the temporary file at the moment of the rename (C1-T20, C1-T23).
7. **Sidecar order:** nothing that belongs to the old file (the database, `-journal`, `-wal`, `-shm`) is modified or deleted before the rename succeeds. **A failed rename leaves the old database and every sidecar byte-identical** (C1-T28). Stale sidecars are deleted **after** a successful rename (C1-T29) or, for a healthy file, in the diagnosis after a failed lookup (C1-T30 to C1-T32).
8. **Crash safety:** the recovery keeps no state between processes and is idempotent. Each crash point of 6.1.8 ends with a working dictionary or the error state, never a half-installed file (C1-T33 to C1-T36). Real process death at crash points 1, 2 and 4 is tested by script on API 24 and API 36 (C1-T37), **if the debug-only hook is approved by the owner**; otherwise the report states that real process death was not tested.
9. **At most one automatic replacement per incident**, also under concurrency (C1-T19, C1-T21, C1-T22). No loop.
10. **If the recovery fails:** the error state with Retry; "Did you mean" is hidden; no history entry; no "not found" event; Retry starts a new incident (C1-T21, C1-T26).
11. A normal "no result" is unchanged; `queriesThatAlreadyFindRowsAreUnchangedInContentAndOrder` and the golden list pass (C1-T25).
12. **The dictionary in the repository and in the APK assets are byte-identical** (SHA-256 `e3f2b38b8b8a29ef…`); no dictionary id changed; the recovery only reads the assets (C1-T27).
13. The first-run copy (C3) uses the same copy, verify, replace and sidecar routine, and its failure shows the same error state (C1-T02).
14. The **mutation checks** of 6.1.7 (including deleting the sidecars before the rename, and reusing a leftover `.tmp`) each make the named tests fail and are restored identical.

**C2: restore after process death (D4).**
- On API 24 and API 36, a scripted process death with results on screen brings back the **same tab, the last query and the results** (searched again from the database).
- The restore adds **no history entry** and sends **no search event** (a unit test asserts it); a blank saved query is ignored; a failure on restore gives the C1 error state.
- A swipe-away or Force Stop starting clean is accepted.

**C7: blank query (D11).**
- An empty or whitespace-only query starts no search: the results stay, no history entry, no event (JVM test and UI-SRCH-06). A normal query still searches.

**C4, C5, C6, C8, C9, C10, C11.** Each has its test or its scripted check (section 6). The offline start and search stay green on API 24 and 36 (C4); the `recreate()` and "Don't keep activities" cases pass (C5); the hard-coded strings of C8 move to
`strings.xml` with no behavior change; the `StrictMode` log is clean in debug (C9); one `bmgr` restore is recorded (C10); the golden list is unchanged (C11). C6 (tablet) is reported as run or as a gap.

**A: UI regression tests.** Section 4.4, with the Orchestrator and the D9 review done first.

**B: compatibility.** Section 5.3: API 24 still passes everything it passes today; each added level runs the full instrumented suite and the `qa` smoke test; **QG-1** is stated.

**D: housekeeping.** After the integration: `.DS_Store` and `.kotlin/` are in `.gitignore` in one commit on its own branch from `main`; `git status` is clean after a full build; the commit contains nothing else.

**CI (D10).** A workflow runs on pull requests to `main` and pushes to `main`: unit tests, the three builds, and `lintDebug` as its own step. It passes on current `main`, it fails when a test is deliberately broken (checked once on a
throwaway change, not merged), it uses no secret and read-only permissions, it does **not** run instrumented tests, and [README.md](README.md) says what it does.

**Orchestrator (D5) and test-only dependencies (D9).** The compatibility note of 4.2.1 exists before the first dependency is used; the suite passes under the Orchestrator on API 24 and API 36; the equivalent of the lightweight adb flow is documented; the run time is recorded;
the APK file lists of debug, `qa` and release are unchanged.

### 10.4 For the UI Foundation proposal (to be approved, not built)

- The owner has approved or changed the structure in 8.5, the component list in 8.4 and the order in 8.6.
- The working tokens of 8.2 have been reviewed against the final logo; the dark-mode values, the alert roles and the small-text blue are chosen with the mockup, every pair checked for contrast.
- The three language tabs stay until the mockups exist (D7); the Arabic typeface is chosen in the UI Foundation Sprint (D8).
- A later UI Foundation sprint has its own plan and acceptance criteria, in the same format.

### 10.5 For F: Google Play compliance and release readiness

- **Policy Issues (F1):** the owner has provided the screenshot(s) of the Play Console **Policy overview** and of each issue's detail page. Each of the two issues is recorded as shown (its name, status, the policy it cites, the affected version, any deadline and the remediation Play suggests), with **no interpretation added**. Each is then resolved, or has a plan the owner approved. After the fix, a dated screenshot shows no open policy issue.
  Until the screenshot exists, the status is **PENDING INVESTIGATION** and nothing is assumed about a violation.
- **Trader Status Declaration (F2):** completed in the Play Console **before 2027-02-01**; the completion is recorded in the report with its date (the proposed internal target is 2027-01-15).
- **Data Safety (F3):** the form was reviewed line by line against the inventory of 14.3 and against what each SDK documents at that time; any difference is corrected by the owner in the Console and recorded.
- **Permissions and SDKs (F4):** the permissions of the **final merged** release manifest (not only the app's own manifest) were reviewed; each is either needed or removed with a tested change; the SDK versions were checked for known deprecations or required updates.
- **AdMob, UMP and Firebase (F5):** the AdMob consent message is published; the consent flow was exercised with `consent_debug` (EEA, US, other); what Analytics collects, and whether it should follow the consent choice, was reviewed and decided by the owner.
- **Release gate (F6):** the gate of 14.5 is green, and the owner has signed it off in writing, **before any Production release**.
- **Evidence:** every item above is backed by a screenshot or a console confirmation from the owner, or by a command output from the repository; nothing is declared compliant without evidence.

## 11. Procedures used and proposed (so that results can be repeated)

**Observed in this audit (API 36 emulator, 1,080 x 2,400, `qa` APK unless stated):**
1. Offline: `adb shell svc wifi disable` and `svc data disable`; `adb shell dumpsys connectivity` reports "Active default network: none"; a fresh install, the four intro slides (tap next three times, then DONE), the English tab, text `water`, Enter. Restore the network afterwards with `svc wifi enable` and `svc data enable`.
2. Process death: with results on screen, `adb shell input keyevent KEYCODE_HOME`, `adb shell am kill com.mynasmah.mykamus`, `adb shell am start -W -n com.mynasmah.mykamus/.ui.view.intro.ActivtitySplashscreen` (the launcher alias).
3. Corrupted dictionary copy (debug build only, because it needs `run-as`; **never** the repository file): force-stop the app, then
   `adb shell "run-as com.mynasmah.mykamus sh -c 'head -c 8192 /dev/urandom > databases/mykamus_6_0.db'"` (the quoting matters: the redirect must run inside `run-as`), start the app, search. Afterwards uninstall the app so that the damaged copy is removed.

**Experiment of revision 3 (API 24 and API 36 emulators), to repeat it:** a throwaway Java class (not in the repository), compiled with `javac --release 8`, turned into a dex jar with `d8 --min-api 24`, pushed to `/data/local/tmp`, and run as the `shell` user with
`CLASSPATH=/data/local/tmp/probe.jar app_process /data/local/tmp ProbeMain /data/local/tmp/ren`. It makes two files (an old target and a new temporary file) and checks `File.renameTo`, `Os.rename`, `Files.move(ATOMIC_MOVE)` (by reflection, so a missing class is reported, not fatal), a stream and a SQLite
connection opened before the replacement, a rename across file systems and inside a read-only directory (the errno), `fsync` of the file and of the directory, and `/proc/self/fd` before and after closing a connection. The results are in 6.1.5. The files were removed from the emulators afterwards.

**Proposed for Sprint 4:**
4. `qa` smoke test script on each API level: fresh install of the `qa` APK; launch; intro; home; autocomplete ("wat"); the keyboard's search button; Enter by `input keyevent 66`; Arabic input and 60 Enter presses through the black-box probe described in section 13.3 of the integration review (the debug test APK cannot instrument the R8 build); a crash-buffer check after each step.
5. Process death script (UI-REC-02) and `bmgr` backup and restore (C10), run by hand on each device.
6. Matrix run, one emulator at a time: build everything, `./gradlew --stop`, boot the AVD with `-memory 1536`, install the debug and test APKs, run `adb shell am instrument -w …`, uninstall, shut down.

## 12. The owner's decisions (D1 to D12) and what remains to confirm

Decisions given on 2026-11-29 after reading revision 1. The numbers are the owner's. Where a decision left room for interpretation, I wrote my reading and asked a question (Q); **the owner answered Q1 to Q8 on 2026-11-29 (below)**.

| ID | Decision | Applied in | Status |
|---|---|---|---|
| **D1** | Integrate **all the old branches from the bottom up with merge commits**. **Sprint 4 starts from `main` after all the integration is done.** The Sprint 3 branch is **not** an automatic fallback. | 2.5, 2.8, H3 (section 7), risk 2, 10.1, 13 | **Decided.** The checklist is 2.8. Nothing is started. |
| **D2** | Fast-forwarding phase 5 to `4b00e7e` is **accepted in principle**; **wait for the final review before pushing**. | 2.4, 2.8 step 1.4 (HOLD), risk 3 | **Accepted in principle; push on hold.** No push was made. |
| **D3** | Keep the five `.idea` files for now. **Do not change the history.** | 2.4, H5 (section 7) | **Decided.** |
| **D4** | After process death **restore the active tab and the last query**, and **run the search again from the database**. | C2, 6.2, UI-REC-02, 10.3 | **Decided.** My additions, which follow from the decision: the restore writes no history entry and sends no event; only a non-blank query is saved; the results are not saved. |
| **D5** | Use the **AndroidX Test Orchestrator with `clearPackageData`**. | 4.2, 4.4, risk 5, 10.3 | **Decided**, subject to the review of D9. |
| **D6** | Working colors: Royal Blue `#0878E8`, Navy `#102F56`, Cyan `#35B9E9`, Background `#F7FAFE`, Surface `#FFFFFF`. They are **working design tokens, subject to the final logo review**. | 8.2, risk 11, UF-6 | **Recorded; not applied to any file.** Computed contrast is in 8.2 (Royal Blue on white 4.32:1; Cyan on white 2.27:1). |
| **D7** | **Keep the three language tabs for now.** Re-evaluate after the UI mockups exist. | 8.4 item 3 | **Decided.** |
| **D8** | **Defer the choice of the Arabic typeface** until the UI Foundation Sprint. | 8.3, risk 12, UF-6 | **Decided.** |
| **D9** | Allow the **test-only dependencies that are needed, after a compatibility review**. | 4.2, 4.2.1, risk 10, 10.3 | **Decided.** No dependency is added by this plan. **Confirmed (Q8):** the review result is recorded before the dependency is used; if the review finds a problem, work stops and approval is requested. |
| **D10** | **Add CI** for unit tests, builds and lint. Instrumented tests stay out of CI until an emulator runner is decided. | 2.6, 10.3, risk 18 | **Decided.** Comes after the integration. Not started. |
| **D11** | **Ignore a blank query.** Do not run a search when the input is empty or only white space. | C7, 6.2, UI-SRCH-06, 10.3 | **Decided.** |
| **D12** | **Real-phone testing is not confirmed.** Record it as a **QA gap** until a device is available. | 5.1, 5.3, risk 20, 10.2 | **Decided:** QA gap **QG-1**. |

**C1 additions (owner, 2026-11-29)** are applied in the C1 row of section 6, in **6.1**, in UI-ERR-01 and UI-ERR-02 (4.3), in risk 16 and in **10.3**:
verify the dictionary source before recovery; use a temporary file and an atomic replacement; limit automatic recovery to one attempt per incident; if recovery fails, show the error state and Retry; do not change the original
database in the repository or the dictionary ids.

**Branch integration:** the full checklist is **2.8**. Sprint 4 starts from `main` only after the integration of Sprint 3 is complete and verified (**10.1**).

### Answers to Q1 to Q8 (owner, 2026-11-29)

| # | Question | Answer | Applied in |
|---|---|---|---|
| Q1 | C1: is this the right reading of "one attempt per incident"? | **Agreed.** | 6.1.3 step 2 |
| Q2 | C1: is a constant SHA-256 in the code, tied to the repository asset by a unit test, the right way to verify the source? | **Agreed.** | 6.1.3 step 5, C1-T18 |
| Q3 | Tokens: when are the dark-mode values, the four alert colors and the small-text blue chosen? | **Agreed:** with the UI mockup, in the UI Foundation Sprint (UF-6). | 8.2, UF-6 |
| Q4 | After the integration, keep the ten merged branches or delete them? | **Keep all the old branches after the merge.** | 2.8 rules |
| Q5 | Make CI a required check on `main`? | **It may become one after it has been stable and green for a period.** | 2.6 |
| Q6 | Where is `SPRINT_4_PLAN.md` committed? | **On the first Sprint 4 branch, after the integration is complete and the owner approves.** | 2.8 (rules and step 5.3) |
| Q7 | C7: after an ignored blank Enter, does the bar return to the page's last query? | **Agreed: it returns to the last query of the page.** | 6.2 |
| Q8 | D9: is recording the compatibility review result before using a dependency enough? | **Agreed; if the review finds a problem, stop and ask for approval.** | 4.2.1, D9 |

**No question is open.** Revision 4 changes C1 again (the order of the sidecar deletion, crash safety, the contract gate: 6.1.8 and 6.1.9) and adds workstream F (section 14). **Input pending from the owner:** the Play Console **Policy overview** screenshot (14.2). **One approval is requested inside C1:** the debug-only crash-point hook needed for real process-death tests (C1-T37).

## 13. Order of work once approved (nothing starts before the final approval)

1. **Final approval** of this plan (the owner), and answers to Q1 to Q8 where they matter.
2. **Integration** (checklist 2.8): the owner opens and merges the ten pull requests; Claude verifies each tip and each gate. No code is written. The push of phase 5 (D2) happens at step 1.4 only after the owner's explicit go-ahead.
3. **Gate G-12:** the owner confirms "integration verified" in writing. If it cannot be given, Sprint 4 waits.
4. **Sprint 4, from `main`**, in this order, each on its own branch with its own pull request based on `main`:
   1. CI (2.6), because it checks everything that follows.
   2. `chore/gitignore-housekeeping`: `.DS_Store` and `.kotlin/`, one commit (H1, H2).
   3. The dependency compatibility review (4.2.1) and the Orchestrator (D5).
   4. **C1 and C3, gate first (6.1.9):** write the production file replacer and the contract test C1-T24 only; run C1-T24 in the app's own `databases/` on API 24 and API 36; report the raw output. **If either fails, stop and report to the owner.** Only if both pass, implement the rest of the recovery, with the JVM tests first, then the device tests.
   5. C7 (blank query) and C2 (restore after process death).
   6. Workstream A: the UI tests, History, Bookmarks, Settings, Navigation, Search and autocomplete, Arabic input.
   7. Workstream B: the matrix on API 26, 31 and 35 when the environment allows, and the QG-1 statement.
   8. C4 to C6 and C8 to C11 as needed, then the Sprint 4 report.
   9. **F, Google Play compliance and release readiness (section 14):** the investigation starts as soon as the owner provides the Policy overview screenshot and can run in parallel with the other workstreams; the Trader Status Declaration is due **before 2027-02-01**; the compliance release gate must be green before any Production release.
5. After acceptance: the UI Foundation Sprint, with its own plan.

Each step ends with the verification list of 10.2, a report, and **no commit and no push until the owner says so**.

## 14. F. Google Play compliance and release readiness (new in revision 4)

### 14.1 Status: pending investigation

| Item | What is known | Status |
|---|---|---|
| **Two Policy Issues** shown in the Google Play Console | **Their type and cause are not known.** The owner has not yet provided the Policy overview. | **PENDING INVESTIGATION.** **Nothing is assumed about a violation**; no code or declaration is changed because of them until they are known. |
| **Trader Status Declaration** | The owner's deadline is **before 2027-02-01**: 64 days from 2026-11-29. What the declaration asks for is read from the Play Console, not assumed here. | NOT STARTED. Owner action. Proposed internal target: 2027-01-15. |
| Data Safety, permissions, SDKs, AdMob, Firebase and the other declarations | To be reviewed from the verified inventory of 14.3. | PROPOSED. |
| Compliance as a release gate | Defined in 14.5. | PROPOSED. |

Claude has **no access** to the Play Console, AdMob or Firebase consoles. Everything that lives there reaches this plan only as evidence from the owner (14.2).

### 14.2 What is needed from the owner (inputs)

| # | Input | Used for |
|---|---|---|
| P1 | A screenshot of the Play Console **Policy overview**, and of the detail page of **each** of the two issues (its name, status, the policy it cites, the affected app and version, any deadline, the remediation Play suggests) | F1: the investigation cannot start without it |
| P2 | Whether the Trader Status Declaration is already filled, and a confirmation (a screenshot) when it is complete | F2 |
| P3 | Screenshots of the Console pages: **Data safety**, **App content** (ads declaration, target audience, content rating, privacy policy URL), and **App signing** if relevant | F3, F5, F6 |
| P4 | The AdMob state: whether the **consent message** (Privacy & messaging) is published, and the app's ad units as the Console shows them (identifiers are not copied into the repository documents) | F5 |
| P5 | Optional: the Firebase Analytics settings (data retention, data sharing) | F5 |

### 14.3 Inventory from the repository (EXISTING, verified in this revision; an inventory, **not** a compliance verdict)

| Item | Verified fact | Source |
|---|---|---|
| Application and target | `com.mynasmah.mykamus`; minSdk 24, targetSdk 36, compileSdk 37; `versionCode` 70, `versionName` 7.0 | `app/build.gradle.kts`, merged release manifest |
| Permissions the app declares itself | `INTERNET`, `ACCESS_NETWORK_STATE` | `AndroidManifest.xml` |
| Permissions in the **final merged release manifest** | `INTERNET`, `ACCESS_NETWORK_STATE`, `WAKE_LOCK`, `FOREGROUND_SERVICE`, `com.google.android.gms.permission.AD_ID`, `ACCESS_ADSERVICES_AD_ID`, `ACCESS_ADSERVICES_ATTRIBUTION`, `ACCESS_ADSERVICES_TOPICS`, `com.google.android.finsky.permission.BIND_GET_INSTALL_REFERRER_SERVICE`, and the app's own `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`. The ones beyond the first two come from libraries through the manifest merge. | The merged manifest of the release build in `app/build/intermediates/merged_manifests/release/` (from a build made in this session) |
| Advertising | Google Mobile Ads (`play-services-ads` 25.5.0); banner ads on Home, History, Bookmarks and Details; the SDK is initialised only once consent is known | `libs.versions.toml`, `AdConsent.kt`, `AdBanner.kt` |
| Consent | UMP (`user-messaging-platform` 4.0.0) gathers consent for **ads**; the message is created in AdMob, not in the app; Settings shows the privacy options entry where required. **No code gates Analytics on this consent** (no `setAnalyticsCollectionEnabled` or consent-mode code was found). | `AdConsent.kt`, a search of the sources |
| Firebase | BOM 35.2.0 with Analytics and Crashlytics; Crashlytics collection only in release builds (`BuildConfig.REPORT_CRASHES`); `google-services.json` is tracked | `app/build.gradle.kts`, `MainApplication.kt` |
| What Analytics receives from the app | One `search` event for every user search, with **`search_term` = the text the user typed**, `language` and `result` (found or not-found), sent from `KamusViewModel.search` | `SearchRecorder.kt`, `KamusViewModel.kt` |
| Local user data | Bookmarks, history and settings are in shared preferences and are included in backup; the dictionary database is excluded from backup | `backup_rules.xml`, `data_extraction_rules.xml` |
| Other libraries | AppIntro 6.3.1, ShineButton 1.0.0, Gson 2.15.0, Material 1.14.0, Hilt 2.60.1, and a vendored Lucene (spell suggestions) | `libs.versions.toml`, `app/libs` |
| Privacy policy link in the app | **None found** by a search of the strings and constants for "privacy" and "policy" (the Settings entry is the UMP privacy-options entry). Whether the Play listing has a policy URL cannot be seen from the repository. | A search of the sources |

The "search sends the typed text to Analytics" row is **a fact to review against the Data Safety form and the consent flow**. It is not stated here as a violation, and nothing is changed because of it before the owner decides.

### 14.4 The workstream (PROPOSED)

| Step | What | Who | Depends on |
|---|---|---|---|
| F1 | **Investigate the two Policy Issues:** record each as shown; map it to evidence in the repository only where the issue points at something concrete; propose a remedy; the owner approves; implement and test any change; then ask Play to review (in the Console) | Owner supplies; Claude analyses and proposes | P1 |
| F2 | **Trader Status Declaration** before 2027-02-01 | Owner | P2 |
| F3 | **Data Safety reconciliation:** compare the form with the inventory of 14.3 and with the SDK documentation read at that time | Claude prepares the comparison; the owner edits the Console | P3 |
| F4 | **Permissions and SDK review:** each permission of the merged manifest needed or removed (with a tested change); SDK versions checked | Claude | none |
| F5 | **AdMob, UMP and Firebase review:** the consent flow in the EEA, US and other modes (`consent_debug`); whether Analytics should follow the consent choice (a decision for the owner); the ads declaration | Claude and the owner | P3, P4 |
| F6 | **The release gate** (14.5) | Owner signs; Claude verifies what is in the repository | F1 to F5 |

### 14.5 Compliance release gate (before any Production release)

| # | Check | Evidence |
|---|---|---|
| RG-1 | The Play Console shows **no open policy issue** | A dated screenshot of the Policy overview |
| RG-2 | The **Trader Status Declaration** is complete | The Console confirmation and its date |
| RG-3 | The **Data Safety** form matches the inventory and the SDK disclosures | The owner's confirmation and the comparison of F3 |
| RG-4 | The permissions of the **final merged** manifest of the build being released match the declarations and are all needed | The merged manifest of that build |
| RG-5 | The **ads declaration**, the AdMob consent message and the UMP flow are correct and were tested with `consent_debug` | The test record; the AdMob console confirmation |
| RG-6 | The version code and target SDK of the build are accepted by the Console | The Console |
| RG-7 | A **privacy policy URL** is set in the Console and reachable | The owner's confirmation |
| RG-8 | The technical release checks pass: unit tests, builds, lint, the instrumented suite on API 24 and 36, the `qa` smoke test | The Sprint 4 report |
| RG-9 | **The owner signs off in writing** | The owner's message |

No Production release is made, and nothing is uploaded to Play by Claude, until every line is green.

### 14.6 Guardrails

- **No assumption about a violation.** The two Policy Issues stay pending until P1 arrives.
- No code, permission, SDK or declaration is changed for compliance before the cause is known and the owner approves.
- Claude does not access or change the Play Console, AdMob or Firebase, and submits nothing to Google.
- Everything declared compliant has evidence (14.5).

## 15. What this audit did not do

- No implementation, no redesign, no dependency added, no setting changed.
- No commit, push, merge, rebase, reset, squash or force-push. (This file is created in the working tree and is **not committed**.)
- Revisions 2, 3 and 4 changed only this document: no source code, no branch, no commit, no push, no merge, no rebase, no reset. In revision 3, throwaway experiment code (outside the repository) ran on the API 24 and API 36 emulators with `app_process` in `/data/local/tmp` and was removed; no application code was written.
- At revision 3 the index showed `docs/.DS_Store` and this file as **staged**: the owner staged them on purpose, to see what changed. Claude did not touch the index, so the changes of revision 3 show as unstaged changes (`git diff`) on top of the staged revision 2 (see checklist step 1.3).
- Revision 4 did not touch the staged index (the owner's staging stays as it is), changed no source code or database, and did not access the Play Console, AdMob or Firebase. Nothing was assumed about the two Policy Issues.
- The original dictionary and its ids were not modified; no linguistic data was added or invented.
- Nothing was installed on the Mac. On the emulator: the `qa` and debug APKs and a hand-built probe APK were installed and removed again; the emulator's network was switched off and back on; a corrupted dictionary copy was created **on the emulator only** and removed by uninstalling the app.
- GitHub's API and the repository settings were not read (section 2.1).
- API 24 was not used for the offline, process-death and corrupted-copy observations (only API 36 was).
