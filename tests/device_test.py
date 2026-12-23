"""Exercise release-like debug APK through real Android media projection + gestures."""
import re, subprocess, time, xml.etree.ElementTree as ET
PKG="com.pamin.captureflow.auto.v12"
def adb(*args, check=True):
    return subprocess.run(["adb",*args],check=check,text=True,stdout=subprocess.PIPE,stderr=subprocess.STDOUT).stdout
def shell(*args, check=True): return adb("shell",*args,check=check)
def nodes():
    shell("uiautomator","dump","/sdcard/captureflow-test.xml",check=False)
    data=shell("cat","/sdcard/captureflow-test.xml",check=False)
    try: return list(ET.fromstring(data).iter("node"))
    except ET.ParseError:return []
def locate(labels, timeout=20):
    deadline=time.time()+timeout
    while time.time()<deadline:
        for n in nodes():
            if any(x in (n.attrib.get("text",""),n.attrib.get("content-desc","")) for x in labels):
                m=re.fullmatch(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]",n.attrib.get("bounds",""))
                if m:
                    a,b,c,d=map(int,m.groups());return (a+c)//2,(b+d)//2
        time.sleep(1)
    return None
def tap(labels,timeout=20):
    p=locate(labels,timeout)
    if not p: raise RuntimeError(f"UI control not found: {labels}")
    shell("input","tap",str(p[0]),str(p[1]));time.sleep(1)
def main():
    print(adb("install","-r","CaptureFlow-Auto-1.2.apk"))
    # Test-only setup on disposable emulator; never changes a user's phone.
    shell("appops","set",PKG,"SYSTEM_ALERT_WINDOW","allow")
    shell("pm","grant",PKG,"android.permission.POST_NOTIFICATIONS",check=False)
    shell("settings","put","secure","enabled_accessibility_services",PKG+"/com.pamin.captureflow.ScrollAssist")
    shell("settings","put","secure","accessibility_enabled","1")
    shell("wm","size","1080x2160")
    shell("wm","density","360")
    shell("am","start","-n",PKG+"/com.pamin.captureflow.MainActivity")
    time.sleep(4)
    tap(["Start screen capture"])
    tap(["Start now","Start","Share screen","Start recording","Start sharing"],45)
    time.sleep(5)
    tap(["Test auto-scroll"],25)
    time.sleep(2)
    # Use the floating control's accessibility label when exposed, otherwise its configured location.
    p=locate(["Capture screenshot. Long press to show controls.","◉"],6)
    if p is None: p=(int(43*2.25),int(176*2.25))
    shell("input","swipe",str(p[0]),str(p[1]),str(p[0]),str(p[1]),"1100")
    time.sleep(1)
    p=locate(["Auto scroll to end"],8)
    if p is None:p=(int(75*2.25),int(224*2.25))
    shell("input","tap",str(p[0]),str(p[1]))
    deadline=time.time()+180
    while time.time()<deadline:
        logs=adb("logcat","-d","-s","CaptureFlowAuto:I","*:S",check=False)
        if "AUTO_FINISHED" in logs:
            print(logs)
            if "TEST_BOTTOM_REACHED" not in logs:raise AssertionError("Auto stopped before test-page bottom")
            if not re.search(r"AUTO_FINISHED reason=End of scroll detected frames=([3-9]|[1-9][0-9]+)",logs):raise AssertionError("No confirmed full-scroll completion")
            files=shell("ls","/sdcard/Pictures/CaptureFlow")
            print(files)
            if not re.search(r"AutoLong.*\.png",files):raise AssertionError("No long PNG saved")
            print("DEVICE TEST PASSED: reached bottom, saved long screenshot")
            return
        time.sleep(4)
    raise AssertionError("Timed out waiting for automatically saved screenshot")
try: main()
finally:
    print(adb("logcat","-d","-s","CaptureFlowAuto:I","AndroidRuntime:E","*:S",check=False)[-18000:])
