package com.souhelin.batterystart;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.text.DateFormat;
import java.util.Date;
import java.util.Locale;

public class MainActivity extends Activity {
    private BatteryManager batteryManager;
    private TextView chargeValue, statusValue, tempValue, voltageValue, currentValue;
    private TextView healthValue, connectionValue, sessionValue, diagnosisValue;
    private Button sessionButton;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean receiverRegistered, sessionActive, isPlugged;
    private int sessionStartLevel = -1, lastLevel = -1, currentLevel = -1;
    private long lastIncreaseAt, sessionStartedAt;
    private String lastStatus = "Aguardando leitura", lastConnection = "Desconectado";
    private String lastHealth = "Indisponível", lastTemperature = "Indisponível";
    private String lastVoltage = "Indisponível", lastCurrent = "Indisponível";

    private final Runnable sampler = new Runnable() {
        @Override public void run() {
            if (!isFinishing()) {
                updateBatteryInfo();
                handler.postDelayed(this, 30_000L);
            }
        }
    };
    private final BroadcastReceiver batteryReceiver = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) { updateFromIntent(intent); }
    };

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        batteryManager = (BatteryManager) getSystemService(BATTERY_SERVICE);
        buildInterface();
        updateBatteryInfo();
    }

    @Override protected void onResume() {
        super.onResume();
        if (!receiverRegistered) {
            registerReceiver(batteryReceiver, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
            receiverRegistered = true;
        }
        handler.removeCallbacks(sampler);
        handler.post(sampler);
    }

    @Override protected void onPause() {
        handler.removeCallbacks(sampler);
        if (receiverRegistered) {
            unregisterReceiver(batteryReceiver);
            receiverRegistered = false;
        }
        super.onPause();
    }

    private void buildInterface() {
        int ink = 0xFF20232A, muted = 0xFF606875;
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFFF5F6FA);
        TextView header = new TextView(this);
        header.setText("Battery Start");
        header.setTextColor(ink);
        header.setTextSize(25);
        header.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        header.setPadding(dp(20), dp(22), dp(20), dp(4));
        root.addView(header);
        TextView subtitle = new TextView(this);
        subtitle.setText("Diagnóstico local da bateria e do carregamento");
        subtitle.setTextColor(muted);
        subtitle.setTextSize(13);
        subtitle.setPadding(dp(20), 0, dp(20), dp(14));
        root.addView(subtitle);

        ScrollView scroll = new ScrollView(this);
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(16), dp(4), dp(16), dp(24));
        scroll.addView(content);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));

        LinearLayout hero = card(content);
        addLabel(hero, "NÍVEL DA BATERIA", muted);
        chargeValue = addValue(hero, "--%", 34, ink);
        statusValue = addLabel(hero, "Verificando estado...", muted);

        LinearLayout readings = card(content);
        addSectionTitle(readings, "Leituras");
        tempValue = addRow(readings, "Temperatura");
        voltageValue = addRow(readings, "Tensão");
        currentValue = addRow(readings, "Corrente");
        healthValue = addRow(readings, "Saúde informada pelo Android");
        connectionValue = addRow(readings, "Conexão");

        LinearLayout quick = card(content);
        addSectionTitle(quick, "Carregamento rápido");
        TextView fast = addLabel(quick,
                "A opção interna da Samsung não pode ser consultada por uma API pública. Confira em Configurações > Assistência do aparelho > Bateria > Configurações de carregamento.",
                muted);
        fast.setTextSize(13);

        LinearLayout test = card(content);
        addSectionTitle(test, "Teste de carregamento");
        sessionValue = addLabel(test, "Nenhuma sessão em andamento.", muted);
        sessionButton = new Button(this);
        sessionButton.setText("Iniciar monitoramento");
        test.addView(sessionButton);
        sessionButton.setOnClickListener(v -> toggleSession());

        LinearLayout result = card(content);
        addSectionTitle(result, "Resultado");
        diagnosisValue = addLabel(result, "Aguardando dados suficientes para avaliar.", ink);
        diagnosisValue.setTextSize(14);

        Button report = new Button(this);
        report.setText("Gerar e compartilhar relatório");
        report.setOnClickListener(v -> shareReport());
        content.addView(report, new LinearLayout.LayoutParams(-1, -2));
        TextView privacy = new TextView(this);
        privacy.setText("Privacidade: as leituras ficam no aparelho. Nenhuma conta ou conexão com a internet é usada. O compartilhamento só acontece quando você toca no botão de relatório.");
        privacy.setTextColor(muted);
        privacy.setTextSize(12);
        privacy.setPadding(dp(8), dp(14), dp(8), dp(4));
        content.addView(privacy);
        setContentView(root);
    }

    private LinearLayout card(LinearLayout parent) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(16), dp(14), dp(16), dp(14));
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(0xFFFFFFFF);
        shape.setCornerRadius(dp(18));
        box.setBackground(shape);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = dp(12);
        parent.addView(box, lp);
        return box;
    }
    private TextView addLabel(LinearLayout parent, String text, int color) {
        TextView view = new TextView(this);
        view.setText(text); view.setTextColor(color); view.setTextSize(14);
        parent.addView(view); return view;
    }
    private TextView addValue(LinearLayout parent, String text, int size, int color) {
        TextView view = addLabel(parent, text, color);
        view.setTextSize(size); view.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        view.setPadding(0, dp(3), 0, dp(4)); return view;
    }
    private void addSectionTitle(LinearLayout parent, String text) {
        TextView title = addValue(parent, text, 17, 0xFF20232A);
        title.setPadding(0, 0, 0, dp(10));
    }
    private TextView addRow(LinearLayout parent, String label) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(7), 0, dp(7));
        TextView left = new TextView(this);
        left.setText(label); left.setTextSize(13); left.setTextColor(0xFF606875);
        TextView right = new TextView(this);
        right.setText("—"); right.setTextSize(13); right.setTextColor(0xFF20232A);
        right.setGravity(Gravity.END);
        row.addView(left, new LinearLayout.LayoutParams(0, -2, 1));
        row.addView(right, new LinearLayout.LayoutParams(0, -2, 1));
        parent.addView(row); return right;
    }
    private int dp(float value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    private void updateBatteryInfo() {
        Intent sticky = registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        if (sticky != null) updateFromIntent(sticky);
    }
    private void updateFromIntent(Intent intent) {
        int level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
        int scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
        currentLevel = (level >= 0 && scale > 0) ? Math.round(level * 100f / scale) : -1;
        int status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
        int plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0);
        int temp = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, -1);
        int voltage = intent.getIntExtra(BatteryManager.EXTRA_VOLTAGE, -1);
        int health = intent.getIntExtra(BatteryManager.EXTRA_HEALTH, -1);
        isPlugged = plugged != 0;
        lastStatus = statusText(status);
        lastConnection = connectionText(plugged);
        lastTemperature = temp >= 0 ? String.format(Locale.getDefault(), "%.1f °C", temp / 10f) : "Indisponível";
        lastVoltage = voltage > 0 ? String.format(Locale.getDefault(), "%.3f V", voltage / 1000f) : "Indisponível";
        lastHealth = healthText(health);
        lastCurrent = readCurrent();

        if (chargeValue != null) {
            chargeValue.setText(currentLevel >= 0 ? currentLevel + "%" : "Indisponível");
            statusValue.setText(lastStatus);
            tempValue.setText(lastTemperature); voltageValue.setText(lastVoltage);
            currentValue.setText(lastCurrent); healthValue.setText(lastHealth);
            connectionValue.setText(lastConnection);
            updateDiagnosis();
        }
        if (sessionActive) {
            long now = System.currentTimeMillis();
            if (currentLevel > lastLevel) lastIncreaseAt = now;
            lastLevel = currentLevel;
            updateSessionText();
        }
    }
    private String readCurrent() {
        if (batteryManager == null || Build.VERSION.SDK_INT < 21) return "Indisponível";
        int microAmps = batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW);
        if (microAmps == Integer.MIN_VALUE || microAmps == 0) return "Indisponível";
        return String.format(Locale.getDefault(), "%d mA (sistema)", microAmps / 1000);
    }
    private String statusText(int status) {
        switch (status) {
            case BatteryManager.BATTERY_STATUS_CHARGING: return "Carregando";
            case BatteryManager.BATTERY_STATUS_FULL: return "Bateria cheia";
            case BatteryManager.BATTERY_STATUS_DISCHARGING: return "Descarregando";
            case BatteryManager.BATTERY_STATUS_NOT_CHARGING: return "Não está carregando";
            default: return "Estado indisponível";
        }
    }
    private String connectionText(int plugged) {
        if (plugged == 0) return "Sem carregador conectado";
        if (plugged == BatteryManager.BATTERY_PLUGGED_USB) return "USB";
        if (plugged == BatteryManager.BATTERY_PLUGGED_AC) return "Tomada / AC";
        if (plugged == BatteryManager.BATTERY_PLUGGED_WIRELESS) return "Sem fio";
        return "Fonte conectada (tipo não identificado)";
    }
    private String healthText(int health) {
        switch (health) {
            case BatteryManager.BATTERY_HEALTH_GOOD: return "Boa (informação do sistema)";
            case BatteryManager.BATTERY_HEALTH_OVERHEAT: return "Temperatura elevada";
            case BatteryManager.BATTERY_HEALTH_DEAD: return "Falha indicada pelo sistema";
            case BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE: return "Sobretensão indicada";
            case BatteryManager.BATTERY_HEALTH_COLD: return "Temperatura baixa";
            case BatteryManager.BATTERY_HEALTH_UNSPECIFIED_FAILURE: return "Falha não especificada";
            default: return "Indisponível";
        }
    }
    private void updateDiagnosis() {
        if (currentLevel < 0) { diagnosisValue.setText("O Android não disponibilizou o nível da bateria."); return; }
        StringBuilder result = new StringBuilder();
        if (lastHealth.startsWith("Boa")) result.append("O sistema informa saúde normal. ");
        else if (!lastHealth.equals("Indisponível")) result.append("Atenção: ").append(lastHealth).append(". ");
        else result.append("A saúde da bateria não foi disponibilizada pelo sistema. ");
        if (lastTemperature.equals("Indisponível")) result.append("Temperatura indisponível. ");
        else {
            float c = Float.parseFloat(lastTemperature.replace(" °C", "").replace(",", "."));
            if (c >= 45f) result.append("Temperatura alta: interrompa o uso e deixe o aparelho esfriar. ");
            else if (c >= 40f) result.append("Temperatura acima do ideal; acompanhe. ");
            else result.append("Temperatura sem alerta neste momento. ");
        }
        if (isPlugged && lastStatus.equals("Não está carregando"))
            result.append("O carregador está conectado, mas o sistema informa que não está carregando.");
        else if (!isPlugged) result.append("Conecte o carregador para testar uma sessão.");
        else result.append("Acompanhe a sessão para identificar possíveis pausas.");
        diagnosisValue.setText(result.toString());
    }
    private void toggleSession() {
        if (!sessionActive) {
            sessionActive = true; sessionStartLevel = currentLevel; lastLevel = currentLevel;
            sessionStartedAt = System.currentTimeMillis(); lastIncreaseAt = sessionStartedAt;
            sessionButton.setText("Encerrar monitoramento"); updateSessionText();
        } else {
            sessionActive = false; sessionButton.setText("Iniciar monitoramento");
            String previous = getPreferences(MODE_PRIVATE).getString("history", "");
            String entry = "Sessão: " + dateTime(sessionStartedAt) + " | início " +
                    sessionStartLevel + "% | fim " + currentLevel + "% | " +
                    (isPlugged ? "conectado" : "desconectado");
            getPreferences(MODE_PRIVATE).edit().putString("history", entry + "\n" + previous).apply();
            sessionValue.setText(entry);
        }
    }
    private void updateSessionText() {
        if (!sessionActive || sessionValue == null) return;
        long elapsed = (System.currentTimeMillis() - sessionStartedAt) / 60_000L;
        String text = "Em andamento • " + elapsed + " min • início " + sessionStartLevel +
                "% • atual " + currentLevel + "%";
        if (!isPlugged) text += "\nAviso: carregador desconectado durante o teste.";
        else if (lastStatus.equals("Não está carregando")) text += "\nAviso: conectado, mas o Android informa que não carrega.";
        else if (currentLevel == lastLevel && System.currentTimeMillis() - lastIncreaseAt >= 15 * 60_000L
                && currentLevel < 100) text += "\nPossível pausa: nível sem aumento por 15 minutos. Confirme com mais tempo.";
        sessionValue.setText(text);
    }
    private String dateTime(long time) {
        return DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(new Date(time));
    }
    private void shareReport() {
        String history = getPreferences(MODE_PRIVATE).getString("history", "Nenhuma sessão anterior.");
        String report = "BATTERY START — RELATÓRIO\nGerado em: " + dateTime(System.currentTimeMillis()) +
                "\n\nDispositivo: informação não coletada pelo aplicativo\nBateria: " + currentLevel +
                "%\nEstado: " + lastStatus + "\nConexão: " + lastConnection +
                "\nTemperatura: " + lastTemperature + "\nTensão: " + lastVoltage +
                "\nCorrente: " + lastCurrent + "\nSaúde informada pelo Android: " + lastHealth +
                "\n\nCarregamento rápido: opção interna da Samsung não acessível por API pública." +
                "\n\nSessão atual: " + (sessionActive ? sessionValue.getText() : "Nenhuma") +
                "\n\nHistórico local:\n" + history +
                "\n\nObservação: leituras dependem do hardware e do Android. Este relatório não substitui diagnóstico técnico.";
        Intent send = new Intent(Intent.ACTION_SEND);
        send.setType("text/plain");
        send.putExtra(Intent.EXTRA_SUBJECT, "Relatório Battery Start");
        send.putExtra(Intent.EXTRA_TEXT, report);
        startActivity(Intent.createChooser(send, "Compartilhar relatório"));
    }
}
