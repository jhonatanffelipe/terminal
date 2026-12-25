#!/bin/bash
# Compila o proot (fork do Termux) estático com musl, usando o zig como compilador cruzado.
set -e; cd "$(dirname "$0")/.."; B=$PWD/build; T=$B/talloc-musl; mkdir -p $T/sys
printf '#!/bin/sh\nexec python3 -m ziglang cc -target aarch64-linux-musl -fno-sanitize=all "$@"\n' > $B/zcc; chmod +x $B/zcc
cp nativo/compat_musl.h $T/; cp nativo/talloc_replace.h build/up/talloc/replace.h; cp build/up/talloc/talloc.h $T/; cp /usr/include/x86_64-linux-gnu/sys/queue.h $T/sys/
$B/zcc -O2 -w -Ibuild/up/talloc -c build/up/talloc/talloc.c -o $T/talloc.o; python3 -m ziglang ar rcs $T/libtalloc.a $T/talloc.o
cd build/up/proot/src; sed -i 's/^proot: | loader\/loader-m32/#&/' GNUmakefile
M="make V=1 STRIP=aarch64-linux-gnu-strip OBJCOPY=aarch64-linux-gnu-objcopy OBJDUMP=aarch64-linux-gnu-objdump PROOT_UNBUNDLE_LOADER=/x"
$M CC=aarch64-linux-gnu-gcc loader/loader
CPPFLAGS="-I$T -w -D_LARGEFILE64_SOURCE -include $T/compat_musl.h" CFLAGS=-DNDEBUG LDFLAGS="-static -L$T -Wl,-z,max-page-size=16384" $M CC=$B/zcc proot
