"""Прототип движка: загружает пакеты, проверяет ссылки и считает лист персонажа.

Запуск:  python3 data-model/tools/check.py data-model/examples
Не production-код — проверка, что схема из README.md работает на практике.
"""
import json
import math
import re
import sys
from pathlib import Path

ABILITIES = ["str", "dex", "con", "int", "wis", "cha"]
# Ячейки половинного заклинателя (2024): индекс = уровень класса - 1
HALF_CASTER_SLOTS = [
    [2], [2], [3], [3], [4, 2], [4, 2], [4, 3], [4, 3], [4, 3, 2], [4, 3, 2],
    [4, 3, 3], [4, 3, 3], [4, 3, 3, 1], [4, 3, 3, 1], [4, 3, 3, 2], [4, 3, 3, 2],
    [4, 3, 3, 3, 1], [4, 3, 3, 3, 1], [4, 3, 3, 3, 2], [4, 3, 3, 3, 2],
]


def load_packs(root: Path, pack_ids):
    entities, patches, problems = {}, [], []
    for pid in pack_ids:
        pdir = root / "content" / pid
        pack = json.loads((pdir / "pack.json").read_text())
        for rel in pack["files"]:
            f = pdir / rel
            if not f.exists():
                problems.append(f"{pid}: файл из pack.json не найден: {rel}")
                continue
            data = json.loads(f.read_text())
            for e in data if isinstance(data, list) else [data]:
                if e["type"] == "patch":
                    patches.append(e)
                elif e["id"] in entities:
                    problems.append(f"дубликат ID: {e['id']}")
                else:
                    entities[e["id"]] = e
    for p in patches:
        tgt = entities.get(p["target"])
        if tgt is None:
            problems.append(f"patch: цель не найдена {p['target']}")
        elif p["op"] == "append":
            tgt[p["path"]] = tgt.get(p["path"], []) + p["value"]
    return entities, problems


def mod(score):
    return (score - 10) // 2


def evaluate(formula, env):
    expr = re.sub(r"col:(\w+)", lambda m: str(env["cols"].get(m.group(1)) or 0), str(formula))
    return eval(expr, {"__builtins__": {}}, {**env["vars"], "max": max, "min": min,
                                             "floor": math.floor, "ceil": math.ceil})


