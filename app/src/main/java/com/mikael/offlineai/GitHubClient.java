package com.mikael.offlineai;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

public final class GitHubClient {
    private GitHubClient() {}

    public static JSONObject authenticatedUser(String token) throws Exception {
        return get("https://api.github.com/user", token);
    }

    public static JSONArray repositories(String token) throws Exception {
        JSONObject response = get(
                "https://api.github.com/user/repos?per_page=12&sort=updated&direction=desc",
                token);
        if (response.has("items")) return response.optJSONArray("items");
        // The GitHub repositories endpoint returns a top-level array.
        return new JSONArray();
    }

    private static JSONObject get(String address, String token) throws Exception {
        HttpURLConnection connection = (HttpURLConnection) new URL(address).openConnection();
        connection.setRequestMethod("GET");
        connection.setConnectTimeout(15000);
        connection.setReadTimeout(30000);
        connection.setRequestProperty("Accept", "application/vnd.github+json");
        connection.setRequestProperty("Authorization", "Bearer " + token);
        connection.setRequestProperty("X-GitHub-Api-Version", "2022-11-28");
        try {
            int code = connection.getResponseCode();
            InputStream stream = code >= 200 && code < 300
                    ? connection.getInputStream() : connection.getErrorStream();
            if (stream == null) throw new Exception("GitHub respondeu com HTTP " + code + ".");
            String raw = readLimited(stream, 2 * 1024 * 1024);
            if (code < 200 || code >= 300) {
                String message;
                try { message = new JSONObject(raw).optString("message", raw); }
                catch (Exception ignored) { message = raw; }
                throw new Exception("GitHub HTTP " + code + ": " + message);
            }
            if (raw.trim().startsWith("[")) {
                JSONObject wrapper = new JSONObject();
                wrapper.put("items", new JSONArray(raw));
                return wrapper;
            }
            return new JSONObject(raw);
        } finally {
            connection.disconnect();
        }
    }

    private static String readLimited(InputStream input, int limit) throws Exception {
        try (InputStream stream = input; ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[8192];
            int count, total = 0;
            while ((count = stream.read(buffer)) != -1) {
                total += count;
                if (total > limit) throw new Exception("Resposta do GitHub muito grande.");
                output.write(buffer, 0, count);
            }
            return output.toString("UTF-8");
        }
    }
}
