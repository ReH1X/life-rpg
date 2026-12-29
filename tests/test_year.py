import json
import unittest
import xml.etree.ElementTree as ET
from datetime import date, timedelta, datetime
from annual import annual, intensity, length, load, prescription, year
from atlas import MOVES, key_for, muscle_map, movement
from rules import MSK, steps, training
from test_python import Host, App, asset


class YearTest(unittest.TestCase):
    def setUp(self):
        self.a = App(":memory:", Host())
        self.a.data["name"] = "Test"
        self.day(0)

    def tearDown(self):
        self.a.close()

    def day(self, offset):
        instant = datetime(2027, 1, 1, tzinfo=MSK)+timedelta(days=offset)
        self.a.clock = lambda: instant.timestamp()
        self.a.rollover()

    def test_calendar(self):
        days = [prescription(d) for d in range(365)]
        self.assertEqual(sum(bool(d["items"]) for d in days), 260)
        self.assertFalse(days[-1]["items"])
        for w in range(52):
            self.assertEqual(sum(bool(d["items"]) for d in days[7*w:7*w+7]),5)
            self.assertEqual(load(w)["easy"], w%4==3)
            p = load(w)
            if w%4==3:
                self.assertEqual(p["intervals"][0],0)
                self.assertEqual(intensity(w)[2],4)
            if w < 48 and w%4==2:
                self.assertEqual(intensity(w),("Тяжёлая",8,2))
                self.assertGreater(p["sets"]*p["reps"],load(w+1)["sets"]*load(w+1)["reps"])
            self.assertEqual(load(w,True)["intervals"][0],0)
        for i in range(6):
            training(json.dumps(dict(version=1, title="План",days=days[56*i:56*i+56])))
        found = {key_for(x["name"]) for d in days for x in d["items"]}
        self.assertEqual(found, set(MOVES))
        for k in found:
            ET.fromstring(muscle_map(k))
            if movement(k):
                ET.fromstring(movement(k))
        for i,d in enumerate(days):
            self.assertLessEqual(d.get("minutes",0),75)
            self.assertLessEqual(len(steps(prescription(i,True))),len(steps(d)))

    def test_rollover_and_legacy(self):
        a = self.a
        self.day(-3)
        a.start(training(asset("demo.lrtraining")))
        a.schedule_year("2027-01-01")
        self.assertFalse(annual(a.data["block"]))
        self.day(0)
        self.assertEqual(length(a.data["archives"][0]),3)
        self.assertTrue(annual(a.data["block"]))
        self.assertEqual(len(a.session),len(steps(prescription(0))))
        for i in [55,56,111,112,167,168,223,224,279,280,335,336,363,364]:
            self.day(i)
            self.assertEqual(a.offset, i)
            self.assertEqual(bool(a.session),bool(prescription(i)["items"]))
            self.assertTrue(a.d.get("gentle"))
            self.assertIn("Спорт",a.sport())
        self.day(365)
        self.assertEqual(a.session,[])
        a.start(training(asset("demo.lrtraining")))
        self.assertEqual(length(a.data["archives"][1]),365)

    def test_chain_and_reward(self):
        a = self.a
        a.schedule_year(a.day)
        self.day(46*7+5)
        a.d["gentle"] = False
        session = a.session
        changes = 0
        for i,item in enumerate(session):
            self.assertEqual(a.d.get("done",0),i)
            if a.d.get("rest"):
                a.workout("reset",i)
            if not a.d.get("end"):
                a.workout("timer",i)
            a.d["end"] = 1
            a.workout("expired",i)
            if item.get("chain"):
                changes += 1
                self.assertGreater(a.d["end"],0)
            else:
                a.workout("done",i)
        self.assertEqual(changes,17)
        self.assertTrue(a.completed)
        self.assertEqual(a.rewards().count("Тренировка"),1)
        self.assertFalse(a.d["strength"])

    def test_ui(self):
        a = self.a
        a.schedule_year(a.day)
        self.assertIn("Входная",a.sport())
        self.assertIn("Присед к стулу",a.day_sheet(prescription(0),a.day))
        for k in MOVES:
            self.assertIn('class="atlas"',a.exercise(k))
        for k in range(7):
            self.assertIn("Неделя",a.report(a.data["block"],False,k))
        self.assertIn("Тяжёлая",a.report(a.data["block"]))
        self.assertIn("2027-12-31",a.report(a.data["block"],True,6))
