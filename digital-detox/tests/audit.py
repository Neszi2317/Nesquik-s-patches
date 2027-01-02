"""Compare the input and *rebuilt* APK, including the original protection components.
Usage: python tests/audit.py original.apk patched.apk toolchain-directory
Requires JDK and androguard 4.1.4; reuses the repository's DEX disassembler.
"""
import hashlib
import sys
import subprocess
from pathlib import Path
from tempfile import TemporaryDirectory
from zipfile import ZipFile
from lxml import etree
from loguru import logger
from androguard.core.apk import APK
from androguard.core.axml import AXMLPrinter

logger.remove()
original, patched, toolchain = map(Path, sys.argv[1:])
root = Path(__file__).resolve().parents[2]
ns = "{http://schemas.android.com/apk/res/android}"
before, after = APK(str(original)), APK(str(patched))
assert before.get_package() == after.get_package() == "com.urbandroid.ddc"
assert before.get_androidversion_code() == after.get_androidversion_code() == "597"
assert set(before.get_permissions()) == set(after.get_permissions())
m1, m2 = before.get_android_manifest_xml(), after.get_android_manifest_xml()
app = m2.find("application")
new = {n.get(ns+"name"): n for n in app if (n.get(ns+"name") or "").startswith("fr.nesquik.detox.")}
assert set(new) == {"fr.nesquik.detox.Devices","fr.nesquik.detox.Boot","fr.nesquik.detox.Stream","fr.nesquik.detox.Delivery"}
assert new["fr.nesquik.detox.Devices"].get(ns+"exported") == "false"
assert new["fr.nesquik.detox.Delivery"].get(ns+"permission") == "android.permission.BIND_JOB_SERVICE"
for node in new.values():
    app.remove(node)
visibility = m2.xpath("queries/package[@android:name='io.heckel.ntfy']", namespaces={"android":ns[1:-1]})
assert len(visibility) == 0
def structure(node):
    return (node.tag,tuple(sorted(node.attrib.items())),tuple(structure(n) for n in node))
assert structure(m1) == structure(m2), "Existing manifest changed"
r=after.get_android_resources()
res_id=r.get_res_id_by_key(after.get_package(),"xml","settings_main")
title=r.get_res_id_by_key(after.get_package(),"string","nesquik_detox_sync_title")
translations={value for config,value in r.get_resolved_res_configs(title)}
assert {"Device synchronization","Synchronisation des appareils"} <= translations
for _, path in r.get_resolved_res_configs(res_id):
    prefs=AXMLPrinter(after.get_file(path)).get_xml_obj()
    option, = prefs.findall(".//*[@"+ns+"key='nesquik_detox_sync']")
    assert option.tag == "fr.nesquik.detox.DevicesPreference"
    assert option.find("intent") is None, "Settings must resolve the installed package at runtime"
with ZipFile(original) as a, ZipFile(patched) as b:
    libs = {n for n in a.namelist() if n.startswith("lib/") and not n.endswith("/")}
    assert libs == {n for n in b.namelist() if n.startswith("lib/") and not n.endswith("/")}
    for name in libs:
        assert hashlib.sha256(a.read(name)).digest()==hashlib.sha256(b.read(name)).digest()
print("PASS existing manifest, native libraries, bilingual settings routing")
with TemporaryDirectory() as tmp:
    jar=str(toolchain/"morphe.jar")
    subprocess.run(["javac","-cp",jar,"-d",tmp,str(root/"x/Dump.java")],check=True)
    def dump(apk,mode,*selectors):
        return subprocess.check_output(["java","-cp",tmp+":"+jar,"Dump",str(apk),mode,*selectors])
    protected=["Lcom/urbandroid/ddc/service/","Lcom/urbandroid/ddc/receiver/",
               "Lcom/urbandroid/ddc/context/Settings;","Lcom/urbandroid/ddc/model/Challenge;"]
    import re
    def methods(apk):
        data=dump(apk,"dump",*protected,"Lcom/urbandroid/ddc/activity/MainActivity;","Lcom/urbandroid/ddc/adapter/ChallengeAdapter")
        return {part.splitlines()[0]:[re.sub(rb"^[0-9]+ ","".encode(),line) for line in part.splitlines()[1:]] for part in data.split(b"METHOD ")[1:]}
    old,new=methods(original),methods(patched)
    assert old.keys()==new.keys()
    changed=[name for name in old if old[name]!=new[name]]
    assert len(changed)==3,changed
    for name in changed:
        if b"ChallengeAdapter;->" in name:
            ops=new[name]
            i,=[idx for idx,line in enumerate(ops) if b"Scope;->decorate(" in line]
            assert b"MOVE_RESULT_OBJECT" in ops[i+1] and b"->setPositiveButton(" in ops[i+2]
            assert ops[:i]+ops[i+2:]==old[name]
            args=re.search(rb"\{(\d+),(\d+),",ops[i]).groups()
            call=re.search(rb"\{(\d+),\d+,(\d+),",ops[i+2]).groups()
            assert args==call and ops[i+1].endswith(b"v"+args[1])
            continue
        extra=[l for l in new[name] if b"Lfr/nesquik/detox/Ui;" in l]
        assert len(extra)==1 and (b"ChallengeService;->start(" in name and b"->confirmed(" in extra[0] or b"MainActivity;->onResume(" in name and b"->resume(" in extra[0])
        assert old[name]==[l for l in new[name] if l not in extra], name
    print("PASS",len(old),"host method listings compared, only three additive hooks including the dialog callback")
