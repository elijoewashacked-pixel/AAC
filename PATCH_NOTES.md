# APEX AC 0.5.9-alpha — detector expansion patch

This is a small overlay patch for the existing APEX AC 0.5.9-alpha repository. Extract at the repository root and preserve paths.

## Added detectors
- `airjump`: review-only detection of a descending airborne phase followed by a distinct-tick upward relaunch without a tracked impulse.
- `spider`: review-only sustained upward movement near a solid two-block wall, requiring eight consecutive observations and a minimum rise. It checks at most eight blocks in chunks already loaded and never asks Bukkit to load a chunk.
- `inventorymove`: review-only sustained, directionally consistent movement while a non-player container inventory is open.

All three are registered in `CheckBootstrap`, have plain-language staff alert descriptions, clean player state on quit, are bounded, and remain disabled by default. No movement is cancelled, corrected, or punished by these checks.

## Important scope
This patch adds three concrete detectors; it does not complete the entire anti-cheat catalogue. They are preliminary heuristics and require live Paper 1.21.11 validation. Other deferred checks remain deferred; client-only ESP/freecam visuals cannot be directly observed by the server, and behavioral checks such as aim assistance cannot prove intent from server data alone.

## Apply
Overlay this ZIP onto the 0.5.9-alpha repository root. Do not replace unrelated files. Run the full Maven verification using JDK 21, then use an isolated Paper 1.21.11 test server.
