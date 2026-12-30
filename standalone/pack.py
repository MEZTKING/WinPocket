"""Bundle Android PIE executables and their native dependency closure."""
from pathlib import Path
import shutil, subprocess, re, json
root=Path('sys')
usr=root/'data/data/com.termux/files/usr'
libs=usr/'lib'
dest=Path("native/lib/arm64-v8a")
assets=Path("assets")
for d in [dest,assets/'rom/keymaps',assets/'notices']:d.mkdir(exist_ok=True,parents=True)
files={}
aliases={}
def copy(path,out):
    files[str(path.relative_to(root))]=out.name
    shutil.copyfile(path,out)
def elf(path,name=None):
    if path.name in aliases:return
    alias=name or 'libwp%03d.so'%len(aliases)
    aliases[path.name]=alias
    copy(path,dest/alias)
    (dest/alias).chmod(0o755)
    for dep in re.findall(r'Shared library: \[(.*?)\]',subprocess.check_output(['readelf','-d',path],text=True)):
        if dep in ('libm.so','libdl.so','liblog.so','libc.so'):continue
        child=libs/dep
        if not child.exists():child=libs/'swtpm'/dep
        elf(child)
elf(usr/'bin/qemu-system-x86_64','libpc.so')
elf(usr/'bin/swtpm','libtpm.so')
(assets/'map.txt').write_text(''.join(f'{k} {v}\n' for k,v in aliases.items()))
for f in ['OVMF_CODE_4M.ms.fd','OVMF_VARS_4M.ms.fd','OVMF_VARS_4M.fd']:
    copy(root/'usr/share/OVMF'/f,assets/'rom'/f)
for f in ['vgabios-stdvga.bin','kvmvapic.bin','efi-e1000e.rom','keymaps/en-us']:
    copy(usr/'share/qemu'/f,assets/'rom'/f)
print(len(aliases),'native files')
Path('components.json').write_text(json.dumps(files,indent=2)+'\n')
for line in Path('binary.lock').read_text().splitlines():
    pkg=line.split('/')[-1].split('_')[0]
    if pkg=='termux-licenses':continue
    where=usr/'share/doc'/dict(libdw='libelf',**{'qemu-common':'qemu-system-x86-64-headless'}).get(pkg,pkg)
    if pkg=='ovmf':where=root/'usr/share/doc/ovmf'
    notices=[n for n in where.iterdir() if n.is_file() and n.name.lower().startswith(('copyright','license','copying','readme.ijg','bsd'))]
    if not notices:raise ValueError(pkg)
    for n in notices:
        shutil.copyfile(n,assets/'notices'/(pkg+'-'+n.name+'.txt'))
for name in ['binary.lock','components.json','SOURCES.md']:
    shutil.copyfile(name,assets/name)
