"""Optional smoke test with Chromium and Playwright installed."""

import os
from playwright.sync_api import sync_playwright
from test_python import App, Host, MAIN, json

with sync_playwright() as pw:
    browser = pw.chromium.launch(
        args=["--disable-gpu", "--disable-software-rasterizer"],
        executable_path=os.getenv("CHROMIUM"),
    )
    a = App(":memory:", Host())
    page = browser.new_page(viewport={"width": 360, "height": 760})
    page.set_default_timeout(10000)
    errors = []
    page.on("pageerror", lambda exc: errors.append(str(exc)))
    page.on(
        "console", lambda msg: errors.append(msg.text) if msg.type == "error" else None
    )
    page.context.set_offline(True)
    page.add_init_script("""
        window.Life = {
            read: () => window.name,
            submit: msg => window.lastEvent = msg
        };
    """)
    entry = (MAIN / "assets/index.html").as_uri()
    page.goto(entry)

    def render(result):
        data = json.loads(result)
        assert "html" in data, data
        page.evaluate("s => { window.name=s; }", data["html"])
        page.goto(entry)
        assert page.url == entry
        assert page.locator("main").count() == 1
        assert page.evaluate("document.body.scrollWidth <= innerWidth")
        assert not errors, errors

    def click(text):
        page.get_by_role("button", name=text, exact=True).first.click()
        event = page.evaluate("window.lastEvent")
        assert event, text
        render(a.dispatch("event", event))

    render(a.dispatch("open"))
    page.fill("[name=name]", "Тест")
    click("Открыть задания на сегодня")
    page.evaluate("window.showUsage(-1,false)")
    assert "Разреши доступ" in page.inner_text("#usageText")
    click("Лимит и бонусы  ›")
    for value, expected in [(175,"осталось 0 ч 5 мин"), (180,"лимит исчерпан"),
                            (195,"сверх лимита 0 ч 15 мин")]:
        page.evaluate("n => window.showUsage(n,true)", value)
        assert expected in page.inner_text("#usageText")
    assert "включены" in page.inner_text("#alertState")
    click("‹ Назад")
    page.locator("summary").first.click()
    page.fill("[name=title]", "Книга")
    page.locator("[name=n]").first.fill("30")
    click("Записать минуты")
    assert a.reading == 30
    for name in [
        "Профиль",
        "Характеристики ›",
        "Спорт",
        "Сила и выносливость",
        "Начать блок",
        "Начать тренировку",
        "Навыки",
        "Шахматы",
        "Добавить навык",
        "Начать курс",
        "Все квесты ›",
        "Питание",
    ]:
        click(name)
    assert page.locator("img").count() == 12
    page.evaluate(
        "Promise.all(Array.from(document.images, i=>{i.loading='eager';return i.decode()}))"
    )
    assert not errors, errors
    click("Задания")
    assert a.reading == 30
    click("Навыки")
    click("Программирование")
    assert "План · 500 ч" in page.inner_text("main")
    page.locator("summary").first.click()
    assert "конвертер единиц" in page.inner_text("main")
    click("Добавить навык")
    click("Начать курс")
    page.fill("[name=n]", "75")
    click("Записать время")
    assert "Записано · 1 ч 15 мин" in page.inner_text("main")
    page.locator("summary").first.click()
    page.locator("details button").first.click()
    render(a.dispatch("event", page.evaluate("window.lastEvent")))
    assert "План · 20 ч" in page.inner_text("main")
    click("Спорт")
    click("Домашняя программа")
    click("Посмотреть год")
    click("Недели 1–8  ›")
    assert "Неделя 3 · Тяжёлая" in page.inner_text("main")
    page.locator("summary").first.click()
    page.get_by_text("Открыть упражнения", exact=True).first.click()
    render(a.dispatch("event", page.evaluate("window.lastEvent")))
    page.get_by_text("Техника и мышцы  ›", exact=True).nth(3).click()
    render(a.dispatch("event", page.evaluate("window.lastEvent")))
    assert page.locator("svg.atlas").count() == 1
    assert "Квадрицепсы" in page.inner_text("main")
    click("Спорт")
    click("Домашняя программа")
    click("Начать сегодня")
    click("Лёгкий день")
    click("Вернуть план дня")
    click("Начать тренировку")
    click("Запустить таймер подхода")
    assert page.locator("time").count() == 1
    a.close()
    browser.close()
    print("Mobile browser checks passed")
