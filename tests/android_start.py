"""Install Focus on a disposable Android emulator before running this check."""

import re
import subprocess
import time
import xml.etree.ElementTree as ET


def adb(*args):
    return subprocess.check_output(["adb", *args], timeout=30).decode()


def wait_for(text):
    for _ in range(8):
        time.sleep(2)
        adb("shell", "uiautomator", "dump", "/sdcard/life-ui.xml")
        root = ET.fromstring(adb("exec-out", "cat", "/sdcard/life-ui.xml"))
        labels = []
        for node in root.iter("node"):
            label = node.get("text") or node.get("content-desc", "")
            if label:
                labels.append(label)
            if text in label or node.get("class") == text:
                print("Found", text)
                return node
        print("Visible", labels[:20])
        assert "ERR_INVALID_RESPONSE" not in str(labels)
    raise AssertionError(text)


def tap(node):
    x, y, r, b = map(int, re.findall(r"\d+", node.get("bounds")))
    print("Tap", node.get("text"), node.get("bounds"))
    adb("shell", "input", "tap", str((x + r) // 2), str((y + b) // 2))


package = "dev.liferpg.block.python.focus"
component = package + "/dev.liferpg.pilot.MainActivity"
print(adb("shell", "am", "start", "-W", "-n", component))
wait_for("Начало пути")
tap(wait_for("android.widget.EditText"))
adb("shell", "input", "text", "Tester")
if "mInputShown=true" in adb("shell", "dumpsys", "input_method"):
    adb("shell", "input", "keyevent", "BACK")
tap(wait_for("Открыть задания на сегодня"))
wait_for("Экранное время")
wait_for("Лимит 3 ч")
wait_for("Разреши доступ")
adb("shell", "input", "keyevent", "HOME")
adb("shell", "appops", "set", package, "GET_USAGE_STATS", "allow")
adb("shell", "input", "keyevent", "KEYCODE_SLEEP")
time.sleep(2)
adb("shell", "input", "keyevent", "KEYCODE_WAKEUP")
adb("shell", "wm", "dismiss-keyguard")
adb("shell", "am", "start", "-W", "-n", component)
wait_for("На экране")
tap(wait_for("Лимит и бонусы"))
wait_for("Бонусы за сегодня")
tap(wait_for("Назад"))
wait_for("Чтение")
tap(wait_for("Профиль"))
wait_for("Tester")
adb("shell", "am", "force-stop", package)
print(adb("shell", "am", "start", "-W", "-n", component))
wait_for("Чтение")
tap(wait_for("Навыки"))
tap(wait_for("Малярное дело"))
wait_for("План · 50 ч")
tap(wait_for("Добавить навык"))
tap(wait_for("Начать курс"))
wait_for("Основы покрытия")
tap(wait_for("Спорт"))
tap(wait_for("Домашняя программа"))
tap(wait_for("Посмотреть год"))
wait_for("Техника и база")
tap(wait_for("Спорт"))
wait_for("Домашняя программа")
adb("shell", "input", "swipe", "155", "480", "155", "160", "450")
tap(wait_for("Атлас упражнений"))
tap(wait_for("Присед к стулу"))
wait_for("Квадрицепсы")
print("Android WebView startup, navigation and restart passed")
