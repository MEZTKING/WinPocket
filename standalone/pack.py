"""Pack unmodified Debian arm64 ELF files under Android native library names."""
from pathlib import Path
import shutil, subprocess, re, sys, json, hashlib
root=Path(sys.argv[1]).absolute()
libs=root/'usr/lib/aarch64-linux-gnu'
dest=Path("native/lib/arm64-v8a")
assets=Path("assets")
for d in [dest,assets/'rom',assets/'notices']:d.mkdir(exist_ok=True,parents=True)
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
        child=libs/dep
        if not child.exists():child=libs/'swtpm'/dep
        elf(child)
elf(libs/'ld-linux-aarch64.so.1','libloader.so')
elf(root/'usr/bin/qemu-system-x86_64','libpc.so')
elf(root/'usr/bin/swtpm','libtpm.so')
(assets/'map.txt').write_text(''.join(f'{k} {v}\n' for k,v in aliases.items()))
for f in ['OVMF/OVMF_CODE_4M.ms.fd','OVMF/OVMF_VARS_4M.ms.fd','seabios/vgabios-stdvga.bin','qemu/kvmvapic.bin','qemu/efi-e1000e.rom']:
    copy(root/'usr/share'/f,assets/'rom'/Path(f).name)
print(len(aliases),'native files')
Path('components.json').write_text(json.dumps(files,indent=2)+'\n')
(assets/'rom/keymaps').mkdir(exist_ok=True)
shutil.copyfile(root/'usr/share/qemu/keymaps/en-us',assets/'rom/keymaps/en-us')
for line in Path('binary.lock').read_text().splitlines():
    pkg=line.split('/')[-1].split('_')[0]
    notice=root/'usr/share/doc'/pkg/'copyright'
    if not notice.is_file():raise RuntimeError('missing notice '+pkg)
    shutil.copyfile(notice,assets/'notices'/(pkg+'.txt'))
for name in ['binary.lock','source.lock','components.json']:
    shutil.copyfile(name,assets/name)
android='data/data/com.termux/files/usr/glibc/lib/'
for name in ['ld-linux-aarch64.so.1','libc.so.6','libm.so.6']:
    alias=aliases[name]
    del files['usr/lib/aarch64-linux-gnu/'+name]
    copy(root/android/name,dest/alias)
    (dest/alias).chmod(0o755)
Path('components.json').write_text(json.dumps(files,indent=2)+'\n')
for name in ['android.lock','components.json','android-runtime.txt']:
    shutil.copyfile(name,assets/name)
for name in ['LGPL-2.1','LGPL-3','GPL-3']:
    shutil.copyfile(Path('/usr/share/common-licenses')/name,assets/'notices'/(name+'.txt'))
