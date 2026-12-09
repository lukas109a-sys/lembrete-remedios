package com.lukas.lembreteremedios;

import android.app.AlarmManager;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * Agenda os alarmes das doses com o AlarmManager do Android.
 * Os alarmes ficam salvos em SharedPreferences para poderem ser
 * reagendados depois de reiniciar o celular (BootReceiver).
 */
public class AlarmScheduler {
    public static final String CHANNEL_ID = "lembrete_remedio_alarme";
    public static final String PREFS_NAME = "lembrete_alarmes";
    private static final String KEY_ALARMES = "alarmes";
    private static final String KEY_ACAO = "acao_pendente";

    public static class Alarme {
        public String id;
        public long time;
        public String med;
        public String dose;

        Alarme(String id, long time, String med, String dose) {
            this.id = id;
            this.time = time;
            this.med = med;
            this.dose = dose;
        }
    }

    public static void ensureChannel(Context ctx) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return;
        NotificationManager nm = ctx.getSystemService(NotificationManager.class);
        if (nm == null || nm.getNotificationChannel(CHANNEL_ID) != null) return;
        Uri som = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM);
        NotificationChannel ch = new NotificationChannel(
                CHANNEL_ID, "Alarmes de remédio", NotificationManager.IMPORTANCE_HIGH);
        ch.setDescription("Alarme em tela cheia na hora de tomar o remédio");
        ch.setSound(som, null);
        ch.enableVibration(true);
        ch.setVibrationPattern(new long[]{0, 500, 500, 500});
        nm.createNotificationChannel(ch);
    }

    public static void schedule(Context ctx, String id, long triggerAtMillis, String med, String dose) {
        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        PendingIntent pi = pendingReceiver(ctx, id, med, dose);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (am.canScheduleExactAlarms()) {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi);
            } else {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi);
            }
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi);
        } else {
            am.setExact(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi);
        }
        salvar(ctx, id, triggerAtMillis, med, dose);
    }

    public static void cancel(Context ctx, String id) {
        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        if (am != null) {
            PendingIntent pi = pendingReceiver(ctx, id, "", "");
            am.cancel(pi);
            pi.cancel();
        }
        remover(ctx, id);
    }

    public static void cancelAll(Context ctx) {
        for (Alarme a : carregar(ctx)) cancel(ctx, a.id);
    }

    /** Mostra a notificação com intent de tela cheia (abre o AlarmActivity por cima da tela de bloqueio). */
    public static void showAlarmNotification(Context ctx, String id, String med, String dose) {
        ensureChannel(ctx);
        Intent full = new Intent(ctx, AlarmActivity.class);
        full.putExtra("doseId", id);
        full.putExtra("med", med);
        full.putExtra("dose", dose);
        full.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent fullPi = PendingIntent.getActivity(ctx, id.hashCode(), full,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Intent open = new Intent(ctx, MainActivity.class);
        open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent openPi = PendingIntent.getActivity(ctx, 0, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        NotificationCompat.Builder b = new NotificationCompat.Builder(ctx, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                .setContentTitle("Hora do remédio!")
                .setContentText(med + " — " + dose)
                .setPriority(NotificationCompat.PRIORITY_MAX)
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setFullScreenIntent(fullPi, true)
                .setContentIntent(openPi)
                .setAutoCancel(true)
                .setVibrate(new long[]{0, 500, 500, 500});
        try {
            NotificationManagerCompat.from(ctx).notify(id.hashCode(), b.build());
        } catch (SecurityException ignored) {
            // Sem permissão de notificação: o alarme em tela cheia não aparece.
            // O aplicativo ainda mostra o alarme quando aberto.
        }
    }

    // ---- persistência (para reagendar depois de reiniciar) ----

    static void salvar(Context ctx, String id, long time, String med, String dose) {
        List<Alarme> lista = carregar(ctx);
        for (int i = 0; i < lista.size(); i++) {
            if (lista.get(i).id.equals(id)) {
                lista.remove(i);
                break;
            }
        }
        lista.add(new Alarme(id, time, med, dose));
        gravar(ctx, lista);
    }

    static void remover(Context ctx, String id) {
        List<Alarme> lista = carregar(ctx);
        for (int i = 0; i < lista.size(); i++) {
            if (lista.get(i).id.equals(id)) {
                lista.remove(i);
                break;
            }
        }
        gravar(ctx, lista);
    }

    static List<Alarme> carregar(Context ctx) {
        List<Alarme> lista = new ArrayList<>();
        try {
            String raw = prefs(ctx).getString(KEY_ALARMES, "[]");
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.getJSONObject(i);
                lista.add(new Alarme(o.getString("id"), o.getLong("time"),
                        o.optString("med", ""), o.optString("dose", "")));
            }
        } catch (Exception ignored) {
        }
        return lista;
    }

    static void gravar(Context ctx, List<Alarme> lista) {
        try {
            JSONArray arr = new JSONArray();
            for (Alarme a : lista) {
                JSONObject o = new JSONObject();
                o.put("id", a.id);
                o.put("time", a.time);
                o.put("med", a.med);
                o.put("dose", a.dose);
                arr.put(o);
            }
            prefs(ctx).edit().putString(KEY_ALARMES, arr.toString()).apply();
        } catch (Exception ignored) {
        }
    }

    static SharedPreferences prefs(Context ctx) {
        return ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    /** Ação escolhida na tela do alarme ("tomada|id" ou "pulada|id"), lida pela página. */
    static void setAcaoPendente(Context ctx, String acao) {
        prefs(ctx).edit().putString(KEY_ACAO, acao).apply();
    }

    static String getAcaoPendente(Context ctx) {
        return prefs(ctx).getString(KEY_ACAO, "");
    }

    static void limparAcaoPendente(Context ctx) {
        prefs(ctx).edit().remove(KEY_ACAO).apply();
    }

    private static PendingIntent pendingReceiver(Context ctx, String id, String med, String dose) {
        Intent i = new Intent(ctx, AlarmReceiver.class);
        i.putExtra("doseId", id);
        i.putExtra("med", med);
        i.putExtra("dose", dose);
        return PendingIntent.getBroadcast(ctx, id.hashCode(), i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }
}
