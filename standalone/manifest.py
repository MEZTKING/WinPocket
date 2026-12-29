"""Generate update.txt from the verified signed output, after copying to downloads."""
import hashlib, pathlib, subprocess, re, sys
apk = pathlib.Path(sys.argv[1])
subprocess.run(['apksigner','verify',str(apk)],check=True)
line = subprocess.check_output(['aapt','dump','badging',str(apk)],text=True).splitlines()[0]
m = re.match(r"package: name='io.meztking.winpocket.local' versionCode='([0-9]+)' versionName='([0-9]+\.[0-9]+\.[0-9]+)'",line)
if not m or apk.name != 'WinPocket-'+m[2]+'.apk':
    sys.exit('Check package and filename')
print(m[1],m[2],apk.stat().st_size,hashlib.sha256(apk.read_bytes()).hexdigest())
