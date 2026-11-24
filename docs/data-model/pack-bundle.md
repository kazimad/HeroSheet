# Pack bundle (importing your own content)

A **pack bundle** is one JSON file that the app can import from *Settings → Import pack*. It carries a pack's
manifest and all of its entities and patches inline. The formal description is `pack-bundle.schema.json`; the
entity shapes are those of `README.md` §5-§13.

```json
{
  "id": "my-books",
  "name": "My books",
  "version": "1.0.0",
  "ruleset": "5e-2024",
  "license": "Private use",
  "attribution": "optional text shown on the About screen",
  "dependsOn": ["srd-2024"],
  "entities": [
    { "id": "my-books:oath-of-vengeance", "type": "subclass", "name": "Oath of Vengeance",
      "ruleset": "5e-2024", "source": { "pack": "my-books" }, "classId": "srd-2024:paladin",
      "tags": ["paladin"], "features": [] },
    { "type": "patch", "target": "srd-2024:spell-list/paladin", "op": "append",
      "path": "spells", "value": ["srd-2024:fireball"] }
  ]
}
```

## Rules the importer enforces

| Rule | Why |
|---|---|
| `id` is 2-41 characters of `a-z`, `0-9`, `-` | Stable, URL-safe prefix |
| `name`, `version`, `license` are present; `ruleset` is `5e-2024`, `5e-2014` or `mixed` | Shown in Settings/About |
| Every entity `id` starts with `"<pack id>:"` | A pack can never overwrite another pack's content |
| `dependsOn` packs are installed | Patches and references resolve |
| Entities decode against the schema; no duplicate ids; patch targets exist | Same loader the app uses |
| The id of a built-in pack cannot be reused; re-importing a private id replaces it | |
| At most 5 MB | |

Imported packs are always **private** (they can be switched off and removed). Nothing is stored unless the whole
bundle is valid; errors name the entity or field at fault. Do not put text from books you do not have the right to
copy into a bundle you share.
