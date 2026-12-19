package com.mikael.offlineai;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

public final class ApiClient {
    private ApiClient() {}

    public static JSONArray listModels(String baseUrl, String apiKey) throws Exception {
        HttpURLConnection connection = open(baseUrl + "/models", apiKey, "GET");
        try {
            JSONObject response = readJsonResponse(connection);
            JSONArray data = response.optJSONArray("data");
            return data == null ? new JSONArray() : data;
        } finally {
            connection.disconnect();
        }
    }

    public static String chat(String baseUrl, String apiKey, String model,
                              JSONArray messages) throws Exception {
        HttpURLConnection connection = open(baseUrl + "/chat/completions", apiKey, "POST");
        try {
            connection.setDoOutput(true);
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            JSONObject body = new JSONObject();
            body.put("model", model);
            body.put("messages", messages);
            byte[] payload = body.toString().getBytes(StandardCharsets.UTF_8);
            connection.setFixedLengthStreamingMode(payload.length);
            try (OutputStream output = connection.getOutputStream()) {
                output.write(payload);
                output.flush();
            }
            JSONObject response = readJsonResponse(connection);
            JSONArray choices = response.optJSONArray("choices");
            if (choices == null || choices.length() == 0) {
                throw new Exception("A API não retornou uma resposta no formato esperado.");
            }
            JSONObject message = choices.getJSONObject(0).optJSONObject("message");
            if (message == null) throw new Exception("Resposta da API sem o campo message.");
            Object content = message.opt("content");
            if (content instanceof String) return (String) content;
            if (content instanceof JSONArray) {
                JSONArray parts = (JSONArray) content;
                StringBuilder result = new StringBuilder();
                for (int i = 0; i < parts.length(); i++) {
                    JSONObject part = parts.optJSONObject(i);
                    if (part != null && part.has("text")) {
                        if (result.length() > 0) result.append('\n');
                        result.append(part.optString("text"));
                    }
                }
                return result.length() == 0 ? content.toString() : result.toString();
            }
            return content == null ? "A IA retornou uma resposta vazia." : content.toString();
        } finally {
            connection.disconnect();
        }
    }

    /** Returns the assistant message, preserving OpenAI-compatible tool_calls when present. */
    public static JSONObject chatMessage(String baseUrl, String apiKey, String model,
                                         JSONArray messages, JSONArray tools) throws Exception {
        HttpURLConnection connection = open(baseUrl + "/chat/completions", apiKey, "POST");
        try {
            connection.setDoOutput(true);
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            JSONObject body = new JSONObject();
            body.put("model", model);
            body.put("messages", messages);
            if (tools != null && tools.length() > 0) {
                body.put("tools", tools);
                body.put("tool_choice", "auto");
            }
            byte[] payload = body.toString().getBytes(StandardCharsets.UTF_8);
            connection.setFixedLengthStreamingMode(payload.length);
            try (OutputStream output = connection.getOutputStream()) {
                output.write(payload);
                output.flush();
            }
            JSONObject response = readJsonResponse(connection);
            JSONArray choices = response.optJSONArray("choices");
            if (choices == null || choices.length() == 0) {
                throw new Exception("A API não retornou uma resposta no formato esperado.");
            }
            JSONObject message = choices.getJSONObject(0).optJSONObject("message");
            if (message == null) throw new Exception("Resposta da API sem o campo message.");
            return message;
        } finally {
            connection.disconnect();
        }
    }

    private static HttpURLConnection open(String address, String apiKey, String method)
            throws Exception {
        String clean = address == null ? "" : address.trim().replaceAll("/+$", "");
        if (!clean.startsWith("https://")) {
            throw new IllegalArgumentException("Use um endereço HTTPS para proteger sua chave de API.");
        }
        URL url = new URL(clean);
        HttpURLConnection connection = (HttpURLConnection) url.openConnection();
        connection.setRequestMethod(method);
        connection.setConnectTimeout(20000);
        connection.setReadTimeout(90000);
        connection.setRequestProperty("Accept", "application/json");
        connection.setRequestProperty("Authorization", "Bearer " + apiKey);
        return connection;
    }

    private static JSONObject readJsonResponse(HttpURLConnection connection) throws Exception {
        int code = connection.getResponseCode();
        InputStream stream = code >= 200 && code < 300
                ? connection.getInputStream() : connection.getErrorStream();
        if (stream == null) throw new Exception("A API respondeu com HTTP " + code + ".");
        String response = readLimited(stream, 2 * 1024 * 1024);
        JSONObject json;
        try {
            json = new JSONObject(response);
        } catch (Exception error) {
            if (code < 200 || code >= 300) {
                throw new Exception("Erro HTTP " + code + ": " + response.substring(0,
                        Math.min(response.length(), 350)));
            }
            throw new Exception("A resposta da API não é JSON válido.");
        }
        if (code < 200 || code >= 300) {
            JSONObject detail = json.optJSONObject("error");
            String message = detail == null ? json.optString("message", json.toString())
                    : detail.optString("message", detail.toString());
            throw new Exception("Erro HTTP " + code + ": " + message);
        }
        return json;
    }

    private static String readLimited(InputStream input, int limit) throws Exception {
        try (InputStream stream = input; ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[8192];
            int count;
            int total = 0;
            while ((count = stream.read(buffer)) != -1) {
                total += count;
                if (total > limit) throw new Exception("A resposta excedeu o limite de tamanho.");
                output.write(buffer, 0, count);
            }
            return output.toString("UTF-8");
        }
    }
}
