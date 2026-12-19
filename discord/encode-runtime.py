"""Encode local UI code using strings in a verified Discord HBC98 table."""
import hashlib
import json
import re
import pathlib
import struct
import sys

bundle, script, destination = map(pathlib.Path, sys.argv[1:4])
mapping_path = pathlib.Path(sys.argv[4]) if len(sys.argv) > 4 else None
data = bundle.read_bytes()
digest = hashlib.sha256(data).hexdigest()
originals = {
    "bcfb913f073dd2c4d45243cafb10baa9cc3951edb6d92928bd31914f3df382f0": 355010,
    "d13445048e91d544a630bd88f2fed60d7785bf2d85ea24eb5b790b358fd16202": 357017,
}
version = originals.get(digest)
if version is None:
    sys.exit("Expected the original Discord 355010 or 357017 assets/index.android.bundle")
if mapping_path and version != 357017:
    sys.exit("Metro module remap is only valid for 357017")
functions, kinds, identifiers, strings, overflow = struct.unpack_from("<5I", data, 40)
table = 128 + functions * 12 + (kinds + identifiers) * 4
storage = table + strings * 4 + overflow * 8
words = {}
for i in range(strings):
    entry = struct.unpack_from("<I", data, table + i * 4)[0]
    length = entry >> 24
    if entry & 1 or not 1 <= length <= 64:
        continue
    offset = storage + ((entry >> 1) & 0x7fffff)
    word = data[offset:offset + length]
    if word.isascii():
        words.setdefault(word, i)
source = script.read_text()
if mapping_path:
    mapping = json.loads(mapping_path.read_text())
    source = re.sub(r"\b(?:" + "|".join(mapping) + r")\b", lambda m: str(mapping[m[0]]), source)
source = source.encode("ascii", "backslashreplace")
pieces = []
pos = 0
while pos < len(source):
    for length in range(min(64, len(source) - pos), 0, -1):
        word = source[pos:pos + length]
        if word in words:
            pieces.append(words[word])
            pos += length
            break
    else:
        sys.exit(f"Unencodable source byte at {pos}")
# Only the first Metro module (id 0) installs the wrappers. The original factory
# and its parameters are still on the frame; all original instructions follow.
prefix = bytearray([137, 1, 2, 177, 0, 0, 0, 0, 1])  # LoadParam; JmpTrueLong
prefix.extend(struct.pack("<BBH", 8, 2, len(pieces)))  # NewArray
for index, sid in enumerate(pieces):
    prefix.extend(struct.pack("<BBI", 145, 3, sid))
    prefix.extend(struct.pack("<BBBI", 89, 2, 3, index))  # DefineOwnByIndexL
prefix.extend(struct.pack("<BBBBH", 69, 3, 2, 2, words[b"join"]))
prefix.extend(struct.pack("<BBH", 144, 4, 255))  # empty separator
prefix.extend([110, 4, 3, 2, 4, 61, 2])  # Call2; GetGlobalObject
prefix.extend(struct.pack("<BBBBH", 72, 3, 2, 3, words[b"eval"]))
prefix.extend([110, 4, 3, 2, 4])
struct.pack_into("<i", prefix, 4, len(prefix) - 3)
destination.write_bytes(prefix)
