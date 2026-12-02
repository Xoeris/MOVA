package com.xoeris.android.app.mova.api;

import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MovaApi {
    private static final String BASE_URL = "https://api.xoeris.com/api/database1/user/";
    private static final String APP_SECRET = "mova-dev-secret-123";
    private static final ExecutorService executor = Executors.newSingleThreadExecutor();
    private static final Handler mainHandler = new Handler(Looper.getMainLooper());

    public interface ApiCallback {
        void onSuccess(JSONObject response);
        void onError(String error);
    }

    public static void signUpOrUpdate(String username, String email, String password, String otp, ApiCallback callback) {
        executor.execute(() -> {
            try {
                URL url = new URL(BASE_URL + username);
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("POST");
                conn.setRequestProperty("Content-Type", "application/json");
                conn.setRequestProperty("X-Mova-App-Secret", APP_SECRET);
                conn.setDoOutput(true);

                JSONObject payload = new JSONObject();
                payload.put("email", email);
                payload.put("password_hash", password); 
                payload.put("otp", otp);

                try (OutputStream os = conn.getOutputStream()) {
                    byte[] input = payload.toString().getBytes("utf-8");
                    os.write(input, 0, input.length);
                }

                int code = conn.getResponseCode();
                if (code >= 200 && code < 300) {
                    BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream(), "utf-8"));
                    StringBuilder response = new StringBuilder();
                    String responseLine;
                    while ((responseLine = br.readLine()) != null) {
                        response.append(responseLine.trim());
                    }
                    JSONObject jsonResponse = new JSONObject(response.toString());
                    mainHandler.post(() -> callback.onSuccess(jsonResponse));
                } else {
                    String errorMsg = "Error code: " + code;
                    try (java.io.InputStream es = conn.getErrorStream()) {
                        if (es != null) {
                            BufferedReader br = new BufferedReader(new InputStreamReader(es, "utf-8"));
                            StringBuilder errorResponse = new StringBuilder();
                            String line;
                            while ((line = br.readLine()) != null) {
                                errorResponse.append(line.trim());
                            }
                            JSONObject jsonError = new JSONObject(errorResponse.toString());
                            if (jsonError.has("error")) {
                                errorMsg = jsonError.getString("error");
                                if (jsonError.has("details")) {
                                    errorMsg += ": " + jsonError.getString("details");
                                }
                            }
                        }
                    } catch (Exception ignored) {}
                    final String finalError = errorMsg;
                    mainHandler.post(() -> callback.onError(finalError));
                }
            } catch (Exception e) {
                Log.e("MovaApi", "Network Error", e);
                mainHandler.post(() -> callback.onError(e.getMessage()));
            }
        });
    }

    public static void login(String identifier, String password, String deviceId, String otp, boolean rememberDevice, ApiCallback callback) {
        executor.execute(() -> {
            try {
                URL url = new URL("https://api.xoeris.com/api/database1/login");
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("POST");
                conn.setRequestProperty("Content-Type", "application/json");
                conn.setRequestProperty("X-Mova-App-Secret", APP_SECRET);
                conn.setDoOutput(true);

                JSONObject payload = new JSONObject();
                payload.put("identifier", identifier);
                payload.put("password", password); 
                payload.put("device_id", deviceId);
                if (otp != null && !otp.isEmpty()) {
                    payload.put("otp", otp);
                }
                payload.put("remember_device", rememberDevice);

                try (OutputStream os = conn.getOutputStream()) {
                    byte[] input = payload.toString().getBytes("utf-8");
                    os.write(input, 0, input.length);
                }

                int code = conn.getResponseCode();
                if (code >= 200 && code < 300) {
                    BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream(), "utf-8"));
                    StringBuilder response = new StringBuilder();
                    String responseLine;
                    while ((responseLine = br.readLine()) != null) {
                        response.append(responseLine.trim());
                    }
                    JSONObject jsonResponse = new JSONObject(response.toString());
                    mainHandler.post(() -> callback.onSuccess(jsonResponse));
                } else {
                    String errorMsg = "Error code: " + code;
                    try (java.io.InputStream es = conn.getErrorStream()) {
                        if (es != null) {
                            BufferedReader br = new BufferedReader(new InputStreamReader(es, "utf-8"));
                            StringBuilder errorResponse = new StringBuilder();
                            String line;
                            while ((line = br.readLine()) != null) {
                                errorResponse.append(line.trim());
                            }
                            JSONObject jsonError = new JSONObject(errorResponse.toString());
                            if (jsonError.has("error")) {
                                errorMsg = jsonError.getString("error");
                                if (jsonError.has("details")) {
                                    errorMsg += ": " + jsonError.getString("details");
                                }
                            }
                        }
                    } catch (Exception ignored) {}
                    final String finalError = errorMsg;
                    mainHandler.post(() -> callback.onError(finalError));
                }
            } catch (Exception e) {
                Log.e("MovaApi", "Network Error", e);
                mainHandler.post(() -> callback.onError(e.getMessage()));
            }
        });
    }

    public static void requestOtp(String email, ApiCallback callback) {
        executor.execute(() -> {
            try {
                URL url = new URL("https://api.xoeris.com/api/database1/request-otp");
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("POST");
                conn.setRequestProperty("Content-Type", "application/json");
                conn.setRequestProperty("X-Mova-App-Secret", APP_SECRET);
                conn.setDoOutput(true);

                JSONObject payload = new JSONObject();
                payload.put("email", email);

                try (OutputStream os = conn.getOutputStream()) {
                    byte[] input = payload.toString().getBytes("utf-8");
                    os.write(input, 0, input.length);
                }

                int code = conn.getResponseCode();
                if (code >= 200 && code < 300) {
                    BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream(), "utf-8"));
                    StringBuilder response = new StringBuilder();
                    String responseLine;
                    while ((responseLine = br.readLine()) != null) {
                        response.append(responseLine.trim());
                    }
                    JSONObject jsonResponse = new JSONObject(response.toString());
                    mainHandler.post(() -> callback.onSuccess(jsonResponse));
                } else {
                    String errorMsg = "Error code: " + code;
                    try (java.io.InputStream es = conn.getErrorStream()) {
                        if (es != null) {
                            BufferedReader br = new BufferedReader(new InputStreamReader(es, "utf-8"));
                            StringBuilder errorResponse = new StringBuilder();
                            String line;
                            while ((line = br.readLine()) != null) {
                                errorResponse.append(line.trim());
                            }
                            JSONObject jsonError = new JSONObject(errorResponse.toString());
                            if (jsonError.has("error")) {
                                errorMsg = jsonError.getString("error");
                                if (jsonError.has("details")) {
                                    errorMsg += ": " + jsonError.getString("details");
                                }
                            }
                        }
                    } catch (Exception ignored) {}
                    final String finalError = errorMsg;
                    mainHandler.post(() -> callback.onError(finalError));
                }
            } catch (Exception e) {
                Log.e("MovaApi", "Network Error", e);
                mainHandler.post(() -> callback.onError(e.getMessage()));
            }
        });
    }

    public static void updateProfile(String email, String otp, String newUsername, String newEmail, String newPassword, ApiCallback callback) {
        executor.execute(() -> {
            try {
                URL url = new URL("https://api.xoeris.com/api/database1/update-profile");
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("POST");
                conn.setRequestProperty("Content-Type", "application/json");
                conn.setRequestProperty("X-Mova-App-Secret", APP_SECRET);
                conn.setDoOutput(true);

                JSONObject payload = new JSONObject();
                payload.put("email", email);
                payload.put("otp", otp);
                if (newUsername != null && !newUsername.isEmpty()) payload.put("newUsername", newUsername);
                if (newEmail != null && !newEmail.isEmpty()) payload.put("newEmail", newEmail);
                if (newPassword != null && !newPassword.isEmpty()) payload.put("newPassword", newPassword);

                try (OutputStream os = conn.getOutputStream()) {
                    byte[] input = payload.toString().getBytes("utf-8");
                    os.write(input, 0, input.length);
                }

                int code = conn.getResponseCode();
                if (code >= 200 && code < 300) {
                    BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream(), "utf-8"));
                    StringBuilder response = new StringBuilder();
                    String responseLine;
                    while ((responseLine = br.readLine()) != null) {
                        response.append(responseLine.trim());
                    }
                    JSONObject jsonResponse = new JSONObject(response.toString());
                    mainHandler.post(() -> callback.onSuccess(jsonResponse));
                } else {
                    String errorMsg = "Error code: " + code;
                    try (java.io.InputStream es = conn.getErrorStream()) {
                        if (es != null) {
                            BufferedReader br = new BufferedReader(new InputStreamReader(es, "utf-8"));
                            StringBuilder errorResponse = new StringBuilder();
                            String line;
                            while ((line = br.readLine()) != null) {
                                errorResponse.append(line.trim());
                            }
                            JSONObject jsonError = new JSONObject(errorResponse.toString());
                            if (jsonError.has("error")) {
                                errorMsg = jsonError.getString("error");
                                if (jsonError.has("details")) {
                                    errorMsg += ": " + jsonError.getString("details");
                                }
                            }
                        }
                    } catch (Exception ignored) {}
                    final String finalError = errorMsg;
                    mainHandler.post(() -> callback.onError(finalError));
                }
            } catch (Exception e) {
                Log.e("MovaApi", "Network Error", e);
                mainHandler.post(() -> callback.onError(e.getMessage()));
            }
        });
    }

    public static void googleLogin(String credential, ApiCallback callback) {
        executor.execute(() -> {
            try {
                URL url = new URL("https://api.xoeris.com/api/database1/google-login");
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("POST");
                conn.setRequestProperty("Content-Type", "application/json");
                conn.setDoOutput(true);
                JSONObject payload = new JSONObject();
                payload.put("credential", credential);
                try (OutputStream os = conn.getOutputStream()) {
                    byte[] input = payload.toString().getBytes("utf-8");
                    os.write(input, 0, input.length);
                }
                int code = conn.getResponseCode();
                if (code >= 200 && code < 300) {
                    BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream(), "utf-8"));
                    StringBuilder response = new StringBuilder();
                    String responseLine;
                    while ((responseLine = br.readLine()) != null) {
                        response.append(responseLine.trim());
                    }
                    JSONObject jsonResponse = new JSONObject(response.toString());
                    mainHandler.post(() -> callback.onSuccess(jsonResponse));
                } else {
                    String errorMsg = "Error code: " + code;
                    try (java.io.InputStream es = conn.getErrorStream()) {
                        if (es != null) {
                            BufferedReader br = new BufferedReader(new InputStreamReader(es, "utf-8"));
                            StringBuilder errorResponse = new StringBuilder();
                            String line;
                            while ((line = br.readLine()) != null) {
                                errorResponse.append(line.trim());
                            }
                            JSONObject jsonError = new JSONObject(errorResponse.toString());
                            if (jsonError.has("error")) {
                                errorMsg = jsonError.getString("error");
                                if (jsonError.has("details")) {
                                    errorMsg += ": " + jsonError.getString("details");
                                }
                            }
                        }
                    } catch (Exception ignored) {}
                    final String finalError = errorMsg;
                    mainHandler.post(() -> callback.onError(finalError));
                }
            } catch (Exception e) {
                Log.e("MovaApi", "Network Error", e);
                mainHandler.post(() -> callback.onError(e.getMessage()));
            }
        });
    }

    public static void githubLogin(String code, ApiCallback callback) {
        executor.execute(() -> {
            try {
                URL url = new URL("https://api.xoeris.com/api/database1/github-login");
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("POST");
                conn.setRequestProperty("Content-Type", "application/json");
                conn.setDoOutput(true);
                JSONObject payload = new JSONObject();
                payload.put("code", code);
                try (OutputStream os = conn.getOutputStream()) {
                    byte[] input = payload.toString().getBytes("utf-8");
                    os.write(input, 0, input.length);
                }
                int codeResp = conn.getResponseCode();
                if (codeResp >= 200 && codeResp < 300) {
                    BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream(), "utf-8"));
                    StringBuilder response = new StringBuilder();
                    String line;
                    while ((line = br.readLine()) != null) response.append(line.trim());
                    JSONObject jsonResponse = new JSONObject(response.toString());
                    mainHandler.post(() -> callback.onSuccess(jsonResponse));
                } else {
                    mainHandler.post(() -> callback.onError("GitHub login failed: " + codeResp));
                }
            } catch (Exception e) {
                mainHandler.post(() -> callback.onError(e.getMessage()));
            }
        });
    }

    public static void syncSubscription(String token, ApiCallback callback) {
        executor.execute(() -> {
            try {
                URL url = new URL("https://api.xoeris.com/api/database1/sync");
                HttpURLConnection conn = (HttpURLConnection) url.openConnection();
                conn.setRequestMethod("GET");
                conn.setConnectTimeout(15000);
                conn.setReadTimeout(20000);
                conn.setRequestProperty("Content-Type", "application/json");
                conn.setRequestProperty("X-Mova-App-Secret", APP_SECRET);
                if (token != null && !token.isEmpty()) {
                    conn.setRequestProperty("Authorization", "Bearer " + token);
                }
                int code = conn.getResponseCode();
                if (code >= 200 && code < 300) {
                    BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream(), "utf-8"));
                    StringBuilder response = new StringBuilder();
                    String line;
                    while ((line = br.readLine()) != null) response.append(line.trim());
                    JSONObject jsonResponse = new JSONObject(response.toString());
                    mainHandler.post(() -> callback.onSuccess(jsonResponse));
                } else {
                    mainHandler.post(() -> callback.onError("Sync failed with status: " + code));
                }
            } catch (Exception e) {
                mainHandler.post(() -> callback.onError(e.getMessage()));
            }
        });
    }
}
