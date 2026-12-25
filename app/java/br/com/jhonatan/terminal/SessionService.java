package br.com.jhonatan.terminal;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.os.IBinder;

import com.termux.terminal.TerminalSession;

import java.util.ArrayList;

/** Mantém as abas vivas quando o app vai para segundo plano. */
public final class SessionService extends Service {

    static final ArrayList<TerminalSession> sessions = new ArrayList<TerminalSession>();
    static int current = 0;
    private static final String EXIT = "sair";

    @Override public IBinder onBind(Intent i) { return null; }

    @Override
    public int onStartCommand(Intent i, int flags, int id) {
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        nm.createNotificationChannel(new NotificationChannel("sessao", "Sessões abertas", NotificationManager.IMPORTANCE_LOW));
        int imm = PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT;
        PendingIntent open = PendingIntent.getActivity(this, 0, new Intent(this, MainActivity.class), imm);
        PendingIntent exit = PendingIntent.getService(this, 1, new Intent(this, SessionService.class).setAction(EXIT), imm);
        startForeground(1, new Notification.Builder(this, "sessao")
            .setSmallIcon(R.drawable.ic_stat)
            .setColor(0xffbd93f9)
            .setContentTitle("Terminal")
            .setContentText("Terminal em execução")
            .setContentIntent(open)
            .setOngoing(true)
            .addAction(new Notification.Action.Builder(null, "Encerrar", exit).build())
            .build());
        if (i != null && EXIT.equals(i.getAction())) {
            for (TerminalSession s : new ArrayList<TerminalSession>(sessions)) MainActivity.kill(s);
            sessions.clear();
            stopForeground(true);
            stopSelf();
            if (MainActivity.instance != null) MainActivity.instance.finishAndRemoveTask();
        } else if (sessions.isEmpty()) {
            stopForeground(true);
            stopSelf();
        }
        return START_NOT_STICKY;
    }
}
