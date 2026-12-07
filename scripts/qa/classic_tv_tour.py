"""Walk MoPlayer Classic screens on a TV/emulator via adb and capture each one.

Usage: ANDROID_SERIAL=<device> python3 scripts/qa/classic_tv_tour.py <out-dir> [package]
The app must already have a source. Screens are opened by tapping real controls found
in the live view hierarchy, so the tour follows layout changes."""
import re, subprocess, sys, time

import os
T = os.environ.get("ANDROID_SERIAL", "192.168.3.80:5555")
OUT = sys.argv[1]
PKG = sys.argv[2] if len(sys.argv) > 2 else "com.mo.moplayer"


def adb(*a, out=False):
    r = subprocess.run(["adb", "-s", T, *a], capture_output=True)
    return r.stdout if out else None


def dump():
    adb("shell", "uiautomator", "dump", "/sdcard/ui.xml")
    return adb("shell", "cat", "/sdcard/ui.xml", out=True).decode("utf-8", "ignore")


def tap_id(rid, xml=None):
    xml = xml or dump()
    m = re.search(r'resource-id="' + re.escape(PKG) + r':id/' + rid + r'"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', xml)
    if not m:
        print("missing", rid)
        return False
    x1, y1, x2, y2 = map(int, m.groups())
    adb("shell", "input", "tap", str((x1 + x2) // 2), str((y1 + y2) // 2))
    return True


def key(k, n=1, gap=0.35):
    for _ in range(n):
        adb("shell", "input", "keyevent", k)
        time.sleep(gap)


def shot(name, wait=2.5):
    time.sleep(wait)
    data = adb("exec-out", "screencap", "-p", out=True)
    open(f"{OUT}/{name}.png", "wb").write(data)
    print("captured", name)


def home():
    adb("shell", "am", "force-stop", PKG); time.sleep(0.5)
    adb("shell", "am", "start", "-n", f"{PKG}/com.mo.moplayer.ui.login.LoginActivity")
    time.sleep(9)


home(); shot("01-home", 1)
for rid, name in [("dockLive", "02-live"), ("dockMovies", "04-movies"), ("dockSeries", "06-series"),
                  ("dockFavorites", "08-favorites"), ("dockSearch", "09-search"), ("dockSettings", "10-settings")]:
    home()
    if tap_id(rid):
        shot(name, 4)
        if name == "02-live":
            # The dock was tapped, so the TV is in touch mode: tap the first channel to play it.
            tap_id("channelContainer"); shot("03-live-play", 9); key("KEYCODE_BACK"); time.sleep(1.5)
        if name == "04-movies":
            key("KEYCODE_DPAD_RIGHT", 2); key("KEYCODE_DPAD_CENTER"); shot("05-movie-detail", 4)
        if name == "06-series":
            key("KEYCODE_DPAD_RIGHT", 2); key("KEYCODE_DPAD_CENTER"); shot("07-series-detail", 4)
        if name == "10-settings":
            xml = dump()
            for i, cat in enumerate(re.findall(r'resource-id="' + re.escape(PKG) + r':id/(?:settingsCategoryItem|categoryRoot|tvCategoryName)"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', xml)[:6]):
                x1, y1, x2, y2 = map(int, cat)
                adb("shell", "input", "tap", str((x1 + x2) // 2), str((y1 + y2) // 2))
                shot(f"11-settings-{i}", 2.5)
home()
tap_id("weatherWidget"); shot("12-weather-details", 3); key("KEYCODE_BACK")
adb("shell", "am", "force-stop", PKG)
