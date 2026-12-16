# APEX AC 0.5.9-alpha compile hotfix

## Fix
Adds the missing `FlagReviewEngine.java` required by `AutomaticFlagReviewer`, `AlertService`, `AlertMessageFormatter`, and `ConsoleAlertFormatter`.

The supplied GitHub Actions log shows 11 unresolved-symbol errors, all caused by this one absent class. This patch restores the exact source file from the 0.5.8 flag-review implementation and includes its regression test.

## Apply
1. Extract this ZIP directly into the root of your existing APEX AC repository.
2. Allow the `src/` folders to merge with the existing `src/` folder.
3. Confirm this exact file exists in GitHub: `src/main/java/com/apexac/assistant/FlagReviewEngine.java`.
4. Commit and push the change.
5. Re-run `mvn --batch-mode --no-transfer-progress -U clean verify` in GitHub Actions.

Do not extract into a nested `APEX_AC_0.5.9-alpha_COMPILE_FIX/` folder inside the repository. The ZIP entries already begin with `src/` so they land at the correct project-relative paths.

## Verification performed here
- `javac --release 21` compiled `FlagReviewEngine`, `AutomaticFlagReviewer`, and the current `CheckSignal` together.
- 21 Java regression assertions passed for empty/single evidence, corroboration, lag-related likely-false-positive, one-category inconclusive, stressed server context, malformed packet repetition, duplicate deduplication, stale evidence, missing context, and player isolation.
- ZIP integrity and project-relative paths verified.

## Limits
This hotfix specifically resolves the missing `FlagReviewEngine` errors in the supplied log. It is not a claim that a complete Maven/Paper build has passed. Re-run the full workflow; report any new compiler or test errors separately.
