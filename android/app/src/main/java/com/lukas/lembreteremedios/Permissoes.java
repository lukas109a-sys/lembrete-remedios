package com.lukas.lembreteremedios;

import android.Manifest;
import android.app.AlarmManager;
import android.app.AlertDialog;
import android.app.NotificationManager;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

/**
 * Pede as permissões que o alarme em tela cheia precisa.
 * Cada aviso aparece só uma vez. Se o usuário recusar, o alarme
 * continua funcionando com o aplicativo aberto (como na versão web).
 */
public class Permissoes {
    private static final String PREFS = "lembrete_permissoes";
    private static final int PEDIDO_NOTIFICACAO = 1001;

    public static void verificar(final AppCompatActivity activity) {
        // 1) Permissão de notificações (Android 13+)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(activity, Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(activity,
                        new String[]{Manifest.permission.POST_NOTIFICATIONS}, PEDIDO_NOTIFICACAO);
            }
        }
        // 2) Alarmes exatos (Android 12+)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            AlarmManager am = (AlarmManager) activity.getSystemService(Context.ALARM_SERVICE);
            if (am != null && !am.canScheduleExactAlarms() && !jaMostrou(activity, "exato")) {
                mostrar(activity, "exato",
                        "Permitir alarmes exatos",
                        "Para o remédio tocar na hora certa, mesmo com o celular bloqueado, ative \"Alarmes e lembretes\" para o Lembrete de Remédios.",
                        new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                                Uri.parse("package:" + activity.getPackageName())));
            }
        }
        // 3) Notificações em tela cheia (Android 14+)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            NotificationManager nm = (NotificationManager) activity.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null && !nm.canUseFullScreenIntent() && !jaMostrou(activity, "tela_cheia")) {
                Intent i = new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS);
                i.putExtra(Settings.EXTRA_APP_PACKAGE, activity.getPackageName());
                mostrar(activity, "tela_cheia",
                        "Permitir tela cheia",
                        "Para o alarme abrir por cima da tela de bloqueio, ative \"Notificações em tela cheia\" nas configurações do aplicativo.",
                        i);
            }
        }
    }

    private static boolean jaMostrou(Context ctx, String chave) {
        return ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(chave, false);
    }

    private static void marcarMostrou(Context ctx, String chave) {
        SharedPreferences.Editor e = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit();
        e.putBoolean(chave, true);
        e.apply();
    }

    private static void mostrar(final AppCompatActivity activity, final String chave,
                                String titulo, String mensagem, final Intent intent) {
        marcarMostrou(activity, chave);
        new AlertDialog.Builder(activity)
                .setTitle(titulo)
                .setMessage(mensagem)
                .setPositiveButton("Abrir configurações", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface d, int w) {
                        try {
                            activity.startActivity(intent);
                        } catch (Exception ignored) {
                        }
                    }
                })
                .setNegativeButton("Depois", null)
                .setCancelable(true)
                .show();
    }
}
