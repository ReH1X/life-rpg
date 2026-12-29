"""Home programme v1. Keep the prescription deterministic for archived days."""
from datetime import date

PHASES = (
    ("Техника и база", "Привыкни к пяти занятиям. Начни без груза и с высокой опорой. Первые четыре недели без ускорений."),
    ("Мышцы и опора", "Увеличь объём базовых упражнений. Добавляй вес только после двух уверенных занятий."),
    ("Сила и контроль", "Меньше повторений, больше отдыха. Можно добавить небольшой груз или усложнить один вариант движения."),
    ("Силовая выносливость", "Уменьши груз. В круговой работе сохраняй одинаковую технику от первого до последнего круга."),
    ("Работа на высокой интенсивности", "Один интервальный день. Разгоняйся за счёт частоты шага. Силовую нагрузку удерживай."),
    ("Сила и выносливость", "Сохрани силовые показатели и удлини быстрые отрезки. В конце сравни результаты с началом года."),
    ("Закрепление", "Четыре недели. Убавь объём, повтори знакомые движения и подведи итоги без попыток на максимум."),
)
GUIDE = (
    ("Волны нагрузки", "Недели 1 и 5 — входные, 2 и 6 — средние, 3 и 7 — тяжёлые, 4 и 8 — разгрузка. На входной снизь груз или упрости вариант. В финальные четыре недели тяжёлых тренировок нет."),
    ("Как выбрать нагрузку", "Начни с собственного веса. Оставляй 2 чистых повтора на тяжёлой неделе, 3 на средней и 4 на входной или разгрузочной. Цифры на экране — ориентир. Если техника ухудшается, остановись раньше. Отдых можно продлить."),
    ("Когда усложнять", "Если два занятия подряд прошли с запасом и без боли, добавь один повтор ИЛИ минимальный груз в плотно закрытый рюкзак. При росте числа подходов вес оставь прежним. Не гонись за календарём."),
    ("Отягощение дома", "Для приседаний прижми закрытый рюкзак к груди. В тяге проверь швы и ручку. Для моста можно положить лёгкий рюкзак на таз и придерживать. Если груза нет, добавь паузу в безопасной точке. Для ходьбы и интервалов сними рюкзак."),
    ("Круг и растяжка", "В круге выполняй по одному подходу каждого упражнения. Между кругами отдохни дольше. После заминки растягивайся до мягкого натяжения, без рывков. В парных упражнениях повтори заданное число раз с каждой стороны."),
    ("Турник и кисть", "Подтягивания только на надёжной перекладине, без рывков. Вместо них — тяга рюкзака с опорой. Держи кисть прямо. Для отжиманий используй неподвижные рукоятки. Альтернатива — жим лёгких бутылок лёжа с нейтральным хватом."),
    ("Спина и восстановление", "Используй устойчивую опору, двигайся в комфортной амплитуде. При боли, онемении или слабости прерви занятие и обратись за медицинской оценкой. После перерыва выбери лёгкий день. Пропущенные тренировки не складывай."),
    ("Как оценивать темп", "Шкала усилия от 0 до 10. Умеренный темп — 4–5, можно говорить фразами. Быстрый — 6–8, остаётся несколько слов. Не работай на пределе. Если дыхание не восстановилось, пропусти ускорение и продолжай спокойно."),
    ("Оценка времени", "Длительность примерная. Учтены таймеры, паузы и примерно 4 секунды на повтор. На смену упражнений и дополнительный отдых может уйти больше времени."),
    ("Контроль прогресса", "В первую и каждую восьмую неделю сравни первый подход тяги и отжиманий при том же запасе, усилие за первые 10 минут одинакового шага и расстояние от носка до стены при касании коленом без отрыва пятки. Записывай условия и результат."),
)
WEEK = ("Ноги и жим", "Ровный темп", "Тяга и устойчивость", "Отдых",
        "Силовой круг", "Кардио", "Отдых")
# Main lifts: pairs of working sets and target reps. Waves 1–3, 5–7.
STRENGTH = (
    ((2, 6), (2, 7), (2, 8), (2, 8), (2, 9), (2, 10)),
    ((2, 10), (3, 7), (3, 8), (3, 8), (3, 9), (3, 10)),
    ((3, 6), (3, 7), (3, 8), (3, 7), (3, 8), (3, 9)),
    ((3, 9), (3, 10), (3, 11), (3, 10), (3, 11), (3, 12)),
    ((3, 9), (3, 9), (3, 10), (3, 9), (3, 10), (3, 10)),
    ((3, 8), (3, 9), (3, 10), (3, 9), (3, 10), (3, 11)),
    ((2, 8), (2, 9), (2, 10)),
)
# Explicit work/recovery pairs avoid counting recovery as another fast interval.
INTERVALS = (
    ((0,0,0), (0,0,0), (0,0,0), (4,20,100), (5,20,100), (6,20,100)),
    ((5,25,95), (6,25,95), (6,30,90), (6,30,90), (7,30,90), (8,30,90)),
    ((6,35,85), (7,35,85), (8,35,85), (7,40,80), (8,40,80), (8,45,75)),
    ((7,45,75), (8,45,75), (9,45,75), (8,50,80), (9,50,80), (10,50,80)),
    ((8,60,90), (9,60,90), (10,60,90), (8,75,105), (9,75,105), (10,75,105)),
    ((8,90,120), (9,90,120), (10,90,120), (8,105,120), (9,105,120), (9,120,120)),
    ((6,60,90), (7,60,90), (6,60,90)),
)


