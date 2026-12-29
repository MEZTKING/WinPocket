#!/usr/bin/env bash
# Run in a disposable Linux workspace with QEMU and a JDK, no Windows media required.
set -euo pipefail
cd "$(dirname "$0")"
tmp=$(mktemp -d)
trap 'if [[ -n ${pid:-} ]]; then kill "$pid" 2>/dev/null || true; fi; rm -rf "$tmp"' EXIT
bash -n assets/WinPocket.sh
sed '1,/^proot-distro .*GUEST/d; /^GUEST$/d' assets/WinPocket.sh >"$tmp/guest"
bash -n "$tmp/guest"
javac -d "$tmp" Rfb.java Smoke.java
head -c 4 /dev/urandom | od -An -tx1 | tr -d ' \n' >"$tmp/pass"
qemu-system-x86_64 -accel tcg -m 256 -display none -object secret,id=p,file="$tmp/pass" -vnc 127.0.0.1:7,password-secret=p -nic none -monitor none -serial none &
pid=$!
sleep 2
kill -0 "$pid"
timeout 10 java -cp "$tmp" io.meztking.winpocket.Smoke <"$tmp/pass"
