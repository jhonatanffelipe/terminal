#!/bin/bash
# Monta o Ubuntu 24.04 arm64 com zsh, Oh My Zsh, Spaceship e Zinit já configurados (como root).
set -e; cd "$(dirname "$0")/.."; R=$PWD/build/rootfs; S=$PWD/sistema/arquivos; H=$R/home/usuario
[ -e /proc/sys/fs/binfmt_misc/register ] || mount -t binfmt_misc none /proc/sys/fs/binfmt_misc
[ -e /proc/sys/fs/binfmt_misc/qemu-aarch64 ] || cat /usr/lib/binfmt.d/qemu-aarch64.conf > /proc/sys/fs/binfmt_misc/register
debootstrap --variant=minbase --arch=arm64 --components=main,universe --include=ca-certificates noble "$R" http://ports.ubuntu.com/ubuntu-ports
for p in noble noble-updates noble-security; do echo "deb http://ports.ubuntu.com/ubuntu-ports $p main universe restricted multiverse"; done > $R/etc/apt/sources.list
echo 'Acquire::Languages "none";' > $R/etc/apt/apt.conf.d/99nolang; echo 'APT::Sandbox::User "root";' > $R/etc/apt/apt.conf.d/98proot
export DEBIAN_FRONTEND=noninteractive
chroot $R apt-get update; chroot $R apt-get upgrade -y
chroot $R apt-get install -y --no-install-recommends zsh git curl wget nano less eza fzf openssh-client unzip zip xz-utils bzip2 \
  iproute2 iputils-ping procps ncurses-term locales htop tree file jq dialog man-db rsync tzdata bat vim-tiny netcat-openbsd dnsutils
sed -i 's/^# *\(pt_BR.UTF-8\|en_US.UTF-8\)/\1/' $R/etc/locale.gen; chroot $R locale-gen; echo LANG=pt_BR.UTF-8 > $R/etc/default/locale
sed -i '1i usuario:x:0:0:usuario:/home/usuario:/usr/bin/zsh' $R/etc/passwd
printf '127.0.0.1 localhost\n::1 localhost\n' > $R/etc/hosts; echo tablet > $R/etc/hostname
mkdir -p $H/.cache $H/.zsh_cache $H/.local/share/zinit/plugins; cp -r $S/home/. $H/; cp -r $S/usr/. $R/usr/; cp $S/etc/gitconfig $R/etc/; touch $H/.hushlogin
cl() { git clone -q --depth 1 "https://github.com/$1" "$2"; }
cl ohmyzsh/ohmyzsh $H/.oh-my-zsh; cl spaceship-prompt/spaceship-prompt $H/.oh-my-zsh/custom/themes/spaceship-prompt
ln -s spaceship-prompt/spaceship.zsh-theme $H/.oh-my-zsh/custom/themes/spaceship.zsh-theme
Z=$H/.local/share/zinit; cl zdharma-continuum/zinit $Z/zinit.git
for p in zdharma-continuum/{fast-syntax-highlighting,zinit-annex-as-monitor,zinit-annex-bin-gem-node,zinit-annex-patch-dl,zinit-annex-rust} zsh-users/{zsh-autosuggestions,zsh-completions}; do cl $p $Z/plugins/${p/\//---}; done
# Gera o cache do autocomplete no build, para o app abrir rápido.
mount -t proc proc $R/proc; trap "umount $R/proc" EXIT
env -i HOME=/home/usuario USER=usuario TERM=xterm-256color COLORTERM=truecolor LANG=pt_BR.UTF-8 PATH=/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin chroot $R zsh -lic 'cd; zcompile .zshrc; zcompile .zcompdump'
umount $R/proc; trap - EXIT
printf 'nameserver 1.1.1.1\nnameserver 8.8.8.8\n' > $R/etc/resolv.conf; chroot $R apt-get clean; find $R/var/lib/apt/lists -type f -delete
mkdir -p app/assets; tar -C $R --sort=name --format=gnu --hard-dereference --exclude='./dev/*' --exclude='./proc/*' --exclude='./sys/*' --numeric-owner --owner=0 --group=0 -c . | xz -T0 --lzma2=preset=9,dict=16MiB > app/assets/rootfs.tar.xz
