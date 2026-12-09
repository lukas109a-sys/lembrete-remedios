package com.lukas.lembreteremedios;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

public class AlarmReceiver extends BroadcastReceiver {

    public static final String CHANNEL_ID = "lembrete_remedios_alarme";
    public static final String EXTRA_MEDICINE = "medicine";
    public static final String EXTRA_DOSE = "dose";
    public static final String EXTRA_TIME = "time";

    @Override
    public void onReceive(Context context, Intent intent) {
        String medicine = intent.getStringExtra(EXTRA_MEDICINE);
        String dose = intent.getStringExtra(EXTRA_DOSE);
        String time = intent.getStringExtra(EXTRA_TIME);
        if (medicine == null) medicine = "Remédio";
        if (dose == null) dose = "";
        if (time == null) time = "08:00";

        // Abre a tela de alarme em tela cheia, sobre a tela de bloqueio.
        Intent alarmIntent = new Intent(context, AlarmActivity.class);
        alarmIntent.putExtra(EXTRA_MEDICINE, medicine);
        alarmIntent.putExtra(EXTRA_DOSE, dose);
        alarmIntent.putExtra(EXTRA_TIME, time);
        alarmIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                | Intent.FLAG_ACTIVITY_CLEAR_TOP
                | Intent.FLAG_ACTIVITY_SINGLE_TOP);

        // Tenta abrir a tela do alarme direto por cima de qualquer app.
        // Se o sistema bloquear a abertura em segundo plano, a
        // notificação com full-screen intent abaixo é o caminho de volta.
        try {
            context.startActivity(alarmIntent);
        } catch (Exception ignored) {
        }

        PendingIntent fullScreenIntent = PendingIntent.getActivity(
                context, 0, alarmIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        NotificationManager manager =
                (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID, "Alarme de remédio",
                    NotificationManager.IMPORTANCE_HIGH);
            channel.setDescription("Alarme em tela cheia na hora da dose");
            channel.setBypassDnd(true);
            channel.setLockscreenVisibility(
                    android.app.Notification.VISIBILITY_PUBLIC);
            manager.createNotificationChannel(channel);
        }

        android.app.Notification notification =
                new android.app.Notification.Builder(context, CHANNEL_ID)
                        .setSmallIcon(android.R.drawable.ic_dialog_info)
                        .setContentTitle("Hora do remédio!")
                        .setContentText(medicine + " - " + dose)
                        .setPriority(android.app.Notification.PRIORITY_MAX)
                        .setCategory(android.app.Notification.CATEGORY_ALARM)
                        .setFullScreenIntent(fullScreenIntent, true)
                        .setAutoCancel(true)
                        .build();
        manager.notify(1, notification);

        // A voz em português é falada na AlarmActivity, que abre em
        // tela cheia sobre a tela de bloqueio. Este receiver apenas
        // dispara a notificação com full-screen intent.
    }
}
