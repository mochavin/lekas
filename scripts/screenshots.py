#!/usr/bin/env python3
"""Drives the real debug build on an emulator and captures README screenshots + a demo video.

Run by .github/workflows/screenshots.yml inside reactivecircus/android-emulator-runner.
Everything is real app UI: tasks are typed through the quick-add field like a user would.
"""
import os
import re
import subprocess
import sys
import time
import xml.etree.ElementTree as ET

OUT = sys.argv[1] if len(sys.argv) > 1 else "media"
PKG = "app.lekas"
APK = "app/build/outputs/apk/debug/app-debug.apk"
os.makedirs(OUT, exist_ok=True)


def adb(*args, check=True):
    r = subprocess.run(["adb", *args], capture_output=True, text=True)
    if check and r.returncode != 0:
        print("adb failed:", args, r.stdout, r.stderr)
    return r.stdout


def sh(*args):
    return adb("shell", *args)


def wait(s=1.0):
    time.sleep(s)


DENSITY = 2.625


def dump():
    for _ in range(6):
        out = sh("uiautomator", "dump", "/sdcard/ui.xml")
        if "dumped" in out:
            xml = sh("cat", "/sdcard/ui.xml")
            try:
                return ET.fromstring(xml[xml.index("<"):])
            except Exception:
                pass
        wait(0.7)
    raise RuntimeError("uiautomator dump failed")


