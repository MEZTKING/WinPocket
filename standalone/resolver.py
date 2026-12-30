"""Use the QEMU process working directory, private to this VM."""
from pathlib import Path
root=Path(__file__).parent
name=dict(l.split() for l in (root/'assets/map.txt').read_text().splitlines())['libslirp.so']
lib=root/'native/lib/arm64-v8a'/name
raw=lib.read_bytes()
old=b'/data/data/com.termux/files/usr/etc/resolv.conf\0'
new=b'./resolv.conf\0'.ljust(len(old),b'\0')
if raw.count(old)==1:lib.write_bytes(raw.replace(old,new))
elif raw.count(new)!=1:raise SystemExit('Check libslirp resolver path before packaging')
