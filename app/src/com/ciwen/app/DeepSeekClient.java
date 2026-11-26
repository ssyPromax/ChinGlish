package com.ciwen.app;

import android.os.Handler;
import android.os.Looper;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.zip.GZIPInputStream;

/** Minimal streaming client for the DeepSeek chat-completions API. */
public class DeepSeekClient {
    public interface Listener {
        void onChunk(String content, String reasoning);

        void onDone(String fullContent);

        void onError(String message);

        void onCancelled();
    }

    private static final String ENDPOINT = "https://api.deepseek.com/chat/completions";

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());
    private final AtomicBoolean cancelled = new AtomicBoolean(false);

    private volatile HttpURLConnection connection;
    private volatile boolean running;

    public boolean isRunning() {
        return running;
    }

    public void send(final String apiKey, final String model, final String systemPrompt,
                     final List<ChatMessage> conversation, final Listener listener) {
        if (running) {
            main.post(new Runnable() {
                @Override
                public void run() {
                    listener.onError("上一条还在回答，请稍候或先点停止。");
                }
            });
            return;
        }
        running = true;
        cancelled.set(false);
        executor.execute(new Runnable() {
            @Override
            public void run() {
                doSend(apiKey, model, systemPrompt, conversation, listener);
            }
        });
    }

    public void cancel() {
        cancelled.set(true);
        HttpURLConnection conn = connection;
        if (conn != null) {
            try {
                conn.disconnect();
            } catch (Exception ignored) {
            }
        }
    }

    public void close() {
        cancel();
        executor.shutdownNow();
    }

    private void doSend(String apiKey, String model, String systemPrompt,
                        List<ChatMessage> conversation, Listener listener) {
        HttpURLConnection conn = null;
        try {
            JSONArray messages = new JSONArray();
            JSONObject system = new JSONObject();
            system.put("role", "system");
            system.put("content", systemPrompt);
            messages.put(system);
            for (ChatMessage message : conversation) {
                JSONObject item = new JSONObject();
                item.put("role", message.role);
                item.put("content", message.content);
                messages.put(item);
            }

            JSONObject body = new JSONObject();
            body.put("model", model);
            body.put("messages", messages);
            body.put("stream", true);
            body.put("temperature", 0.6);

            URL url = new URL(ENDPOINT);
            conn = (HttpURLConnection) url.openConnection();
            connection = conn;
            conn.setRequestMethod("POST");
            conn.setConnectTimeout(20000);
            conn.setReadTimeout(180000);
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            conn.setRequestProperty("Accept", "text/event-stream");
            conn.setRequestProperty("Accept-Encoding", "identity");
            conn.setRequestProperty("Authorization", "Bearer " + apiKey);
            conn.setRequestProperty("User-Agent", "ChinGlish/1.1 (Android)");

            byte[] payload = body.toString().getBytes(StandardCharsets.UTF_8);
            conn.setFixedLengthStreamingMode(payload.length);
            OutputStream os = conn.getOutputStream();
            try {
                os.write(payload);
                os.flush();
            } finally {
                try {
                    os.close();
                } catch (Exception ignored) {
                }
            }

            int code = conn.getResponseCode();
            if (code != HttpURLConnection.HTTP_OK) {
                final String error = friendlyError(code, readAll(conn.getErrorStream()));
                main.post(new Runnable() {
                    @Override
                    public void run() {
                        listener.onError(error);
                    }
                });
                return;
            }

            InputStream input = conn.getInputStream();
            String encoding = conn.getContentEncoding();
            if (encoding != null && encoding.toLowerCase(Locale.US).contains("gzip")) {
                input = new GZIPInputStream(input);
            }
            BufferedReader reader = new BufferedReader(
                    new InputStreamReader(input, StandardCharsets.UTF_8));
            StringBuilder full = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                if (cancelled.get()) {
                    break;
                }
                if (!line.startsWith("data:")) {
                    continue;
                }
                String data = line.substring(5).trim();
                if (data.isEmpty()) {
                    continue;
                }
                if ("[DONE]".equals(data)) {
                    break;
                }
                JSONObject event;
                try {
                    event = new JSONObject(data);
                } catch (Exception ignored) {
                    continue;
                }
                JSONArray choices = event.optJSONArray("choices");
                if (choices == null || choices.length() == 0) {
                    continue;
                }
                JSONObject choice = choices.optJSONObject(0);
                if (choice == null) {
                    continue;
                }
                JSONObject delta = choice.optJSONObject("delta");
                if (delta == null) {
                    continue;
                }
                String content = delta.optString("content", "");
                String reasoning = delta.optString("reasoning_content", "");
                if (!content.isEmpty()) {
                    full.append(content);
                }
                if (!content.isEmpty() || !reasoning.isEmpty()) {
                    final String chunk = content;
                    final String think = reasoning;
                    main.post(new Runnable() {
                        @Override
                        public void run() {
                            listener.onChunk(chunk, think);
                        }
                    });
                }
            }

            if (cancelled.get()) {
                main.post(new Runnable() {
                    @Override
                    public void run() {
                        listener.onCancelled();
                    }
                });
            } else {
                final String result = full.toString();
                main.post(new Runnable() {
                    @Override
                    public void run() {
                        listener.onDone(result);
                    }
                });
            }
        } catch (Exception e) {
            if (cancelled.get()) {
                main.post(new Runnable() {
                    @Override
                    public void run() {
                        listener.onCancelled();
                    }
                });
            } else {
                final String message = e.getMessage() == null
                        ? e.getClass().getSimpleName() : e.getMessage();
                main.post(new Runnable() {
                    @Override
                    public void run() {
                        listener.onError("网络请求失败：" + message);
                    }
                });
            }
        } finally {
            running = false;
            connection = null;
            if (conn != null) {
                try {
                    conn.disconnect();
                } catch (Exception ignored) {
                }
            }
        }
    }

    private String readAll(InputStream input) {
        if (input == null) {
            return "";
        }
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[4096];
            int read;
            while ((read = input.read(buffer)) > 0) {
                out.write(buffer, 0, read);
            }
            try {
                input.close();
            } catch (IOException ignored) {
            }
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        } catch (Exception e) {
            return "";
        }
    }

    private String friendlyError(int code, String raw) {
        String detail = "";
        if (raw != null && !raw.isEmpty()) {
            try {
                JSONObject object = new JSONObject(raw);
                JSONObject error = object.optJSONObject("error");
                if (error != null) {
                    detail = error.optString("message", "");
                }
            } catch (Exception ignored) {
            }
        }
        switch (code) {
            case 400:
                return detail.isEmpty() ? "请求参数有误（HTTP 400）。" : "请求失败：" + detail;
            case 401:
                return "API Key 无效或已失效，请在设置里重新填写。";
            case 402:
                return "DeepSeek 账户余额不足，请到 platform.deepseek.com 充值。";
            case 429:
                return "请求太频繁，请稍后再试。";
            default:
                if (code >= 500) {
                    return "DeepSeek 服务暂时不可用（HTTP " + code + "），请稍后再试。";
                }
                return detail.isEmpty()
                        ? "DeepSeek 返回错误（HTTP " + code + "）。"
                        : "DeepSeek 返回错误：" + detail;
        }
    }
}
