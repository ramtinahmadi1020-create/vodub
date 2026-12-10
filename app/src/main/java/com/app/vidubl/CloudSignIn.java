package com.app.vidubl;

import java.io.IOException;
import java.net.URL;
import java.net.HttpURLConnection;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import org.json.JSONObject;

final class CloudSignIn {
    static final String ORIGIN = "https://vodub-api.upfilecc.workers.dev";
    static boolean token(String text) { return text != null && text.matches("[a-f0-9]{64}"); }
    static String verifier() { byte[] data = new byte[32]; new SecureRandom().nextBytes(data); return hex(data); }
    static String challenge(String verifier) {
        try { return hex(MessageDigest.getInstance("SHA-256").digest(verifier.getBytes(StandardCharsets.UTF_8))); }
        catch (java.security.NoSuchAlgorithmException e) { throw new IllegalStateException(e); }
    }
    private static String hex(byte[] data) {
        StringBuilder result = new StringBuilder(data.length * 2);
        for (byte b : data) result.append(Character.forDigit((b >>> 4) & 15, 16)).append(Character.forDigit(b & 15, 16));
        return result.toString();
    }
    private static HttpURLConnection connect(String path) throws IOException {
        HttpURLConnection connection = (HttpURLConnection) new URL(ORIGIN + path).openConnection();
        connection.setConnectTimeout(12000); connection.setReadTimeout(12000); connection.setInstanceFollowRedirects(false);
        return connection;
    }
    static final class ApiError extends IOException {
        final int status;
        ApiError(int status) { this.status = status; }
    }
    static JSONObject api(String path, String session, String form) throws Exception {
        HttpURLConnection connection = connect(path);
        try {
            connection.setRequestProperty("X-Vidubl-Build", Integer.toString(BuildConfig.VERSION_CODE));
            if (token(session)) connection.setRequestProperty("Authorization", "Bearer " + session);
            if (form != null) {
                byte[] bytes = form.getBytes(StandardCharsets.UTF_8);
                connection.setRequestMethod("POST"); connection.setDoOutput(true);
                connection.setRequestProperty("Content-Type", "application/x-www-form-urlencoded");
                connection.setFixedLengthStreamingMode(bytes.length);
                try (java.io.OutputStream out = connection.getOutputStream()) { out.write(bytes); }
            }
            int status = connection.getResponseCode();
            if (status != 200) throw new ApiError(status);
            try (java.io.InputStream in = connection.getInputStream(); java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream()) {
                byte[] buf = new byte[4096];
                for (int n; (n = in.read(buf)) != -1;) {
                    if (out.size() + n > 524288) throw new IOException("Response too large");
                    out.write(buf, 0, n);
                }
                return new JSONObject(new String(out.toByteArray(), StandardCharsets.UTF_8));
            }
        } finally { connection.disconnect(); }
    }
    static boolean active(String session) throws IOException {
        HttpURLConnection connection = connect("/api/session");
        try {
            connection.setRequestProperty("Authorization", "Bearer " + session);
            int status = connection.getResponseCode();
            if (status == 401) return false;
            if (status != 200) throw new IOException("Session check failed");
            return true;
        } finally { connection.disconnect(); }
    }
    static void revoke(String session) throws IOException {
        HttpURLConnection connection = connect("/api/session/revoke");
        try {
            connection.setRequestMethod("POST");
            connection.setRequestProperty("Authorization", "Bearer " + session);
            if (connection.getResponseCode() != 204) throw new IOException("Session revocation failed");
        } finally { connection.disconnect(); }
    }
    static String exchange(String code, String verifier) throws Exception {
        HttpURLConnection connection = connect("/api/auth/android/exchange");
        try {
            byte[] body = new JSONObject().put("code", code == null ? JSONObject.NULL : code).put("verifier", verifier).toString().getBytes(StandardCharsets.UTF_8);
            connection.setRequestMethod("POST"); connection.setDoOutput(true);
            connection.setRequestProperty("Content-Type", "application/json");
            connection.setFixedLengthStreamingMode(body.length);
            try (java.io.OutputStream out = connection.getOutputStream()) { out.write(body); }
            int status = connection.getResponseCode();
            if (code == null && status == 204) return null;
            if (status != 200) throw new IOException("Exchange rejected");
            byte[] buffer = new byte[256]; int size = 0;
            try (java.io.InputStream in = connection.getInputStream()) {
                int count;
                while (size < buffer.length && (count = in.read(buffer, size, buffer.length - size)) != -1) size += count;
            }
            String session = new JSONObject(new String(buffer, 0, size, StandardCharsets.UTF_8)).optString("session");
            if (!token(session)) throw new IOException("Invalid session");
            return session;
        } finally { connection.disconnect(); }
    }
}
