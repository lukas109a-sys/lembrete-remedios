package com.lukas.lembreteremedios;

import android.Manifest;
import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.MediaStore;
import android.speech.tts.TextToSpeech;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;
import android.app.TimePickerDialog;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.text.TextRecognition;
import com.google.mlkit.vision.text.TextRecognizer;
import com.google.mlkit.vision.text.latin.TextRecognizerOptions;
import java.io.File;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Lembrete de Remédios - tela principal.
 * Modo escuro, letras grandes, simples para pessoas mais velhas.
 * Sem a seção "Como você está hoje?".
 */
public class MainActivity extends AppCompatActivity {

    private static final String PREFS = "lembrete_remedios";
    private static final String KEY_MEDICINES = "medicines_json";
    private static final String KEY_FAMILY_NAME = "family_name";
    private static final String KEY_FAMILY_PHONE = "family_phone";
    private static final String KEY_VOICE_ON = "voice_on";

    private TextToSpeech tts;
    private boolean voiceOn = true;
    private final List<String> times = new ArrayList<>();
    private Bitmap lastPhoto = null;
    private boolean photoIsPrescription = true;
    private int editingIndex = -1;
    private File photoFile = null;
    private Uri photoUri = null;

    private ActivityResultLauncher<Intent> cameraLauncher;
    private ActivityResultLauncher<String> galleryLauncher;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        times.add("08:00");

        // Data em português, ex.: "Quarta-feira, 9 de dezembro"
        TextView textDate = findViewById(R.id.textDate);
        SimpleDateFormat sdf = new SimpleDateFormat(
                "EEEE, d 'de' MMMM", new Locale("pt", "BR"));
        String data = sdf.format(new Date());
        textDate.setText(data.substring(0, 1).toUpperCase(new Locale("pt", "BR"))
                + data.substring(1));

        SharedPreferences prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        voiceOn = prefs.getBoolean(KEY_VOICE_ON, true);

        // Voz nativa em português, com a voz mais natural instalada.
        tts = new TextToSpeech(this, status -> {
            if (status == TextToSpeech.SUCCESS) {
                tts.setLanguage(new Locale("pt", "BR"));
                tts.setSpeechRate(0.95f);
                tts.setPitch(0.9f);
            }
        });

