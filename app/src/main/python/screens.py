import base64
import json
import re
from html import escape

from game import Game
from atlas import MOVES, key_for, muscle_map, movement
from annual import intensity, description
from annual import GUIDE, PHASES, WEEK, annual, length, row_at, stage, year
from courses import CATALOG, breakdown, course_pack, duration, totals
from layout import COLORS, TABS, THEMES, head, icon
from rules import (
    BOOK,
    CHESS,
    check,
    label,
    number,
    skill,
    steps,
    training,
)


def h(x):
    return escape(str(x))


def field(name, title, value="", kind="numeric"):
    return f'<label>{h(title)}<input name="{name}" inputmode="{kind}" value="{h(value)}"></label>'


def meter(value, goal, unit=""):
    return f'{"✓ " if value >= goal else ""}{value} / {goal} {unit}<progress value="{value}" max="{goal}"></progress>'


def card(content):
    return "<section>" + content + "</section>"


def fold(title, content):
    return "<details><summary>" + h(title) + "</summary>" + content + "</details>"


def nutrition(row):
    return "%.0f ккал · Б %.1f · Ж %.1f · У %.1f" % tuple(row[3:7])


class App(Game):
    def __init__(self, path, host):
        super().__init__(path)
        self.host = host
        self.menu = json.loads(self.asset("menu.json"))
        self.stack = [("today",)]
        self.health_text = ""
        self.pending = None
        self.serial = 0
        self.actions = {}

    def asset(self, name):
        return base64.b64decode(str(self.host.asset(name)))

    def close(self):
        self.actions.clear()
        self.host = None
        self.db.close()

    def linked(self):
        return self.data["connected"]

    def push(self, *route):
        self.stack.append(route)

    def back(self):
        if len(self.stack) > 1:
            self.stack.pop()
        else:
            self.tab("today")

    def tab(self, name):
        self.stack = [(name,)]

    def native(self, name, **params):
        self.response.update(action=name, **params)

    def register(self, fn):
        self.serial += 1
        self.actions[self.serial] = fn
        return self.serial

    def button(self, title, fn, style="", html=False):
        return f'<button type="button" class="{style}" onclick="act({self.register(fn)},this)">{title if html else h(title)}</button>'

    def link(self, title, fn):
        return self.button(title, lambda _: fn(), "link")

    def form(self, fields, title, fn):
        return (
            '<form onsubmit="return false">'
            + fields
            + self.button(title, fn)
            + "</form>"
        )

    def preview(self, kind, data):
        try:
            self.pending = skill(data) if kind == "skill" else training(data)
        except Exception as exc:
            raise ValueError("Файл повреждён или формат не поддерживается") from exc
        self.push("preview_" + kind)

    def dispatch(self, kind, a="", b=""):
        self.response = {}
        try:
            if self.day != self.game_date():
                self.rollover()
                self.tab("today")
                self.response["toast"] = "Новый день по Москве"
            elif kind == "event":
                index, values = json.loads(a)
                if index not in self.actions:
                    return "{}"
                self.actions[index](values)
                if self.response.get("action") in (
                    "usage",
                    "notify",
                    "board",
                    "skill",
                    "plan",
                    "settings",
                    "connect",
                    "sync",
                ):
                    return json.dumps(self.response)
            elif kind == "back":
                self.back()
            elif kind == "import":
                self.preview(a, base64.b64decode(b))
            elif kind == "permission":
                self.data["connected"] = a == "yes"
                if a != "yes":
                    self.response["toast"] = "Доступ не выдан"
            elif kind == "health":
                self.health_text = b
                if a and self.linked():
                    self.set_steps(a, "health")
                self.save()
                if self.stack[-1][0] not in ("today", "health_screen", "profile"):
                    return "{}"
            elif kind == "resume":
                return "{}"
            self.save()
            self.render()
        except Exception as exc:
            self.db.rollback()
            self.restore()
            self.rollover()
            self.response = {
                "toast": str(exc)
                if isinstance(exc, ValueError)
                else "Не удалось сохранить данные"
            }
            if not isinstance(exc, ValueError):
                import traceback

                traceback.print_exc()
                self.tab("today")
                self.render()
        return json.dumps(self.response, ensure_ascii=False)

    def render(self):
        self.actions.clear()
        theme = self.data["theme"]
        route, *args = self.stack[-1]
        html = (
            head(theme)
            + f"<header>LIFE RPG <span>{self.day[8:]}.{self.day[5:7]} · МСК</span></header>"
        )
        if not self.data["name"]:

            def signup(v):
                self.data["name"] = label(v["name"], 32)

            html += "<h1>Начало пути</h1>" + card(
                self.form(
                    field("name", "Как тебя называть?", kind="text"),
                    "Открыть задания на сегодня",
                    signup,
                )
                + "<p>Профиль и записи хранятся на устройстве.</p>"
            )
        else:
            if len(self.stack) > 1:
                html += self.link("‹ Назад", self.back)
            html += getattr(self, route)(*args)
            html += "</main><nav>"
            for key, title, i in TABS:
                html += self.button(
                    icon(i) + title,
                    lambda _, k=key: self.tab(k),
                    "selected" if key == self.stack[0][0] else "",
                    True,
                )
            html += "</nav>"
        self.response.update(
            html=html + "</body></html>",
            home=self.stack == [("today",)],
            awake=route == "session_screen",
            color="#" + COLORS[theme].split()[1 if theme in (1, 2, 3) else 4],
        )

    def save(self):
        super().save()
        if hasattr(self.host, "setBudget"):
            self.host.setBudget(self.day, self.screen_base, len(self.rewards()) * 60)

    def screen_card(self, detail=False):
        base = self.screen_base
        earned = self.rewards()
        total = base + 60 * len(earned)
        def duration(n):
            return f"{n // 60} ч" + (f" {n % 60} мин" if n % 60 else "")

        content = (
            '<h2>Экранное время</h2>'
            f'<b>Лимит {duration(total)}</b> · {duration(base)} + {len(earned)} ч'
            f'<progress id="usageBar" max="{total}"></progress>'
            '<p id="usageText">Проверяю доступ…</p>'
        )
        if not detail:
            return card(content + self.link("Лимит и бонусы  ›", lambda: self.push("focus")))

        def change(v):
            n = number(v["hours"], 24) * 60 + number(v["minutes"], 59)
            check(1 <= n <= 1440, "Укажи от 1 минуты до 24 часов")
            self.data["screen_base"] = n

        return (
            card(content + self.link("Доступ к статистике Android", lambda: self.native("usage"))
                 + self.link("Уведомления о лимите", lambda: self.native("notify"))
                 + '<p id="alertState"></p><small>Считаем время с разблокированным экраном. '
                   'В фоне проверяем примерно раз в 15 минут. Android может задержать '
                   'предупреждение. Телефон остаётся доступен.</small>')
            + card('<h2>Бонусы за сегодня</h2>'
                   + "".join(f"<p>✓ {h(t)} · +1 ч</p>" for t in earned)
                   + "<p>По часу за цель чтения, цель шагов, завершённую тренировку "
                     "и 60 минут каждого закреплённого навыка. Каждая цель учитывается раз в день. "
                     "Бонусы сгорают в 00:00 МСК.</p>")
            + card("<h2>Базовый лимит</h2>" + self.form(
                field("hours", "Часы", base // 60) + field("minutes", "Минуты", base % 60),
                "Сохранить лимит", change))
        )

    def focus(self):
        return self.screen_card(True)

    def today(self):
        d = self.d
        r, w = d["goals"]
        html = "<h1>Сегодня</h1>" + self.screen_card()
        books = "<h2>Чтение</h2>" + meter(self.reading, r, "мин.")
        for title, n in d["books"].items():
            books += fold(
                f"{title} · {n} мин.",
                self.form(
                    field("n", "Минуты · 0 для удаления", n),
                    "Сохранить",
                    lambda v, t=title: self.book(t, v["n"], True),
                ),
            )
        books += fold(
            "Добавить книгу",
            self.form(
                field("title", "Название", kind="text") + field("n", "Минуты"),
                "Записать минуты",
                lambda v: self.book(v["title"], v["n"]),
            ),
        )
        html += card(books)
        walk = "<h2>Шаги</h2>" + meter(self.walk, w, "шагов")
        if d["source"] == "estimate":
            walk += "<p>Оценка по тренировке</p>"
        if not (self.linked() and self.host.hasSteps()):
            walk += fold(
                "Ввести итог с шагомера",
                self.form(
                    field("n", "Шаги", self.walk),
                    "Сохранить",
                    lambda v: self.manual_steps(v["n"]),
                ),
            )
        walk += self.link(
            ("● " if self.linked() else "○ ") + "Health Connect  ›",
            lambda: self.push("health_screen"),
        )
        html += card(walk)
        for k in self.daily():
            html += card(
                "<h2>"
                + h(self.packs[k]["title"])
                + "</h2>"
                + meter(self.state(k).get("day:" + self.day, 0), 60, "мин.")
                + self.link(self.next(k)["title"], lambda k=k: self.push("course", k))
                + self.link("Поднять выше ↑", lambda k=k: self.move(k))
                + self.link("Открепить", lambda k=k: self.pin(k))
            )

        def goals(v):
            self.d["goals"] = [number(v["r"], 1440, 1), number(v["w"], 999999, 1)]

        return (
            html
            + self.button("＋  Добавить умение", lambda _: self.tab("skills"))
            + fold(
                "Дневные цели",
                self.form(
                    field("r", "Чтение, мин.", r) + field("w", "Шаги", w),
                    "Сохранить",
                    goals,
                ),
            )
        )

    def manual_steps(self, total):
        check(
            not self.linked() or not self.host.hasSteps(),
            "Шаги поступают из Health Connect",
        )
        self.set_steps(total, "manual")

    def health_screen(self):
        def disconnect():
            self.data["connected"] = False
            self.health_text = ""

        html = "<h1>Health Connect</h1><p>Для чтения данных нужен Android 14 или новее. Данные за день по Москве остаются на устройстве. Шаги заменяют дневной итог.</p>"
        if self.linked():
            html += (
                card("<p>" + h(self.health_text or "Ожидание данных") + "</p>")
                + self.button("Обновить", lambda _: self.native("sync"))
                + self.link("Отключить синхронизацию", disconnect)
            )
        else:
            html += self.button("Подключить", lambda _: self.native("connect"))
        return html + self.link("Настроить разрешения", lambda: self.native("settings"))

    def profile(self):
        s = self.stats()
        n, xp, target = s["level"]
        current, best = s["streak"]
        html = (
            f'<h1>{h(self.data["name"])}</h1><section class="hero"><h2>Уровень {n}</h2>'
        )
        html += (
            meter(xp, target, "XP") if target else "Максимальный уровень"
        ) + f"<p>Золото · {s['gold']}</p></section>"
        html += card(
            "<h2>Персонаж</h2>"
            + self.link("Характеристики  ›", lambda: self.push("traits"))
            + self.button("Достижения", lambda _: self.push("badges"))
        )
        html += card(
            f"<h2>Дни подряд</h2>Сейчас {current} · Рекорд {best}"
            + fold(
                "Как считается серия?",
                "Закрой чтение, шаги, тренировку по плану и по часу каждого закреплённого навыка. Отдых и болезнь освобождают от тренировки. Смена дня в 00:00 МСК.",
            )
        )
        html += fold(
            "Темы приложения",
            "".join(
                self.link(
                    ("✓ " if i == self.data["theme"] else "") + name,
                    lambda i=i: self.data.update(theme=i),
                )
                for i, name in enumerate(THEMES)
            ),
        )
        return (
            html
            + self.link("Health Connect", lambda: self.push("health_screen"))
            + "<p>LIFE RPG · 0.2.2.1-python.5</p>"
        )

    def traits(self):
        names = [
            "Сила",
            "Выносливость",
            "Логика",
            "Память",
            "Внимание",
            "Творчество",
            "Ловкость",
            "Дисциплина",
        ]
        hints = [
            "+2 за тренировку с повторениями",
            "+1 за цель шагов и +1 за тренировку",
            "+1 за шахматный квест",
            "+1 за цель чтения",
            "+1 за чтение до цели и +1 за квест",
            "+2 за квест книжного ремесла",
            "+1 за книжный квест или тренировку с повторениями",
            "+1 за обе цели дня, тренировку или квест",
        ]
        html = '<h1>Характеристики</h1><div class="grid">'
        for name, value, i, hint in zip(
            names, self.stats()["traits"], [5, 6, 13, 12, 14, 15, 7, 18], hints
        ):
            html += f"<details><summary>{icon(i)}{name} · ?<br>{meter(value, 100)}</summary>{hint}</details>"
        return html + "</div>"

    def badges(self):
        s = self.stats()
        html = "<h1>Достижения</h1>"
        for title, n, unit, goals in [
            ("Первая сотня", s["minutes"], "мин.", [100]),
            ("Дальний путь", s["steps"], "шагов", [100000]),
            ("Первый финиш", s["workouts"], "тренировок", [1]),
            ("В ритме", s["workouts"], "тренировок", [10]),
            (
                "Без пропусков",
                s["streak"][1],
                "дней",
                [30, 90, 180, 365, 1000, 2000, 3650],
            ),
        ]:
            target = next((x for x in goals if x > n), goals[-1])
            dots = " ".join("●" if n >= x else "○" for x in goals)
            html += card(
                f"<h2>{title}</h2><strong>{dots}</strong><p>{' · '.join(map(str, goals))}</p>"
                + meter(min(n, target), target, unit)
            )
        return html

    def food(self):
        meals = self.d["meals"]
        budget = "<h2>Питание за сегодня</h2>"
        names = ["Ккал", "Белки, г", "Жиры, г", "Углеводы, г"]
        for i, name in enumerate(names):
            budget += (
                name
                + " · "
                + meter(
                    int(sum(row[3 + i] for row in meals) + 0.5), self.data["food"][i]
                )
            )

        def record(v, goal):
            values = [number(v[str(i)], 99999, int(goal or not i)) for i in range(4)]
            if goal:
                self.data["food"] = values
            else:
                meals.append(["", label(v["title"]), "", *values])

        for goal in [True, False]:
            fields = "" if goal else field("title", "Название", kind="text")
            fields += "".join(
                field(str(i), name, self.data["food"][i] if goal else "")
                for i, name in enumerate(names)
            )
            budget += fold(
                "Изменить цели" if goal else "Записать своё блюдо",
                self.form(fields, "Сохранить", lambda v, g=goal: record(v, g)),
            )
        for i, row in enumerate(meals):
            budget += fold(
                row[1],
                nutrition(row)
                + self.link("Убрать запись", lambda i=i: self.d["meals"].pop(i)),
            )
        html = card(budget) + "<p>КБЖУ на порцию приблизительные.</p>"
        group = ""
        for i, row in enumerate(self.menu):
            if group != row[0]:
                group = row[0]
                html += "<h2>" + h(group) + "</h2>"
            html += card(
                f'<img loading="lazy" src="food{i}.webp" alt="{h(row[1])}"><h3>{h(row[1])}</h3>'
                + nutrition(row)
                + fold(
                    "Открыть рецепт",
                    "<p>"
                    + h(row[2])
                    + "</p>"
                    + self.form(
                        field("portion", "Число порций", "1", "decimal"),
                        "Добавить в дневник",
                        lambda v, row=row: self.portion(row, v["portion"]),
                    ),
                )
            )
        return html

    def portion(self, row, value):
        s = value.strip().replace(",", ".")
        check(
            re.fullmatch(r"[0-9]{1,2}(\.[0-9]{1,2})?", s) and float(s) > 0,
            "Например, 0,5",
        )
        self.d["meals"].append(
            ["", row[1] + " × " + s, "", *[x * float(s) for x in row[3:7]]]
        )

    def skills(self):
        html = "<h1>Навыки</h1>"
        for k, p in self.packs.items():
            state = self.state(k)
            n = sum(bool(state.get("done:" + i)) for i in p["quests"])
            html += card(
                "<h2>"
                + h(p["title"])
                + "</h2>"
                + self.summary(breakdown(p, state))
                + meter(n, len(p["quests"]), "квестов")
                + self.link("Открыть  ›", lambda k=k: self.push("course", k))
            )
        for k, name, file in [
            (CHESS, "Шахматы", "chess"),
            (BOOK, "Книжное ремесло", "bookcraft"),
        ]:
            if k not in self.packs:
                html += self.button(
                    name,
                    lambda _, f=file: self.preview("skill", self.asset(f + ".lrskill")),
                )
        html += self.link("Импортировать .lrskill", lambda: self.native("skill"))
        html += "<h2>Каталог курсов</h2><p>Оценки времени на самостоятельную практику</p>"

        def choose(key):
            self.pending = course_pack(key)
            self.push("preview_skill")

        for key in CATALOG:
            pack = course_pack(key)
            if pack["id"] in self.packs:
                continue
            units = breakdown(pack, {})
            plan, _ = totals(units)
            html += card(
                f"<small>{len(units)} подкурсов · {duration(plan)}</small>"
                + self.link(pack["title"], lambda key=key: choose(key))
            )
        return html

    def summary(self, units):
        plan, actual = totals(units)
        return (f"<p>Подкурсов · {len(units)}</p><b>План · {duration(plan)}</b>"
                f"<p>Записано · {duration(actual)}</p>")

    def syllabus(self, pack, state=None):
        units = breakdown(pack, state or {})
        html = "<h2>Подкурсы</h2>"
        for i, unit in enumerate(units, 1):
            rows = unit["quests"]
            done = unit["done"]
            body = ""
            for q in rows:
                label = h(q["title"]) + " · " + duration(q["minutes"])
                if state is None:
                    body += f"<p>{label}</p>"
                else:
                    if state.get("done:" + q["id"]):
                        label = "✓ " + label
                    body += self.button(label, lambda _, q=q: self.push("lesson", pack["id"], q["id"]), "link", True)
            title = f"{i}. {unit['title']} · {duration(unit['plan'])}"
            if state is not None:
                title += f" · {done}/{len(rows)}"
                if done == len(rows):
                    title = "✓ " + title
                body = f"<p>Записано · {duration(unit['actual'])}</p>" + body
            html += fold(title, body)
        return html

    def preview_skill(self):
        p = self.pending

        def confirm(v):
            self.install(p)
            self.tab("skills")
            self.push("course", p["id"])

        return card(
            f"<h2>{h(p['title'])}</h2><p>{h(p['description'])}</p>{len(p['quests'])} квестов · {h(p['version'])}<p>{h(p['author'])}</p>"
            + self.summary(breakdown(p, {}))
            + self.button("Добавить навык", confirm)
        ) + self.syllabus(p)

    def pin(self, k):
        pins = self.data["pins"]
        if k in pins:
            pins.remove(k)
        else:
            pins.append(k)

    def move(self, k):
        pins = self.data["pins"]
        i = pins.index(k)
        if i > 0:
            pins[i - 1], pins[i] = pins[i], pins[i - 1]

    def quest(self, k, q):
        p = self.packs[k]
        node = p["nodes"][q["node"]]
        html = "<h3>" + h(q["title"]) + "</h3>"
        if k == BOOK and 1 <= q["day"] <= 30:
            i = [
                0,
                0,
                1,
                2,
                3,
                2,
                4,
                5,
                6,
                6,
                -1,
                2,
                3,
                8,
                7,
                7,
                -1,
                -1,
                7,
                2,
                7,
                8,
                7,
                3,
                4,
                8,
                5,
                6,
                6,
                8,
            ][q["day"] - 1]
            if i >= 0:
                html += f'<img loading="lazy" src="book{i}.webp" alt="Иллюстрация к заданию">'
        html += (
            "<p>"
            + h(q["action"])
            + "</p><b>Готово, когда</b><p>"
            + h(q["doneWhen"])
            + "</p>"
        )
        if k == CHESS and q.get("chess"):

            def board(v):
                data = json.dumps(
                    dict(app=True, quests=[q], nodes=[node]), ensure_ascii=False
                )
                self.native("board", data=base64.b64encode(data.encode()).decode())

            html += self.button("Открыть доску", board)
        return html

    def course(self, k):
        p = self.packs[k]
        state = self.state(k)
        pinned = k in self.data["pins"]
        html = "<h1>" + h(p["title"]) + "</h1>"
        html += self.summary(breakdown(p, state))
        q = self.next(k)
        if not q:
            html += card("✓ Курс освоен")
        elif not state["active"]:
            html += card(
                h(p["description"])
                + self.button(
                    "Начать курс", lambda _: self.state(k).update(active=True)
                )
            )
        else:
            html += meter(
                state.get("day:" + self.day, 0),
                60 if pinned else p["goal"],
                "мин. сегодня",
            )
            html += self.link(
                "Открепить" if pinned else "Закрепить на сегодня и следующие дни",
                lambda: self.pin(k),
            )

            def log(values, finish):
                self.practice(k, q["id"], values["n"], finish)
                self.response["toast"] = (
                    "Квест завершён" if finish else "Время записано"
                )

            html += card(
                f"<small>{h(p['nodes'][q['node']]['title'])}</small>" + self.quest(k, q)
                + f'<p>План · {duration(q["minutes"])} · Записано {duration(state.get("time:" + q["id"], 0))}</p><form onsubmit="return false">'
                + field("n", "Минуты занятия")
                + self.button("Записать время", lambda v: log(v, False))
                + self.button("Завершить квест", lambda v: log(v, True))
                + "</form>"
            )
        if q and state["active"]:
            html += self.link(
                "Приостановить навык", lambda: self.state(k).update(active=False)
            )
        html += self.link("Материалы  ›", lambda: self.push("materials", k))
        return html + self.link("Все квесты  ›", lambda: self.push("quests", k)) + self.syllabus(p, state)

    def materials(self, k):
        p = self.packs[k]
        html = "<h1>Материалы</h1>"
        if p["materials"]:
            html += card("<br>".join("• " + h(s) for s in p["materials"]))
        for node in p["nodes"].values():
            before = "".join(
                "<p>Сначала · " + h(p["nodes"][i]["title"]) + "</p>"
                for i in node["requires"]
            )
            html += fold(node["title"], before + "<p>" + h(node["lesson"]) + "</p>")
        return html

    def quests(self, k):
        p = self.packs[k]
        return "<h1>Квесты</h1>" + self.syllabus(p, self.state(k))

    def lesson(self, k, qid):
        q = self.packs[k]["quests"][qid]
        actual = self.state(k).get("time:" + qid, 0)
        return card(self.quest(k, q) + f"<p>План · {duration(q['minutes'])} · Записано · {duration(actual)}</p>")

    def sport(self):
        b = self.data["block"]
        html = "<h1>Спорт</h1>"
        active = b and 0 <= self.offset < length(b)
        scheduled = self.data.get("year_start")
        if scheduled:
            html += card(f"<h2>Год дома · старт {scheduled}</h2>"
                         + self.link("Посмотреть год", lambda: self.push("calendar", year(scheduled), True))
                         + self.link("Отменить запланированный старт", lambda: self.data.pop("year_start", None)))
        elif not (active and annual(b)):
            html += card(
                "<h2>Год дома</h2><p>6 блоков по 8 недель и 4 недели закрепления. Три силовых дня, два кардиодня и два дня отдыха.</p>"
                + self.button("Домашняя программа", lambda _: self.push("year_preview"))
            )
        if b:
            html += "<h2>" + h(b["title"]) + "</h2>"
            if active:
                row = row_at(b, self.offset, self.d)
                if annual(b):
                    k = stage(self.offset)
                    period = "Итоги года" if self.offset == 364 else f"Неделя {self.offset//7+1} из 52"
                    body = f"<small>{period} · День {self.offset+1} из 365</small><p>{PHASES[k][0]}</p>"
                    if self.offset < 364:
                        body += "<strong>" + intensity(self.offset//7, self.d.get("gentle"))[0] + "</strong>"
                else:
                    body = f"<p>Неделя {self.offset // 7 + 1} · День {self.offset + 1} из 56</p>"
                body += f"<h2>{h(row['title'])}</h2>"
                if annual(b):
                    if row.get("minutes"):
                        body += f"<strong>Около {row['minutes']} мин</strong>"
                    body += f"<p>{h(row['note'])}</p>"
                if not self.session:
                    if not annual(b):
                        body += "Сегодня отдых"
                elif self.d.get("sick"):
                    body += "Отменено по болезни" + self.link(
                        "Вернуть занятие", lambda: self.d.update(sick=False)
                    )
                elif self.completed:
                    body += "✓ Тренировка выполнена"
                else:
                    body += meter(self.d.get("done", 0), len(self.session), "этапов")
                    body += self.button(
                        "Продолжить тренировку" if self.d.get("done") or self.d.get("end")
                        else "Начать тренировку",
                        lambda _: self.push("session_screen"),
                    )
                    if annual(b) and not (self.d.get("done") or self.d.get("end")):
                        lite = bool(self.d.get("gentle"))
                        body += self.link("Вернуть план дня" if lite else "Лёгкий день",
                                          lambda: self.d.update(gentle=not lite))
                    if annual(b):
                        body += self.link("Упражнения на сегодня", lambda: self.push("day_sheet", row, self.day))
                    else:
                        body += fold("Упражнения на сегодня", self.plan_items(row))
                    body += fold(
                        "Отменить по болезни",
                        self.link("Подтвердить отмену",
                                  lambda: self.d.update(sick=True, end=0, rest=False)),
                    )
                html += card(body)
            html += self.link("Расписание и прогресс", lambda: self.plan_report(b))
            if annual(b) and active:
                html += self.journal(b)
                html += self.link("Как менять нагрузку", lambda: self.push("training_guide"))
        if not active and not scheduled:
            if b and not annual(b):
                html += self.link("Повторить программу", lambda: self.preview("plan", json.dumps(b)))
            html += card(
                "<h2>Отдельный блок на 8 недель</h2><p>Классический вариант с ходьбой.</p>"
                + self.button("Сила и выносливость",
                              lambda _: self.preview("plan", self.asset("demo.lrtraining")))
                + self.link("Загрузить .lrtraining", lambda: self.native("plan"))
            )
        html += self.link("Атлас упражнений", lambda: self.push("atlas"))
        for old in reversed(self.data["archives"]):
            html += self.link(old["start"]+" · "+old["title"], lambda old=old: self.plan_report(old))
        return html

    def journal(self, b):
        def log(v):
            value = v["note"].strip()
            self.d["training_note"] = label(value, 240) if value else ""
            self.response["toast"] = "Дневник сохранён"

        previous = ""
        for i in range(self.offset-7, -1, -7):
            day = self.day_at(b,i)
            text = self.data["days"].get(day, {}).get("training_note")
            if text:
                previous = f"<p>{day} · {h(text)}</p>"
                break
        return card("<h2>Дневник нагрузки</h2>"+previous
                    + self.form(field("note","Вес, повторы, усилие из 10, самочувствие",
                                      self.d.get("training_note",""),"text"),
                                "Сохранить запись",log))

    def plan_report(self, b):
        self.push("calendar" if annual(b) else "report", b)

    def training_guide(self):
        return "<h1>Нагрузка дома</h1>"+"".join(card(f"<h2>{t}</h2><p>{v}</p>") for t,v in GUIDE)

    def year_preview(self):
        def begin(start):
            self.schedule_year(start)
            self.tab("sport")

        occupied = self.d.get("done") or self.d.get("end") or self.d.get("workout")
        first = self.day_at(year(self.day), int(bool(occupied)))
        target = max(first, "2027-01-01")
        html = "<h1>Год дома</h1>"
        body = ("<p>Собственный вес, рюкзак, бутылки с водой, стена и устойчивый стул. Турник по желанию.</p>"
                "<p>Разминка перед каждым занятием. Растяжка после него до мягкого натяжения. При боли остановись.</p>")
        b = self.data["block"]
        if b and self.offset < length(b):
            body += "<p>Со старта годовой программы прежний блок уйдёт в архив. Записи сохранятся.</p>"
        if occupied:
            body += "<p>Сегодня уже есть тренировка. Ближайший старт завтра.</p>"
        body += self.link("Как менять нагрузку", lambda: self.push("training_guide"))
        body += self.link("Посмотреть год", lambda: self.push("calendar", year(target), True))
        if first < target:
            body += self.button("Старт 1 января 2027", lambda _: begin(target))
        body += self.button("Начать завтра" if occupied else "Начать сегодня", lambda _: begin(first))
        html += card(body)
        for i, t in enumerate(WEEK):
            html += f"<p>День {i+1} · {t}</p>"
        return html

    def calendar(self, b, preview=False):
        html = "<h1>Год дома</h1>"
        html += f"<p>{b['start']} — {self.day_at(b,364)} · 260 занятий</p>"
        html += "<p>Входная → средняя → тяжёлая → разгрузка.</p><p>В каждом блоке недели 4 и 8 облегчённые. В финале разгрузка на неделе 52. День 365 — отдых и итоги.</p>"
        for k, (title, desc) in enumerate(PHASES):
            i = k*56
            end = 365 if k == 6 else i+56
            caption = f"Блок {k+1} · 8 недель" if k < 6 else "Финал · 4 недели и итоги"
            if not preview and self.day_at(b,i) <= self.day <= self.day_at(b,end-1):
                caption = "Сейчас · "+caption
            body = f"<small>{caption}</small><h2>{title}</h2><p>{self.day_at(b,i)} — {self.day_at(b,end-1)}</p><p>{desc}</p>"
            body += self.wave(k)
            if not preview:
                count = sum(bool(self.data["days"].get(self.day_at(b,j),{}).get("workout"))
                            for j in range(i,end))
                body += meter(count, 20 if k==6 else 40, "занятий")
            html += card(body+self.link(f"Недели {i//7+1}–{end//7}  ›",
                                       lambda k=k: self.push("report", b, preview, k)))
        return html

    def preview_plan(self):
        b = self.pending

        def confirm(v):
            self.start(b)
            self.tab("sport")

        count = sum(bool(d["items"]) for d in b["days"])
        return card(
            f"<h2>{h(b['title'])}</h2><p>8 недель · {count} занятий. День 1 — сегодня. Выбор на 56 дней.</p><p>Для встроенного плана нужны турник, резинка, стул и устойчивые упоры. Оставляй 2–3 повтора в запасе. При боли остановись.</p>"
            + self.link(
                "Состав программы",
                lambda: self.push("report", dict(b, start=self.day), True),
            )
            + self.button("Начать блок", confirm)
        )

    def exercise(self, key):
        _, muscles, cue, option = MOVES[key]
        return (f"<h1>{h(key)}</h1>" + card(movement(key) + muscle_map(key)
                + f"<h3>{h(muscles)}</h3><p>{h(cue)}</p><strong>Как адаптировать</strong><p>{h(option)}</p>")
                + self.button("К плану", lambda _: self.back()))

    def atlas(self):
        return ("<h1>Атлас упражнений</h1><p>Зелёным выделены основные мышцы. Схемы условные.</p>"
                + "".join(self.link(k, lambda k=k: self.push("exercise", k)) for k in MOVES))

    def plan_items(self, row, detailed=False):
        html = ""
        for x in row["items"]:
            if not detailed:
                html += f"<p>{h(x['name'])}<br>{x['sets']} × {self.goal(x)} · отдых {x['rest']} с</p>"
                continue
            key = key_for(x["name"])
            dose = f"{x['sets']} × {self.goal(x)}"
            if x["rest"]:
                dose += f" · отдых {x['rest']} с"
            if "чередуй" in x["name"]:
                dose += f" · по {x['sets']//2} на сторону"
            html += (f"<h3>{h(x['name'])}</h3><strong>{dose}</strong><p>{h(MOVES[key][1])}</p>"
                     + self.link("Техника и мышцы  ›", lambda key=key: self.push("exercise",key)))
        return html

    def day_sheet(self, row, day):
        return f"<h1>{h(row['title'])}</h1><p>{day} · {h(row['note'])}</p>" + card(self.plan_items(row,True))

    def wave(self, phase):
        bars = ""
        for w in range(phase*8, min(52, (phase+1)*8)):
            name, rating, _ = intensity(w)
            color = {5:"#4c9395",6:"#26865a",7:"#b58030",8:"#bf552a"}[rating]
            bars += (f'<div style="flex:1;text-align:center"><div style="background:{color};'
                     f'height:{(rating-3)*10}px;border-radius:5px"></div><small>{w+1}</small></div>')
        return '<div style="display:flex;align-items:flex-end;gap:5px" aria-label="Нагрузка по неделям">'+bars+"</div>"

    def goal(self, item):
        if "reps" in item:
            return f"{item['reps']} повт."
        n = item["seconds"]
        return f"{n // 60} мин." if not n % 60 else f"{n} сек."

    def report(self, b, preview=False, phase=0):
        html = ""
        counts = dict.fromkeys(
            ["Выполнено", "Частично", "Пропущено", "По болезни", "Отдых"], 0
        )
        first = phase * 56
        last = min(length(b), first+56) if phase < 6 else length(b)
        for i in range(first, last):
            if i == 364:
                html += "<h2>День 365</h2>"
            elif not i % 7:
                if annual(b):
                    level, effort, spare = intensity(i//7)
                    html += card(f"<h2>Неделя {1+i//7} · {level}</h2>"
                                 f"<strong>Силовая · до {effort}/10 · запас {spare}</strong>"
                                 f"<p>{description(i//7)}</p>")
                else:
                    html += f"<h2>Неделя {1+i//7}{' · Разгрузка' if i == 49 else ''}</h2>"
            day = self.day_at(b, i)
            d = {} if preview else self.data["days"].get(day, {})
            row = row_at(b, i, d)
            n = d.get("done", 0)
            total = len(steps(row))
            status = ""
            if not total:
                status = "Отдых"
            elif d.get("sick"):
                status = "По болезни"
            elif n == total:
                status = "Выполнено"
            elif day < self.day:
                status = "Частично" if n else "Пропущено"
            if status:
                counts[status] += 1
            info = f"<p>{h(row.get('note',''))}</p>" if annual(b) else ""
            if annual(b) and row.get("minutes"):
                info = f"<strong>Около {row['minutes']} мин</strong>" + info
            if d.get("training_note"):
                info += f"<p>Дневник · {h(d['training_note'])}</p>"
            mark = f" {n}/{total}" if total and not preview else ""
            if annual(b):
                info += self.link("Открыть упражнения", lambda r=row, day=day: self.push("day_sheet", r, day)) if total else ""
            else:
                info += self.plan_items(row)
            html += fold(f"{day} · {row['title']} · {status}{mark}", info)
        full = counts["Выполнено"]
        if not preview:
            html = (
                card(
                    "<br>".join(f"{k} · {v}" for k, v in counts.items())
                    + f"<p>+{full * 30} XP · +{full * 50} золота</p>"
                )
                + html
            )
        title = PHASES[phase][0] if annual(b) else b["title"]
        return "<h1>" + h(title) + "</h1>" + html

    def session_screen(self):
        i = self.d.get("done", 0)
        row = row_at(self.data["block"], self.offset, self.d)
        item = self.session[i]
        end = self.d.get("end", 0)
        rest = self.d.get("rest")

        def step(action):
            self.workout(action, i)
            if action == "expired":
                self.native("ring")
            if self.completed:
                self.back()

        html = meter(i, len(self.session), "этапов")
        title, _, detail = item["name"].partition("·")
        if annual(self.data["block"]):
            html += f"<p>{h(row['note'])}</p>"
        html += f'<section class="hero"><h2>{"Отдых" if rest else h(title)}</h2><p>{h("Далее · " + item["name"] if rest else detail)}</p>Подход {item["ordinal"]} из {item["sets"]} · {self.goal(item)}<br>'
        if item.get("chain") and annual(self.data["block"]):
            html += "<p>Темп сменится автоматически по сигналу.</p>"
        if end > 0:
            html += f"<time></time><script>timer({end},{self.register(lambda _: step('expired'))})</script></section>"
            html += self.button(
                "Закончить отдых" if rest else "Сбросить таймер подхода",
                lambda _: step("reset"),
            )
        elif not end and "seconds" in item:
            html += "</section>" + self.button(
                "Запустить таймер подхода", lambda _: step("timer")
            )
        else:
            html += "</section>" + self.button(
                "Подход выполнен", lambda _: step("done")
            )
        if annual(self.data["block"]):
            key = key_for(item["name"])
            _, muscles, cue, option = MOVES[key]
            html += fold("Техника и мышцы", movement(key)+muscle_map(key)+f"<h3>{muscles}</h3><p>{cue}</p><p>{option}</p>")
        return (
            html
            + self.link("Выйти и продолжить позже", self.back)
            + fold("Сегодня по плану", self.plan_items(row))
        )
