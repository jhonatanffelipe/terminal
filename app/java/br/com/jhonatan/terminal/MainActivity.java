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
import android.text.Editable;
import android.text.InputType;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.util.Log;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.Menu;
import android.view.MenuItem;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.termux.terminal.TerminalSession;
import com.termux.terminal.TerminalSessionClient;
import com.termux.view.TerminalView;
import com.termux.view.TerminalViewClient;

import java.util.ArrayList;

public final class MainActivity extends Activity implements TerminalSessionClient, TerminalViewClient {

    static MainActivity instance;

    private Tema tema;
    // Cores da interface, do tema em uso
    private int BG, BAR, LINE, FG, COMMENT, ACCENT;

    private SharedPreferences prefs;
    private TerminalView term;
    private LinearLayout root, tabs, keys;
    private HorizontalScrollView tabScroll;
    private FrameLayout overlay;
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
        prefs = getSharedPreferences("prefs", MODE_PRIVATE);
        tema = Tema.por(this, prefs.getString("cores", "dracula"));
        if (tema == null) tema = Tema.todos(this).get(0);
        if (tema.claro) setTheme(R.style.Claro);
        super.onCreate(b);
        instance = this;
        BG = tema.fundo; BAR = tema.barra; LINE = tema.linha; FG = tema.texto; COMMENT = tema.apagado; ACCENT = tema.destaque;
        tema.aplicar();
        for (TerminalSession s : sessions()) if (s.getEmulator() != null) s.getEmulator().mColors.reset();
        getWindow().setStatusBarColor(BAR);
        getWindow().setNavigationBarColor(BAR);
        getWindow().getDecorView().setSystemUiVisibility(tema.claro
            ? View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR : 0);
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
        root.addView(center, new LinearLayout.LayoutParams(-1, 0, 1));

        buildKeys();
        FrameLayout all = new FrameLayout(this);
        all.addView(root, new FrameLayout.LayoutParams(-1, -1));
        overlay = new FrameLayout(this);
        overlay.setBackgroundColor(BG);
        overlay.setClickable(true);
        overlay.setVisibility(View.GONE);
        all.addView(overlay, new FrameLayout.LayoutParams(-1, -1));
        setContentView(all);
        advance();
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

    private Typeface font() {
        return Typeface.createFromAsset(getAssets(), prefs.getBoolean("fira", false) ? "fonts/fira.ttf" : "fonts/jetbrains.ttf");
    }

    private boolean keyboardShown;

    @Override
    public void onWindowFocusChanged(boolean has) {
        super.onWindowFocusChanged(has);
        // Abre o teclado uma vez, quando a janela já pode recebê-lo.
        View f = getCurrentFocus();
        if (!has || keyboardShown || f == null || (f == term && overlay.getVisibility() == View.VISIBLE)) return;
        keyboardShown = true;
        ((InputMethodManager) getSystemService(INPUT_METHOD_SERVICE)).showSoftInput(f, 0);
    }