def dismiss_system_dialogs(root):
    """Slow cold boots on CI sometimes show "X isn't responding"; answer Wait and move on."""
    if not any("isn't responding" in n.get("text", "") for n in root.iter("node")):
        return False
    for n in root.iter("node"):
        if n.get("text", "") == "Wait":
            x1, y1, x2, y2 = map(int, re.findall(r"\d+", n.get("bounds")))
            sh("input", "tap", str((x1 + x2) // 2), str((y1 + y2) // 2))
            print("dismissed ANR dialog")
            time.sleep(1.5)
            return True
    return False


def nodes(text=None, desc=None, regex=False):
    found = []
    root = dump()
    if dismiss_system_dialogs(root):
        root = dump()
    for n in root.iter("node"):
        t, d = n.get("text", ""), n.get("content-desc", "")
        ok = True
        if text is not None:
            ok = re.fullmatch(text, t, re.I) is not None if regex else t == text
        if desc is not None:
            ok = ok and (re.fullmatch(desc, d, re.I) is not None if regex else d == desc)
        if ok:
            x1, y1, x2, y2 = map(int, re.findall(r"\d+", n.get("bounds")))
            found.append((x1, y1, x2, y2))
    return found


def find(text=None, desc=None, regex=False, pick="first", timeout=8):
    end = time.time() + timeout
    while time.time() < end:
        f = nodes(text, desc, regex)
        if f:
            return max(f, key=lambda b: b[1]) if pick == "lowest" else f[0]
        wait(0.5)
    raise RuntimeError(f"not found: text={text} desc={desc}")


def tap_xy(x, y):
    sh("input", "tap", str(int(x)), str(int(y)))


def tap(text=None, desc=None, regex=False, pick="first", dx=0, timeout=8):
    x1, y1, x2, y2 = find(text, desc, regex, pick, timeout)
    tap_xy((x1 + x2) / 2 + dx, (y1 + y2) / 2)


def type_text(s, per_word=0.0):
    words = s.split(" ")
    for i, w in enumerate(words):
        if i:
            sh("input", "keyevent", "62")
        for ch in w:  # one key at a time, like a person typing
            sh("input", "text", ch)
        wait(per_word or 0.1)


def shot(name, delay=1.2):
    wait(delay)
    if not name.startswith("03"):  # never disturb the quick-add frame
        nodes()
    with open(os.path.join(OUT, name + ".png"), "wb") as f:
        f.write(subprocess.run(["adb", "exec-out", "screencap", "-p"], capture_output=True).stdout)
    print("shot", name)


def back():
    sh("input", "keyevent", "4")
    wait(0.9)


def add_task(text, slow=False, before_submit=None):
    tap(desc="Add task")
    wait(1.6)
    type_text(text, per_word=0.25 if slow else 0)
    if before_submit:
        before_submit()
    wait(0.6 if slow else 0.3)
    tap(text="Add", pick="lowest")
    wait(1.2)


def check_task(title):
    x1, y1, x2, y2 = find(title)
    tap_xy(x1 - 22 * DENSITY, (y1 + y2) / 2)  # check circle sits left of the title


def nav(label):
    tap(text=label, pick="lowest")
    wait(1.0)


def launch():
    sh("am", "start", "-W", "-n", f"{PKG}/.ui.MainActivity")
    wait(2.5)


# ---- setup ---------------------------------------------------------------
m = re.search(r"(\d+)\s*$", sh("wm", "density").strip())
if m:
    DENSITY = int(m.group(1)) / 160
adb("install", "-r", "-g", APK)
sh("pm", "grant", PKG, "android.permission.POST_NOTIFICATIONS")
sh("cmd", "uimode", "night", "no")
sh("settings", "put", "global", "sysui_demo_allowed", "1")
for extra in (
    ["-e", "command", "enter"],
    ["-e", "command", "clock", "-e", "hhmm", sh("date", "+%H%M").strip()],  # real device time
    ["-e", "command", "battery", "-e", "level", "100", "-e", "plugged", "false"],
    ["-e", "command", "network", "-e", "wifi", "show", "-e", "level", "4", "-e", "fully", "true", "-e", "mobile", "hide"],
    ["-e", "command", "notifications", "-e", "visible", "false"],
):
    sh("am", "broadcast", "-a", "com.android.systemui.demo", *extra)

wait(20)  # let the cold-booted system settle before driving the UI
launch()
nodes()  # clears any ANR dialog
launch()
shot("00-empty")

# Seed tasks through the real quick-add field (EN + ID phrasing).
for t in [
    "Review pull request tod 10:00",
    "Read 20 pages today",
    "Pay electricity bill tom 09:00",
    "Rapat tim besok jam 3 sore",
    "Gym every mon 18:30",
    "Water the plants every day 07:30",
    "Dentist 12 dec 14:00",
]:
    add_task(t)
nav("Inbox")
for t in ["Buy coffee beans", "Renew passport", "Ideas for the weekend"]:
    add_task(t)
nav("Today")

# ---- demo video ------------------------------------------------------------
rec = subprocess.Popen(["adb", "shell", "screenrecord", "--bit-rate", "8000000", "--time-limit", "90", "/sdcard/demo.mp4"])
wait(1.5)
add_task("Call mom fri 19:00", slow=True, before_submit=lambda: shot("03-quick-add", delay=0.6))
wait(0.8)
check_task("Read 20 pages")
wait(2.0)
nav("Upcoming")
wait(1.5)
nav("Inbox")
wait(1.2)
nav("Today")
wait(1.0)
tap(desc="Settings")
wait(1.5)
tap(text="Sage")
wait(1.5)
back()
wait(1.2)
tap(desc="Settings")
wait(1.2)
tap(text="Brass")
wait(1.0)
back()
wait(1.5)
sh("pkill", "-INT", "screenrecord")
rec.wait(timeout=30)
wait(2)
adb("pull", "/sdcard/demo.mp4", os.path.join(OUT, "demo.mp4"))

# ---- screenshots -----------------------------------------------------------
nav("Today")
shot("01-today")
nav("Upcoming")
shot("02-upcoming")
nav("Inbox")
shot("05-inbox")
nav("Upcoming")
tap(text="Pay electricity bill")
shot("04-edit", delay=1.5)
back()
nav("Today")
tap(desc="Settings")
shot("06-settings", delay=1.5)
back()
tap(desc="Completed tasks")
shot("07-done", delay=1.3)
tap(desc="Completed tasks")
wait(1.0)

sh("cmd", "uimode", "night", "yes")
wait(2.5)
nav("Upcoming")
shot("08-dark")
nav("Today")
sh("cmd", "uimode", "night", "no")
wait(2.0)

# ---- widget ----------------------------------------------------------------
try:
    sh("input", "keyevent", "3")
    wait(1.5)
    sh("am", "start", "-n", f"{PKG}/.debug.PinWidgetActivity")
    wait(2.0)
    tap(text=r"(add to home screen|add|add automatically)", regex=True, pick="lowest")
    wait(3.0)
    sh("input", "keyevent", "3")
    shot("09-widget", delay=2.5)
    tap(text="Pay electricity bill")
    shot("10-widget-edit", delay=2.0)
    back()
except Exception as e:  # widget pinning depends on the emulator launcher
    print("widget step failed:", e)
    shot("09-widget-failed")

print("done")
