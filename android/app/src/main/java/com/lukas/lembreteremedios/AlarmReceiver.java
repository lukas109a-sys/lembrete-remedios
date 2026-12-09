package com.lukas.lembreteremedios;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import java.util.Calendar;

/**
 * Recebe o alarme do sistema, mostra a notificação em tela cheia
 * e reagenda a mesma dose para o dia seguinte, para o alarme
 * continuar funcionando mesmo que o aplicativo não seja aberto.
 * Ao abrir o aplicativo, a página cancela e reagenda tudo de novo
 * com os dados atualizados.
 */
public class AlarmReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        String id = intent.getStringExtra("doseId");
        String med = intent.getStringExtra("med");
        String dose = intent.getStringExtra("dose");
        if (id == null) return;
        if (med == null) med = "";
        if (dose == null) dose = "";

        AlarmScheduler.showAlarmNotification(context, id, med, dose);

        try {
            String[] partes = id.split("\\|");
            String novoId = id;
            if (partes.length == 3) {
                Calendar cal = Calendar.getInstance();
                cal.add(Calendar.DAY_OF_YEAR, 1);
                String amanha = String.format("%04d-%02d-%02d",
                        cal.get(Calendar.YEAR),
                        cal.get(Calendar.MONTH) + 1,
                        cal.get(Calendar.DAY_OF_MONTH));
                novoId = partes[0] + "|" + partes[1] + "|" + amanha;
            }
            AlarmScheduler.schedule(context, novoId,
                    System.currentTimeMillis() + 24L * 60 * 60 * 1000, med, dose);
        } catch (Exception ignored) {
        }
    }
}
