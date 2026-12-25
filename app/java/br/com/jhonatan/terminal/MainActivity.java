package br.com.jhonatan.terminal;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.RippleDrawable;
import android.content.res.ColorStateList;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.text.TextUtils;
import android.util.Log;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.Menu;
import android.view.MenuItem;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.InputMethodManager;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import com.termux.terminal.TerminalColors;
import com.termux.terminal.TerminalSession;
import com.termux.terminal.TerminalSessionClient;
import com.termux.view.TerminalView;
import com.termux.view.TerminalViewClient;

import java.util.ArrayList;
import java.util.Properties;

public final class MainActivity extends Activity implements TerminalSessionClient, TerminalViewClient {

    static MainActivity instance;

    // Paleta Dracula
    static final int BG = 0xff282a36, BAR = 0xff21222c, LINE = 0xff44475a, FG = 0xfff8f8f2,
        COMMENT = 0xff6272a4, PURPLE = 0xffbd93f9, PINK = 0xffff79c6;

    private SharedPreferences prefs;
    private TerminalView term;
    private LinearLayout root, tabs, keys;
    private HorizontalScrollView tabScroll;
    private View installer;
    private ProgressBar bar;
    private TextView installText;
    private int fontSize;
    private boolean ctrl, alt, installing;
    private TextView ctrlKey, altKey;
    private Typeface uiFont;

    private ArrayList<TerminalSession> sessions() { return SessionService.sessions; }

