#!/usr/bin/env python3
"""Mide frames reales con `dumpsys gfxinfo framestats`.

Uso: measure_frames.py <salida.json> [--label NOMBRE]

No inventa datos: si no hay muestras, lo informa.
"""
import json
import re
import subprocess
import sys
import time

SERIAL = "adb-FY241121017F-yvyWNN._adb-tls-connect._tcp"
PKG = "com.dilson.remoteir"
ADB = "adb"


def sh(args, timeout=60):
    return subprocess.run(
        [ADB, "-s", SERIAL] + args, capture_output=True, text=True, timeout=timeout
    ).stdout


def measure(label, out_path):
    # 1. Estado de pantalla
    display = sh(["shell", "dumpsys", "display"])
    active = ""
    for line in display.splitlines():
        if "mActiveSfDisplayMode" in line:
            m = re.search(r"peakRefreshRate=([\d.]+)", line)
            if m:
                active = m.group(1)
            break

    # 2. Calentamiento: se fuerza la primera página para partir siempre del
    #    mismo estado visual (la carga es determinista entre página 1 y 2).
    for _ in range(3):
        sh(["shell", "input", "swipe", "160", "1150", "950", "1150", "110"], timeout=30)
        time.sleep(0.4)
    time.sleep(0.3)

    # 3. Reiniciar contadores
    sh(["shell", "dumpsys", "gfxinfo", PKG, "reset"])
    time.sleep(0.3)

    # 4. Carga medida: alternancia determinista entre página 1 y página 2.
    #    Cada fling dispara la animación del pager (fotogramas reales).
    for _ in range(8):
        sh(["shell", "input", "swipe", "950", "1150", "160", "1150", "110"], timeout=30)
        time.sleep(0.4)
        sh(["shell", "input", "swipe", "160", "1150", "950", "1150", "110"], timeout=30)
        time.sleep(0.4)
    time.sleep(0.5)

    # 4. Leer framestats
    raw = sh(["shell", "dumpsys", "gfxinfo", PKG, "framestats"], timeout=90)
    durations = []
    in_block = False
    header = None
    for line in raw.splitlines():
        if line.startswith("---PROFILEDATA---"):
            in_block = not in_block
            header = None
            continue
        if not in_block:
            continue
        parts = line.split(",")
        if header is None:
            header = parts
            continue
        if len(parts) < 15 or not parts[0].isdigit():
            continue
        try:
            row = {k.strip().lower(): v for k, v in zip(header, parts)}
            intended = int(row["intendedvsync"])
            completed = int(row["framecompleted"])
            if intended > 0 and completed > 0:
                d = (completed - intended) / 1_000_000.0
                # Descarta filas con dominios de reloj mezclados (valor negativo)
                # o fotogramas anómalamente largos que no son de la interacción.
                if 0.0 < d < 200.0:
                    durations.append(d)
        except (KeyError, ValueError):
            continue

    # 5. Resumen de gfxinfo
    summary = sh(["shell", "dumpsys", "gfxinfo", PKG])
    janky = None
    p50 = p90 = p95 = p99 = None
    m = re.search(r"Janky frames:\s*(\d+)", summary)
    if m:
        janky = int(m.group(1))
    for name in ("50th", "90th", "95th", "99th"):
        m = re.search(name + r" percentile:\s*(\d+)ms", summary)
        if m:
            value = int(m.group(1))
            if name == "50th":
                p50 = value
            elif name == "90th":
                p90 = value
            elif name == "95th":
                p95 = value
            elif name == "99th":
                p99 = value
    total_frames = None
    m = re.search(r"Total frames rendered:\s*(\d+)", summary)
    if m:
        total_frames = int(m.group(1))
    jank_pct = None
    m = re.search(r"Janky frames:\s*\d+\s*\(([\d.]+)%\)", summary)
    if m:
        jank_pct = float(m.group(1))

    if not durations:
        result = {
            "label": label,
            "error": "sin muestras de framestats",
            "display_hz": active,
        }
        print(json.dumps(result, indent=2))
        with open(out_path, "w") as fh:
            json.dump(result, fh, indent=2)
        return

    durations.sort()
    n = len(durations)

    def pct(fraction):
        idx = int((n - 1) * fraction)
        return round(durations[idx], 2)

    budget = 8.333
    dropped = sum(1 for d in durations if d > budget)
    result = {
        "label": label,
        "display_hz": active,
        "samples": n,
        "avg_ms": round(sum(durations) / n, 2),
        "p50_ms": pct(0.50),
        "p90_ms": pct(0.90),
        "p95_ms": pct(0.95),
        "p99_ms": pct(0.99),
        "max_ms": round(durations[-1], 2),
        "over_budget": dropped,
        "over_budget_pct": round(dropped * 100.0 / n, 2),
        "gfxinfo_total_frames": total_frames,
        "gfxinfo_janky": janky,
        "gfxinfo_jank_pct": jank_pct,
        "gfxinfo_p50": p50,
        "gfxinfo_p90": p90,
        "gfxinfo_p95": p95,
        "gfxinfo_p99": p99,
    }
    print(json.dumps(result, indent=2))
    with open(out_path, "w") as fh:
        json.dump(result, fh, indent=2)


if __name__ == "__main__":
    out = sys.argv[1] if len(sys.argv) > 1 else "/tmp/frames.json"
    label = sys.argv[3] if len(sys.argv) > 3 else "medicion"
    measure(label, out)