    private int dp(float v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    // ── instalação ─────────────────────────────────────────────────────

    /** Primeira abertura: nome, cores, Ubuntu. Cada etapa só aparece se ainda faltar. */
    private void advance() {
        if (!prefs.contains("usuario")) showName();
        else if (!prefs.contains("cores")) showThemes(true);
        else if (!Rootfs.installed(this)) install();
        else ready();
    }

    private LinearLayout page(String title, String subtitle) {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setGravity(Gravity.CENTER);
        l.setPadding(dp(24), dp(24), dp(24), dp(24));
        TextView t = text(title, 22, FG);
        t.setGravity(Gravity.CENTER);
        l.addView(t);
        TextView s = text(subtitle, 14, COMMENT);
        s.setGravity(Gravity.CENTER);
        s.setPadding(0, dp(8), 0, dp(20));
        l.addView(s);
        ScrollView sv = new ScrollView(this);
        sv.setFillViewport(true);
        sv.addView(l, new FrameLayout.LayoutParams(-1, -2));
        overlay.removeAllViews();
        overlay.addView(sv, new FrameLayout.LayoutParams(-1, -1));
        overlay.setVisibility(View.VISIBLE);
        return l;
    }

    private void showName() {
        LinearLayout l = page("Como você quer ser chamado?", "O nome aparece no terminal e na sua pasta do Ubuntu.");
        final EditText e = new EditText(this);
        e.setTypeface(uiFont);
        e.setTextSize(18);
        e.setTextColor(FG);
        e.setHintTextColor(COMMENT);
        e.setHint("seu nome");
        e.setSingleLine(true);
        e.setGravity(Gravity.CENTER);
        e.setBackgroundTintList(ColorStateList.valueOf(ACCENT));
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        e.setImeOptions(EditorInfo.IME_ACTION_DONE | EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        String old = Rootfs.usuarioInstalado(this);
        if (old != null && !old.equals("usuario")) e.setText(old);
        l.addView(e, new LinearLayout.LayoutParams(dp(300), -2));
        final TextView info = text("", 13, COMMENT);
        info.setGravity(Gravity.CENTER);
        info.setPadding(0, dp(10), 0, dp(16));
        l.addView(info);
        final TextView go = solid("Continuar");
        l.addView(go, new LinearLayout.LayoutParams(dp(200), dp(48)));
        final Runnable check = new Runnable() { @Override public void run() {
            String n = Rootfs.normalizar(e.getText().toString());
            boolean bad = !n.isEmpty() && Rootfs.reservado(MainActivity.this, n);
            info.setText(n.isEmpty() ? "Use letras e números" : bad ? "O Ubuntu já usa \"" + n + "\". Escolha outro." : "Sua pasta: /home/" + n);
            go.setEnabled(!n.isEmpty() && !bad);
            go.setAlpha(go.isEnabled() ? 1f : .4f);
        } };
        check.run();
        e.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void afterTextChanged(Editable s) { check.run(); }
        });
        final Runnable save = new Runnable() { @Override public void run() {
            if (!go.isEnabled()) return;
            prefs.edit().putString("usuario", Rootfs.normalizar(e.getText().toString())).apply();
            ((InputMethodManager) getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(e.getWindowToken(), 0);
            advance();
        } };
        go.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { save.run(); } });
        e.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override public boolean onEditorAction(TextView v, int a, KeyEvent k) {
                if (k == null || k.getAction() == KeyEvent.ACTION_DOWN) save.run();
                return true;
            }
        });
        e.requestFocus();
        e.setSelection(e.length());
    }

    private void showThemes(final boolean first) {
        ((InputMethodManager) getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(root.getWindowToken(), 0);
        LinearLayout l = page("Escolha as cores", "Dá para trocar depois no botão de paleta ou com o comando cores.");
        android.util.DisplayMetrics m = getResources().getDisplayMetrics();
        int cols = m.widthPixels > m.heightPixels || m.widthPixels >= dp(600) ? 3 : 2;
        int gap = dp(8);
        int size = Math.min((m.widthPixels - dp(48)) / cols - 2 * gap, dp(260));
        if (cols == 3) size = Math.max(dp(130), Math.min(size, (m.heightPixels - dp(210)) / 2 - 2 * gap));
        java.util.List<Tema> all = Tema.todos(this);
        LinearLayout line = null;
        for (int i = 0; i < all.size(); i++) {
            if (i % cols == 0) {
                line = new LinearLayout(this);
                line.setGravity(Gravity.CENTER);
                l.addView(line);
            }
            final Tema t = all.get(i);
            TemaView v = new TemaView(this, t, t.id.equals(tema.id), uiFont, LINE);
            v.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View x) { setTema(t.id); } });
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(size, size);
            p.setMargins(gap, gap, gap, gap);
            line.addView(v, p);
        }
        if (!first) {
            TextView c = button("Fechar", 15);
            c.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { closeOverlay(); } });
            l.addView(c, new LinearLayout.LayoutParams(dp(200), dp(48)));
        }
    }

    private void setTema(String id) {
        if (Tema.por(this, id) == null) return;
        boolean same = prefs.contains("cores") && id.equals(tema.id);
        prefs.edit().putString("cores", id).apply();
        if (same) closeOverlay(); else recreate();
    }

    private void closeOverlay() {
        overlay.setVisibility(View.GONE);
        overlay.removeAllViews();
        focusTerm();
    }

    private boolean choosingLater() { return overlay.getVisibility() == View.VISIBLE && !sessions().isEmpty(); }

    private void install() {
        if (installing) return;
        installing = true;
        LinearLayout l = page("Preparando o Ubuntu", "");
        installText = (TextView) l.getChildAt(1);
        installText.setText("Só na primeira vez. Leva cerca de um minuto.");
        bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(100);
        bar.setProgressTintList(ColorStateList.valueOf(ACCENT));
        l.addView(bar, new LinearLayout.LayoutParams(dp(280), -2));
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
                    ((View) installText.getParent()).setOnClickListener(new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            install();
                        }
                    });
                } });
            }
        }.start();
    }

    private void ready() {
        // A permissão vem antes da primeira aba, que já abre no armazenamento do tablet.
        if (sessions().isEmpty() && !hasStorage() && !prefs.getBoolean("askedStorage", false)) {
            prefs.edit().putBoolean("askedStorage", true).apply();
            page("Seus arquivos", "Permita o acesso para o terminal abrir nas pastas do tablet, como Documentos e Download.");
            askStorage();
            return;
        }
        overlay.setVisibility(View.GONE);
        overlay.removeAllViews();
        if (sessions().isEmpty()) {
            try {
                Rootfs.preparar(this);
            } catch (Exception e) {
                Log.e("Terminal", "configuração", e);
                toast("Falha ao aplicar a configuração: " + e.getMessage());
            }
            Rootfs.writeGroups(this);
            newTab();
        } else {
            for (TerminalSession s : sessions()) s.updateTerminalSessionClient(this);
            select(Math.min(SessionService.current, sessions().size() - 1));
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
        if (sessions().isEmpty()) advance();
        else if (hasStorage()) toast("Pronto. As novas abas abrem no armazenamento do tablet");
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
        TextView pal = button("\uDB80\uDFD8", 18);
        pal.setContentDescription("Escolher as cores");
        pal.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { showThemes(false); } });
        top.addView(pal, new LinearLayout.LayoutParams(dp(48), -1));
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
            LayerDrawable d = new LayerDrawable(new android.graphics.drawable.Drawable[]{new ColorDrawable(on ? ACCENT : LINE), new ColorDrawable(on ? BG : BAR)});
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
        n.add(0, 9, 0, "Cores…");
        n.add(0, 10, 0, "Trocar o nome…");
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
                    case 9: showThemes(false); break;
                    case 10: confirmRename(); break;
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
                    closeAll();
                    prefs.edit().remove("config").apply();
                    install();
                }
            }).show();
    }

    private void closeAll() {
        for (TerminalSession s : new ArrayList<TerminalSession>(sessions())) kill(s);
        sessions().clear();
        renderTabs();
        stopService(new Intent(this, SessionService.class));
    }

    private void confirmRename() {
        new AlertDialog.Builder(this)
            .setTitle("Trocar o nome?")
            .setMessage("As abas abertas serão fechadas. Seus arquivos continuam no lugar, na pasta com o novo nome.")
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Continuar", new DialogInterface.OnClickListener() {
                @Override public void onClick(DialogInterface d, int w) {
                    closeAll();
                    prefs.edit().remove("usuario").apply();
                    showName();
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
        ctrlKey.setTextColor(ctrl ? ACCENT : FG);
        altKey.setTextColor(alt ? ACCENT : FG);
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

    private TextView solid(String s) {
        TextView t = text(s, 16, BG);
        t.setGravity(Gravity.CENTER);
        GradientDrawable g = new GradientDrawable();
        g.setColor(ACCENT);
        g.setCornerRadius(dp(8));
        t.setBackground(g);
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
            if (overlay != null && overlay.getVisibility() == View.VISIBLE) return;
            ((InputMethodManager) getSystemService(INPUT_METHOD_SERVICE)).showSoftInput(term, 0);
        } });
    }

    // ── TerminalSessionClient ──────────────────────────────────────────

    @Override public void onTextChanged(TerminalSession s) { if (s == term.mTermSession) term.onScreenUpdated(); }
    @Override
    public void onTitleChanged(TerminalSession s) {
        String t = s.getTitle();
        if (t != null && t.startsWith("terminal:cores")) { // comando "cores"
            if (s == term.mTermSession) {
                if (t.length() > 15) setTema(t.substring(15)); else showThemes(false);
            }
            return;
        }
        renderTabs();
    }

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
                case KeyEvent.KEYCODE_P: showThemes(false); return true;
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

    @Override public void onBackPressed() { if (choosingLater()) closeOverlay(); else moveTaskToBack(true); }

    @Override public void logError(String t, String m) { Log.e(t, "" + m); }
    @Override public void logWarn(String t, String m) { Log.w(t, "" + m); }
    @Override public void logInfo(String t, String m) { }
    @Override public void logDebug(String t, String m) { }
    @Override public void logVerbose(String t, String m) { }
    @Override public void logStackTraceWithMessage(String t, String m, Exception e) { Log.e(t, "" + m, e); }
    @Override public void logStackTrace(String t, Exception e) { Log.e(t, "", e); }
}
