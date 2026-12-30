# WinPocket 0.3.2 runtime sources

The Android executables and dependency libraries are derived from Termux main ARM64 packages. The build script resolver.py replaces the fixed Termux resolver path in libslirp with ./resolv.conf in the private virtual machine directory. The APK contains the package notices under assets/notices. See binary.lock for the package versions, hashes and download URLs and components.json for the installed file mapping. The Android linker and core libraries are supplied by the device.

- QEMU 11.1.4 source https://download.qemu.org/qemu-11.1.4.tar.xz
- swtpm 0.10.2 source https://github.com/stefanberger/swtpm/releases/tag/v0.10.2
- Termux Android build scripts, patches and upstream source links https://github.com/termux/termux-packages/tree/master/packages
- OVMF source https://sources.debian.org/src/edk2/2025.02-8+deb13u1/

Each Termux package uses its package directory or parent package. Consult the package build.sh for source URLs, patches and configuration. See the source links below for package recipes.

- alsa-lib · [build recipe and history](https://github.com/termux/termux-packages/commits/master/packages/alsa-lib)

- argp · [build recipe and history](https://github.com/termux/termux-packages/commits/master/packages/argp)

- dbus · [build recipe and history](https://github.com/termux/termux-packages/commits/master/packages/dbus)

- dtc · [build recipe and history](https://github.com/termux/termux-packages/commits/master/packages/dtc)

- glib · [build recipe and history](https://github.com/termux/termux-packages/commits/master/packages/glib)

- gst-plugins-base · [build recipe and history](https://github.com/termux/termux-packages/commits/master/packages/gst-plugins-base)

- gstreamer · [build recipe and history](https://github.com/termux/termux-packages/commits/master/packages/gstreamer)

- jack2 · [build recipe and history](https://github.com/termux/termux-packages/commits/master/packages/jack2)

- json-glib · [build recipe and history](https://github.com/termux/termux-packages/commits/master/packages/json-glib)

- libandroid-execinfo · [build recipe and history](https://github.com/termux/termux-packages/commits/master/packages/libandroid-execinfo)

- libandroid-shmem · [build recipe and history](https://github.com/termux/termux-packages/commits/master/packages/libandroid-shmem)

- libandroid-support · [build recipe and history](https://github.com/termux/termux-packages/commits/master/packages/libandroid-support)

- libandroid-sysv-semaphore · [build recipe and history](https://github.com/termux/termux-packages/commits/master/packages/libandroid-sysv-semaphore)

- libbz2 · [build recipe and history](https://github.com/termux/termux-packages/commits/master/packages/libbz2)

- libc++ · [build recipe and history](https://github.com/termux/termux-packages/commits/master/packages/libcxx)

- libcurl · [build recipe and history](https://github.com/termux/termux-packages/commits/master/packages/libcurl)

- libdb · [build recipe and history](https://github.com/termux/termux-packages/commits/master/packages/libdb)

- libdw · [build recipe and history](https://github.com/termux/termux-packages/commits/master/packages/elfutils)

- libelf · [build recipe and history](https://github.com/termux/termux-packages/commits/master/packages/elfutils)

- libffi · [build recipe and history](https://github.com/termux/termux-packages/commits/master/packages/libffi)

- libflac · [build recipe and history](https://github.com/termux/termux-packages/commits/master/packages/libflac)

- libgmp · [build recipe and history](https://github.com/termux/termux-packages/commits/master/packages/libgmp)

- libgnutls · [build recipe and history](https://github.com/termux/termux-packages/commits/master/packages/libgnutls)

- libiconv · [build recipe and history](https://github.com/termux/termux-packages/commits/master/packages/libiconv)

- libidn2 · [build recipe and history](https://github.com/termux/termux-packages/commits/master/packages/libidn2)

- libjpeg-turbo · [build recipe and history](https://github.com/termux/termux-packages/commits/master/packages/libjpeg-turbo)

- liblz4 · [build recipe and history](https://github.com/termux/termux-packages/commits/master/packages/liblz4)

- liblzma · [build recipe and history](https://github.com/termux/termux-packages/commits/master/packages/liblzma)

- liblzo · [build recipe and history](https://github.com/termux/termux-packages/commits/master/packages/liblzo)

- libmp3lame · [build recipe and history](https://github.com/termux/termux-packages/commits/master/packages/libmp3lame)

- libmpg123 · [build recipe and history](https://github.com/termux/termux-packages/commits/master/packages/libmpg123)

- libnettle · [build recipe and history](https://github.com/termux/termux-packages/commits/master/packages/libnettle)

- libnghttp2 · [build recipe and history](https://github.com/termux/termux-packages/commits/master/packages/libnghttp2)

- libnghttp3 · [build recipe and history](https://github.com/termux/termux-packages/commits/master/packages/libnghttp3)

- libngtcp2 · [build recipe and history](https://github.com/termux/termux-packages/commits/master/packages/libngtcp2)

- libogg · [build recipe and history](https://github.com/termux/termux-packages/commits/master/packages/libogg)

- libopus · [build recipe and history](https://github.com/termux/termux-packages/commits/master/packages/libopus)

- liborc · [build recipe and history](https://github.com/termux/termux-packages/commits/master/packages/liborc)

- libpixman · [build recipe and history](https://github.com/termux/termux-packages/commits/master/packages/libpixman)

- libpng · [build recipe and history](https://github.com/termux/termux-packages/commits/master/packages/libpng)

- libsamplerate · [build recipe and history](https://github.com/termux/termux-packages/commits/master/packages/libsamplerate)

- libsasl · [build recipe and history](https://github.com/termux/termux-packages/commits/master/packages/libsasl)

- libseccomp · [build recipe and history](https://github.com/termux/termux-packages/commits/master/packages/libseccomp)

- libslirp · [build recipe and history](https://github.com/termux/termux-packages/commits/master/packages/libslirp)

- libsndfile · [build recipe and history](https://github.com/termux/termux-packages/commits/master/packages/libsndfile)

- libspice-server · [build recipe and history](https://github.com/termux/termux-packages/commits/master/packages/libspice-server)

- libssh2 · [build recipe and history](https://github.com/termux/termux-packages/commits/master/packages/libssh2)

- libssh · [build recipe and history](https://github.com/termux/termux-packages/commits/master/packages/libssh)

- libtasn1 · [build recipe and history](https://github.com/termux/termux-packages/commits/master/packages/libtasn1)

- libtpms · [build recipe and history](https://github.com/termux/termux-packages/commits/master/packages/libtpms)

- libunistring · [build recipe and history](https://github.com/termux/termux-packages/commits/master/packages/libunistring)

- libusb · [build recipe and history](https://github.com/termux/termux-packages/commits/master/packages/libusb)

- libusbredir · [build recipe and history](https://github.com/termux/termux-packages/commits/master/packages/libusbredir)

- libvorbis · [build recipe and history](https://github.com/termux/termux-packages/commits/master/packages/libvorbis)

- ncurses · [build recipe and history](https://github.com/termux/termux-packages/commits/master/packages/ncurses)

- openssl · [build recipe and history](https://github.com/termux/termux-packages/commits/master/packages/openssl)

- p11-kit · [build recipe and history](https://github.com/termux/termux-packages/commits/master/packages/p11-kit)

- pcre2 · [build recipe and history](https://github.com/termux/termux-packages/commits/master/packages/pcre2)

- pulseaudio · [build recipe and history](https://github.com/termux/termux-packages/commits/master/packages/pulseaudio)

- qemu-common · [build recipe and history](https://github.com/termux/termux-packages/commits/master/packages/qemu-system-x86-64-headless)

- qemu-system-x86-64-headless · [build recipe and history](https://github.com/termux/termux-packages/commits/master/packages/qemu-system-x86-64-headless)

- swtpm · [build recipe and history](https://github.com/termux/termux-packages/commits/master/packages/swtpm)

- zlib · [build recipe and history](https://github.com/termux/termux-packages/commits/master/packages/zlib)

- zstd · [build recipe and history](https://github.com/termux/termux-packages/commits/master/packages/zstd)

- termux-licenses · [build recipe and history](https://github.com/termux/termux-packages/commits/master/packages/termux-licenses)
