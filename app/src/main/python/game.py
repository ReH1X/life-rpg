import json
import sqlite3
import time
from datetime import date, datetime, timedelta

from annual import annual, length, row_at, year
from rules import (
    BOOK,
    CHESS,
    DEFAULTS,
    MSK,
    cadence,
    check,
    label,
    level,
    number,
    steps,
    streak,
    upcoming,
    version,
)


class Game:
    def __init__(self, path, clock=time.time):
        self.clock = clock
        self.db = sqlite3.connect(path)
        self.db.execute(
            "CREATE TABLE IF NOT EXISTS game (slot TEXT PRIMARY KEY, data TEXT NOT NULL)"
        )
        self.restore()
        self.rollover()

    def restore(self):
        row = self.db.execute("SELECT data FROM game WHERE slot='profile'").fetchone()
        self.data = (
            json.loads(row[0])
            if row
            else dict(
                name="",
                theme=0,
                days={},
                pins=[],
                courses={},
                archives=[],
                block=None,
                food=DEFAULTS.copy(),
                connected=False,
            )
        )
        self.packs = dict(
            (key, json.loads(value))
            for key, value in self.db.execute(
                "SELECT slot,data FROM game WHERE slot!='profile'"
            )
        )

    def game_date(self):
        return datetime.fromtimestamp(self.clock(), MSK).date().isoformat()

    def rollover(self):
        self.day = self.game_date()
        days = self.data["days"]
        if self.day not in days:
            prev = days.get(max((x for x in days if x < self.day), default=""), {})
            days[self.day] = dict(
                books={},
                goals=prev.get("goals", [30, 15000]).copy(),
                meals=[],
                steps=0,
                source="",
                complete=False,
            )
        self.d = days[self.day]
        start = self.data.get("year_start")
        if start and self.day >= start:
            self.activate_year(start)
        b = self.data["block"]
        if annual(b) and 7 <= self.offset < length(b) and "gentle" not in self.d:
            # First visit after a gap: avoid jumping straight into sharp intervals.
            self.d["gentle"] = not any(
                days.get(self.day_at(b, self.offset-i), {}).get("workout")
                for i in range(1,8)
            ) and not (self.d.get("done") or self.d.get("end"))

    @property
    def screen_base(self):
        return self.data.get("screen_base", 180)

    def rewards(self):
        read, walk = self.d["goals"]
        earned = []
        if self.reading >= read:
            earned.append("Чтение")
        if self.walk >= walk:
            earned.append("Шаги")
        if self.d.get("workout"):
            earned.append("Тренировка")
        return earned + list(self.d.get("screen_skills", {}).values())

    def save(self):
        # Keep credit when a completed course disappears or is unpinned.
        for k in self.data["pins"]:
            state = self.state(k)
            if state["active"] and state.get("day:" + self.day, 0) >= 60:
                self.d.setdefault("screen_skills", {})[k] = self.packs[k]["title"]
        self.d["complete"] = (
            self.reading >= self.d["goals"][0]
            and self.walk >= self.d["goals"][1]
            and (not self.session or self.d.get("sick") or self.completed)
            and all(self.state(k).get("day:" + self.day, 0) >= 60 for k in self.daily())
        )
        with self.db:
            self.db.execute(
                "REPLACE INTO game VALUES('profile',?)",
                (json.dumps(self.data, ensure_ascii=False),),
            )

    def day_at(self, b, i):
        return (date.fromisoformat(b["start"]) + timedelta(days=i)).isoformat()

    @property
    def reading(self):
        return sum(self.d["books"].values())

    @property
    def offset(self):
        b = self.data["block"]
        return (
            (date.fromisoformat(self.day) - date.fromisoformat(b["start"])).days
            if b
            else -1
        )

    @property
    def session(self):
        if not self.data["block"] or not 0 <= self.offset < length(self.data["block"]):
            return []
        return steps(row_at(self.data["block"], self.offset, self.d))

    @property
    def completed(self):
        return bool(self.session) and self.d.get("done", 0) == len(self.session)

    @property
    def walk(self):
        if self.d["source"] or self.data["connected"] or not self.completed:
            return self.d["steps"]
        return (
            sum(x.get("seconds", 0) * cadence(x["name"]) for x in self.session) + 30
        ) // 60

    def book(self, title, minutes, existing=False):
        title = label(title)
        books = self.d["books"]
        n = number(minutes, 1440, 0 if existing else 1)
        if not existing:
            check(
                title.casefold() not in map(str.casefold, books),
                "Эта книга уже записана",
            )
        check(
            self.reading - books.get(title, 0) + n <= 1440,
            "За сутки доступно 1440 минут",
        )
        if n:
            books[title] = n
        else:
            books.pop(title, None)

    def set_steps(self, total, source):
        self.d.update(steps=number(total), source=source)

    def install(self, pack):
        k = pack["id"]
        check(k != "profile")
        check(
            k not in self.packs
            or version(pack["version"]) > version(self.packs[k]["version"]),
            "Эта или более новая версия уже установлена",
        )
        self.db.execute(
            "REPLACE INTO game VALUES(?,?)", (k, json.dumps(pack, ensure_ascii=False))
        )
        self.packs[k] = pack
        self.data["courses"].setdefault(k, {"active": False})

    def state(self, k):
        return self.data["courses"][k]

    def next(self, k):
        return upcoming(self.packs[k], self.state(k))

    def daily(self):
        return [
            k for k in self.data["pins"] if self.state(k)["active"] and self.next(k)
        ]

    def practice(self, k, qid, minutes, done):
        state = self.state(k)
        q = self.next(k)
        check(state["active"] and q and qid == q["id"], "Занятие уже изменилось")
        day = "day:" + self.day
        n = number(minutes or "0", 1440 - state.get(day, 0), 0 if done else 1)
        for key in (day, "time:" + qid):
            state[key] = state.get(key, 0) + n
        if done:
            state["done:" + qid] = True

    def activate_year(self, start):
        old = self.data["block"]
        if old and old["start"] < start:
            self.data["archives"].append(dict(old, until=start))
        self.data["block"] = year(start)
        self.data.pop("year_start", None)

    def schedule_year(self, start):
        check(start >= self.day)
        old = self.data["block"]
        check(not annual(old) or self.offset >= length(old))
        if start == self.day:
            check(not (self.d.get("done") or self.d.get("end") or self.d.get("workout")),
                  "Сегодня уже есть тренировка. Начни завтра.")
            self.d.pop("sick", None)
            self.activate_year(start)
        else:
            self.data["year_start"] = start

    def start(self, plan):
        old = self.data["block"]
        if old:
            check(self.offset >= length(old), "Сначала заверши текущий блок")
            self.data["archives"].append(old)
        self.data["block"] = dict(plan, start=self.day)

    def workout(self, action, index):
        d = self.d
        check(
            not d.get("sick")
            and index == d.get("done", 0)
            and index < len(self.session)
        )
        item = self.session[index]
        now = int(self.clock() * 1000)
        end = d.get("end", 0)
        if action == "timer":
            check(not end and item.get("seconds"))
            d.update(end=now + 1000 * item["seconds"], rest=False)
        elif action == "reset":
            d.update(end=0, rest=False)
        elif action == "expired":
            check(0 < end <= now)
            if (not d["rest"] and annual(self.data["block"]) and item.get("chain")
                    and index+1 < len(self.session)):
                next_time = self.session[index+1]["seconds"]
                d.update(done=index+1, end=now+next_time*1000, rest=False)
            else:
                d.update(end=0 if d["rest"] else -1, rest=False)
        elif action == "done":
            check(end == (-1 if "seconds" in item else 0))
            rest = item["rest"] if index + 1 < len(self.session) else 0
            d.update(
                done=index + 1, end=now + 1000 * rest if rest else 0, rest=bool(rest)
            )
            if self.completed:
                d["workout"] = True
                d["strength"] = any("reps" in s for s in self.session)
                if not d["source"] and not self.data["connected"]:
                    d.update(steps=self.walk, source="estimate")

    def stats(self):
        xp = gold = reading = walking = both = minutes = walk = workouts = strength = 0
        hits = []
        for key, d in self.data["days"].items():
            if key > self.day:
                continue
            n = sum(d["books"].values())
            w = d["steps"]
            minutes += n
            walk += w
            xp += n + w // 250
            gold += n * 2 + w // 125
            read = n >= d["goals"][0]
            moved = w >= d["goals"][1]
            reading += read
            walking += moved
            both += read and moved
            workouts += d.get("workout", False)
            strength += d.get("strength", False)
            if d["complete"]:
                hits.append(key)
        counts = {
            k: sum(bool(self.state(k).get("done:" + i)) for i in p["quests"])
            for k, p in self.packs.items()
        }
        quests = sum(counts.values())
        books = counts.get(BOOK, 0)
        traits = [
            strength * 2,
            walking + workouts,
            counts.get(CHESS, 0),
            reading,
            reading + quests,
            books * 2,
            books + strength,
            both + workouts + quests,
        ]
        return dict(
            level=level(xp + workouts * 30),
            gold=gold + workouts * 50,
            streak=streak(hits, self.day),
            traits=[min(100, v) for v in traits],
            minutes=minutes,
            steps=walk,
            workouts=workouts,
        )
