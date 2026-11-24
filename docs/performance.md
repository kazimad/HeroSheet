# Performance

Budget (brief §8): cold start after the first import < 2 s on a mid-range phone.

Measured on the Android emulator (Pixel 6, API 30, arm64, **debug build**, warm disk):

| Step | Time |
|---|---:|
| Process start to first frame (`am start -W`, cold) | ~0.5 s |
| First launch only: import of the whole SRD pack (~600 entities) into Room | ~0.2 s |
| Later launches: pack version check (reads `pack.json` only) | ~0.01 s |
| Build of the content index (parse ~600 entities, patches) | ~85 ms (first call, cold JIT) |
| Cached index lookup | < 1 ms |

A release build with a real mid-range CPU will differ; even at four times these figures the budget has room. What was
done: the index is parsed on `Dispatchers.Default` (not on the main thread), cached per set of enabled packs, and the
engine runs off the main thread as well. `ContentImportTest.buildingTheFullIndexStaysFast` guards against regressions
(3 s budget on a cold JVM, 100 ms for the cached lookup).

Not done: a Baseline Profile, and measurements on a physical mid-range device or on iOS.
