#!/usr/bin/env python3
"""Check one filtered SegmentProbe log and export playback samples. No device metadata."""
import csv
import re
import sys
from pathlib import Path

log = Path(sys.argv[1]).read_text()
if 'menu test passed' not in log or 'focus=true multiline=true' not in log:
    raise SystemExit('Missing menu, focus or persistence confirmation')
if 'RESULT markers=true zone=true jump=true calls=1' not in log:
    raise SystemExit('Missing final success of the three playback checks')
pattern = r'SegmentProbe[^:]*: (\d+) (\d+) (\d+) (true|false) (true|false) (\d+\.\d+)'
rows = re.findall(pattern, log)
if {row[0] for row in rows} != set('0123456'):
    raise SystemExit('Missing playback phase')
for phase, position, state, covered, playing, volume in rows:
    t = int(position)
    if float(volume) != 1.0:
        raise SystemExit('Volume changed')
    if phase != '5' and (2000 <= t < 6000 or 10000 <= t < 13000) and covered != 'true':
        raise SystemExit('Uncovered sample at ' + position)
    if phase == '1' and (covered != 'true' or playing != 'false'):
        raise SystemExit('Pause failed')
if not any(r[0]=='2' and r[2]=='3' and r[3]=='false' for r in rows):
    raise SystemExit('Image did not return after forward seek')
if not any(r[0]=='3' and r[2]=='3' and r[3]=='true' for r in rows):
    raise SystemExit('No cover after backward seek')
if not any(r[0]=='6' and int(r[1])>18500 and r[3]=='false' for r in rows):
    raise SystemExit('Image did not return after automatic skip')
with open(sys.argv[2], 'w', newline='') as f:
    writer = csv.writer(f, lineterminator='\n')
    writer.writerow(['phase','position_ms','state','mask','playWhenReady','volume'])
    writer.writerows(rows)
print('Verified', len(rows), 'samples')
