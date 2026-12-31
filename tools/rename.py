#!/usr/bin/env python3
"""Gives the mod another name everywhere at once.

usage: tools/rename.py <id> <package> <class> <file name> <English name> <Chinese name>
e.g.   tools/rename.py spacemod spacemod SpaceMod spacemod "Space mod" 太空模组

The current values are kept in tools/name.txt, one per line in the same order.
"""
import pathlib
import subprocess
import sys

root = pathlib.Path(__file__).resolve().parent.parent
state = root / "tools/name.txt"
old = state.read_text(encoding="utf-8").split("\n")[:6]
new = sys.argv[1:7]
if len(new) != 6:
    sys.exit(__doc__)
oid, opkg, ocls, ofile, oen, ozh = old
nid, npkg, ncls, nfile, nen, nzh = new
# markers first, so that an old value which is part of a new one is not replaced twice
pairs = [(f"dev.{opkg}", "\1P", f"dev.{npkg}"), (f"dev/{opkg}", "\1Q", f"dev/{npkg}"), (ocls, "\1C", ncls),
         (f"buildin1/{ofile}", "\1G", f"buildin1/{nfile}"), (oen, "\1E", nen), (ozh, "\1Z", nzh)]
special = {"gradle.properties": [(f"archives_base_name={ofile}", f"archives_base_name={nfile}")],
           "settings.gradle": [(f"rootProject.name = '{ofile}'", f"rootProject.name = '{nfile}'")]}
files = subprocess.run(["git", "ls-files", "-co", "--exclude-standard", "-z"], cwd=root, capture_output=True, text=True, check=True).stdout.split("\0")
for name in filter(None, files):
    path = root / name
    if not path.is_file() or name in ("tools/rename.py", "tools/name.txt"):
        continue
    try:
        text = path.read_text(encoding="utf-8")
    except UnicodeDecodeError:
        text = None
    if text is not None:
        done = text
        for a, b in special.get(name, []):
            done = done.replace(a, b.replace(nfile, "\1F"))
        for a, mark, _ in pairs:
            done = done.replace(a, mark)
        done = done.replace(oid, nid)
        for _, mark, b in pairs:
            done = done.replace(mark, b)
        done = done.replace("\1F", nfile)
        if done != text:
            path.write_text(done, encoding="utf-8")
    target = name.replace(f"dev/{opkg}/", f"dev/{npkg}/").replace(f"assets/{oid}/", f"assets/{nid}/").replace(f"data/{oid}/", f"data/{nid}/").replace(ocls, ncls)
    if pathlib.Path(target).name.startswith(oid + "."):
        target = str(pathlib.Path(target).with_name(pathlib.Path(target).name.replace(oid, nid, 1)))
    if target != name:
        (root / target).parent.mkdir(parents=True, exist_ok=True)
        path.rename(root / target)
state.write_text("\n".join(new) + "\n", encoding="utf-8")
for d in sorted((p for p in root.rglob("*") if p.is_dir() and ".git" not in p.parts), key=lambda p: -len(p.parts)):
    if not any(d.iterdir()):
        d.rmdir()
print("Renamed to", nen)
