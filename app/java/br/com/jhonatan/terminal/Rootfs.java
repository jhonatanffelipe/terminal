package br.com.jhonatan.terminal;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.ConnectivityManager;
import android.net.LinkProperties;
import android.os.Environment;
import android.os.StatFs;
import android.system.Os;

import org.tukaani.xz.XZInputStream;

import java.io.BufferedInputStream;
import java.io.BufferedReader;
import java.io.EOFException;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.FileReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.InetAddress;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.TimeZone;

/** Instala o Ubuntu embutido no APK e monta a linha de comando do proot. */
final class Rootfs {

    interface Progress { void onProgress(int percent); }

    /** Versão dos arquivos de configuração; aumente para atualizar instalações antigas. */
    private static final int CONFIG = 2;
    private static final long NEEDED = 900L * 1024 * 1024;

    static File dir(Context c) { return new File(c.getFilesDir(), "ubuntu"); }

    static boolean installed(Context c) { return new File(dir(c), "usr/bin/env").exists(); }

    static void install(Context c, Progress p) throws Exception {
        File tmp = new File(c.getFilesDir(), "ubuntu.tmp");
        delete(tmp);
        delete(dir(c));
        if (new StatFs(c.getFilesDir().getPath()).getAvailableBytes() < NEEDED)
            throw new IOException("Espaço insuficiente: libere cerca de 1 GB no tablet.");
        if (!tmp.mkdirs()) throw new IOException("Não foi possível criar a pasta do sistema.");
        InputStream raw = c.getAssets().open("rootfs.tar.xz");
        try {
            CountingStream counter = new CountingStream(raw, c.getAssets().openFd("rootfs.tar.xz").getLength(), p);
            InputStream in = new BufferedInputStream(new XZInputStream(new BufferedInputStream(counter, 1 << 16)), 1 << 16);
            untar(in, tmp);
        } finally {
            raw.close();
        }
        if (!tmp.renameTo(dir(c))) throw new IOException("Não foi possível concluir a instalação.");
    }

    // ── usuário e configuração ─────────────────────────────────────────

    static String usuario(Context c) {
        return c.getSharedPreferences("prefs", Context.MODE_PRIVATE).getString("usuario", "usuario");
    }

