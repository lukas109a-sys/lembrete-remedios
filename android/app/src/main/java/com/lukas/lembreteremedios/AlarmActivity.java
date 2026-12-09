package com.lukas.lembreteremedios;

import android.content.Intent;
import android.graphics.Color;
import android.media.Ringtone;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

/**
 * Tela cheia do alarme: abre por cima da tela de bloqueio,
 * com som e vibração, e botões grandes para pessoas mais velhas.
 * O botão "Tomei" / "Pular" guarda a escolha para a página aplicar
 * quando o aplicativo abrir.
 */
public class AlarmActivity extends AppCompatActivity {
    private Ringtone ringtone;
    private Vibrator vibrator;
    private String doseId = "";
    private String med = "";
    private String dose = "";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true);
            setTurnScreenOn(true);
        }
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
                | WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED
                | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
                | WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD);

        Intent i = getIntent();
        if (i != null) {
            if (i.getStringExtra("doseId") != null) doseId = i.getStringExtra("doseId");
            if (i.getStringExtra("med") != null) med = i.getStringExtra("med");
            if (i.getStringExtra("dose") != null) dose = i.getStringExtra("dose");
        }

        tocarAlarme();
        montarTela();
    }

    private void montarTela() {
        LinearLayout raiz = new LinearLayout(this);
        raiz.setOrientation(LinearLayout.VERTICAL);
        raiz.setGravity(Gravity.CENTER);
        raiz.setPadding(48, 48, 48, 48);
        raiz.setBackgroundColor(Color.parseColor("#f4f7f5"));

        TextView sino = new TextView(this);
        sino.setText("🔔");
        sino.setTextSize(64);
        sino.setGravity(Gravity.CENTER);
        raiz.addView(sino);

        TextView titulo = new TextView(this);
        titulo.setText("Hora do remédio!");
        titulo.setTextSize(36);
        titulo.setTextColor(Color.parseColor("#111827"));
        titulo.setGravity(Gravity.CENTER);
        titulo.setPadding(0, 16, 0, 8);
        raiz.addView(titulo);

        TextView nome = new TextView(this);
        nome.setText(med);
        nome.setTextSize(32);
        nome.setTextColor(Color.parseColor("#111827"));
        nome.setGravity(Gravity.CENTER);
        nome.setPadding(0, 8, 0, 4);
        raiz.addView(nome);

        TextView doseTxt = new TextView(this);
        doseTxt.setText(dose);
        doseTxt.setTextSize(26);
        doseTxt.setTextColor(Color.parseColor("#374151"));
        doseTxt.setGravity(Gravity.CENTER);
        doseTxt.setPadding(0, 4, 0, 32);
        raiz.addView(doseTxt);

        raiz.addView(botao("✓  Tomei", "#0f766e", "#ffffff", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                AlarmScheduler.setAcaoPendente(AlarmActivity.this, "tomada|" + doseId);
                abrirApp();
            }
        }));
        raiz.addView(botao("Adiar 10 min", "#e5e7eb", "#111827", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                AlarmScheduler.schedule(AlarmActivity.this, doseId,
                        System.currentTimeMillis() + 10 * 60 * 1000, med, dose);
                finish();
            }
        }));
        raiz.addView(botao("Pular", "#e5e7eb", "#111827", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                AlarmScheduler.setAcaoPendente(AlarmActivity.this, "pulada|" + doseId);
                abrirApp();
            }
        }));
        raiz.addView(botao("Abrir o aplicativo", "#ffffff", "#0f766e", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                abrirApp();
            }
        }));

        setContentView(raiz);
    }

    private Button botao(String texto, String fundo, String corTexto, View.OnClickListener acao) {
        Button b = new Button(this);
        b.setText(texto);
        b.setTextSize(24);
        b.setAllCaps(false);
        b.setBackgroundColor(Color.parseColor(fundo));
        b.setTextColor(Color.parseColor(corTexto));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 170);
        lp.setMargins(0, 0, 0, 28);
        b.setLayoutParams(lp);
        b.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                pararAlarme();
                acao.onClick(v);
            }
        });
        return b;
    }

    private void abrirApp() {
        Intent i = new Intent(this, MainActivity.class);
        i.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        startActivity(i);
        finish();
    }

    private void tocarAlarme() {
        try {
            Uri som = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM);
            if (som == null) {
                som = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION);
            }
            ringtone = RingtoneManager.getRingtone(this, som);
            if (ringtone != null) ringtone.play();
        } catch (Exception ignored) {
        }
        try {
            vibrator = (Vibrator) getSystemService(VIBRATOR_SERVICE);
            if (vibrator != null) {
                long[] padrao = {0, 600, 400, 600, 400, 600};
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    vibrator.vibrate(VibrationEffect.createWaveform(padrao, 0));
                } else {
                    vibrator.vibrate(padrao, 0);
                }
            }
        } catch (Exception ignored) {
        }
    }

    private void pararAlarme() {
        try {
            if (ringtone != null && ringtone.isPlaying()) ringtone.stop();
        } catch (Exception ignored) {
        }
        try {
            if (vibrator != null) vibrator.cancel();
        } catch (Exception ignored) {
        }
    }

    @Override
    protected void onDestroy() {
        pararAlarme();
        super.onDestroy();
    }
}
