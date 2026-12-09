package com.lukas.lembreteremedios;

import android.app.AlarmManager;
import android.app.KeyguardManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.os.Vibrator;
import android.speech.tts.TextToSpeech;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import java.util.Calendar;
import java.util.Locale;

/** Tela de alarme em tela cheia, sobre a tela de bloqueio. */
public class AlarmActivity extends AppCompatActivity {

    private TextToSpeech tts;
    private String medicine = "Remédio";
    private String dose = "";
    private String time = "08:00";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true);
            setTurnScreenOn(true);
        } else {
            getWindow().addFlags(
                    WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED
                            | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
                            | WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        }
        KeyguardManager keyguardManager =
                (KeyguardManager) getSystemService(Context.KEYGUARD_SERVICE);
        if (keyguardManager != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            keyguardManager.requestDismissKeyguard(this, null);
        }

        setContentView(R.layout.activity_alarm);

        medicine = getIntent().getStringExtra(AlarmReceiver.EXTRA_MEDICINE);
        dose = getIntent().getStringExtra(AlarmReceiver.EXTRA_DOSE);
        time = getIntent().getStringExtra(AlarmReceiver.EXTRA_TIME);
        if (medicine == null) medicine = "Remédio";
        if (dose == null) dose = "";
        if (time == null) time = "08:00";

        TextView textMedicine = findViewById(R.id.textAlarmMedicine);
        TextView textTime = findViewById(R.id.textAlarmTime);
        textMedicine.setText(medicine + " - " + dose);
        textTime.setText(time);

        Vibrator vibrator = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
        if (vibrator != null) {
            vibrator.vibrate(new long[]{0, 500, 500, 500}, 0);
        }

        tts = new TextToSpeech(this, status -> {
            if (status == TextToSpeech.SUCCESS) {
                tts.setLanguage(new Locale("pt", "BR"));
                tts.setSpeechRate(0.95f);
                tts.setPitch(0.9f);
                falarDose();
            }
        });

        Button buttonTaken = findViewById(R.id.buttonAlarmTaken);
        Button buttonSnooze = findViewById(R.id.buttonAlarmSnooze);
        Button buttonListen = findViewById(R.id.buttonAlarmListen);

        buttonTaken.setOnClickListener(v -> {
            pararVibracao();
            MainActivity.marcarTomado(this, medicine, time);
            finish();
        });
        buttonSnooze.setOnClickListener(v -> {
            pararVibracao();
            adiar10Minutos();
            finish();
        });
        buttonListen.setOnClickListener(v -> falarDose());
    }

    private void falarDose() {
        if (tts == null) return;
        String fala = "Hora do remédio! " + medicine + ", " + dose
                + ", agora, " + HoraPorExtenso.falar(time);
        tts.speak(fala, TextToSpeech.QUEUE_FLUSH, null, "dose");
    }

    private void pararVibracao() {
        Vibrator vibrator = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
        if (vibrator != null) vibrator.cancel();
        if (tts != null) tts.stop();
    }

    private void adiar10Minutos() {
        Calendar calendar = Calendar.getInstance();
        calendar.add(Calendar.MINUTE, 10);
        Intent intent = new Intent(this, AlarmReceiver.class);
        intent.putExtra(AlarmReceiver.EXTRA_MEDICINE, medicine);
        intent.putExtra(AlarmReceiver.EXTRA_DOSE, dose);
        intent.putExtra(AlarmReceiver.EXTRA_TIME, time);
        PendingIntent pendingIntent = PendingIntent.getBroadcast(
                this, 0, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        AlarmManager alarmManager = (AlarmManager) getSystemService(Context.ALARM_SERVICE);
        if (alarmManager != null) {
            alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP, calendar.getTimeInMillis(), pendingIntent);
        }
    }

    @Override
    protected void onDestroy() {
        if (tts != null) {
            tts.stop();
            tts.shutdown();
        }
        super.onDestroy();
    }
}
