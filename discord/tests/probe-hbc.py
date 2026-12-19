"""Run RN and local Metro fixtures inside a copy of the exact Morphe output."""
import argparse
import hashlib
import json
import re
from pathlib import Path
import struct
import subprocess
import sys
import tempfile
import zipfile

cli = argparse.ArgumentParser(description=__doc__)
cli.add_argument("stock_hbc", type=Path)
cli.add_argument("patched_apk", type=Path)
cli.add_argument("bettercord_checkout", type=Path, help="Bettercord checkout matching the target (v0.0.12 or v0.0.13)")
cli.add_argument("hermes", type=Path, help="Hermes 250829098.0.16 executable or wrapper")
cli.add_argument("--nesquik", action="store_true", help="Expect Hide Users to be installed")
cli.add_argument("--bettercord", action="store_true", help="Expect Bettercord settings to be installed")
args = cli.parse_args()
sys.path.insert(0, str(args.bettercord_checkout / "scripts/hbc"))
from hbc import HBC, OPINFO, OPS

here = Path(__file__).resolve().parent
harness = (args.bettercord_checkout / "tests/hermes-startup.js").read_text()
start = harness.index("                // Any release:")
end = harness.index("\n            }", start)
fixtures = (here / "metro-fixtures.js").read_text()
if hashlib.sha256(args.stock_hbc.read_bytes()).hexdigest() == "d13445048e91d544a630bd88f2fed60d7785bf2d85ea24eb5b790b358fd16202":
    mapping = json.loads((here.parent / "runtime/modules-357017.json").read_text())
    fixtures = re.sub(r"\b(?:" + "|".join(mapping) + r")\b", lambda m: str(mapping[m[0]]), fixtures)
harness = harness[:start] + fixtures + harness[end:]
with tempfile.TemporaryDirectory() as work:
    work = Path(work)
    code = work / "index.hbc"
    with zipfile.ZipFile(args.patched_apk) as apk:
        code.write_bytes(apk.read("assets/index.android.bundle"))
    hbc = HBC(str(code))
    entry = hbc.func(0)
    assert entry["expanded"] and entry["frame"] >= 16
    js = work / "probe.js"
    js.write_text(harness)
    encoded = work / "probe.bin"
    subprocess.run([sys.executable, here.parent / "encode-runtime.py", args.stock_hbc, js, encoded], check=True)

    # Move the fixture setup from the first Metro define to the global entry for
    # this VM run only. The global reserves six non-pointer registers.
    raw = encoded.read_bytes()
    assert raw[:4] == bytes([137, 1, 2, 177])
    prefix = bytearray(raw[9:])
    pc = 0
    while pc < len(prefix):
        op = prefix[pc]
        name, operands = OPS[op]
        _, offsets, size = OPINFO[op]
        for kind, (offset, _) in zip(operands, offsets):
            if kind == "Reg8":
                prefix[pc + offset] += 8
        if name in ("GetById", "TryGetById"):
            prefix[pc + 3] = entry["read"] + (name == "TryGetById")
        pc += size
    data = bytearray(code.read_bytes()[:-20])
    offset = entry["offset"]
    body = data[offset:offset + entry["size"]]
    header = entry["header"]
    struct.pack_into("<I", data, header, len(data))
    data.extend(prefix + body)
    struct.pack_into("<I", data, header + 12, len(prefix) + len(body))
    data[header + 32] += 2
    if entry["flags"] & 8:
        count = struct.unpack_from("<I", data, header + 40)[0]
        for i in range(count * 3):
            field = header + 44 + i * 4
            address = struct.unpack_from("<I", data, field)[0]
            struct.pack_into("<I", data, field, address + len(prefix))
    struct.pack_into("<I", data, 32, len(data) + 20)
    data.extend(hashlib.sha1(data).digest())
    probe = work / "probe.hbc"
    probe.write_bytes(data)
    run = subprocess.run([args.hermes.resolve(), probe], stdout=subprocess.PIPE, text=True, timeout=90, check=True)
    print(run.stdout, end="")
    lines = set(run.stdout.splitlines())
    expected = {"RN_INITIALIZED", "HIDE_USERS_ROUTE " + str(args.nesquik).lower(),
                "BETTERCORD_ROUTE " + str(args.bettercord).lower()}
    if args.nesquik:
        expected.update(("HBC_FILTER_PASS", "HBC_TYPING_MEMBERS_REACTIONS_PASS", "HBC_SETTINGS_PAGE_PASS"))
    if expected - lines:
        raise SystemExit(f"Missing signals: {expected - lines}")
