"""Fetch the locked Debian packages or corresponding sources and verify hashes."""
import concurrent.futures as cf, hashlib, subprocess, sys
from pathlib import Path
mode='source' if '--sources' in sys.argv else 'binary'
cache=Path('cache')/mode
cache.mkdir(parents=True,exist_ok=True)
def fetch(line):
    digest,url=line.split()
    dst=cache/url.split('/')[-1]
    if not dst.exists():
        subprocess.run(['curl','-fSL','--retry','3',url,'-o',dst],check=True)
    if hashlib.sha256(dst.read_bytes()).hexdigest()!=digest:
        raise ValueError(f'Checksum failed for {dst}')
    return dst
with cf.ThreadPoolExecutor(5) as pool:
    paths=list(pool.map(fetch,Path(mode+'.lock').read_text().splitlines() + (Path('notices.lock').read_text().splitlines()+Path('android.lock').read_text().splitlines() if mode=='binary' else [])))
if mode=='binary':
    for path in paths:
        subprocess.run(['dpkg-deb','-x',path,'cache/root'],check=True)
    subprocess.run([sys.executable,'pack.py','cache/root'],check=True)