def compute(char, entities):
    unresolved, pending = set(), []

    def get(eid):
        e = entities.get(eid)
        if e is None:
            unresolved.add(eid)
        return e

    b = char["build"]
    scores = dict(b["abilityScores"]["base"])
    total_level = sum(c["level"] for c in b["classes"])
    prof = 2 + (total_level - 1) // 4

    # 1. Собрать активные способности: (owner_key, feature, class_level, class_entity)
    active = []
    species = get(b["speciesId"])
    if species:
        active += [(f["id"], f, total_level, None) for f in species["features"]]
    bg = get(b["backgroundId"])
    if bg:
        active.append((bg["id"], {"id": bg["id"], "name": bg["name"], "grants": bg["grants"]}, total_level, None))
    for i, cl in enumerate(b["classes"]):
        cls = get(cl["classId"])
        if not cls:
            continue
        if i == 0:
            active.append((cls["id"], {"id": cls["id"], "name": "Starting proficiencies",
                                       "grants": cls["startingGrants"]}, cl["level"], cls))
        active += [(f["id"], f, cl["level"], cls) for f in cls["features"] if f["level"] <= cl["level"]]
        sub = get(cl["subclassId"]) if cl.get("subclassId") else None
        if sub:
            active += [(f["id"], f, cl["level"], cls) for f in sub["features"] if f["level"] <= cl["level"]]
    for ft in b["feats"]:
        feat = get(ft["id"])
        if feat:
            active.append((feat["id"], {"id": feat["id"], "name": feat["name"], "grants": feat["grants"]}, total_level, None))

    # 2. Применить grants
    profs, resources, mods, spells, senses, resist = {}, [], [], set(), [], []
    replaced = {f.get("replaces") for _, f, _, _ in active if f.get("replaces")}
    for key, f, clevel, cls in active:
        if f["id"] in replaced:
            continue
        for g in f.get("grants", []):
            t = g["type"]
            if t == "proficiency":
                profs.setdefault(g["kind"], set()).update(g["ids"])
            elif t == "choice":
                ckey = f"{key}#{g['id']}"
                picked = b["choices"].get(ckey)
                if not picked:
                    pending.append(f"{ckey}: {g['prompt']}")
                    continue
                if len(picked) != g["choose"]:
                    pending.append(f"{ckey}: выбрано {len(picked)} из {g['choose']}")
                tmpl = g["grant"]
                if tmpl["type"] == "proficiency":
                    profs.setdefault(tmpl["kind"], set()).update(picked)
                elif tmpl["type"] == "ability_score":
                    for a in picked:
                        scores[a.split("/")[-1]] += tmpl["amount"]
                elif tmpl["type"] in ("feat", "subclass", "item", "spell"):
                    for pid in picked:
                        if not pid.startswith("ref:"):
                            get(pid)
                    if tmpl["type"] == "spell":
                        spells.update(picked)
            elif t == "spell":
                spells.update(g["ids"])
                for sid in g["ids"]:
                    get(sid)
            elif t == "resource":
                resources.append((g, clevel, cls))
            elif t == "modifier":
                mods.append((g, clevel, cls))
            elif t == "sense":
                senses.append(f"{g['sense']} {g['range']} ft")
            elif t == "resistance":
                resist += g["damageTypes"]
            elif t == "feat":
                get(g["id"])

    def env_for(clevel, cls):
        v = {"level": total_level, "class_level": clevel, "prof": prof}
        for a in ABILITIES:
            v[a] = scores[a]
            v[f"{a}_mod"] = mod(scores[a])
        cols = {k: (vals[clevel - 1] if cls and clevel <= len(vals) else None)
                for k, vals in (cls or {}).get("columns", {}).items()}
        return {"vars": v, "cols": cols}

    # 3. Производные значения
    first = b["classes"][0]
    cls0 = entities.get(first["classId"])
    hp = 0
    for i, cl in enumerate(b["classes"]):
        c = entities.get(cl["classId"])
        if not c:
            continue
        die = c["hitDie"]
        avg = die // 2 + 1
        for lvl in range(1, cl["level"] + 1):
            base = die if (i == 0 and lvl == 1) else (cl["hpRolls"][lvl - 1] if len(cl.get("hpRolls", [])) >= lvl else avg)
            hp += base + mod(scores["con"])
    hp_bonus = sum(evaluate(g["value"], env_for(cl, c)) for g, cl, c in mods if g["target"] == "hp_max")

    saves = {}
    for a in ABILITIES:
        bonus = mod(scores[a]) + (prof if f"ref:save/{a}" in profs.get("save", set()) else 0)
        saves[a] = bonus

    res_out = {g["id"]: evaluate(g["max"], env_for(cl, c)) for g, cl, c in resources}
    slots = None
    sc = cls0.get("spellcasting") if cls0 else None
    if sc and sc["progression"] == "half":
        slots = HALF_CASTER_SLOTS[first["level"] - 1]
    spell_dc = 8 + prof + mod(scores[sc["ability"]]) if sc else None

    return {
        "level": total_level, "prof": prof, "scores": scores,
        "mods": {a: mod(scores[a]) for a in ABILITIES},
        "hp_max": hp + hp_bonus, "saves": saves,
        "skills": sorted(profs.get("skill", set())),
        "resources_max": res_out, "spell_slots": slots, "spell_dc": spell_dc,
        "always_prepared": sorted(spells), "senses": senses, "resistances": resist,
        "pending_choices": pending, "unresolved": sorted(unresolved),
    }


def main():
    root = Path(sys.argv[1] if len(sys.argv) > 1 else ".")
    for cf in sorted((root / "characters").glob("*.json")):
        char = json.loads(cf.read_text())
        entities, problems = load_packs(root, char["packs"])
        print(f"== {cf.name}: загружено сущностей: {len(entities)}")
        for p in problems:
            print("  ПРОБЛЕМА:", p)
        r = compute(char, entities)
        for k, v in r.items():
            print(f"  {k}: {v}")


if __name__ == "__main__":
    main()
