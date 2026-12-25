#!/bin/bash
# Gera o APK sem Gradle nem NDK: clang, javac, dx, aapt, zipalign, apksigner.
# Assinatura: defina CHAVE (arquivo .jks) e SENHA; sem elas, uma chave local é criada.
set -e; cd "$(dirname "$0")/../app"; O=$PWD/../build; UP=$O/up; mkdir -p assets/fonts
cp $UP/fontes/patched-fonts/JetBrainsMono/Ligatures/JetBrainsMonoNerdFontMono-Regular.ttf assets/fonts/jetbrains.ttf; cp $UP/fontes/patched-fonts/FiraCode/FiraCodeNerdFontMono-Regular.ttf assets/fonts/fira.ttf
cp temas.txt assets/; mkdir -p assets/config; A=../sistema/arquivos; cp $A/home/.config/terminal/{joker,listview,tablet}.zsh $A/usr/local/bin/{sudo,tema,cores} $A/etc/gitconfig assets/config/
CHAVE=${CHAVE:-$O/chave.jks}; SENHA=${SENHA:-terminal}; unset JAVA_TOOL_OPTIONS _JAVA_OPTIONS CFLAGS CPPFLAGS LDFLAGS
AJ=$UP/sdk/android-35/android.jar; RJ=$UP/sdk/android-28/android.jar
JD=$(dirname $(find /usr/lib/jvm -name jni.h | head -1)); L=lib/arm64-v8a; rm -rf ./out ./lib; mkdir -p out/gen out/cls out/dex $L
CC="clang --target=aarch64-linux-android26 -fuse-ld=lld -nostdlib -nostdinc -shared -fPIC -O2 -w -Wl,-z,max-page-size=16384 -Wl,--hash-style=both"
$CC -fno-builtin -Wl,-soname,libc.so jni/stub.c -o out/libc.so
$CC -fno-builtin -isystem $(clang -print-resource-dir)/include -isystem /usr/aarch64-linux-gnu/include -I$JD -I$JD/linux -fvisibility=default -Wl,-soname,libtermux.so -Wl,--no-undefined jni/termux.c out/libc.so -o $L/libtermux.so
cp $UP/proot/src/proot $L/libproot.so; cp $UP/proot/src/loader/loader $L/libproot-loader.so
aarch64-linux-gnu-strip $L/libproot.so $L/libtermux.so; aarch64-linux-gnu-strip $L/libproot-loader.so
aapt package -f -m -J out/gen --extra-packages com.termux.view -M AndroidManifest.xml -S res -A assets -I $RJ -0 xz -0 ttf -F out/app.apk
javac -nowarn -encoding UTF-8 -source 8 -target 8 -bootclasspath $AJ -cp /usr/share/java/xz.jar -d out/cls $(find java out/gen -name '*.java') 2>&1 | grep -v "^Note\|warning" || true
mkdir -p out/xz; (cd out/xz; unzip -qo /usr/share/java/xz.jar; rm -rf META-INF module-info.class)
java -Xmx1500m -cp /usr/share/java/com.android.dx.jar com.android.dx.command.Main --dex --min-sdk-version=26 --output=out/dex/classes.dex out/cls out/xz
(cd out/dex; zip -q ../app.apk classes.dex); zip -qr out/app.apk lib
zipalign -f -p 4 out/app.apk out/aligned.apk
[ -f "$CHAVE" ] || keytool -genkeypair -keystore "$CHAVE" -storepass "$SENHA" -keypass "$SENHA" -alias terminal -keyalg RSA -keysize 2048 -validity 20000 -dname "CN=Terminal" 2>/dev/null
apksigner sign --ks "$CHAVE" --ks-pass "pass:$SENHA" --out ../Terminal.apk out/aligned.apk
apksigner verify --verbose ../Terminal.apk | head -4; ls -l ../Terminal.apk
