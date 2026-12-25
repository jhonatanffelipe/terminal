package br.com.jhonatan.terminal;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.View;

/** Cartão quadrado com uma prévia do tema. */
final class TemaView extends View {
    private final Tema t;
    private final boolean atual;
    private final int moldura;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float d;

    TemaView(Context c, Tema t, boolean atual, Typeface fonte, int moldura) {
        super(c);
        this.t = t;
        this.atual = atual;
        this.moldura = moldura;
        d = getResources().getDisplayMetrics().density;
        p.setTypeface(fonte);
        setContentDescription("Tema " + t.nome + (atual ? ", em uso" : ""));
        setClickable(true);
        setFocusable(true);
    }

    @Override
    protected void onMeasure(int w, int h) {
        int s = MeasureSpec.getSize(w);
        setMeasuredDimension(s, s);
    }

    @Override
    protected void onDraw(Canvas c) {
        float s = getWidth(), b = (atual ? 3 : 1) * d, r = 12 * d;
        RectF box = new RectF(b, b, s - b, s - b);
        p.setStyle(Paint.Style.FILL);
        p.setColor(t.fundo);
        c.drawRoundRect(box, r, r, p);
        c.save();
        Path clip = new Path();
        clip.addRoundRect(box, r, r, Path.Direction.CW);
        c.clipPath(clip);
        // barra de abas
        p.setColor(t.barra);
        c.drawRect(0, 0, s, s * .13f, p);
        p.setColor(t.fundo);
        c.drawRect(0, b, s * .45f, s * .13f, p);
        p.setColor(t.destaque);
        c.drawRect(0, 0, s * .45f, b + 2 * d, p);

        float x = s * .07f, fs = s * .068f, lh = s * .115f, y = s * .25f;
        p.setTextSize(fs);
        prompt(c, x, y, fs, "ls");
        y += lh;
        texto(c, x, y, "docs", 4);
        texto(c, x + s * .25f, y, "src", 4);
        texto(c, x + s * .45f, y, "app.ts", 2);
        y += lh;
        prompt(c, x, y, fs, "git");
        y += lh;
        texto(c, x, y, "erro", 1);
        texto(c, x + s * .25f, y, "aviso", 3);
        texto(c, x + s * .52f, y, "ok", 2);
        // nome
        p.setColor(t.texto);
        p.setTextSize(s * .085f);
        p.setTextAlign(Paint.Align.CENTER);
        c.drawText(t.nome, s / 2, s * .81f, p);
        // amostras
        float n = s * .085f, sx = s / 2 - n * 3.5f;
        int[] am = {1, 3, 2, 6, 4, 5};
        for (int i = 0; i < am.length; i++) {
            p.setColor(t.cores[am[i]]);
            c.drawCircle(sx + n * (i + 1), s * .895f, n * .33f, p);
        }
        p.setTextAlign(Paint.Align.LEFT);
        c.restore();
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(b);
        p.setColor(atual ? t.destaque : moldura);
        c.drawRoundRect(new RectF(b / 2, b / 2, s - b / 2, s - b / 2), r, r, p);
        p.setStyle(Paint.Style.FILL);
    }

    private void prompt(Canvas c, float x, float y, float fs, String cmd) {
        float top = y - fs * .98f, bot = y + fs * .32f, seta = fs * .5f;
        String[] s = {" eu ", " app ", " main "};
        int[] cor = {4, 5, 2};
        for (int i = 0; i < 3; i++) {
            float w = p.measureText(s[i]);
            p.setColor(t.cores[cor[i]]);
            c.drawRect(x, top, x + w, bot, p);
            if (i > 0) seta(c, x, top, bot, seta, t.cores[cor[i - 1]]);
            p.setColor(t.fundo);
            c.drawText(s[i], x + (i > 0 ? seta * .4f : 0), y, p);
            x += w;
        }
        seta(c, x, top, bot, seta, t.cores[2]);
        p.setColor(t.texto);
        c.drawText(cmd, x + fs * .9f, y, p);
    }

    private void seta(Canvas c, float x, float top, float bot, float w, int cor) {
        Path q = new Path();
        q.moveTo(x - 1, top);
        q.lineTo(x + w, (top + bot) / 2);
        q.lineTo(x - 1, bot);
        q.close();
        p.setColor(cor);
        c.drawPath(q, p);
    }

    private void texto(Canvas c, float x, float y, String s, int cor) {
        p.setColor(t.cores[cor]);
        c.drawText(s, x, y, p);
    }
}
