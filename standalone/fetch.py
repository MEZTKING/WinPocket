"""Recreate the native runtime from locked Android binaries and OVMF."""
import concurrent.futures as cf, hashlib, subprocess, sys
from pathlib import Path
cache=Path('cache')
cache.mkdir(exist_ok=True)
def fetch(line):
    digest,url=line.split()
    dst=cache/url.split('/')[-1]
    if not dst.exists():
        subprocess.run(['curl','-fsSL','--retry','3',url,'-o',dst],check=True)
    if hashlib.sha256(dst.read_bytes()).hexdigest()!=digest:
        raise ValueError(f'Checksum failed for {dst}')
    return dst
with cf.ThreadPoolExecutor(5) as pool:
    paths=list(pool.map(fetch,Path('binary.lock').read_text().splitlines()))
for path in paths:
    subprocess.run(['dpkg-deb','-x',path,'sys'],check=True)
subprocess.run([sys.executable,'pack.py'],check=True)
