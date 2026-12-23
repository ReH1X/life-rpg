"""LIFE RPG 0.2.2.1. No Android imports in game rules."""

import io
import json
import re
import zipfile
from datetime import date, timedelta, timezone
from graphlib import TopologicalSorter

MSK = timezone(timedelta(hours=3))
CHESS = "life.skills.chess"
BOOK = "life.crafts.bookcraft"
PLANNED = [
    ("Малярное дело", 50),
    ("Кулинария", 80),
    ("Шитьё", 100),
    ("Вождение", 120),
    ("Слесарное дело", 180),
    ("Мастер на все руки", 220),
    ("Рисование", 250),
    ("3D-моделирование", 300),
    ("Автомеханика", 400),
    ("Игра на музыкальных инструментах", 450),
    ("Программирование", 500),
    ("Иностранные языки", 600),
]
DEFAULTS = [3000, 170, 92, 373]


def check(ok, msg="Проверь данные файла"):
    if not ok:
        raise ValueError(msg)


def number(n, high=999999, low=0):
    check(
        type(n) in (str, int)
        and re.fullmatch("[0-9]{1,6}", str(n))
        and low <= int(n) <= high,
        f"Введи целое число от {low} до {high}",
    )
    return int(n)


def label(s, limit=90):
    check(
        isinstance(s, str) and 0 < len(s.strip()) <= limit,
        f"Укажи название до {limit} символов",
    )
    return s.strip()


def cost(level):
    if level <= 20:
        n = 7500 * 8 ** ((level - 10) / 10)
    elif level <= 100:
        n = 60000 * (10000000 / 60000) ** ((level - 20) / 80)
    else:
        n = 10000000 * 2 ** ((level - 100) / 10)
    return int(n + 0.5)


def level(xp):
    n = 1
    while n < 110 and xp >= cost(n + 1):
        n += 1
        xp -= cost(n)
    return n, xp, cost(n + 1) if n < 110 else 0


def streak(days, today):
    previous = None
    run = best = 0
    for day in sorted(days):
        now = date.fromisoformat(day)
        run = run + 1 if previous and (now - previous).days == 1 else 1
        best = max(best, run)
        previous = now
    return (
        run if previous and (date.fromisoformat(today) - previous).days <= 1 else 0
    ), best


def cadence(name):
    n = re.sub("без (спринта|бега|ходьбы)", "", name.lower().replace("ё", "е"))
    if re.search("спринт|sprint", n):
        return 180
    if re.search("(?<![а-яa-z])(бег|беж|пробеж|джогг|run|jog)", n):
        return 160
    if re.search("ходьб|марш на месте|шагаем|walk|шаг на месте", n):
        if re.search("бодр|быстр", n):
            return 120
        if re.search("спокойн|замедл", n):
            return 80
        return 100
    return 0


def training(data):
    plan = json.loads(data)
    check(
        type(plan["version"]) is int
        and plan["version"] == 1
        and len(plan["days"]) == 56
    )
    label(plan["title"])
    for row in plan["days"]:
        label(row["title"])
        check(isinstance(row["items"], list) and len(row["items"]) <= 40)
        size = 0
        for item in row["items"]:
            label(item["name"])
            check(("reps" in item) != ("seconds" in item))
            for key, lo, hi in [
                ("sets", 1, 30),
                ("rest", 0, 1800),
                ("seconds", 1, 3600) if "seconds" in item else ("reps", 1, 999),
            ]:
                check(type(item[key]) is int and lo <= item[key] <= hi)
            size += item["sets"]
        check(size <= 150)
    check(any(day["items"] for day in plan["days"]))
    return plan


def steps(row):
    return [
        dict(item, ordinal=i + 1) for item in row["items"] for i in range(item["sets"])
    ]


def version(s):
    check(re.fullmatch(r"(0|[1-9][0-9]{0,7})(\.(0|[1-9][0-9]{0,7})){2}", s))
    return tuple(map(int, s.split(".")))


def identifier(item):
    key = item["id"]
    check(re.fullmatch("[a-zA-Z0-9_-][a-zA-Z0-9_.-]{0,95}", key))
    return key


def index(rows, edges=None):
    check(isinstance(rows, list) and len(rows) <= 1000)
    items = {identifier(r): r for r in rows}
    check(len(items) == len(rows), "Повтор ID")
    if edges:
        check(items)
        graph = TopologicalSorter()
        for key, row in items.items():
            label(row["title"], 4096)
            check(isinstance(row[edges], list) and set(row[edges]) <= items.keys())
            graph.add(key, *row[edges])
        graph.prepare()
    return items


def skill(raw):
    check(
        22 <= len(raw) <= 524288 and raw[-22:-18] == b"PK\x05\x06",
        "Нужен .lrskill до 512 КиБ",
    )
    files = {}
    remaining = 786432
    with zipfile.ZipFile(io.BytesIO(raw)) as z:
        check(4 <= len(z.infolist()) <= 5)
        for f in z.infolist():
            check(
                re.fullmatch(r"[A-Za-z0-9_-]{1,80}\.(json|txt)", f.orig_filename)
                and f.filename not in files
                and f.file_size <= remaining
                and not f.flag_bits & 1
                and f.compress_type in (0, 8)
            )
            with z.open(f) as stream:
                data = stream.read(remaining + 1)
            remaining -= len(data)
            check(remaining >= 0)
            files[f.filename] = data.decode()

    def parse(path):
        obj = json.loads(files[path])
        stack = [(obj, 1)]
        while stack:
            value, depth = stack.pop()
            if isinstance(value, (list, dict)):
                check(depth <= 32)
                stack.extend(
                    (v, depth + 1)
                    for v in (value.values() if isinstance(value, dict) else value)
                )
        return obj

    m = parse("manifest.json")
    identifier(m)
    version(m["version"])
    for k in ("author", "description", "title"):
        label(m[k], 4096)
    check(
        m["format"] == "lrskill"
        and type(m["schemaVersion"]) is int
        and m["schemaVersion"] == 1
    )
    paths = m["files"]
    used = {"manifest.json"}
    for key in ("skill", "practice", "guide", "tests"):
        if key == "tests" and key not in paths:
            continue
        path = paths[key]
        check(path not in used and path.endswith(".txt" if key == "guide" else ".json"))
        used.add(path)
    check(used == files.keys())
    info, practice = parse(paths["skill"]), parse(paths["practice"])
    check(info["title"] == m["title"] and info["dependencies"]["required"] == [])
    nodes = index(info["nodes"], "requires")
    quests = index(practice["quests"], "after")
    index(info["sources"])
    for node in nodes.values():
        label(node["lesson"], 4096)
    for q in quests.values():
        check(q["node"] in nodes and q["mode"] in ("practice", "correction"))
        for k in ("action", "doneWhen"):
            label(q[k], 4096)
        for k, maximum in [("day", 10000), ("minutes", 1440)]:
            check(type(q[k]) is int and 1 <= q[k] <= maximum)
    goal = practice["schedule"]["activeMinutes"]
    check(type(goal) is int and 1 <= goal <= 1440)
    check(isinstance(info.get("materials", []), list))
    return dict(
        m, goal=goal, nodes=nodes, quests=quests, materials=info.get("materials", [])
    )


def upcoming(pack, state):
    return next(
        (
            q
            for k, q in pack["quests"].items()
            if not state.get("done:" + k)
            and all(state.get("done:" + p) for p in q["after"])
        ),
        None,
    )
