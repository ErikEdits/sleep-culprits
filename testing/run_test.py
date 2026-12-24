"""In-game test of Sleep Culprits in real dev clients.

    python testing/run_test.py --only fabric-1.21.1,neoforge-26.3 [--visible] [--parallel 2]

Each client starts hidden and muted (so it never takes the mouse or plays sound), creates a world,
builds the test scene, clicks the bed and checks what the mod marks (see testing/java/.../Driver.java).
Results: testing/results/<build>/ with sleeptest-result.txt and the screenshots, plus summary.md.
"""
import argparse
import shutil
import subprocess
import sys
import time
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
RESULTS = ROOT / "testing" / "results"

OPTIONS = """onboardAccessibility:false
pauseOnLostFocus:false
soundCategory_master:0.0
tutorialStep:none
skipMultiplayerWarning:true
joinedFirstServer:true
renderDistance:6
simulationDistance:6
guiScale:2
lang:en_us
"""


def run_one(build, visible, gallery=False):
    loader, mc = build.split("-", 1)
    project = f":{loader}-{mc.replace('.', '_')}"
    run_dir = ROOT / loader / mc / "run"
    if run_dir.exists():
        shutil.rmtree(run_dir)
    (run_dir / "config").mkdir(parents=True)
    options = OPTIONS.replace("guiScale:2", "guiScale:3") if gallery else OPTIONS
    (run_dir / "options.txt").write_text(options, encoding="utf-8")
    if gallery:
        # the driver builds a room scene, makes the window 1600x900 and takes the Modrinth pictures
        (run_dir / "sleeptest-gallery.txt").write_text("gallery pictures\n", encoding="utf-8")
    if loader == "neoforge":
        (run_dir / "config" / "fml.toml").write_text("earlyWindowControl = false\n", encoding="utf-8")
    if not visible:
        (run_dir / "sleeptest-hidden.txt").write_text("hide the window\n", encoding="utf-8")

    out = RESULTS / (("gallery-" if gallery else "") + build)
    if out.exists():
        shutil.rmtree(out)
    out.mkdir(parents=True)
    log = out / "gradle.log"
    gradlew = str(ROOT / ("gradlew.bat" if sys.platform == "win32" else "gradlew"))
    start = time.time()
    with open(log, "w", encoding="utf-8", errors="replace") as f:
        try:
            subprocess.run([gradlew, f"{project}:runClient", "-PsleepTest", "--console=plain"],
                           cwd=ROOT, stdout=f, stderr=subprocess.STDOUT, timeout=1200)
        except subprocess.TimeoutExpired:
            f.write("\nTIMEOUT\n")
    seconds = int(time.time() - start)

    res = run_dir / "sleeptest-result.txt"
    text = res.read_text(encoding="utf-8", errors="replace") if res.exists() else ""
    if res.exists():
        shutil.copy2(res, out / res.name)
    for png in (run_dir / "screenshots").glob("*.png") if (run_dir / "screenshots").exists() else []:
        shutil.copy2(png, out / png.name)
    latest = run_dir / "logs" / "latest.log"
    chat = []
    if latest.exists():
        shutil.copy2(latest, out / "latest.log")
        chat = [l.split("[CHAT] ", 1)[1].strip() for l in latest.read_text(encoding="utf-8", errors="replace").splitlines()
                if "[CHAT] " in l and "Sleep Culprits" in l]
    passed = "RESULT PASS" in text and (gallery or any("keep" in c or "keeps" in c for c in chat) and any("Sweet dreams" in c for c in chat))
    verdict = "PASS" if passed else "FAIL"
    last = [l for l in text.splitlines() if l.startswith("RESULT")]
    print(f"{build}: {verdict} ({seconds}s) {last[-1] if last else 'no result file'}", flush=True)
    for c in chat:
        print(f"    chat: {c}", flush=True)
    return build, verdict, seconds, (last[-1] if last else "no result"), chat


def main():
    sys.stdout.reconfigure(encoding="utf-8", errors="replace")
    ap = argparse.ArgumentParser()
    ap.add_argument("--only", required=True, help="comma list like fabric-1.21.1,neoforge-26.3")
    ap.add_argument("--visible", action="store_true", help="show the game window")
    ap.add_argument("--parallel", type=int, default=1)
    ap.add_argument("--gallery", action="store_true", help="take the Modrinth gallery pictures instead of the test")
    args = ap.parse_args()
    builds = [b.strip() for b in args.only.split(",") if b.strip()]
    RESULTS.mkdir(parents=True, exist_ok=True)
    with ThreadPoolExecutor(max_workers=max(1, args.parallel)) as pool:
        rows = list(pool.map(lambda b: run_one(b, args.visible, args.gallery), builds))
    lines = ["| Build | Result | Time | Driver | Chat |", "|---|---|---|---|---|"]
    for build, verdict, seconds, last, chat in rows:
        lines.append(f"| {build} | {verdict} | {seconds}s | {last} | {' / '.join(chat)} |")
    (RESULTS / "summary.md").write_text("\n".join(lines) + "\n", encoding="utf-8")
    print("\n".join(lines))
    sys.exit(0 if all(r[1] == "PASS" for r in rows) else 1)


if __name__ == "__main__":
    main()
