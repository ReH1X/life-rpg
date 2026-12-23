"""Optional smoke test with Chromium and Playwright installed."""

import os
from playwright.sync_api import sync_playwright
from test_python import App, Host, json

with sync_playwright() as pw:
    browser = pw.chromium.launch(
        args=["--disable-gpu", "--single-process", "--no-zygote"],
        executable_path=os.getenv("CHROMIUM"),
    )
    a = App(":memory:", Host())
    page = browser.new_page(viewport={"width": 360, "height": 760})
    page.set_default_timeout(10000)
    events = []

    def on_dialog(dialog):
        events.append(dialog.message)
        dialog.accept()

    page.on("dialog", on_dialog)

    def render(result):
        data = json.loads(result)
        assert "html" in data, data
        page.set_content(data["html"])
        assert page.evaluate("document.body.scrollWidth <= innerWidth")

    def click(text):
        page.get_by_role("button", name=text, exact=True).first.click()
        render(a.dispatch("event", events.pop()))

    render(a.dispatch("open"))
    page.fill("[name=name]", "Тест")
    click("Открыть задания на сегодня")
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
    a.close()
    browser.close()
    print("Mobile browser checks passed")