    // ── ciclo de vida ──────────────────────────────────────────────────

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        instance = this;
        prefs = getSharedPreferences("prefs", MODE_PRIVATE);
        applyDracula();
        fontSize = prefs.getInt("font", dp(15));
        uiFont = Typeface.createFromAsset(getAssets(), "fonts/jetbrains.ttf");

        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);
        buildTopBar();

        FrameLayout center = new FrameLayout(this);
        term = new TerminalView(this, null);
        term.setTerminalViewClient(this);
        term.setTextSize(fontSize);
        term.setTypeface(font());
        term.setFocusable(true);
        term.setFocusableInTouchMode(true);
        term.setKeepScreenOn(false);
        FrameLayout.LayoutParams tp = new FrameLayout.LayoutParams(-1, -1);
        tp.setMargins(dp(10), dp(8), dp(10), dp(4));
        center.addView(term, tp);
        installer = buildInstaller();
        center.addView(installer, new FrameLayout.LayoutParams(-1, -1));
        root.addView(center, new LinearLayout.LayoutParams(-1, 0, 1));

        buildKeys();
        setContentView(root);

        if (Rootfs.installed(this)) ready(); else install();
    }

    @Override
    protected void onDestroy() {
        if (instance == this) instance = null;
        super.onDestroy();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (term != null) term.onScreenUpdated();
    }

    private void applyDracula() {
        Properties p = new Properties();
        p.setProperty("background", "#282a36");
        p.setProperty("foreground", "#f8f8f2");
        p.setProperty("cursor", "#ff79c6");
        String[] c = {"#21222c", "#ff5555", "#50fa7b", "#f1fa8c", "#bd93f9", "#ff79c6", "#8be9fd", "#f8f8f2",
            "#6272a4", "#ff6e6e", "#69ff94", "#ffffa5", "#d6acff", "#ff92df", "#a4ffff", "#ffffff"};
        for (int i = 0; i < c.length; i++) p.setProperty("color" + i, c[i]);
        TerminalColors.COLOR_SCHEME.updateWith(p);
    }

    private Typeface font() {
        return Typeface.createFromAsset(getAssets(), prefs.getBoolean("fira", false) ? "fonts/fira.ttf" : "fonts/jetbrains.ttf");
    }

    private int dp(float v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    // ── instalação ─────────────────────────────────────────────────────

    private View buildInstaller() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setGravity(Gravity.CENTER);
        l.setBackgroundColor(BG);
        l.setClickable(true);
        TextView t = text("Preparando o Ubuntu", 22, FG);
        l.addView(t);
        installText = text("Só na primeira vez. Leva cerca de um minuto.", 14, COMMENT);
        installText.setGravity(Gravity.CENTER);
        installText.setPadding(dp(24), dp(8), dp(24), dp(20));
        l.addView(installText);
        bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(100);
        bar.setProgressTintList(ColorStateList.valueOf(PURPLE));
        l.addView(bar, new LinearLayout.LayoutParams(dp(280), -2));
        l.setVisibility(View.GONE);
        return l;
    }

    private void install() {
        if (installing) return;
        installing = true;
        installer.setVisibility(View.VISIBLE);
        bar.setProgress(0);
        final Context app = getApplicationContext();
        new Thread("instalador") {
            @Override public void run() {
                String error = null;
                try {
                    Rootfs.install(app, new Rootfs.Progress() {
                        @Override public void onProgress(final int pc) {
                            runOnUiThread(new Runnable() { @Override public void run() { bar.setProgress(pc); } });
                        }
                    });
                } catch (Throwable e) {
                    Log.e("Terminal", "instalação", e);
                    error = e.getMessage() != null ? e.getMessage() : e.toString();
                }
                final String err = error;
                runOnUiThread(new Runnable() { @Override public void run() {
                    installing = false;
                    if (isFinishing() || isDestroyed()) return;
                    if (err == null) { ready(); return; }
                    installText.setText("Não deu certo: " + err + "\nToque para tentar de novo.");
                    installer.setOnClickListener(new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            installer.setOnClickListener(null);
                            installText.setText("Tentando de novo…");
                            install();
                        }
                    });
                } });
            }
        }.start();
    }

    private void ready() {
        installer.setVisibility(View.GONE);
        if (sessions().isEmpty()) {
            Rootfs.writeGroups(this);
            newTab();
        } else {
            for (TerminalSession s : sessions()) s.updateTerminalSessionClient(this);
            select(Math.min(SessionService.current, sessions().size() - 1));
        }
        if (!hasStorage() && !prefs.getBoolean("askedStorage", false)) {
            prefs.edit().putBoolean("askedStorage", true).apply();
            askStorage();
        }
    }

    private boolean hasStorage() {
        return checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED;
    }

    private void askStorage() {
        requestPermissions(new String[]{Manifest.permission.READ_EXTERNAL_STORAGE, Manifest.permission.WRITE_EXTERNAL_STORAGE}, 1);
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] p, int[] r) {
        if (hasStorage()) toast("Pronto. Nas novas abas, seus arquivos ficam em /sdcard");
    }

    // ── abas ───────────────────────────────────────────────────────────

    private void buildTopBar() {
        LinearLayout top = new LinearLayout(this);
        top.setBackgroundColor(BAR);
        tabScroll = new HorizontalScrollView(this);
        tabScroll.setHorizontalScrollBarEnabled(false);
        tabScroll.setFillViewport(true);
        tabs = new LinearLayout(this);
        tabScroll.addView(tabs, new ViewGroup.LayoutParams(-1, -1));
        top.addView(tabScroll, new LinearLayout.LayoutParams(0, -1, 1));
        TextView add = button("+", 20);
        add.setContentDescription("Nova aba");
        add.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { newTab(); } });
        top.addView(add, new LinearLayout.LayoutParams(dp(48), -1));
        final TextView menu = button("\u2630", 16);
        menu.setContentDescription("Menu");
        menu.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { showMenu(v); } });
        top.addView(menu, new LinearLayout.LayoutParams(dp(48), -1));
        root.addView(top, new LinearLayout.LayoutParams(-1, dp(42)));
    }

    private void newTab() {
        if (installing || !Rootfs.installed(this)) return;
        Rootfs.writeDns(this);
        TerminalSession s = new TerminalSession(Rootfs.prootPath(this), getFilesDir().getPath(),
            Rootfs.args(this, hasStorage()), Rootfs.env(this, prefs.getBoolean("compat", false)), 5000, this);
        sessions().add(s);
        startForegroundService(new Intent(this, SessionService.class));
        select(sessions().size() - 1);
    }

    private void select(int i) {
        if (i < 0 || i >= sessions().size()) return;
        SessionService.current = i;
        term.attachSession(sessions().get(i));
        term.onScreenUpdated();
        renderTabs();
        focusTerm();
    }

    /** Só encerra se o processo já existe: kill(0) derrubaria o próprio app. */
    static void kill(TerminalSession s) { if (s.getPid() > 0) s.finishIfRunning(); }

    private void closeTab(TerminalSession s) {
        int i = sessions().indexOf(s);
        if (i < 0) return;
        kill(s);
        sessions().remove(i);
        if (sessions().isEmpty()) {
            stopService(new Intent(this, SessionService.class));
            finishAndRemoveTask();
            return;
        }
        int cur = SessionService.current;
        select(Math.min(i < cur ? cur - 1 : cur, sessions().size() - 1));
    }

    private void renderTabs() {
        tabs.removeAllViews();
        for (int i = 0; i < sessions().size(); i++) {
            final TerminalSession s = sessions().get(i);
            boolean on = i == SessionService.current;
            LinearLayout tab = new LinearLayout(this);
            tab.setGravity(Gravity.CENTER_VERTICAL);
            LayerDrawable d = new LayerDrawable(new android.graphics.drawable.Drawable[]{new ColorDrawable(on ? PINK : LINE), new ColorDrawable(on ? BG : BAR)});
            if (on) d.setLayerInset(1, 0, dp(2), 0, 0); else d.setLayerInset(1, 0, 0, dp(1), dp(1));
            tab.setBackground(d);
            String title = s.getTitle();
            TextView t = text(TextUtils.isEmpty(title) ? "zsh" : title, 13, on ? FG : COMMENT);
            t.setSingleLine(true);
            t.setEllipsize(TextUtils.TruncateAt.START);
            t.setGravity(Gravity.CENTER);
            tab.addView(t, new LinearLayout.LayoutParams(0, -1, 1));
            t.setPadding(dp(12), 0, 0, 0);
            TextView x = text("\u00d7", 17, on ? COMMENT : LINE);
            x.setGravity(Gravity.CENTER);
            x.setContentDescription("Fechar aba");
            x.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { closeTab(s); } });
            tab.addView(x, new LinearLayout.LayoutParams(dp(40), -1));
            tab.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { select(sessions().indexOf(s)); } });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -1, 1);
            tab.setMinimumWidth(dp(150));
            tabs.addView(tab, lp);
        }
    }

    // ── menu ───────────────────────────────────────────────────────────

    private void showMenu(View anchor) {
        PopupMenu m = new PopupMenu(this, anchor);
        Menu n = m.getMenu();
        n.add(0, 1, 0, "Colar");
        n.add(0, 2, 0, "Fonte maior");
        n.add(0, 3, 0, "Fonte menor");
        n.add(0, 4, 0, prefs.getBoolean("fira", false) ? "Usar JetBrains Mono" : "Usar Fira Code");
        n.add(0, 5, 0, keys.getVisibility() == View.VISIBLE ? "Ocultar teclas extras" : "Mostrar teclas extras");
        if (!hasStorage()) n.add(0, 6, 0, "Acessar arquivos do tablet");
        n.add(0, 7, 0, "Modo de compatibilidade").setCheckable(true).setChecked(prefs.getBoolean("compat", false));
        n.add(0, 8, 0, "Reinstalar o Ubuntu…");
        m.setOnMenuItemClickListener(new PopupMenu.OnMenuItemClickListener() {
            @Override public boolean onMenuItemClick(MenuItem it) {
                switch (it.getItemId()) {
                    case 1: paste(); break;
                    case 2: setFontSize(fontSize + dp(1)); break;
                    case 3: setFontSize(fontSize - dp(1)); break;
                    case 4:
                        prefs.edit().putBoolean("fira", !prefs.getBoolean("fira", false)).apply();
                        term.setTypeface(font());
                        break;
                    case 5:
                        boolean show = keys.getVisibility() != View.VISIBLE;
                        prefs.edit().putBoolean("keys", show).apply();
                        keys.setVisibility(show ? View.VISIBLE : View.GONE);
                        break;
                    case 6: askStorage(); break;
                    case 7:
                        prefs.edit().putBoolean("compat", !prefs.getBoolean("compat", false)).apply();
                        toast("Vale para as novas abas");
                        break;
                    case 8: confirmReinstall(); break;
                }
                return true;
            }
        });
        m.show();
    }

    private void confirmReinstall() {
        new AlertDialog.Builder(this)
            .setTitle("Reinstalar o Ubuntu?")
            .setMessage("Isso apaga tudo dentro do terminal: programas instalados, projetos e configurações. Os arquivos em /sdcard não são afetados.")
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Apagar e reinstalar", new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface d, int w) {
                    for (TerminalSession s : new ArrayList<TerminalSession>(sessions())) kill(s);
                    sessions().clear();
                    renderTabs();
                    stopService(new Intent(MainActivity.this, SessionService.class));
                    installText.setText("Reinstalando…");
                    install();
                }
            }).show();
    }

    private void setFontSize(int px) {
        fontSize = Math.max(dp(7), Math.min(dp(40), px));
        prefs.edit().putInt("font", fontSize).apply();
        term.setTextSize(fontSize);
    }

    private void paste() {
        TerminalSession s = term.mTermSession;
        ClipData c = ((ClipboardManager) getSystemService(CLIPBOARD_SERVICE)).getPrimaryClip();
        if (s == null || s.getEmulator() == null || c == null || c.getItemCount() == 0) return;
        CharSequence t = c.getItemAt(0).coerceToText(this);
        if (!TextUtils.isEmpty(t)) s.getEmulator().paste(t.toString());
    }

    // ── teclas extras ──────────────────────────────────────────────────

    private void buildKeys() {
        keys = new LinearLayout(this);
        keys.setBackgroundColor(BAR);
        key("ESC", KeyEvent.KEYCODE_ESCAPE, null);
        key("TAB", KeyEvent.KEYCODE_TAB, null);
        ctrlKey = toggle("CTRL", true);
        altKey = toggle("ALT", false);
        for (String s : new String[]{"~", "/", "-", "|", "$"}) key(s, 0, s);
        key("\u2190", KeyEvent.KEYCODE_DPAD_LEFT, null);
        key("\u2191", KeyEvent.KEYCODE_DPAD_UP, null);
        key("\u2193", KeyEvent.KEYCODE_DPAD_DOWN, null);
        key("\u2192", KeyEvent.KEYCODE_DPAD_RIGHT, null);
        keys.setVisibility(prefs.getBoolean("keys", true) ? View.VISIBLE : View.GONE);
        root.addView(keys, new LinearLayout.LayoutParams(-1, dp(44)));
    }

    private void key(String label, final int code, final String literal) {
        final TextView k = button(label, 14);
        final Handler h = new Handler();
        final Runnable send = new Runnable() { @Override public void run() {
            if (term.mEmulator == null) return;
            if (literal != null) {
                boolean c = readControlKey(), a = readAltKey();
                term.inputCodePoint(TerminalView.KEY_EVENT_SOURCE_VIRTUAL_KEYBOARD, literal.codePointAt(0), c, a);
            } else {
                term.onKeyDown(code, new KeyEvent(KeyEvent.ACTION_DOWN, code));
            }
        } };
        final Runnable repeat = new Runnable() { @Override public void run() { send.run(); h.postDelayed(this, 60); } };
        k.setOnTouchListener(new View.OnTouchListener() {
            @Override public boolean onTouch(View v, MotionEvent e) {
                if (e.getAction() == MotionEvent.ACTION_DOWN) {
                    v.setPressed(true);
                    send.run();
                    if (literal == null) h.postDelayed(repeat, 400);
                } else if (e.getAction() == MotionEvent.ACTION_UP || e.getAction() == MotionEvent.ACTION_CANCEL) {
                    v.setPressed(false);
                    h.removeCallbacks(repeat);
                }
                return true;
            }
        });
        keys.addView(k, new LinearLayout.LayoutParams(0, -1, 1));
    }

    private TextView toggle(String label, final boolean isCtrl) {
        final TextView k = button(label, 14);
        k.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (isCtrl) ctrl = !ctrl; else alt = !alt;
                paintToggles();
            }
        });
        keys.addView(k, new LinearLayout.LayoutParams(0, -1, 1));
        return k;
    }

    private void paintToggles() {
        ctrlKey.setTextColor(ctrl ? PINK : FG);
        altKey.setTextColor(alt ? PINK : FG);
    }

    // ── componentes ────────────────────────────────────────────────────

    private TextView text(String s, int sp, int color) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setTypeface(uiFont);
        return t;
    }

    private TextView button(String s, int sp) {
        TextView t = text(s, sp, FG);
        t.setGravity(Gravity.CENTER);
        t.setBackground(new RippleDrawable(ColorStateList.valueOf(LINE), null, new ColorDrawable(Color.WHITE)));
        t.setFocusable(false);
        return t;
    }

    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }

    private void focusTerm() {
        term.requestFocus();
        term.post(new Runnable() { @Override public void run() {
            ((InputMethodManager) getSystemService(INPUT_METHOD_SERVICE)).showSoftInput(term, 0);
        } });
    }

    // ── TerminalSessionClient ──────────────────────────────────────────

    @Override public void onTextChanged(TerminalSession s) { if (s == term.mTermSession) term.onScreenUpdated(); }
    @Override public void onTitleChanged(TerminalSession s) { renderTabs(); }

    @Override
    public void onSessionFinished(TerminalSession s) {
        // Saída normal fecha a aba; com erro, a mensagem continua na tela até o Enter.
        if (s.getExitStatus() == 0 || s.getExitStatus() == 130) closeTab(s);
    }

    @Override
    public void onCopyTextToClipboard(TerminalSession s, String t) {
        ((ClipboardManager) getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("terminal", t));
    }

    @Override public void onPasteTextFromClipboard(TerminalSession s) { paste(); }
    @Override public void onBell(TerminalSession s) { term.performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP); }
    @Override public void onColorsChanged(TerminalSession s) { term.invalidate(); }
    @Override public void onTerminalCursorStateChange(boolean on) { }
    @Override public void setTerminalShellPid(TerminalSession s, int pid) { }
    @Override public Integer getTerminalCursorStyle() { return null; }
    @Override public boolean hasLogLevelDebug() { return false; }
    @Override public boolean hasLogLevelVerbose() { return false; }

    // ── TerminalViewClient ─────────────────────────────────────────────

    @Override
    public float onScale(float scale) {
        if (scale < 0.9f || scale > 1.1f) {
            setFontSize(fontSize + (scale > 1f ? dp(1) : -dp(1)));
            return 1f;
        }
        return scale;
    }

    @Override public void onSingleTapUp(MotionEvent e) { focusTerm(); }
    @Override public boolean shouldBackButtonBeMappedToEscape() { return false; }
    @Override public boolean shouldEnforceCharBasedInput() { return "samsung".equalsIgnoreCase(Build.MANUFACTURER); }
    @Override public boolean shouldUseCtrlSpaceWorkaround() { return false; }
    @Override public boolean isTerminalViewSelected() { return true; }
    @Override public void copyModeChanged(boolean on) { }

    @Override
    public boolean onKeyDown(int code, KeyEvent e, TerminalSession s) {
        if (code == KeyEvent.KEYCODE_ENTER && s != null && !s.isRunning()) { closeTab(s); return true; }
        if (e.isCtrlPressed() && e.isShiftPressed()) {
            switch (code) {
                case KeyEvent.KEYCODE_T: newTab(); return true;
                case KeyEvent.KEYCODE_W: if (s != null) closeTab(s); return true;
                case KeyEvent.KEYCODE_V: paste(); return true;
            }
        }
        if (e.isCtrlPressed() && code == KeyEvent.KEYCODE_TAB && sessions().size() > 1) {
            int n = sessions().size();
            select((SessionService.current + (e.isShiftPressed() ? n - 1 : 1)) % n);
            return true;
        }
        return false;
    }

    @Override public boolean onKeyUp(int code, KeyEvent e) { return false; }
    @Override public boolean onLongPress(MotionEvent e) { return false; }

    @Override public boolean readControlKey() { boolean r = ctrl; if (r) { ctrl = false; paintToggles(); } return r; }
    @Override public boolean readAltKey() { boolean r = alt; if (r) { alt = false; paintToggles(); } return r; }
    @Override public boolean readShiftKey() { return false; }
    @Override public boolean readFnKey() { return false; }

    @Override
    public boolean onCodePoint(int cp, boolean ctrlDown, TerminalSession s) {
        if (!s.isRunning()) {
            if (cp == '\r' || cp == '\n' || (ctrlDown && cp == 'm')) closeTab(s);
            return true;
        }
        return false;
    }

    @Override public void onEmulatorSet() { }

    @Override public void onBackPressed() { moveTaskToBack(true); }

    @Override public void logError(String t, String m) { Log.e(t, "" + m); }
    @Override public void logWarn(String t, String m) { Log.w(t, "" + m); }
    @Override public void logInfo(String t, String m) { }
    @Override public void logDebug(String t, String m) { }
    @Override public void logVerbose(String t, String m) { }
    @Override public void logStackTraceWithMessage(String t, String m, Exception e) { Log.e(t, "" + m, e); }
    @Override public void logStackTrace(String t, Exception e) { Log.e(t, "", e); }
}
