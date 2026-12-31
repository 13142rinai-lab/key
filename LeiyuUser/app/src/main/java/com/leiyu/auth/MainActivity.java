package com.leiyu.auth;

import android.app.Activity;
import android.os.Bundle;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import android.graphics.Color;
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
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.KeyStore;
import java.security.PrivateKey;
import java.security.Signature;
import java.security.spec.ECGenParameterSpec;
import java.text.SimpleDateFormat;
import java.util.Arrays;
import java.util.Date;
import java.util.Locale;

public class MainActivity extends Activity {
    private static final String BASE = "https://leiyu-cloud-auth.13142rinai.workers.dev";
    private EditText code;
    private TextView status;
    private String token = "";

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(Color.rgb(16, 19, 38));
        getWindow().setNavigationBarColor(Color.rgb(16, 19, 38));

        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(28, 32, 28, 24);
        page.setBackgroundColor(Color.rgb(16, 19, 38));
        ScrollView scroll = new ScrollView(this);
        scroll.addView(page);
        setContentView(scroll);

        TextView title = text("泪羽 · 云端卡密验证器", 24, Color.WHITE);
        page.addView(title);
        TextView hint = text("首次激活将绑定当前设备。请勿向他人透露卡密。", 14, 0xffaeb5d1);
        page.addView(hint);

        code = new EditText(this);
        code.setSingleLine(true);
        code.setHint("请输入卡密");
        code.setTextColor(Color.WHITE);
        code.setHintTextColor(0xff8d96b5);
        page.addView(code, matchWrap());

        addButton(page, "激活并绑定设备", () -> runAuth(true));
        addButton(page, "在线验证授权", () -> runAuth(false));
        status = text("状态：尚未激活", 15, Color.WHITE);
        status.setPadding(0, 20, 0, 0);
        page.addView(status);

        token = getPreferences(0).getString("token", "");
        if (!token.isEmpty()) status.setText("状态：已保存授权凭据，可进行在线验证");
    }

    private TextView text(String value, int size, int color) {
        TextView t = new TextView(this);
        t.setText(value); t.setTextSize(size); t.setTextColor(color);
        t.setPadding(0, 8, 0, 8); return t;
    }
    private LinearLayout.LayoutParams matchWrap() {
        return new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }
    private void addButton(LinearLayout parent, String label, Runnable action) {
        Button b = new Button(this); b.setText(label); parent.addView(b, matchWrap());
        b.setOnClickListener(v -> action.run());
    }

    private void runAuth(boolean activate) {
        final String card = code.getText().toString().trim();
        if (activate && card.isEmpty()) { status.setText("请先输入卡密"); return; }
        if (!activate && token.isEmpty()) { status.setText("请先激活卡密"); return; }
        status.setText("正在连接云端…");
        new Thread(() -> {
            try {
                JSONObject result;
                if (activate) {
                    KeyPair pair = deviceKey();
                    String publicKey = Base64.encodeToString(pair.getPublic().getEncoded(), Base64.NO_WRAP);
                    JSONObject challenge = post("/api/challenge", new JSONObject());
                    String nonce = challenge.getString("nonce");
                    Signature signer = Signature.getInstance("SHA256withECDSA");
                    signer.initSign(pair.getPrivate());
                    signer.update(nonce.getBytes(StandardCharsets.UTF_8));
                    JSONObject request = new JSONObject();
                    request.put("code", card);
                    request.put("publicKey", publicKey);
                    request.put("nonce", nonce);
                    request.put("proof", Base64.encodeToString(derToRaw(signer.sign()), Base64.NO_WRAP));
                    result = post("/api/activate", request);
                    token = result.getString("token");
                    getPreferences(0).edit().putString("token", token).apply();
                } else {
                    JSONObject request = new JSONObject(); request.put("token", token);
                    result = post("/api/verify", request);
                    if (!result.optBoolean("valid", false)) throw new Exception(result.optString("error", "授权无效"));
                }
                final String message = (activate ? "激活成功，设备已绑定" : "授权有效")
                        + "\n卡密到期：" + formatExpiry(result.optLong("cardExpiresAt", 0));
                runOnUiThread(() -> status.setText("状态：" + message));
            } catch (Exception e) {
                final String message = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
                runOnUiThread(() -> status.setText("失败：" + message));
            }
        }).start();
    }

    private KeyPair deviceKey() throws Exception {
        final String alias = "leiyu_device_key_v1";
        KeyStore store = KeyStore.getInstance("AndroidKeyStore"); store.load(null);
        if (!store.containsAlias(alias)) {
            KeyPairGenerator generator = KeyPairGenerator.getInstance("EC", "AndroidKeyStore");
            generator.initialize(new KeyGenParameterSpec.Builder(alias,
                    KeyProperties.PURPOSE_SIGN | KeyProperties.PURPOSE_VERIFY)
                    .setAlgorithmParameterSpec(new ECGenParameterSpec("secp256r1"))
                    .setDigests(KeyProperties.DIGEST_SHA256).build());
            generator.generateKeyPair();
        }
        return new KeyPair(store.getCertificate(alias).getPublicKey(), (PrivateKey) store.getKey(alias, null));
    }

    private byte[] derToRaw(byte[] der) throws Exception {
        int p = 0;
        if (der[p++] != 0x30) throw new Exception("签名格式错误");
        int seqLen = der[p++] & 0xff;
        if (seqLen > der.length - p || der[p++] != 0x02) throw new Exception("签名格式错误");
        int rLen = der[p++] & 0xff; byte[] r = Arrays.copyOfRange(der, p, p + rLen); p += rLen;
        if (der[p++] != 0x02) throw new Exception("签名格式错误");
        int sLen = der[p++] & 0xff; byte[] s = Arrays.copyOfRange(der, p, p + sLen);
        byte[] raw = new byte[64]; copyInteger(r, raw, 0); copyInteger(s, raw, 32); return raw;
    }
    private void copyInteger(byte[] value, byte[] out, int offset) {
        int start = value.length > 32 && value[0] == 0 ? 1 : 0;
        int length = Math.min(32, value.length - start);
        System.arraycopy(value, start, out, offset + 32 - length, length);
    }

    private JSONObject post(String path, JSONObject body) throws Exception {
        HttpURLConnection connection = (HttpURLConnection) new URL(BASE + path).openConnection();
        try {
            connection.setRequestMethod("POST"); connection.setConnectTimeout(15000); connection.setReadTimeout(15000);
            connection.setDoOutput(true); connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            connection.getOutputStream().write(body.toString().getBytes(StandardCharsets.UTF_8));
            int statusCode = connection.getResponseCode();
            InputStream input = statusCode < 400 ? connection.getInputStream() : connection.getErrorStream();
            JSONObject response = new JSONObject(readAll(input));
            if (statusCode >= 400) throw new Exception(response.optString("error", "HTTP " + statusCode));
            return response;
        } finally { connection.disconnect(); }
    }
    private String readAll(InputStream input) throws Exception {
        try (InputStream in = input; ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[4096]; int count;
            while ((count = in.read(buffer)) != -1) out.write(buffer, 0, count);
            return out.toString("UTF-8");
        }
    }
    private String formatExpiry(long epochSeconds) {
        if (epochSeconds <= 0) return "未知";
        return new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(new Date(epochSeconds * 1000L));
    }
}
