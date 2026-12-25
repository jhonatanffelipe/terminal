#!/bin/bash
# Baixa as fontes de terceiros usadas no build (Ubuntu 24.04 x86_64, como root).
set -e; cd "$(dirname "$0")/.."; mkdir -p build/up; cd build/up
apt-get update; apt-get install -y aapt apksigner zipalign dalvik-exchange libxz-java clang lld gawk \
  gcc-aarch64-linux-gnu qemu-user-static debootstrap xz-utils unzip zip dpkg-dev openjdk-21-jdk-headless python3-pip
pip install --break-system-packages ziglang
cl() { [ -d "$2" ] || git clone -q --depth 1 "https://github.com/$1" "$2"; }
cl termux/termux-app termux-app
cl termux/proot proot
[ -d fontes ] || git clone -q --depth 1 --filter=blob:none --sparse https://github.com/ryanoasis/nerd-fonts fontes
git -C fontes sparse-checkout set --no-cone '/patched-fonts/JetBrainsMono/Ligatures/JetBrainsMonoNerdFontMono-Regular.ttf' '/patched-fonts/FiraCode/FiraCodeNerdFontMono-Regular.ttf'
[ -d sdk ] || git clone -q --depth 1 --filter=blob:none --no-checkout https://github.com/Sable/android-platforms sdk
git -C sdk checkout HEAD -- android-28/android.jar android-35/android.jar
[ -d talloc ] || { sed -i 's/^Types: deb$/Types: deb deb-src/' /etc/apt/sources.list.d/ubuntu.sources; apt-get update; apt-get source --download-only talloc; mkdir talloc; tar xf talloc_*.orig.tar.gz -C talloc --strip-components=1; }
