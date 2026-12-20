#!/usr/bin/env python3
"""Informe de versiones: Gradle, AGP, Android SDK y dependencias del catálogo.

Uso: python3 -I .agents/skills/monthly-update/check_versions.py
Solo lectura: no modifica ningún fichero. Solo versiones ESTABLES.
"""
import re
import sys
import urllib.request
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parents[3]
TOML = ROOT / "gradle/libs.versions.toml"
WRAPPER = ROOT / "gradle/wrapper/gradle-wrapper.properties"
APP = ROOT / "app/build.gradle.kts"

REPOS = [
    "https://dl.google.com/dl/android/maven2",
    "https://repo1.maven.org/maven2",
    "https://plugins.gradle.org/m2",
]
UNSTABLE = re.compile(r"(alpha|beta|rc|dev|snapshot|eap|m\d+|preview)", re.I)


def get(url):
    try:
        with urllib.request.urlopen(url, timeout=20) as r:
            return r.read()
    except Exception:
        return None


def versions(group, artifact):
    for repo in REPOS:
        data = get(f"{repo}/{group.replace('.', '/')}/{artifact}/maven-metadata.xml")
        if data:
            return [v.text for v in ET.fromstring(data).iter("version")]
    return []


def key(v):
    return [int(p) if p.isdigit() else 0 for p in re.split(r"[.\-]", v)]


def latest_stable(vs):
    st = [v for v in vs if not UNSTABLE.search(v)]
    return max(st, key=key) if st else None


def parse_toml():
    text = TOML.read_text()
    vers = dict(re.findall(r'^(\w+)\s*=\s*"([^"]+)"', text.split("[libraries]")[0], re.M))
    items = []
    for line in text.split("[libraries]")[1].splitlines():
        m = re.match(r"([\w\-]+)\s*=\s*\{(.*)\}", line.strip())
        if not m:
            continue
        body = m.group(2)
        g = re.search(r'group\s*=\s*"([^"]+)"', body)
        n = re.search(r'name\s*=\s*"([^"]+)"', body)
        vr = re.search(r'version\.ref\s*=\s*"([^"]+)"', body)
        vl = re.search(r'version\s*=\s*"([^"]+)"', body)
        cur = vers.get(vr.group(1)) if vr else (vl.group(1) if vl else None)
        if g and n and cur:
            items.append((m.group(1), g.group(1), n.group(1), cur, vr.group(1) if vr else "(inline)"))
    plug = text.split("[plugins]")[1]
    for name, pid, ref in re.findall(r'([\w\-]+)\s*=\s*\{\s*id\s*=\s*"([^"]+)",\s*version\.ref\s*=\s*"([^"]+)"', plug):
        items.append((f"plugin:{name}", pid, pid + ".gradle.plugin", vers[ref], ref))
    return items


def main():
    print("== Gradle ==")
    cur = re.search(r"gradle-([\d.]+)-bin", WRAPPER.read_text()).group(1)
    data = get("https://services.gradle.org/versions/current")
    new = re.search(r'"version"\s*:\s*"([^"]+)"', data.decode()).group(1) if data else "?"
    print(f"  wrapper {cur} -> {new}{'  [ACTUALIZAR]' if cur != new else ''}")

    print("== Android SDK ==")
    app = APP.read_text()
    comp = re.search(r"release\((\d+)\)", app)
    tgt = re.search(r"targetSdk\s*=\s*(\d+)", app)
    print(f"  compileSdk={comp and comp.group(1)} targetSdk={tgt and tgt.group(1)}")
    repo = get("https://dl.google.com/android/repository/repository2-3.xml")
    if repo:
        txt = repo.decode()
        plats = sorted(
            {m for m in re.findall(r'path="platforms;android-([\d.]+)"', txt)}, key=key
        )
        bts = sorted(
            {m for m in re.findall(r'path="build-tools;([\d.]+)"', txt)}, key=key
        )
        print(f"  última plataforma estable: android-{plats[-1]}")
        print(f"  último build-tools estable: {bts[-1]}")
        print("  (comprobar en developer.android.com/google/play/requirements/target-sdk el targetSdk exigido por Play)")

    print("== AGP / Kotlin / dependencias ==")
    print(f"  {'artefacto':58} {'actual':14} {'última estable':16}")
    for alias, g, n, curv, ref in parse_toml():
        art = n
        if g == "com.google.devtools.ksp":
            g, art = "com.google.devtools.ksp", "symbol-processing-gradle-plugin"
        vs = versions(g, art)
        if not vs and alias.startswith("plugin:"):
            vs = versions(g + ".gradle.plugin", art)
        ls = latest_stable(vs)
        flag = ""
        if ls and key(ls) > key(curv):
            major = key(ls)[0] > key(curv)[0]
            flag = "  [MAJOR]" if major else "  [actualizar]"
        elif not ls:
            flag = "  [?] sin datos"
        print(f"  {g + ':' + n:58} {curv:14} {ls or '-':16}{flag}")
    # AGP no está como librería
    agp = re.search(r'^agp\s*=\s*"([^"]+)"', TOML.read_text(), re.M).group(1)
    ls = latest_stable(versions("com.android.tools.build", "gradle"))
    print(f"  {'com.android.tools.build:gradle (AGP)':58} {agp:14} {ls}")


if __name__ == "__main__":
    sys.exit(main())