    /** Transforma o que foi digitado em nome de usuário do Linux: "João Silva" vira "joao-silva". */
    static String normalizar(String s) {
        String n = Normalizer.normalize(s.trim(), Normalizer.Form.NFD).replaceAll("\\p{M}+", "")
            .toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z0-9_]+", "-").replaceAll("^[-0-9]+", "").replaceAll("-+$", "");
        return n.length() > 24 ? n.substring(0, 24).replaceAll("-+$", "") : n;
    }

    private static List<String> linhas(File f) throws IOException {
        List<String> l = new ArrayList<String>();
        BufferedReader r = new BufferedReader(new InputStreamReader(new FileInputStream(f), StandardCharsets.UTF_8));
        String s;
        while ((s = r.readLine()) != null) l.add(s);
        r.close();
        return l;
    }

    private static String juntar(List<String> l) {
        StringBuilder b = new StringBuilder();
        for (String s : l) b.append(s).append('\n');
        return b.toString();
    }

    /** O usuário que existe hoje no sistema instalado, ou null. */
    static String usuarioInstalado(Context c) {
        try {
            for (String l : linhas(new File(dir(c), "etc/passwd"))) {
                String[] f = l.split(":");
                if (f.length > 5 && f[2].equals("0") && f[5].startsWith("/home/")) return f[0];
            }
        } catch (IOException ignored) { }
        return null;
    }

    /** Nomes que já pertencem ao próprio Ubuntu. */
    static boolean reservado(Context c, String nome) {
        if (nome.equals("root")) return true;
        try {
            for (String l : linhas(new File(dir(c), "etc/passwd")))
                if (l.startsWith(nome + ":") && !l.contains(":/home/" + nome + ":")) return true;
        } catch (IOException ignored) { }
        return (" daemon bin sys sync games man lp mail news uucp proxy www-data backup list irc nobody ").contains(" " + nome + " ");
    }

    /** Aplica o nome escolhido e atualiza a configuração do shell. Rode sem abas abertas. */
    static void preparar(Context c) throws Exception {
        String novo = usuario(c), antigo = usuarioInstalado(c);
        if (antigo != null && !antigo.equals(novo)) renomear(c, antigo, novo);
        SharedPreferences p = c.getSharedPreferences("prefs", Context.MODE_PRIVATE);
        if (p.getInt("config", 1) < CONFIG) {
            atualizar(c, new File(dir(c), "home/" + novo));
            p.edit().putInt("config", CONFIG).apply();
        }
    }

    private static void renomear(Context c, String antigo, String novo) throws Exception {
        File base = new File(dir(c), "home"), de = new File(base, antigo), para = new File(base, novo);
        if (de.isDirectory() && !para.exists() && !de.renameTo(para)) throw new IOException("Não foi possível renomear a pasta do usuário.");
        File pw = new File(dir(c), "etc/passwd");
        List<String> l = linhas(pw);
        for (int i = 0; i < l.size(); i++)
            if (l.get(i).startsWith(antigo + ":") && l.get(i).contains(":/home/" + antigo + ":"))
                l.set(i, novo + ":x:0:0:" + novo + ":/home/" + novo + ":/usr/bin/zsh");
        write(pw, juntar(l));
        String a = "/home/" + antigo + "/", n = "/home/" + novo + "/";
        religar(new File(para, ".local/share/zinit"), a, n);
        File dump = new File(para, ".zcompdump");
        if (dump.exists()) {
            write(dump, juntar(linhas(dump)).replace(a, n));
            new File(para, ".zcompdump.zwc").delete();
        }
    }

    /** Corrige links simbólicos que apontavam para a pasta com o nome antigo. */
    private static void religar(File f, String a, String n) {
        try {
            if (android.system.OsConstants.S_ISLNK(Os.lstat(f.getPath()).st_mode)) {
                String alvo = Os.readlink(f.getPath());
                if (alvo.startsWith(a) && f.delete()) Os.symlink(n + alvo.substring(a.length()), f.getPath());
                return;
            }
        } catch (Exception e) {
            return;
        }
        File[] l = f.listFiles();
        if (l != null) for (File x : l) if (!x.getName().equals(".git")) religar(x, a, n);
    }

    private static void copiar(Context c, String asset, File para, int modo) throws Exception {
        para.getParentFile().mkdirs();
        InputStream in = c.getAssets().open("config/" + asset);
        FileOutputStream o = new FileOutputStream(para);
        byte[] b = new byte[8192];
        int n;
        while ((n = in.read(b)) > 0) o.write(b, 0, n);
        o.close();
        in.close();
        Os.chmod(para.getPath(), modo);
    }

    private static void atualizar(Context c, File home) throws Exception {
        for (String s : new String[]{"joker.zsh", "listview.zsh", "tablet.zsh"})
            copiar(c, s, new File(home, ".config/terminal/" + s), 0644);
        for (String s : new String[]{"cores", "tema", "sudo"})
            copiar(c, s, new File(dir(c), "usr/local/bin/" + s), 0755);
        File git = new File(dir(c), "etc/gitconfig");
        if (!git.exists()) copiar(c, "gitconfig", git, 0644);
        // No .zshrc só mexe nas linhas conhecidas, para manter o que a pessoa editou.
        File rc = new File(home, ".zshrc");
        if (rc.exists()) {
            String t = juntar(linhas(rc)).replace("STYLE='fg=#6272a4'", "STYLE='fg=8'").replace("batcat --theme=Dracula", "batcat --theme=ansi")
                .replace("atlas() { cd ~/www/atlas; }", "atlas() { cd /sdcard/www/atlas 2>/dev/null || cd ~/www/atlas; }");
            if (!t.contains("terminal/tablet.zsh")) t += "\nsource ~/.config/terminal/tablet.zsh\n";
            write(rc, t);
        }
    }

    // ── tar (ustar + nomes longos do GNU) ──────────────────────────────

    static void untar(InputStream in, File root) throws Exception {
        byte[] h = new byte[512];
        byte[] buf = new byte[1 << 16];
        String longName = null, longLink = null;
        while (true) {
            readFully(in, h, 512);
            if (h[0] == 0) break;
            long size = octal(h, 124, 12);
            int mode = (int) octal(h, 100, 8) & 0777;
            char type = (char) h[156];
            if (type == 'L' || type == 'K') {
                byte[] b = new byte[(int) size];
                readFully(in, b, b.length);
                skip(in, pad(size), buf);
                String s = str(b, 0, b.length);
                if (type == 'L') longName = s; else longLink = s;
                continue;
            }
            String name = longName != null ? longName : str(h, 0, 100);
            String link = longLink != null ? longLink : str(h, 157, 100);
            longName = longLink = null;
            if (name.startsWith("./")) name = name.substring(2);
            while (name.endsWith("/")) name = name.substring(0, name.length() - 1);
            if (name.isEmpty() || name.equals(".") || ("/" + name + "/").contains("/../")) {
                skip(in, size + pad(size), buf);
                continue;
            }
            File f = new File(root, name);
            if (type == '5') {
                if (!f.isDirectory() && !f.mkdirs()) throw new IOException("mkdir " + name);
                Os.chmod(f.getPath(), mode | 0700);
            } else if (type == '2') {
                Os.symlink(link, f.getPath());
            } else if (type == '0' || type == 0) {
                FileOutputStream out = new FileOutputStream(f);
                try {
                    long left = size;
                    while (left > 0) {
                        int n = in.read(buf, 0, (int) Math.min(buf.length, left));
                        if (n < 0) throw new EOFException();
                        out.write(buf, 0, n);
                        left -= n;
                    }
                } finally {
                    out.close();
                }
                Os.chmod(f.getPath(), mode | 0600);
                f.setLastModified(octal(h, 136, 12) * 1000);
                skip(in, pad(size), buf);
            } else {
                skip(in, size + pad(size), buf);
            }
        }
        // Consome o fim do arquivo, para o XZ conferir a integridade.
        while (in.read(buf) >= 0) { }
    }

    private static long pad(long size) { return (512 - size % 512) % 512; }

    private static void readFully(InputStream in, byte[] b, int len) throws IOException {
        int off = 0;
        while (off < len) {
            int n = in.read(b, off, len - off);
            if (n < 0) throw new EOFException("Pacote do sistema incompleto");
            off += n;
        }
    }

    private static void skip(InputStream in, long n, byte[] buf) throws IOException {
        while (n > 0) {
            int r = in.read(buf, 0, (int) Math.min(buf.length, n));
            if (r < 0) throw new EOFException();
            n -= r;
        }
    }

    private static String str(byte[] b, int off, int len) {
        int e = off;
        while (e < off + len && b[e] != 0) e++;
        return new String(b, off, e - off, StandardCharsets.UTF_8);
    }

    private static long octal(byte[] b, int off, int len) {
        long v = 0;
        for (int i = off; i < off + len; i++) if (b[i] >= '0' && b[i] <= '7') v = v * 8 + b[i] - '0';
        return v;
    }

    static void delete(File f) {
        // Não segue links simbólicos: apaga só o link.
        boolean link;
        try {
            link = android.system.OsConstants.S_ISLNK(Os.lstat(f.getPath()).st_mode);
        } catch (Exception e) {
            return;
        }
        if (!link && f.isDirectory()) {
            File[] l = f.listFiles();
            if (l != null) for (File x : l) delete(x);
        }
        f.delete();
    }

    private static final class CountingStream extends InputStream {
        private final InputStream in; private final long total; private final Progress p;
        private long done; private int last = -1;
        CountingStream(InputStream in, long total, Progress p) { this.in = in; this.total = Math.max(1, total); this.p = p; }
        private void add(long n) {
            if (n > 0) done += n;
            int pc = (int) (done * 100 / total);
            if (pc != last) { last = pc; p.onProgress(Math.min(100, pc)); }
        }
        @Override public int read() throws IOException { int r = in.read(); if (r >= 0) add(1); return r; }
        @Override public int read(byte[] b, int o, int l) throws IOException { int r = in.read(b, o, l); add(r); return r; }
    }

    // ── execução ───────────────────────────────────────────────────────

    /** DNS da rede atual do tablet, com servidores públicos como reserva. */
    static void writeDns(Context c) {
        List<String> dns = new ArrayList<String>();
        try {
            ConnectivityManager cm = (ConnectivityManager) c.getSystemService(Context.CONNECTIVITY_SERVICE);
            LinkProperties lp = cm.getLinkProperties(cm.getActiveNetwork());
            if (lp != null) for (InetAddress a : lp.getDnsServers())
                if (!a.isLinkLocalAddress() && dns.size() < 2) dns.add(a.getHostAddress());
        } catch (Exception ignored) { }
        dns.add("1.1.1.1");
        if (dns.size() < 3) dns.add("8.8.8.8");
        StringBuilder s = new StringBuilder();
        for (String d : dns) s.append("nameserver ").append(d).append('\n');
        write(new File(dir(c), "etc/resolv.conf"), s.toString());
    }

    /** Dá nome aos grupos do Android, para o Ubuntu não reclamar de grupos desconhecidos. */
    static void writeGroups(Context c) {
        File f = new File(dir(c), "etc/group");
        try {
            StringBuilder out = new StringBuilder();
            BufferedReader r = new BufferedReader(new FileReader(f));
            String l;
            while ((l = r.readLine()) != null) if (!l.startsWith("android_")) out.append(l).append('\n');
            r.close();
            r = new BufferedReader(new FileReader("/proc/self/status"));
            while ((l = r.readLine()) != null) {
                if (l.startsWith("Groups:")) {
                    for (String g : (l.substring(7).trim() + " " + android.os.Process.myUid()).split("\\s+"))
                        if (!g.isEmpty() && !out.toString().contains(":" + g + ":"))
                            out.append("android_").append(g).append(":x:").append(g).append(":\n");
                }
            }
            r.close();
            write(f, out.toString());
        } catch (Exception ignored) { }
    }

    private static void write(File f, String s) {
        try {
            FileOutputStream o = new FileOutputStream(f);
            o.write(s.getBytes(StandardCharsets.UTF_8));
            o.close();
        } catch (IOException ignored) { }
    }

    private static boolean readable(String path) {
        try {
            FileInputStream i = new FileInputStream(path);
            int n = i.read();
            i.close();
            return n >= 0;
        } catch (Exception e) {
            return false;
        }
    }

    static String prootPath(Context c) { return c.getApplicationInfo().nativeLibraryDir + "/libproot.so"; }

    static String[] args(Context c, boolean storage) {
        String root = dir(c).getPath(), user = usuario(c), home = "/home/" + user;
        List<String> a = new ArrayList<String>();
        a.add("proot");
        a.add("--kill-on-exit");
        a.add("--link2symlink");
        a.add("--sysvipc");
        a.add("-0");
        a.add("-L");
        a.add("-r"); a.add(root);
        bind(a, "/dev");
        bind(a, "/dev/urandom:/dev/random");
        bind(a, "/proc");
        bind(a, "/proc/self/fd:/dev/fd");
        bind(a, "/proc/self/fd/0:/dev/stdin");
        bind(a, "/proc/self/fd/1:/dev/stdout");
        bind(a, "/proc/self/fd/2:/dev/stderr");
        bind(a, "/sys");
        bind(a, root + "/tmp:/dev/shm");
        // O Android esconde alguns arquivos do /proc que htop, ps e apt consultam.
        String[] fake = {"loadavg", "stat", "uptime", "version", "vmstat"};
        for (String n : fake)
            if (!readable("/proc/" + n)) bind(a, root + "/usr/share/terminal/proc/" + n + ":/proc/" + n);
        if (storage) bind(a, Environment.getExternalStorageDirectory().getPath() + ":/sdcard");
        a.add("-w"); a.add(storage ? "/sdcard" : home);
        a.add("/usr/bin/env");
        a.add("-i");
        a.add("HOME=" + home);
        a.add("USER=" + user);
        a.add("LOGNAME=" + user);
        if (storage) a.add("TERMINAL_INICIO=/sdcard");
        a.add("SHELL=/usr/bin/zsh");
        a.add("TERM=xterm-256color");
        a.add("COLORTERM=truecolor");
        a.add("LANG=pt_BR.UTF-8");
        a.add("TZ=" + TimeZone.getDefault().getID());
        a.add("TMPDIR=/tmp");
        a.add("PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin:/usr/games:/usr/local/games");
        a.add("/usr/bin/zsh");
        a.add("-l");
        return a.toArray(new String[0]);
    }

    private static void bind(List<String> a, String b) { a.add("-b"); a.add(b); }

    static String[] env(Context c, boolean compat) {
        File tmp = new File(c.getCacheDir(), "proot");
        tmp.mkdirs();
        File l2s = new File(dir(c), ".l2s");
        l2s.mkdirs();
        List<String> e = new ArrayList<String>();
        e.add("PROOT_TMP_DIR=" + tmp.getPath());
        e.add("PROOT_L2S_DIR=" + l2s.getPath());
        e.add("PROOT_LOADER=" + c.getApplicationInfo().nativeLibraryDir + "/libproot-loader.so");
        e.add("PATH=/system/bin");
        if (compat) e.add("PROOT_NO_SECCOMP=1");
        return e.toArray(new String[0]);
    }
}