def year(start):
    return dict(annual=1, title="Дома · год тренировок", start=start)


def annual(plan):
    return bool(plan and plan.get("annual") == 1 and "days" not in plan)


def length(plan):
    size = 365 if annual(plan) else len(plan["days"])
    if "until" in plan:
        return min(size, (date.fromisoformat(plan["until"]) - date.fromisoformat(plan["start"])).days)
    return size


def stage(offset):
    return min(offset // 56, 6)


def load(week, gentle=False):
    block, local = divmod(week, 8)
    wave = local if local < 3 else local - 1
    easy = gentle or local in (3, 7)
    if easy:
        return dict(easy=True, sets=1 if block==0 or gentle else 2, reps=6,
                    steady=18 if gentle else 20+min(block,4)*2, rounds=1 if gentle or not block else 2,
                    circuit=5, intervals=(0,0,0), pull=2)
    sets, reps = STRENGTH[block][wave]
    steady = (22,30,34,37,39,40,30)[block] + (0,2,4,4,6,8)[wave]
    return dict(easy=False, sets=sets, reps=reps, steady=steady,
                rounds=(2,2,2,3,3,3,2)[block],
                circuit=(5,7,8,7,8,9,6)[block] + (0,1,2,1,2,3)[wave],
                intervals=INTERVALS[block][wave],
                pull=(3,3,4,4,4,5,3)[block] + (wave >= 2) + (wave == 5))


def timed(name, seconds, sets=1, rest=0):
    return dict(name=name, sets=sets, seconds=seconds, rest=rest)


def reps(name, count, sets, rest):
    return dict(name=name, sets=sets, reps=count, rest=rest)


def mobility(extended=False):
    stretches = [
        "Икры у стены · пятка на полу",
        "Передняя поверхность бедра · короткий выпад с опорой, таз ровно",
        "Грудные мышцы · предплечье на стене, мягкий поворот",
    ]
    if extended:
        stretches += ["Задняя поверхность бедра · лёжа, подтяни бедро и слегка разогни колено",
                      "Ягодицы лёжа · голень на другом бедре, поясница расслаблена",
                      "Плечи · мягко притяни руку поперёк груди"]
    return [timed(s + ", чередуй стороны", 30, 4 if extended else 2, 5)
            for s in stretches]


PRESS = "Отжимания на упорах · кисть прямая, замена — жим бутылок лёжа"
ROW = "Тяга рюкзака с опорой · каждой рукой, локоть к тазу, спина ровная"
SQUAT = "Присед к стулу · стул у стены, стопы на полу, опускайся 2–3 с"
BRIDGE = "Ягодичный мост · пауза 1 с вверху, без прогиба в пояснице"
CALF = "Подъём на носки у опоры · плавно вниз за 3 с, без пружины"
PULL = "Подтягивания · без раскачки, замена — тяга рюкзака с опорой каждой рукой"


def strength(day, block, p):
    s, n = p["sets"], p["reps"]
    rest = 135 if block == 2 and not p["easy"] else 100
    accessory = min(s, 2)
    hold = 15 if p["easy"] else (20, 25, 30, 30, 35, 40, 20)[block]
    if day == 0:
        return [
            reps(SQUAT, n, s, rest),
            reps(PRESS, n, s, rest),
            reps(ROW, n, s, rest),
            reps(BRIDGE, n+2, s, 75),
            reps(CALF, n+2, accessory, 60),
            timed("Полуприсед у стены · неглубоко, дыши ровно, колени по линии стоп", hold, accessory, 60),
            reps("Опускание пятки лёжа · поочерёдно, на каждую сторону", 6, accessory, 45),
            timed("Боковая планка на предплечье · с колен, чередуй стороны", 15 if p["easy"] else 20+min(block,4)*5, 2, 30),
        ]
    if day == 2:
        return [
            reps(PULL, p["pull"], s, max(rest,120)),
            reps("Присед в разножке · держись за опору, повторы на каждую ногу", max(5,n-2), s, rest),
            reps("Жим бутылок лёжа · ладони друг к другу, опускай плавно", n+2, s, 90),
            reps("Мост с упором на пятки · таз поднимай без прогиба", n, s, 75),
            reps("Разведение рук с лёгкими бутылками · до уровня плеч", n, accessory, 60),
            timed("Удержание на носках · опора у стены, держи пятки чуть выше пола", hold, accessory, 45),
            reps("Подъём на носки сидя · рюкзак на бёдрах, медленно вниз", n+3, accessory, 60),
            timed("Баланс на одной ноге · рядом со стеной, чередуй ноги", 30, 2*accessory, 10),
        ]
    items = []
    for i in range(p["rounds"]):
        k = p["circuit"]
        prefix = f"Круг {i+1} · "
        for name, count in [(SQUAT, k+2), (PRESS, k), (ROW, k), (BRIDGE, k+2), (CALF, k+2)]:
            items.append(reps(prefix+name, count, 1, 45 if block < 3 or p["easy"] else 35))
        items.append(timed(prefix+"Планка на предплечьях · с колен при необходимости",
                           15 if p["easy"] else 20 + min(block,4)*5,
                           rest=100 if i+1 < p["rounds"] else 30))
    return items


def prescription(offset, gentle=False):
    if not 0 <= offset < 365:
        raise IndexError(offset)
    week, day = divmod(offset, 7)
    if offset == 364:
        return dict(title="Итоги года", items=[], note="Отдых. Сравни первые записи с последним блоком и выбери следующую цель.")
    if day in (3, 6):
        return dict(title="Отдых", items=[], note="Обычные дела и сон. Не нужно отрабатывать пропущенные подходы.")
    block = stage(offset)
    p = load(week, gentle)
    title = WEEK[day]
    items = [timed("Разминка · ходьба на месте, ускоряйся постепенно", 300),
             timed("Разминка · круги плечами, мягкие полуприседы и перекаты стоп", 180)]
    _, effort, spare = intensity(week, gentle)
    note = f"Усилие до {effort}/10 · запас {spare} повтора. При боли остановись."
    if p["easy"]:
        note = "Сними дополнительный груз. " + note
    if day in (0, 2, 4):
        items.append(timed("Подготовка · разучи первые два движения в лёгком варианте", 180))
        items += strength(day, block, p)
        if day == 4:
            note += f" Кругов — {p['rounds']}. Выполняй движения по порядку."
        if day == 0 and (week == 0 or week % 8 == 7 or week == 51):
            note += " Запиши первый подход тяги и отжиманий, вариант движения и запас."
    else:
        count, work, recovery = p["intervals"]
        if day == 1 or not count:
            minutes = p["steady"] if day == 1 else max(15, p["steady"]-6)
            title = "Ровный темп и гибкость" if day == 1 else "Лёгкое кардио и подвижность"
            note = f"{minutes} мин одним темпом. {('Легко, можно разговаривать.' if p['easy'] or day == 5 else 'Усилие 4–5 из 10, можно говорить фразами.')}"
            items.append(timed("Ходьба на месте · можно шагать по комнате, без прыжков", minutes*60))
            if day == 1 and (week == 0 or week % 8 == 7 or week == 51):
                note += " Сравни усилие за первые 10 минут и подвижность голеностопа у стены."
        else:
            title = "Интервалы без прыжков"
            effort = ("5–6", "6", "6–7", "7", "7–8", "7–8", "6")[block]
            note = f"{count} раз по {work} с, между ними {recovery} с шагом. Усилие {effort}/10. Если дыхание не восстановилось, продолжай медленно."
            items.append(timed("Ходьба на месте · ровно, подготовься к ускорениям", 480))
            for i in range(count):
                items.extend([
                    dict(timed(f"Быстрый шаг на месте · {i+1}/{count}, усилие {effort}/10", work), chain=True),
                    dict(timed(f"Спокойная ходьба · {i+1}/{count}, восстанови дыхание", recovery), chain=i+1 < count),
                ])
    items.append(timed("Заминка · спокойная ходьба, замедляй шаг", 240))
    items += mobility(day in (1,5))
    # Estimate only. Reps for unilateral movements include both sides.
    seconds = sum((x["rest"] + (x["seconds"] if "seconds" in x else
                   x["reps"] * (8 if "кажд" in x["name"] else 4))) * x["sets"] for x in items)
    return dict(title=title, items=items, note=note, easy=p["easy"], minutes=round(seconds/60))


def row_at(plan, offset, record):
    if annual(plan):
        return prescription(offset, record.get("gentle", False))
    return plan["days"][offset]

# Name, perceived effort (0–10), reps in reserve. Hard means submaximal.
LIGHT = ("Разгрузка", 5, 4)
BASE = ("Входная", 6, 4)
MID = ("Средняя", 7, 3)
HARD = ("Тяжёлая", 8, 2)


def intensity(week, gentle=False):
    if gentle:
        return "Лёгкий день", 5, 4
    if week >= 48:
        return (BASE, MID, BASE, LIGHT)[week - 48]
    return (BASE, MID, HARD, LIGHT, BASE, MID, HARD, LIGHT)[week % 8]


def description(week):
    p = load(week)
    count, work, recovery = p["intervals"]
    cardio = (f"{count} × {work} с быстро / {recovery} с спокойно" if count else
              f"{max(15, p['steady']-6)} мин спокойно")
    return (f"Присед и отжимания · {p['sets']} × {p['reps']}\n"
            f"Ровный шаг · {p['steady']} мин\nЧисло кругов · {p['rounds']}\n"
            f"День 6 · {cardio}")
