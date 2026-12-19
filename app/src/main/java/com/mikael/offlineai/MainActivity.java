package com.mikael.offlineai;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.view.Gravity;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.Locale;

public class MainActivity extends Activity {
    private static final int REQUEST_MODEL = 4102;
    private static final String PREFS = "offline_ai";
    private static final String KEY_MODEL_URI = "model_uri";
    private static final String KEY_MODEL_NAME = "model_name";

    private final int background = Color.rgb(16, 19, 27);
    private final int surface = Color.rgb(27, 32, 44);
    private final int surface2 = Color.rgb(36, 42, 57);
    private final int accent = Color.rgb(139, 156, 255);
    private final int primaryText = Color.rgb(241, 243, 250);
    private final int secondaryText = Color.rgb(166, 174, 194);

    private FrameLayout content;
    private TextView[] tabViews;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(background);
        getWindow().setNavigationBarColor(background);
        buildShell();
        showTab(0, false);
    }

    private void buildShell() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(background);

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.VERTICAL);
        header.setPadding(dp(22), dp(22), dp(22), dp(14));
        header.addView(text("Mikael Offline AI", 23, primaryText, true));
        header.addView(text("Assistente local para programação", 13, secondaryText, false));
        root.addView(header);

        content = new FrameLayout(this);
        root.addView(content, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        LinearLayout navigation = new LinearLayout(this);
        navigation.setOrientation(LinearLayout.HORIZONTAL);
        navigation.setGravity(Gravity.CENTER);
        navigation.setPadding(dp(10), dp(8), dp(10), dp(12));
        navigation.setBackgroundColor(Color.rgb(20, 24, 34));

        String[] labels = {"⌂\nInício", "▣\nModelos", "⚙\nConfig."};
        tabViews = new TextView[3];
        for (int i = 0; i < labels.length; i++) {
            final int tab = i;
            TextView item = text(labels[i], 12, secondaryText, true);
            item.setGravity(Gravity.CENTER);
            item.setPadding(dp(8), dp(9), dp(8), dp(9));
            item.setBackground(round(surface, 16));
            item.setClickable(true);
            item.setFocusable(true);
            item.setOnClickListener(v -> showTab(tab, true));
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, dp(58), 1f);
            params.setMargins(dp(5), 0, dp(5), 0);
            navigation.addView(item, params);
            tabViews[i] = item;
        }
        root.addView(navigation);
        setContentView(root);
    }

    private void showTab(int tab, boolean animate) {
        for (int i = 0; i < tabViews.length; i++) {
            boolean active = i == tab;
            tabViews[i].setTextColor(active ? primaryText : secondaryText);
            tabViews[i].setBackground(round(active ? surface2 : Color.TRANSPARENT, 16));
            if (active && animate) {
                tabViews[i].setScaleX(0.94f);
                tabViews[i].setScaleY(0.94f);
                tabViews[i].animate().scaleX(1f).scaleY(1f)
                        .setDuration(170).setInterpolator(new DecelerateInterpolator()).start();
            }
        }

        View page = tab == 0 ? createHome() : tab == 1 ? createModels() : createSettings();
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);
        scroll.setBackgroundColor(background);
        scroll.addView(page, new ScrollView.LayoutParams(
                ScrollView.LayoutParams.MATCH_PARENT, ScrollView.LayoutParams.WRAP_CONTENT));
        if (animate && content.getChildCount() > 0) {
            View old = content.getChildAt(0);
            old.animate().alpha(0f).setDuration(90).withEndAction(() -> {
                content.removeAllViews();
                scroll.setAlpha(0f);
                content.addView(scroll);
                scroll.animate().alpha(1f).setDuration(150).start();
            }).start();
        } else {
            content.removeAllViews();
            content.addView(scroll);
            scroll.setAlpha(1f);
        }
    }

    private View createHome() {
        LinearLayout page = page();
        page.addView(text("Seu espaço de programação", 20, primaryText, true));
        page.addView(gap(10));
        page.addView(card("STATUS DO PROJETO",
                "A estrutura Android e a geração de APK estão configuradas. " +
                "O motor de inferência local ainda precisa ser integrado e testado."));
        page.addView(gap(12));
        page.addView(card("MODO OFFLINE",
                "O aplicativo não solicita permissão de internet. Depois da integração " +
                "do motor e de um modelo compatível, a conversa poderá acontecer no próprio celular."));
        page.addView(gap(12));
        page.addView(card("PRÓXIMA ETAPA",
                "Abra a aba Modelos para selecionar um arquivo GGUF. Nesta versão inicial, " +
                "o arquivo é apenas selecionado e lembrado; ele ainda não é executado."));
        TextView info = text("Compatibilidade-base: Android 8.0 ou superior. " +
                "O desempenho real dependerá do motor e do tamanho do modelo.", 12, secondaryText, false);
        info.setPadding(dp(3), dp(16), dp(3), 0);
        page.addView(info);
        return page;
    }

    private View createModels() {
        LinearLayout page = page();
        page.addView(text("Modelos locais", 20, primaryText, true));
        page.addView(gap(8));
        page.addView(text("Selecione um arquivo GGUF armazenado no aparelho.", 13, secondaryText, false));
        page.addView(gap(16));

        SharedPreferences prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        String name = prefs.getString(KEY_MODEL_NAME, "");
        TextView current = text("", 14, primaryText, false);
        current.setText(name.isEmpty() ? "Nenhum arquivo selecionado" :
                name + "\n\nArquivo selecionado, mas ainda não executado por um motor de IA.");
        page.addView(card("ARQUIVO SELECIONADO", current.getText().toString()));
        page.addView(gap(14));
        page.addView(actionButton("Selecionar modelo GGUF", this::openModelPicker));
        page.addView(gap(10));
        TextView remove = actionButton("Limpar seleção", () -> {
            prefs.edit().remove(KEY_MODEL_URI).remove(KEY_MODEL_NAME).apply();
            Toast.makeText(this, "Seleção removida.", Toast.LENGTH_SHORT).show();
            showTab(1, false);
        });
        remove.setBackground(round(surface2, 14));
        page.addView(remove);
        page.addView(gap(14));
        page.addView(card("IMPORTANTE",
                "Escolher um modelo não significa que ele já está funcionando. " +
                "A integração do mecanismo de inferência e os testes de memória ainda são necessários."));
        return page;
    }

    private View createSettings() {
        LinearLayout page = page();
        page.addView(text("Configurações", 20, primaryText, true));
        page.addView(gap(12));
        page.addView(card("CONEXÃO",
                "Projeto planejado para funcionar offline. Nenhuma chave de API é necessária nesta base."));
        page.addView(gap(10));
        page.addView(card("VERSÃO", "Mikael Offline AI 0.1.0\nBuild inicial de depuração."));
        page.addView(gap(10));
        page.addView(card("SOBRE O APK",
                "O GitHub Actions compila o APK e disponibiliza o arquivo na seção de artefatos da execução."));
        page.addView(gap(10));
        page.addView(card("PRIVACIDADE",
                "Esta base não envia mensagens nem arquivos para servidores. O seletor de documentos usa o acesso concedido pelo Android."));
        return page;
    }

    private void openModelPicker() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        intent.putExtra(Intent.EXTRA_MIME_TYPES,
                new String[]{"application/octet-stream", "application/x-gguf"});
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        try {
            startActivityForResult(intent, REQUEST_MODEL);
        } catch (Exception exception) {
            Toast.makeText(this, "Não foi possível abrir o seletor de arquivos.", Toast.LENGTH_LONG).show();
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQUEST_MODEL || resultCode != RESULT_OK || data == null || data.getData() == null) {
            return;
        }

        Uri uri = data.getData();
        String fileName = queryDisplayName(uri);
        if (!fileName.toLowerCase(Locale.ROOT).endsWith(".gguf")) {
            Toast.makeText(this, "Selecione um arquivo com extensão .gguf.", Toast.LENGTH_LONG).show();
            return;
        }

        try {
            int readPermission = data.getFlags() & Intent.FLAG_GRANT_READ_URI_PERMISSION;
            if (readPermission != 0) {
                getContentResolver().takePersistableUriPermission(uri, readPermission);
            }
        } catch (SecurityException | IllegalArgumentException ignored) {
            // Alguns provedores não oferecem permissão persistente.
        }

        getSharedPreferences(PREFS, MODE_PRIVATE).edit()
                .putString(KEY_MODEL_URI, uri.toString())
                .putString(KEY_MODEL_NAME, fileName)
                .apply();
        Toast.makeText(this, "Arquivo selecionado. O motor local ainda não está integrado.", Toast.LENGTH_LONG).show();
        showTab(1, false);
    }

    private String queryDisplayName(Uri uri) {
        Cursor cursor = null;
        try {
            cursor = getContentResolver().query(uri, null, null, null, null);
            if (cursor != null && cursor.moveToFirst()) {
                int index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (index >= 0) return cursor.getString(index);
            }
        } catch (Exception ignored) {
            // Usa o nome padrão quando o provedor não informa o nome.
        } finally {
            if (cursor != null) cursor.close();
        }
        String last = uri.getLastPathSegment();
        return last == null ? "modelo.gguf" : last;
    }

    private LinearLayout page() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(dp(20), dp(10), dp(20), dp(22));
        return layout;
    }

    private View card(String heading, String body) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(16), dp(15), dp(16), dp(16));
        box.setBackground(round(surface, 18));
        TextView title = text(heading, 11, accent, true);
        TextView message = text(body, 14, primaryText, false);
        message.setPadding(0, dp(8), 0, 0);
        box.addView(title);
        box.addView(message);
        return box;
    }

    private TextView actionButton(String label, Runnable action) {
        TextView button = text(label, 14, primaryText, true);
        button.setGravity(Gravity.CENTER);
        button.setPadding(dp(14), dp(15), dp(14), dp(15));
        button.setBackground(round(accent, 14));
        button.setClickable(true);
        button.setFocusable(true);
        button.setOnClickListener(v -> {
            button.animate().scaleX(0.98f).scaleY(0.98f).setDuration(65)
                    .withEndAction(() -> button.animate().scaleX(1f).scaleY(1f).setDuration(90).start()).start();
            action.run();
        });
        return button;
    }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        if (bold) view.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return view;
    }

    private View gap(int heightDp) {
        View view = new View(this);
        view.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(heightDp)));
        return view;
    }

    private GradientDrawable round(int color, int radiusDp) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(dp(radiusDp));
        return drawable;
    }

    private int dp(float value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
