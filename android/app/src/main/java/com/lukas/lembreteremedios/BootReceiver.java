package com.lukas.lembreteremedios;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/**
 * Depois de reiniciar o celular, reagenda os alarmes que ainda estão no futuro.
 * Doses cuja hora já passou enquanto o celular estava desligado não são
 * recuperadas — ao abrir o aplicativo elas aparecem como atrasadas.
 */
public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        if (!Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())) return;
        long agora = System.currentTimeMillis();
        for (AlarmScheduler.Alarme a : AlarmScheduler.carregar(context)) {
            if (a.time > agora) {
                AlarmScheduler.schedule(context, a.id, a.time, a.med, a.dose);
            }
        }
    }
}
