package com.leiyu.auth;

import android.app.Activity;
import android.app.AlertDialog;
import android.os.Bundle;
import android.graphics.Color;
import android.text.InputType;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

public class MainActivity extends Activity {
    private static final String BASE = "https://leiyu-cloud-auth.13142rinai.workers.dev";
    private EditText adminToken, count, days, note, cardId;
    private TextView output;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(Color.rgb(16, 19, 38));
        getWindow().setNavigationBarColor(Color.rgb(16, 19, 38));
        LinearLayout page = new LinearLayout(this); page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(24, 28, 24, 24); page.setBackgroundColor(Color.rgb(16, 19, 38));
        ScrollView scroll = new ScrollView(this); scroll.addView(page); setContentView(scroll);

        TextView title = new TextView(this); title.setText("泪羽 · 云端卡密管理中心");
        title.setTextSize(24); title.setTextColor(Color.WHITE); page.addView(title);
        TextView warning = new TextView(this); warning.setText("管理员令牌仅保存在本次运行内存中，不会写入 APK 或自动保存。");
        warning.setTextColor(0xffaeb5d1); warning.setTextSize(13); page.addView(warning);

        adminToken = field("管理员令牌"); adminToken.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD); page.addView(adminToken, matchWrap());
        count = field("生成数量（1-100）"); count.setText("1"); page.addView(count, matchWrap());
        days = field("有效天数（1-3650）"); days.setText("30"); page.addView(days, matchWrap());
        note = field("备注（可选）"); page.addView(note, matchWrap());
        addButton(page, "生成卡密", this::createCards);
        addButton(page, "刷新卡密列表", () -> call("GET", "/api/admin/cards", null));
        cardId = field("卡密 ID（UUID）"); page.addView(cardId, matchWrap());
        addButton(page, "撤销卡密", () -> confirmAction("revoke"));
        addButton(page, "解除设备绑定", () -> confirmAction("unbind"));
        addButton(page, "查看验证日志", () -> call("GET", "/api/admin/logs", null));
        output = new TextView(this); output.setTextColor(Color.WHITE); output.setTextSize(14);
        output.setPadding(0, 18, 0, 0); page.addView(output);
    }

    private EditText field(String hint) {
        EditText edit = new EditText(this); edit.setSingleLine(true); edit.setHint(hint);
        edit.setTextColor(Color.WHITE); edit.setHintTextColor(0xff9aa2bd); return edit;
    }
    private LinearLayout.LayoutParams matchWrap() {
        return new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }
    private void addButton(LinearLayout page, String label, Runnable action) {
        Button button = new Button(this); button.setText(label); page.addView(button, matchWrap());
        button.setOnClickListener(v -> action.run());
    }
    private void show(String message) { runOnUiThread(() -> output.setText(message)); }
    private String bearer() { return adminToken.getText().toString().trim(); }

    private void createCards() {
        try {
            int quantity = Integer.parseInt(count.getText().toString().trim());
            int duration = Integer.parseInt(days.getText().toString().trim());
            if (quantity < 1 || quantity > 100) throw new IllegalArgumentException("生成数量必须为 1-100");
            if (duration < 1 || duration > 3650) throw new IllegalArgumentException("有效天数必须为 1-3650");
            JSONObject body = new JSONObject(); body.put("count", quantity); body.put("days", duration);
            body.put("note", note.getText().toString().trim());
            call("POST", "/api/admin/cards", body);
        } catch (Exception e) { show("参数错误：" + e.getMessage()); }
    }

    private void confirmAction(String action) {
        String id = cardId.getText().toString().trim();
        if (id.isEmpty()) { show("请先填写卡密 ID"); return; }
        String prompt = action.equals("revoke") ? "确认撤销这张卡密？此操作可能无法恢复。" : "确认解除这张卡密的设备绑定？";
        new AlertDialog.Builder(this).setMessage(prompt).setNegativeButton("取消", null)
                .setPositiveButton("确认", (dialog, which) -> call("POST", "/api/admin/cards/" + id + "/" + action, new JSONObject()))
                .show();
    }

    private void call(String method, String path, JSONObject body) {
        final String key = bearer();
        if (key.isEmpty()) { show("请先输入管理员令牌"); return; }
        show("正在请求云端…");
        new Thread(() -> {
            try {
                HttpURLConnection connection = (HttpURLConnection) new URL(BASE + path).openConnection();
                try {
                    connection.setRequestMethod(method); connection.setConnectTimeout(15000); connection.setReadTimeout(15000);
                    connection.setRequestProperty("Authorization", "Bearer " + key);
                    if (body != null) {
                        connection.setDoOutput(true); connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                        connection.getOutputStream().write(body.toString().getBytes(StandardCharsets.UTF_8));
                    }
                    int status = connection.getResponseCode();
                    InputStream stream = status < 400 ? connection.getInputStream() : connection.getErrorStream();
                    JSONObject response = new JSONObject(readAll(stream));
                    if (status >= 400) throw new Exception(response.optString("error", "HTTP " + status));
                    show(response.toString(2));
                } finally { connection.disconnect(); }
            } catch (Exception e) {
                show("请求失败：" + (e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage()));
            }
        }).start();
    }

    private String readAll(InputStream input) throws Exception {
        try (InputStream in = input; ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[4096]; int count;
            while ((count = in.read(buffer)) != -1) out.write(buffer, 0, count);
            return out.toString("UTF-8");
        }
    }
}
