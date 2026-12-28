import base64
import json
import re
import sys
import tempfile
import unittest
from pathlib import Path
from datetime import datetime

MAIN = Path(__file__).resolve().parents[1] / "app/src/main"
sys.path.insert(0, str(MAIN / "python"))
from screens import App
from courses import CATALOG, breakdown, course_pack, duration, totals
from rules import level, streak, skill, training, CHESS, BOOK, MSK


def asset(name):
    return (MAIN / "assets" / name).read_bytes()


class Host:
    def asset(self, name):
        return base64.b64encode(asset(name)).decode()

    def hasSteps(self):
        return True


class TestPort(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.path = str(Path(self.tmp.name) / "game.db")
        self.a = App(self.path, Host())
        self.page = json.loads(self.a.dispatch("open"))["html"]
        self.click("Открыть задания на сегодня", name="Игрок")

    def tearDown(self):
        self.a.close()
        self.tmp.cleanup()

    def click(self, title, **values):
        i = re.search(
            r'act\((\d+),this\)">(?:<svg[^<]*<path[^<]*</svg>)?'
            + re.escape(title)
            + "</button>",
            self.page,
        )
        self.assertIsNotNone(i, title)
        result = json.loads(self.a.dispatch("event", json.dumps([int(i[1]), values])))
        self.assertIn("html", result)
        self.page = result["html"]

    def test_focus(self):
        a = self.a
        self.assertIn("Лимит 3 ч", self.page)
        a.manual_steps(14999)
        a.book("Книга", 29)
        self.assertEqual(a.rewards(), [])
        a.manual_steps(15000)
        a.book("Книга", 30, True)
        a.install(skill(asset("chess.lrskill")))
        a.state(CHESS)["active"] = True
        a.pin(CHESS)
        q = a.next(CHESS)["id"]
        a.practice(CHESS, q, 59, False)
        a.save()
        self.assertEqual(len(a.rewards()), 2)
        a.practice(CHESS, q, 1, True)
        a.save()
        a.pin(CHESS)
        a.manual_steps(15500)
        a.book("Ещё книга", 30)
        a.save()
        self.click("Лимит и бонусы  ›")
        self.assertIn("Лимит 6 ч", self.page)
        self.click("Сохранить лимит", hours="2", minutes="15")
        self.assertIn("Лимит 5 ч 15 мин", self.page)
        a.close()
        self.a = a = App(self.path, Host())
        self.assertEqual(len(a.rewards()), 3)
        a.d["workout"] = True
        a.save()
        self.assertEqual(len(a.rewards()), 4)
        a.manual_steps(1)
        self.assertEqual(len(a.rewards()), 3)
        now = a.clock()
        a.clock = lambda: now + 86400
        a.dispatch("day")
        self.assertEqual(a.rewards(), [])
        self.assertEqual(a.screen_base, 135)

    def test_catalog(self):
        for key, hours in zip(CATALOG, [50,80,100,120,180,220,250,300,400,450,500,600], strict=True):
            pack = course_pack(key)
            groups = breakdown(pack, {})
            self.assertEqual(len(groups), 5)
            self.assertEqual(totals(groups), (hours * 60, 0))
            self.a.install(pack)
            k = pack["id"]
            self.a.state(k)["active"] = True
            for _ in range(10):
                q = self.a.next(k)
                self.a.practice(k, q["id"], 2, True)
            self.assertIsNone(self.a.next(k))
            self.assertEqual(totals(breakdown(pack, self.a.state(k))), (hours * 60, 20))

    def test_subcourses(self):
        self.click("Навыки")
        self.click("Программирование")
        self.assertIn("План · 500 ч", self.page)
        self.assertIn("Основы Python · 60 ч", self.page)
        self.click("Добавить навык")
        self.click("Начать курс")
        self.click("Записать время", n="45")
        self.click("Завершить квест", n="35")
        self.click("Записать время", n="15")
        self.assertIn("Записано · 1 ч 35 мин", self.page)
        self.assertIn("Основы Python · 60 ч · 1/2", self.page)
        self.a.close()
        self.a = App(self.path, Host())
        k = "life.study.code"
        self.assertEqual(totals(breakdown(self.a.packs[k], self.a.state(k))), (30000, 95))

    def test_minutes(self):
        pack = skill(asset("chess.lrskill"))
        groups = breakdown(pack, {})
        self.assertEqual(totals(groups), (12000, 0))
        next(iter(pack["quests"].values()))["minutes"] += 17
        self.assertEqual(duration(totals(breakdown(pack, {}))[0]), "200 ч 17 мин")
        self.assertEqual(totals(breakdown(skill(asset("bookcraft.lrskill")), {})), (1800, 0))

    def test_screens(self):
        self.click("Спорт")
        self.click("Сила и выносливость")
        self.click("Начать блок")
        self.click("Начать тренировку")
        self.click("Запустить таймер подхода")
        self.assertIn("<time>", self.page)
        self.click("Питание")
        self.click("Добавить в дневник", portion="0,5")
        self.assertEqual(self.a.d["meals"][0][3], self.a.menu[0][3] / 2)
        self.click("Профиль")
        self.click("Аметист")
        self.click("Достижения")
        self.assertIn("Без пропусков", self.page)
        self.click("Навыки")
        for title, _ in CATALOG.values():
            self.assertIn(title, self.page)
        self.click("Шахматы")
        self.click("Добавить навык")
        self.click("Начать курс")
        self.assertIn("Открыть доску", self.page)
        self.click("Закрепить на сегодня и следующие дни")
        self.click("Записать время", n="60")
        self.click("Задания")
        self.assertIn("60 / 60", self.page)

    def test_day(self):
        a = self.a
        a.d["goals"] = [30, 12000]
        a.book("Книга", 30)
        a.manual_steps("12000")
        a.save()
        self.assertEqual(a.stats()["streak"], (1, 1))
        self.assertEqual(a.stats()["level"][1], 78)
        self.assertEqual(a.stats()["gold"], 156)
        a.close()
        self.a = App(self.path, Host())
        self.assertEqual(self.a.reading, 30)
        self.assertEqual(self.a.walk, 12000)
        self.a.book("Книга", 0, True)
        self.a.save()
        self.assertEqual(self.a.stats()["streak"], (0, 0))

    def test_stale(self):
        a = self.a
        a.clock = lambda: datetime(2027, 1, 1, 23, 59, 59, tzinfo=MSK).timestamp()
        a.dispatch("resume")
        a.clock = lambda: datetime(2027, 1, 2, 0, 0, 0, tzinfo=MSK).timestamp()
        a.dispatch("event", "bad")
        self.assertEqual(a.day, "2027-01-02")
        self.assertEqual(a.walk, 0)

    def test_training(self):
        a = self.a
        plan = training(asset("demo.lrtraining"))
        self.assertEqual(sum(bool(x["items"]) for x in plan["days"]), 40)
        a.start(plan)
        self.assertEqual(len(a.session), 13)
        for i, item in enumerate(a.session):
            if a.d.get("rest"):
                a.workout("reset", i)
            if "seconds" in item:
                a.workout("timer", i)
                with self.assertRaises(ValueError):
                    a.workout("done", i)
                a.d["end"] = 1
                a.workout("expired", i)
            a.workout("done", i)
            with self.assertRaises(ValueError):
                a.workout("done", i)
        self.assertEqual(a.walk, 800)
        self.assertEqual(a.stats()["traits"][0], 2)
        a.manual_steps(12000)
        self.assertEqual(a.walk, 12000)
        a.dispatch("permission", "yes")
        a.dispatch("health", "13000", "ok")
        self.assertEqual(a.walk, 13000)
        with self.assertRaises(ValueError):
            a.manual_steps(12000)

    def test_progress(self):
        self.assertEqual(level(165110)[0], 17)
        self.assertEqual(level(165109)[0], 16)
        self.assertEqual(level(310097722)[0], 110)
        self.assertEqual(
            streak(["2026-03-01", "2026-03-02", "2026-03-04"], "2026-03-05"), (1, 2)
        )

    def test_all_quests(self):
        a = self.a
        for file, k, n in [("chess", CHESS, 200), ("bookcraft", BOOK, 30)]:
            p = skill(asset(file + ".lrskill"))
            a.install(p)
            a.state(k)["active"] = True
            a.pin(k)
            for i in range(n):
                q = a.next(k)
                self.assertTrue(a.quest(k, q))
                a.practice(k, q["id"], 0, True)
                with self.assertRaises(ValueError):
                    a.practice(k, q["id"], 0, True)
            self.assertIsNone(a.next(k))
            self.assertNotIn(k, a.daily())
        self.assertEqual(a.stats()["traits"][2], 100)
        self.assertEqual(a.stats()["traits"][5], 60)

    def test_bad_input(self):
        a = self.a
        with self.assertRaises(ValueError):
            skill(b"PK")
        with self.assertRaises(ValueError):
            training(asset("demo.lrtraining").replace(b'"sets": 1', b'"sets": 0'))
        with self.assertRaises(ValueError):
            a.book("Book", 1441)
        with self.assertRaises(ValueError):
            a.portion(a.menu[0], "-1")
        a.book("<script>", 1)
        self.assertIn("&lt;script&gt;", a.today())
