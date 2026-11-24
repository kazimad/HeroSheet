# content-pipeline

JVM tool (not part of the app) that converts the SRD 5.2.1 data of
[5e-bits/5e-database](https://github.com/5e-bits/5e-database) (`src/2024/en`, CC-BY-4.0) into HeroSheet content packs.

```
git clone --depth 1 https://github.com/5e-bits/5e-database.git /tmp/5e-database
./gradlew :content-pipeline:run --args="--source /tmp/5e-database/src/2024/en \
    --out shared/data/content/srd-2024 --report content-pipeline/report.md"
```

The output is committed. The pipeline loads its own result with the engine's `ContentLoader` and fails the report on
loader problems or unresolved `srd-2024:` references. See `report.md` for counts and unmapped mechanics, and
`docs/decisions.md` ADR-016 for the mapping rules.
