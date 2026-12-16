# Local verification — APEX AC detector expansion

## Passed
- JDK 21 compilation of the three new checks, pure rule helpers, related project contracts, and focused test source against temporary Bukkit/JUnit API stubs.
- Five JUnit-style movement rule test methods passed in the local reflection runner.
- Positive event-driven smoke fixtures passed for AirJump, Spider, and InventoryMove.
- Negative fixtures passed for continued ordinary ascent, tracked impulse, no-wall Spider, a six-tick ordinary-jump-style wall-adjacent control, and a non-container crafting inventory.
- `CheckBootstrap` syntax/registration compiled against temporary project API stubs.
- Static registration count: 17 concrete check registrations.
- All 14 YAML resource files parsed with duplicate-key rejection.
- `pom.xml` parsed as XML.
- New checks confirmed OFF by default and each has plain-language alert title/reason mapping.
- ZIP integrity verified.

## Not run / limitations
- Full `mvn clean verify` was not run here: Maven and the full Paper/PacketEvents/JUnit dependency set are not available in this environment.
- No live Paper 1.21.11 server or real modified client was run.
- Temporary API stubs do not replace a real Paper compilation or runtime test.
- The three checks are review-only heuristics. They are not definitive proof of cheating and are not safe as standalone punishment inputs.
- InventoryMove can be affected by plugin inventories or server-side pushes. Spider can be affected by custom movement and collision plugins. AirJump can miss or misclassify untracked plugin movement; all remain OFF by default.