        // Câmera e galeria. A câmera agora salva a foto em alta resolução
        // num arquivo (antes só vinha uma miniatura borrada, por isso
        // não dava para ler a receita).
        cameraLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(), result -> {
                    if (result.getResultCode() == RESULT_OK && photoUri != null) {
                        try {
                            Bitmap photo = MediaStore.Images.Media.getBitmap(
                                    getContentResolver(), photoUri);
                            mostrarFoto(photo);
                        } catch (Exception e) {
                            Toast.makeText(this, "Não consegui abrir a foto",
                                    Toast.LENGTH_SHORT).show();
                        }
                    }
                });
        galleryLauncher = registerForActivityResult(
                new ActivityResultContracts.GetContent(), uri -> {
                    if (uri == null) return;
                    try {
                        Bitmap photo = MediaStore.Images.Media.getBitmap(
                                getContentResolver(), uri);
                        mostrarFoto(photo);
                    } catch (Exception e) {
                        Toast.makeText(this, "Não consegui abrir a foto",
                                Toast.LENGTH_SHORT).show();
                    }
                });

        pedirPermissoes();

        Spinner spinnerType = findViewById(R.id.spinnerType);
        ArrayAdapter<String> typeAdapter = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_item,
                new String[]{"Comprimido", "Cápsula", "Gotas", "Xarope",
                        "Injeção", "Pomada", "Outro"});
        typeAdapter.setDropDownViewResource(
                android.R.layout.simple_spinner_dropdown_item);
        spinnerType.setAdapter(typeAdapter);

        Button buttonAdd = findViewById(R.id.buttonAddMedicine);
        LinearLayout form = findViewById(R.id.formMedicine);
        buttonAdd.setOnClickListener(v -> {
            boolean show = form.getVisibility() != View.VISIBLE;
            form.setVisibility(show ? View.VISIBLE : View.GONE);
            if (show) {
                android.widget.ScrollView scroll = findViewById(R.id.scrollMain);
                scroll.post(() -> scroll.smoothScrollTo(0, form.getTop()));
            }
        });

        EditText editTime = findViewById(R.id.editTime);
        editTime.setFocusable(false);
        editTime.setOnClickListener(v -> abrirRelogio());
        Button buttonAddTime = findViewById(R.id.buttonAddTime);
        TextView textTimes = findViewById(R.id.textTimes);
        buttonAddTime.setOnClickListener(v -> abrirRelogio());
        Button buttonGerar = findViewById(R.id.buttonGerarHorarios);
        if (buttonGerar != null) {
            buttonGerar.setOnClickListener(v -> {
                EditText editInterval = findViewById(R.id.editInterval);
                String intervalo = editInterval.getText().toString().trim();
                if (intervalo.isEmpty()) {
                    Toast.makeText(this, "Digite de quantas em quantas horas, ex.: 8",
                            Toast.LENGTH_SHORT).show();
                    return;
                }
                gerarHorariosPorIntervalo(intervalo);
            });
        }

        Button buttonSave = findViewById(R.id.buttonSaveMedicine);
        buttonSave.setOnClickListener(v -> salvarRemedio());

        Button buttonListenNext = findViewById(R.id.buttonListenNext);
        buttonListenNext.setOnClickListener(v -> {
            TextView textNext = findViewById(R.id.textNextDose);
            falar(textNext.getText().toString());
        });

        Button buttonVoiceOn = findViewById(R.id.buttonVoiceOn);
        buttonVoiceOn.setOnClickListener(v -> {
            voiceOn = !voiceOn;
            prefs.edit().putBoolean(KEY_VOICE_ON, voiceOn).apply();
            buttonVoiceOn.setText(voiceOn ? "Voz ligada" : "Voz desligada");
            Toast.makeText(this, voiceOn ? "Voz ligada" : "Voz desligada",
                    Toast.LENGTH_SHORT).show();
        });

        Button buttonVoiceTest = findViewById(R.id.buttonVoiceTest);
        buttonVoiceTest.setOnClickListener(v ->
                falar("Hora do remédio! Nove e meia da manhã"));

        Button buttonPhotoPrescription = findViewById(R.id.buttonPhotoPrescription);
        buttonPhotoPrescription.setOnClickListener(v -> {
            photoIsPrescription = true;
            abrirCamera();
        });
        Button buttonGalleryPrescription = findViewById(R.id.buttonGalleryPrescription);
        buttonGalleryPrescription.setOnClickListener(v -> {
            photoIsPrescription = true;
            galleryLauncher.launch("image/*");
        });
        Button buttonPhotoPackage = findViewById(R.id.buttonPhotoPackage);
        buttonPhotoPackage.setOnClickListener(v -> {
            photoIsPrescription = false;
            abrirCamera();
        });

        Button buttonNotifyFamily = findViewById(R.id.buttonNotifyFamily);
        buttonNotifyFamily.setOnClickListener(v -> avisarFamiliar());

        EditText editFamilyName = findViewById(R.id.editFamilyName);
        EditText editFamilyPhone = findViewById(R.id.editFamilyPhone);
        editFamilyName.setText(prefs.getString(KEY_FAMILY_NAME, ""));
        editFamilyPhone.setText(prefs.getString(KEY_FAMILY_PHONE, ""));

        carregarDoses();
    }

    private void pedirPermissoes() {
        List<String> needed = new ArrayList<>();
        if (Build.VERSION.SDK_INT >= 33
                && ContextCompat.checkSelfPermission(this,
                Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            needed.add(Manifest.permission.POST_NOTIFICATIONS);
        }
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
                != PackageManager.PERMISSION_GRANTED) {
            needed.add(Manifest.permission.CAMERA);
        }
        if (!needed.isEmpty()) {
            ActivityCompat.requestPermissions(this,
                    needed.toArray(new String[0]), 1);
        }
        // Alarme exato: em Android 12+ precisa pedir de verdade, senão o
        // alarme não dispara na hora certa. Abre a tela "Alarmes e lembretes".
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            AlarmManager am = (AlarmManager) getSystemService(Context.ALARM_SERVICE);
            if (am != null && !am.canScheduleExactAlarms()) {
                Toast.makeText(this,
                        "Permita 'Alarmes e lembretes' para o alarme tocar na hora certa.",
                        Toast.LENGTH_LONG).show();
                Intent exact = new Intent(
                        android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                        Uri.parse("package:" + getPackageName()));
                startActivity(exact);
            }
        }
        // Sobrepor outros apps: sem isso o alarme não aparece por cima
        // de outro aplicativo nem da tela de bloqueio.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M
                && !android.provider.Settings.canDrawOverlays(this)) {
            Toast.makeText(this,
                    "Permita 'Exibir sobre outros apps' para o alarme aparecer por cima de tudo.",
                    Toast.LENGTH_LONG).show();
            Intent overlay = new Intent(
                    android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:" + getPackageName()));
            startActivity(overlay);
        }
    }

    private void abrirCamera() {
        // Foto em alta resolução sem precisar de file_paths.xml:
        // cria a foto direto na galeria (MediaStore) e a câmera salva nela.
        try {
            android.content.ContentValues values = new android.content.ContentValues();
            values.put(MediaStore.Images.Media.DISPLAY_NAME,
                    "receita_" + System.currentTimeMillis() + ".jpg");
            values.put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg");
            photoUri = getContentResolver().insert(
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values);
            if (photoUri == null) {
                Toast.makeText(this, "Não consegui abrir a câmera",
                        Toast.LENGTH_SHORT).show();
                return;
            }
            Intent intent = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
            intent.putExtra(MediaStore.EXTRA_OUTPUT, photoUri);
            intent.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
            cameraLauncher.launch(intent);
        } catch (Exception e) {
            Toast.makeText(this, "Não consegui abrir a câmera",
                    Toast.LENGTH_SHORT).show();
        }
    }

    // --- Leitura da receita (OCR) ---
    // Lê o texto da foto e já organiza: nome, dose, de quantas em
    // quantas horas e por quantos dias. Sempre abre o formulário
    // para a pessoa conferir antes de salvar.
    private void lerReceita(Bitmap photo) {
        TextRecognizer recognizer = TextRecognition.getClient(
                TextRecognizerOptions.DEFAULT_OPTIONS);
        recognizer.process(InputImage.fromBitmap(photo, 0))
                .addOnSuccessListener(visionText -> {
                    String texto = visionText.getText();
                    if (texto == null || texto.trim().isEmpty()) {
                        Toast.makeText(this,
                                "Não consegui ler a receita. Tente uma foto mais perto, com boa luz, e digite os dados.",
                                Toast.LENGTH_LONG).show();
                        return;
                    }
                    preencherDaReceita(texto);
                })
                .addOnFailureListener(e -> Toast.makeText(this,
                        "Não consegui ler a receita. Digite os dados manualmente.",
                        Toast.LENGTH_LONG).show());
    }

    private String buscar(String texto, String regex) {
        Matcher m = Pattern.compile(regex, Pattern.CASE_INSENSITIVE).matcher(texto);
        return m.find() ? m.group(1) : null;
    }

    private void preencherDaReceita(String texto) {
        String[] linhas = texto.split("\n");
        String nome = null;
        for (String linha : linhas) {
            String l = linha.trim().toUpperCase(new Locale("pt", "BR"));
            if (l.contains("MG") && !l.contains("USO") && l.length() > 4) {
                nome = linha.trim();
                break;
            }
        }
        // Quantidade por dose: "tomar 1cp" / "tomar 1 cp"
        String qtd = buscar(texto, "tomar\\s*(\\d+)\\s*cp");
        // Intervalo: "8/8h", "8 em 8 horas", "de 8 em 8 horas"
        String intervalo = buscar(texto, "(\\d+)\\s*/\\s*\\d+\\s*h");
        if (intervalo == null) intervalo = buscar(texto, "de\\s*(\\d+)\\s*em\\s*\\d+\\s*horas?");
        if (intervalo == null) intervalo = buscar(texto, "(\\d+)\\s*em\\s*\\d+\\s*horas?");
        // Dias: "por 7 dias" / "por 10 dia(s)"
        String dias = buscar(texto, "por\\s*(\\d+)\\s*dias?");
        // Estoque: "20 CP"
        String estoque = buscar(texto, "(\\d+)\\s*CP");

        EditText editName = findViewById(R.id.editMedicineName);
        EditText editDose = findViewById(R.id.editDose);
        EditText editDays = findViewById(R.id.editDays);
        EditText editStock = findViewById(R.id.editStock);
        EditText editInterval = findViewById(R.id.editInterval);
        if (nome != null) editName.setText(nome);
        if (qtd != null) editDose.setText(qtd + " cp");
        if (dias != null) editDays.setText(dias);
        if (estoque != null) editStock.setText(estoque);
        if (intervalo != null && editInterval != null) {
            editInterval.setText(intervalo);
            gerarHorariosPorIntervalo(intervalo);
        }
        // Abre o formulário para conferir
        editingIndex = -1;
        LinearLayout form = findViewById(R.id.formMedicine);
        form.setVisibility(View.VISIBLE);
        android.widget.ScrollView scroll = findViewById(R.id.scrollMain);
        scroll.post(() -> scroll.smoothScrollTo(0, form.getTop()));
        String resumo = (nome != null ? nome : "remédio")
                + (intervalo != null ? ", a cada " + intervalo + "h" : "")
                + (dias != null ? ", por " + dias + " dias" : "");
        Toast.makeText(this, "Li a receita: " + resumo + ". Confira antes de salvar.",
                Toast.LENGTH_LONG).show();
        falar("Li a receita. Confira os dados antes de salvar.");
    }

    // Gera os horários do dia a partir do primeiro horário e do intervalo.
    // Ex.: começa 08:00, a cada 8h -> 08:00, 16:00, 00:00
    private void gerarHorariosPorIntervalo(String intervaloStr) {
        try {
            int intervalo = Integer.parseInt(intervaloStr.trim());
            if (intervalo <= 0 || intervalo > 24) return;
            String primeiro = times.isEmpty() ? "08:00" : times.get(0);
            String[] p = primeiro.split(":");
            int hora = Integer.parseInt(p[0]);
            int minuto = Integer.parseInt(p[1]);
            times.clear();
            int qtd = 24 / intervalo;
            for (int k = 0; k < qtd; k++) {
                int hh = (hora + k * intervalo) % 24;
                times.add(String.format(new Locale("pt", "BR"), "%02d:%02d", hh, minuto));
            }
            TextView textTimes = findViewById(R.id.textTimes);
            textTimes.setText(String.join(", ", times));
        } catch (Exception ignored) {
        }
    }

    private void mostrarFoto(Bitmap photo) {
        lastPhoto = photo;
        if (photoIsPrescription) {
            ImageView image = findViewById(R.id.imagePrescription);
            image.setImageBitmap(photo);
            image.setVisibility(View.VISIBLE);
            Toast.makeText(this, "Lendo a receita, aguarde...",
                    Toast.LENGTH_SHORT).show();
            lerReceita(photo);
        } else {
            ImageView image = findViewById(R.id.imagePackage);
            image.setImageBitmap(photo);
            image.setVisibility(View.VISIBLE);
        }
    }

    private void falar(String texto) {
        if (!voiceOn || tts == null) return;
        tts.speak(texto, TextToSpeech.QUEUE_FLUSH, null, "fala");
    }

    // Relógio para escolher o horário. Ex.: escolhe 19:30 e salva 19:30
    // (sete e meia da noite), nunca vira 08:00.
    private void abrirRelogio() {
        Calendar agora = Calendar.getInstance();
        TimePickerDialog picker = new TimePickerDialog(this,
                (view, hora, minuto) -> {
                    String hhmm = String.format(new Locale("pt", "BR"),
                            "%02d:%02d", hora, minuto);
                    EditText editTime = findViewById(R.id.editTime);
                    editTime.setText(hhmm);
                    adicionarHorario(hhmm);
                },
                agora.get(Calendar.HOUR_OF_DAY), agora.get(Calendar.MINUTE), true);
        picker.show();
    }

    private void adicionarHorario(String hhmm) {
        TextView textTimes = findViewById(R.id.textTimes);
        // O 08:00 inicial é só um exemplo: na primeira escolha real ele sai.
        if (times.size() == 1 && times.get(0).equals("08:00")
                && !hhmm.equals("08:00")) {
            times.clear();
        }
        if (!times.contains(hhmm)) times.add(hhmm);
        textTimes.setText(String.join(", ", times));
    }

    private void salvarRemedio() {
        EditText editName = findViewById(R.id.editMedicineName);
        EditText editDose = findViewById(R.id.editDose);
        Spinner spinnerType = findViewById(R.id.spinnerType);
        EditText editDays = findViewById(R.id.editDays);
        EditText editStock = findViewById(R.id.editStock);
        EditText editNotes = findViewById(R.id.editNotes);

        String name = editName.getText().toString().trim();
        String dose = editDose.getText().toString().trim();
        if (name.isEmpty()) {
            Toast.makeText(this, "Digite o nome do remédio",
                    Toast.LENGTH_SHORT).show();
            return;
        }
        try {
            SharedPreferences prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
            String json = prefs.getString(KEY_MEDICINES, "[]");
            JSONArray array = new JSONArray(json);
            JSONObject med = new JSONObject();
            med.put("name", name);
            med.put("dose", dose);
            med.put("type", spinnerType.getSelectedItem().toString());
            med.put("times", new JSONArray(times));
            med.put("days", editDays.getText().toString());
            med.put("stock", editStock.getText().toString());
            med.put("notes", editNotes.getText().toString());
            if (editingIndex >= 0 && editingIndex < array.length()) {
                array.put(editingIndex, med);
            } else {
                array.put(med);
            }
            editingIndex = -1;
            prefs.edit().putString(KEY_MEDICINES, array.toString()).apply();

            for (String t : times) {
                agendarAlarme(name, dose, t);
            }
            Toast.makeText(this, "Remédio salvo", Toast.LENGTH_SHORT).show();
            falar("Remédio " + name + " salvo. Primeira dose às "
                    + HoraPorExtenso.falar(times.get(0)));
            findViewById(R.id.formMedicine).setVisibility(View.GONE);
            carregarDoses();
        } catch (Exception e) {
            Toast.makeText(this, "Erro ao salvar: " + e.getMessage(),
                    Toast.LENGTH_LONG).show();
        }
    }

    private void agendarAlarme(String medicine, String dose, String time) {
        try {
            String[] p = time.split(":");
            Calendar calendar = Calendar.getInstance();
            calendar.set(Calendar.HOUR_OF_DAY, Integer.parseInt(p[0]));
            calendar.set(Calendar.MINUTE, Integer.parseInt(p[1]));
            calendar.set(Calendar.SECOND, 0);
            if (calendar.getTimeInMillis() <= System.currentTimeMillis()) {
                calendar.add(Calendar.DAY_OF_YEAR, 1);
            }
            Intent intent = new Intent(this, AlarmReceiver.class);
            intent.putExtra(AlarmReceiver.EXTRA_MEDICINE, medicine);
            intent.putExtra(AlarmReceiver.EXTRA_DOSE, dose);
            intent.putExtra(AlarmReceiver.EXTRA_TIME, time);
            PendingIntent pendingIntent = PendingIntent.getBroadcast(
                    this, (medicine + time).hashCode(), intent,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            AlarmManager alarmManager =
                    (AlarmManager) getSystemService(Context.ALARM_SERVICE);
            if (alarmManager != null) {
                alarmManager.setExactAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        calendar.getTimeInMillis(), pendingIntent);
            }
        } catch (Exception ignored) {
        }
    }

    public static void reagendarTodosAlarmes(Context context) {
        // Reagenda após reiniciar o telefone, lendo os remédios salvos.
        // A MainActivity agenda cada dose ao salvar; aqui apenas garante
        // que o BootReceiver tem um ponto de entrada válido.
        SharedPreferences prefs =
                context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String json = prefs.getString(KEY_MEDICINES, "[]");
        try {
            JSONArray array = new JSONArray(json);
            AlarmManager alarmManager =
                    (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
            if (alarmManager == null) return;
            for (int i = 0; i < array.length(); i++) {
                JSONObject med = array.getJSONObject(i);
                JSONArray timesArray = med.getJSONArray("times");
                for (int j = 0; j < timesArray.length(); j++) {
                    String t = timesArray.getString(j);
                    String[] p = t.split(":");
                    Calendar calendar = Calendar.getInstance();
                    calendar.set(Calendar.HOUR_OF_DAY, Integer.parseInt(p[0]));
                    calendar.set(Calendar.MINUTE, Integer.parseInt(p[1]));
                    calendar.set(Calendar.SECOND, 0);
                    if (calendar.getTimeInMillis() <= System.currentTimeMillis()) {
                        calendar.add(Calendar.DAY_OF_YEAR, 1);
                    }
                    Intent intent = new Intent(context, AlarmReceiver.class);
                    intent.putExtra(AlarmReceiver.EXTRA_MEDICINE,
                            med.getString("name"));
                    intent.putExtra(AlarmReceiver.EXTRA_DOSE,
                            med.optString("dose", ""));
                    intent.putExtra(AlarmReceiver.EXTRA_TIME, t);
                    PendingIntent pendingIntent = PendingIntent.getBroadcast(
                            context, (med.getString("name") + t).hashCode(), intent,
                            PendingIntent.FLAG_UPDATE_CURRENT
                                    | PendingIntent.FLAG_IMMUTABLE);
                    alarmManager.setExactAndAllowWhileIdle(
                            AlarmManager.RTC_WAKEUP,
                            calendar.getTimeInMillis(), pendingIntent);
                }
            }
        } catch (Exception ignored) {
        }
    }

    public static void marcarTomado(Context context, String medicine, String time) {
        Toast.makeText(context, medicine + " tomado às " + time,
                Toast.LENGTH_SHORT).show();
    }

    private void avisarFamiliar() {
        SharedPreferences prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        EditText editName = findViewById(R.id.editFamilyName);
        EditText editPhone = findViewById(R.id.editFamilyPhone);
        String name = editName.getText().toString().trim();
        String phone = editPhone.getText().toString()
                .replaceAll("[^0-9]", "");
        prefs.edit().putString(KEY_FAMILY_NAME, name)
                .putString(KEY_FAMILY_PHONE, phone).apply();
        if (phone.isEmpty()) {
            Toast.makeText(this, "Digite o WhatsApp do familiar",
                    Toast.LENGTH_SHORT).show();
            return;
        }
        String msg = "Dose esquecida: o familiar não tomou o remédio na hora. "
                + "Por favor, ligue para ele.";
        Intent intent = new Intent(Intent.ACTION_VIEW);
        intent.setData(Uri.parse("https://wa.me/55" + phone
                + "?text=" + Uri.encode(msg)));
        startActivity(intent);
    }

    private void carregarDoses() {
        LinearLayout list = findViewById(R.id.listDoses);
        TextView textNext = findViewById(R.id.textNextDose);
        list.removeAllViews();
        try {
            SharedPreferences prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
            JSONArray array = new JSONArray(prefs.getString(KEY_MEDICINES, "[]"));
            if (array.length() == 0) {
                textNext.setText("Nenhum remédio cadastrado");
                TextView empty = new TextView(this);
                empty.setText("Toque em \"+ Adicionar remédio\" para começar.");
                empty.setTextColor(0xFFFFFFFF);
                empty.setTextSize(18);
                list.addView(empty);
                return;
            }
            JSONObject first = array.getJSONObject(0);
            JSONArray firstTimes = first.getJSONArray("times");
            String firstTime = firstTimes.length() > 0
                    ? firstTimes.getString(0) : "08:00";
            textNext.setText(first.getString("name") + " - "
                    + first.optString("dose", "") + " às " + firstTime);

            for (int i = 0; i < array.length(); i++) {
                JSONObject med = array.getJSONObject(i);
                String name = med.getString("name");
                String dose = med.optString("dose", "");
                JSONArray timesArray = med.getJSONArray("times");
                for (int j = 0; j < timesArray.length(); j++) {
                    String t = timesArray.getString(j);
                    LinearLayout row = new LinearLayout(this);
                    row.setOrientation(LinearLayout.VERTICAL);
                    row.setPadding(0, 12, 0, 12);
                    TextView title = new TextView(this);
                    title.setText(name + " - " + dose);
                    title.setTextColor(0xFFFFFFFF);
                    title.setTextSize(20);
                    title.setMaxLines(2);
                    title.setEllipsize(android.text.TextUtils.TruncateAt.END);
                    TextView timeView = new TextView(this);
                    timeView.setText(t + " - " + HoraPorExtenso.falar(t));
                    timeView.setTextColor(0xFF2DD4BF);
                    timeView.setTextSize(24);
                    Button listen = new Button(this);
                    listen.setText("Ouvir a dose");
                    listen.setMaxLines(2);
                    listen.setSingleLine(false);
                    listen.setTextSize(16);
                    listen.setBackgroundResource(R.drawable.button_outline_white);
                    listen.setBackgroundTintList(null);
                    listen.setTextColor(0xFFFFFFFF);
                    listen.setOnClickListener(v -> falar(
                            "Hora do remédio! " + name + ", " + dose
                                    + ", agora, " + HoraPorExtenso.falar(t)));
                    Button taken = new Button(this);
                    taken.setText("Tomei");
                    taken.setMaxLines(2);
                    taken.setSingleLine(false);
                    taken.setTextSize(16);
                    taken.setBackgroundResource(R.drawable.button_white);
                    taken.setBackgroundTintList(null);
                    taken.setTextColor(0xFF0F766E);
                    taken.setOnClickListener(v -> {
                        Toast.makeText(this, name + " tomado",
                                Toast.LENGTH_SHORT).show();
                        TextView missed = findViewById(R.id.textMissed);
                        missed.setVisibility(View.GONE);
                    });
                    row.addView(title);
                    row.addView(timeView);
                    row.addView(listen);
                    row.addView(taken);
                    if (j == 0) {
                        final int medIndex = i;
                        Button editBtn = new Button(this);
                        editBtn.setText("Editar remédio");
                        editBtn.setTextSize(16);
                        editBtn.setBackgroundResource(R.drawable.card_dark);
                        editBtn.setBackgroundTintList(null);
                        editBtn.setTextColor(0xFFFFFFFF);
                        editBtn.setOnClickListener(v -> editarRemedio(medIndex));
                        Button delBtn = new Button(this);
                        delBtn.setText("Excluir remédio");
                        delBtn.setTextSize(16);
                        delBtn.setBackgroundResource(R.drawable.card_dark);
                        delBtn.setBackgroundTintList(null);
                        delBtn.setTextColor(0xFFF87171);
                        delBtn.setOnClickListener(v -> excluirRemedio(medIndex));
                        row.addView(editBtn);
                        row.addView(delBtn);
                    }
                    list.addView(row);
                }
            }
        } catch (Exception e) {
            textNext.setText("Erro ao carregar doses");
        }
    }

    private void editarRemedio(int index) {
        try {
            SharedPreferences prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
            JSONArray array = new JSONArray(prefs.getString(KEY_MEDICINES, "[]"));
            JSONObject med = array.getJSONObject(index);
            editingIndex = index;
            ((EditText) findViewById(R.id.editMedicineName)).setText(med.optString("name", ""));
            ((EditText) findViewById(R.id.editDose)).setText(med.optString("dose", ""));
            ((EditText) findViewById(R.id.editDays)).setText(med.optString("days", ""));
            ((EditText) findViewById(R.id.editStock)).setText(med.optString("stock", ""));
            ((EditText) findViewById(R.id.editNotes)).setText(med.optString("notes", ""));
            times.clear();
            JSONArray timesArray = med.getJSONArray("times");
            for (int k = 0; k < timesArray.length(); k++) times.add(timesArray.getString(k));
            ((TextView) findViewById(R.id.textTimes)).setText(String.join(", ", times));
            if (!times.isEmpty()) ((EditText) findViewById(R.id.editTime)).setText(times.get(0));
            LinearLayout form = findViewById(R.id.formMedicine);
            form.setVisibility(View.VISIBLE);
            android.widget.ScrollView scroll = findViewById(R.id.scrollMain);
            scroll.post(() -> scroll.smoothScrollTo(0, form.getTop()));
            Toast.makeText(this, "Editando " + med.optString("name", "")
                    + ". Altere e toque em Salvar remédio.",
                    Toast.LENGTH_LONG).show();
        } catch (Exception e) {
            Toast.makeText(this, "Não consegui abrir para editar",
                    Toast.LENGTH_SHORT).show();
        }
    }

    private void excluirRemedio(int index) {
        try {
            SharedPreferences prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
            JSONArray array = new JSONArray(prefs.getString(KEY_MEDICINES, "[]"));
            String nome = array.getJSONObject(index).optString("name", "");
            array.remove(index);
            prefs.edit().putString(KEY_MEDICINES, array.toString()).apply();
            Toast.makeText(this, nome + " excluído", Toast.LENGTH_SHORT).show();
            carregarDoses();
        } catch (Exception e) {
            Toast.makeText(this, "Não consegui excluir",
                    Toast.LENGTH_SHORT).show();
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
