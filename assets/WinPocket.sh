#!/data/data/com.termux/files/usr/bin/bash
# WinPocket • local x64 PC for Android • experimental
set -eu
umask 077
action=${1:-menu}
if [ "$action" = menu ]; then
  printf '%s\n' 'WinPocket | Local Windows 11' '1  Prepare emulator' '2  Boot Windows installer' '3  Start Windows' '4  Test UEFI for 90 seconds (no ISO)' '5  Check storage'
  read -rp 'Choose 1–5 > ' choice
  case $choice in 1) action=setup;;2) action=install;;3) action=start;;4) action='test';;5) action=status;;*) exit 1;;esac
fi
case "$action" in setup|install|start|test|status) ;; *) echo 'Use setup, install, start, test or status'; exit 2;; esac
command -v termux-info >/dev/null || { echo 'Run in Termux on Android.'; exit 1; }
home="$HOME/.winpocket"
mkdir -p "$home"
if [ "$action" = setup ]; then
  pkg update -y
  pkg install -y proot-distro
  if ! proot-distro login wp11 -- true >/dev/null 2>&1; then
    proot-distro install debian:trixie --name wp11
  fi
  if [ ! -d "$HOME/storage/downloads" ]; then termux-setup-storage; fi
fi
command -v proot-distro >/dev/null || { echo 'Run setup first.'; exit 1; }
args=(login --isolated --bind "$home:/vm")
if [ "$action" = install ]; then
  iso="$HOME/storage/downloads/Win11.iso"
  [ -r "$iso" ] || { echo 'Save the Microsoft x64 DVD image as Download/Win11.iso and allow Termux storage access.'; exit 1; }
  args+=(--bind "$(realpath "$iso"):/win.iso")
fi
proot-distro "${args[@]}" wp11 -- bash -s -- "$action" <<'GUEST'
set -eu
umask 077
cd /vm
mode=$1
if [ "$mode" = setup ]; then
  export DEBIAN_FRONTEND=noninteractive
  apt-get -o APT::Sandbox::User=root update
  apt-get -o APT::Sandbox::User=root install -y --no-install-recommends qemu-system-x86 qemu-utils ovmf swtpm libslirp0 util-linux
  qemu-system-x86_64 --version
  echo 'Ready for firmware test. Reopen this script and select 4.'
  exit
fi
df -h .
if [ "$mode" = status ]; then du -sh .; exit; fi
exec 9>.lock
flock -n 9 || { echo 'Another VM is running.'; exit 1; }
code=/usr/share/OVMF/OVMF_CODE_4M.ms.fd
vars=/usr/share/OVMF/OVMF_VARS_4M.ms.fd
[ -r "$code" ] && [ -r "$vars" ] || { echo 'Missing OVMF. Run setup.'; exit 1; }
dvd=()
timer=()
case $mode in
  install)
    [ "$(stat -c %s /win.iso)" -gt 3000000000 ] || { echo 'Incomplete DVD image.'; exit 1; }
    if [ ! -f disk.qcow2 ]; then
      [ "$(df -Pk . | awk 'END{print $4}')" -ge 94371840 ] || { echo 'Free at least 90 GiB after downloading the ISO.'; exit 1; }
      qemu-img create -f qcow2 disk.tmp 80G
      mv disk.tmp disk.qcow2
    fi
    dvd=(-drive 'file=/win.iso,media=cdrom,readonly=on,format=raw,index=2' -boot 'once=d,menu=on')
    echo 'Press Space in the viewer on the first DVD prompt only. If missed, use Esc then Boot Manager and select the DVD.'
    ;;
  start) [ -s disk.qcow2 ] || { echo 'Run install first.'; exit 1; };;
  test) timer=(timeout 90); echo 'Check for the UEFI screen. This test ends automatically.';;
esac
if [ "$mode" = test ]; then
  mkdir -p check
  cd check
  qemu-img create -f qcow2 disk.qcow2 1G
elif [ -s nvram.fd ] && [ ! -d tpm ]; then
  echo "Missing TPM state. Restore your backup before starting."; exit 1
elif [ ! -s nvram.fd ] && [ -d tpm ]; then
  echo 'Missing firmware state. Restore your backup before starting.'; exit 1
fi
if [ ! -s nvram.fd ]; then cp "$vars" nvram.tmp; mv nvram.tmp nvram.fd; fi
mkdir -p tpm
rm -f /tmp/wp11.sock
head -c 128 /dev/urandom | tr -dc A-Za-z0-9 | head -c 8 >pass
[ "$(wc -c <pass)" -eq 8 ]
swtpm socket --tpm2 --tpmstate dir=tpm --ctrl type=unixio,path=/tmp/wp11.sock &
pid=$!
cleanup() { kill "$pid" 2>/dev/null || true; wait "$pid" 2>/dev/null || true; rm -f pass /tmp/wp11.sock; }
trap cleanup EXIT
for _ in {1..100}; do [ -S /tmp/wp11.sock ] && break; kill -0 "$pid" 2>/dev/null || break; sleep .1; done
[ -S /tmp/wp11.sock ] || { echo 'TPM did not start.'; exit 1; }
printf 'Local VNC host 127.0.0.1  Port 5907  Password %s\n' "$(cat pass)"
echo 'Leave Termux running. Use Shut down inside Windows.'
rc=0
"${timer[@]}" qemu-system-x86_64 -name WinPocket \
  -machine q35,smm=on -accel tcg,thread=multi -cpu max -smp 2,cores=2 -m 4096 \
  -global driver=cfi.pflash01,property=secure,value=on \
  -drive if=pflash,unit=0,format=raw,readonly=on,file="$code" \
  -drive if=pflash,unit=1,format=raw,file=nvram.fd \
  -chardev socket,id=tp,path=/tmp/wp11.sock -tpmdev emulator,id=tpm0,chardev=tp -device tpm-tis,tpmdev=tpm0 \
  -drive file=disk.qcow2,format=qcow2,index=0,media=disk "${dvd[@]}" \
  -device qemu-xhci -device usb-tablet -vga std -nic user,model=e1000e \
  -display none -object secret,id=localpass,file=pass -vnc 127.0.0.1:7,password-secret=localpass \
  -monitor none -serial none || rc=$?
if [ "$mode" = test ] && [ "$rc" = 124 ]; then echo 'Test timer finished.'; exit 0; fi
exit "$rc"
GUEST
