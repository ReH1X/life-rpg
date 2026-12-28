"""Generate the editable NodeFlow v1 skill map from the offline course data."""
import json
import sys
from pathlib import Path
from itertools import combinations

ROOT = Path(__file__).resolve().parents[1]
MAIN = ROOT / "app/src/main"
sys.path.insert(0, str(MAIN / "python"))
from courses import CATALOG, breakdown, course_pack, duration, totals
from rules import skill

descriptions = {
    "paint": "Подготовь поверхность, подбери цвет и выполни двухцветную панель без полос.",
    "cooking": "Научись планировать порции, сочетать блюда и готовить недельное меню по бюджету.",
    "sewing": "От ручных швов и выкройки до фартука с карманами и проверкой посадки.",
    "driving": "Разбирай дорожные ситуации и отрабатывай манёвры с инструктором. Итог — пробные экзамены.",
    "metal": "Прочитай чертёж, проверь размеры и собери учебный зажим с наставником.",
    "home": "Спланируй ремонт, освой крепёж и собери модуль хранения под свой инструмент.",
    "art": "Освой форму, перспективу и свет. Собери портфолио из трёх законченных иллюстраций.",
    "model": "Создай в Blender сцену мастерской с текстурами, светом и тремя финальными ракурсами.",
    "auto": "Разберись в работе узлов и научись обосновывать план диагностики перед наставником.",
    "music": "Выбери инструмент, развивай слух и ритм. Подготовь собственную аранжировку и программу из трёх номеров.",
    "code": "Разработай трекер на Python, подключи SQLite, проверь тестами и выпусти приложение.",
    "language": "Пройди путь от базовых диалогов до доклада и ответов на вопросы на выбранном языке.",
    "chess": "Научись видеть угрозы, строить план и разбирать партии. Решай позиции на встроенной доске.",
    "bookcraft": "Собери блокнот и собственную книгу. Ветки показывают требования к темам. Задания разных тем чередуются.",
}
lessons = {
    "m1": "Находи поля по координатам и определяй доступные ходы фигур.",
    "m2": "Проверяй защиту от шаха, условия рокировки и особые ходы пешек.",
    "m3": "Ищи мат и проверяй все способы защиты за соперника.",
    "m4": "Сравнивай шахи, взятия и угрозы. Найди выигрышную последовательность.",
    "m5": "Восстанавливай начало партии и объясняй план развития фигур.",
    "m6": "Сравнивай безопасность королей, пешечную структуру и активность фигур.",
    "m7": "Выбирай цель и рассчитывай ответ соперника перед каждым ходом.",
    "m8": "Считай пешечные темпы и проверяй, успеет ли король остановить пешку.",
    "m9": "Воспроизведи фрагмент партии и объясни замысел мастера без подсказки.",
    "m10": "Решай позиции самостоятельно и разбирай ошибки тренировочных партий.",
    "paper": "Сравни сгибы листов, подготовь рабочее место и сложи пробную тетрадь.",
    "design": "Измерь блок, разработай обложку и изготовь твёрдую крышку.",
    "bind": "Сшей тетради в блок, укрепи корешок, добавь форзацы и проверь готовую книгу.",
    "type": "Сравни два размера шрифта на пробной распечатке и выбери более читаемый.",
    "layout": "Подготовь разворот A5, спуск полос и контрольный печатный экземпляр.",
    "edit": "Проверь имена, термины и исправления в тексте мини-книги.",
}
nodes, edges, table = [], [], []


def add(uid, title, body, column, row, group, color=1, kind="task"):
    nodes.append(dict(id=uid, title=title, text=body, x=24+column*500,
                      y=24+row*186, w=418, h=158, color=color, type=kind, group=group))


def connect(source, target, label=""):
    edges.append({"from": source, "to": target, "label": label, "kind": "normal"})


add("map", "LIFE RPG  ·  Навыки", "14 курсов  /  76 подкурсов  /  350 заданий\nВыбери навык в левом столбце. Двигайся вправо по стрелкам. Каждый курс можно начать отдельно.", 0, 0, "Focus · Python.4", 0, "note")
add("guide", "Как читать карту", "Синий — описание навыка и общий план. Зелёный — подкурс и его задания. Стрелка между подкурсами показывает, какая тема нужна для следующей.", 1, 0, "Обозначения", 0, "note")
add("time", "Как считается время", "План курса складывается из времени подкурсов. Фактическое время в LIFE RPG складывается из записанных занятий. На карте показан только план.", 2, 0, "Учёт времени", 0, "note")

row = 1
for key, description in descriptions.items():
    p = course_pack(key) if key in CATALOG else skill((MAIN / "assets" / (key+".lrskill")).read_bytes())
    units = breakdown(p, {})
    total = duration(totals(units)[0])
    title = p["title"]
    table.append(f"| {title} | {len(units)} | {len(p['quests'])} | {total} |")
    add(key, title, f"{total}  ·  Подкурсов {len(units)}  ·  Заданий {len(p['quests'])}\n{description}",
        0, row + (1.5 if key == "bookcraft" else 0), title, 0, "note")
    for i, unit in enumerate(units, 1):
        qs = unit["quests"]
        uid = qs[0]["node"]
        col, offset = i, 0
        if key == "bookcraft":
            col, offset = dict(paper=(1,0), design=(2,0), bind=(1,1),
                               type=(1,2), layout=(2,2), edit=(1,3))[uid]
        if key in CATALOG:
            text = "\n".join(f"{duration(q['minutes'])}  ·  {q['title']}" for q in qs)
        else:
            text = f"Заданий {len(qs)}  ·  по 60 мин\n{lessons[uid]}"
        ref = key+"_"+uid
        add(ref, f"{unit['title']}  ·  {duration(unit['plan'])}", text, col, row+offset, title)
        for parent in p["nodes"][uid]["requires"] or [None]:
            connect(key+"_"+parent if parent else key, ref)
    row += 4 if key == "bookcraft" else 1

ids = {n["id"] for n in nodes}
assert len(ids) == len(nodes) == 93 and len(edges) == 76
assert all(e["from"] in ids and e["to"] in ids for e in edges)
for a, b in combinations(nodes, 2):
    assert abs(a["x"]-b["x"]) >= a["w"] or abs(a["y"]-b["y"]) >= a["h"]
doc = dict(format="NodeFlow", schema_version=1, project="LIFE RPG · Навыки · Focus python.4",
           nodes=nodes, connections=edges)
out = ROOT / "docs/nodeflow/LIFE-RPG-skills.nodeflow"
out.write_text(json.dumps(doc, ensure_ascii=False, indent=2)+"\n", encoding="utf-8")
print("\n".join(table))
