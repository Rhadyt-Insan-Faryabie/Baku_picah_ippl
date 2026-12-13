package com.fight.app.data.api;

import com.fight.app.data.model.AuthResponse;
import com.fight.app.data.model.Fighter;
import com.fight.app.data.model.LoginRequest;
import com.fight.app.data.model.RegisterOtpResponse;
import com.fight.app.data.model.RegisterRequest;
import com.fight.app.data.model.UpdateProfileRequest;

/** Auth & profile endpoints. */
public final class AuthApi {

    private AuthApi() {
    }

    public static void login(String email, String password, ApiCallback<AuthResponse> callback) {
        ApiClient.post("/auth/login", new LoginRequest(email, password), null,
                AuthResponse.class, callback);
    }

    public static void loginWithGoogle(String email, String fullName, ApiCallback<AuthResponse> callback) {
        java.util.Map<String, Object> body = new java.util.HashMap<>();
        body.put("email", email);
        if (fullName != null && !fullName.trim().isEmpty()) {
            body.put("full_name", fullName.trim());
        }
        ApiClient.post("/auth/google", body, null, AuthResponse.class, callback);
    }

    public static void register(RegisterRequest body, ApiCallback<RegisterOtpResponse> callback) {
        ApiClient.post("/auth/register", body, null, RegisterOtpResponse.class, callback);
    }

    public static void verifyEmailOtp(String email, String otpCode, ApiCallback<AuthResponse> callback) {
        java.util.Map<String, Object> body = new java.util.HashMap<>();
        body.put("email", email);
        body.put("otp_code", otpCode);
        ApiClient.post("/auth/verify-email", body, null, AuthResponse.class, callback);
    }

    public static void resendOtp(String email, ApiCallback<RegisterOtpResponse> callback) {
        java.util.Map<String, Object> body = new java.util.HashMap<>();
        body.put("email", email);
        ApiClient.post("/auth/resend-otp", body, null, RegisterOtpResponse.class, callback);
    }

    public static void forgotPassword(String email, ApiCallback<RegisterOtpResponse> callback) {
        java.util.Map<String, Object> body = new java.util.HashMap<>();
        body.put("email", email);
        ApiClient.post("/auth/forgot-password", body, null, RegisterOtpResponse.class, callback);
    }

    public static void resetPasswordWithOtp(
            String email,
            String otpCode,
            String newPassword,
            ApiCallback<RegisterOtpResponse> callback) {
        java.util.Map<String, Object> body = new java.util.HashMap<>();
        body.put("email", email);
        body.put("otp_code", otpCode);
        body.put("new_password", newPassword);
        ApiClient.post("/auth/reset-password", body, null, RegisterOtpResponse.class, callback);
    }

    public static void me(String token, ApiCallback<Fighter> callback) {
        ApiClient.get("/fighters/me", token, Fighter.class, callback);
    }

    public static void getFighterDetail(String token, int fighterId, ApiCallback<Fighter> callback) {
        ApiClient.get("/fighters/" + fighterId, token, Fighter.class, callback);
    }

    public static void getLeaderboard(String token, ApiCallback<java.util.List<Fighter>> callback) {
        java.lang.reflect.Type listType = new com.google.gson.reflect.TypeToken<java.util.List<Fighter>>() {}.getType();
        ApiClient.get("/fighters/leaderboard", token, listType, callback);
    }

    public static void updateProfile(String token, UpdateProfileRequest body,
                                     ApiCallback<Fighter> callback) {
        ApiClient.put("/fighters/me", body, token, Fighter.class, callback);
    }
}
