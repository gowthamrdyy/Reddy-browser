"""Run with a downloaded AdAway hosts.txt, review the diff before shipping."""
from pathlib import Path
import re
import sys

root = Path(__file__).resolve().parents[1]
base = (root/'scripts/base_rules.txt').read_text('ascii').splitlines()
seen = {line.split()[1] for line in base}
hosts = set()
for line in Path(sys.argv[1]).read_text().splitlines():
    fields = line.split('#')[0].split()
    if len(fields) != 2 or fields[0] != '127.0.0.1':
        continue
    host = fields[1].lower()
    if re.fullmatch(r'[a-z0-9-]+(?:\.[a-z0-9-]+)+', host) and re.search('[a-z]$',host):
        hosts.add(host)
extra = []
for host in sorted(hosts, key=lambda h:(h.count('.'),h)):
    labels = host.split('.')
    if any('.'.join(labels[i:]) in seen for i in range(len(labels)-1)):
        continue
    kind = 'tracker' if re.search('analytic|telemetry|track|beacon|metrics|crash|stats|event|pixel|logging|monitor|appsflyer|adjust[.]',host) else 'ad'
    seen.add(host)
    extra.append(f'{kind} {host}')
if len(extra) < 2000:
    raise ValueError('Incomplete source')
(root/'android/res/raw/protection.txt').write_text('\n'.join(base + sorted(extra))+'\n', encoding='ascii')
