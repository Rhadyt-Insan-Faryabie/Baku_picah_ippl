package com.fight.app.ui.auth;

import android.accounts.AccountManager;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.text.InputType;
import android.text.TextUtils;
import android.util.Patterns;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;

import com.fight.app.MainActivity;
import com.fight.app.data.SessionManager;
import com.fight.app.data.api.ApiCallback;
import com.fight.app.data.api.AuthApi;
import com.fight.app.data.model.AuthResponse;

/**
 * Shared Google / Gmail account sign-in helper for LoginActivity and RegisterActivity.
 * Uses Android's system Google account picker (with manual Gmail fallback on emulators)
 * and enforces 1 email = 1 account via /api/auth/google.
 */
public final class GoogleAuthHelper {

    public interface LoadingListener {
        void onLoadingChanged(boolean loading);
    }

    private final AppCompatActivity activity;
    private final LoadingListener loadingListener;
    private final ActivityResultLauncher<Intent> pickerLauncher;

    public GoogleAuthHelper(AppCompatActivity activity, LoadingListener loadingListener) {
        this.activity = activity;
        this.loadingListener = loadingListener;
        this.pickerLauncher = activity.registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                result -> {
                    if (result.getResultCode() == Activity.RESULT_OK && result.getData() != null) {
                        String email = result.getData().getStringExtra(AccountManager.KEY_ACCOUNT_NAME);
                        if (!TextUtils.isEmpty(email)) {
                            authenticateGmail(email, null);
                            return;
                        }
                    }
                    // If user didn't pick an account or emulator has no Google account signed in
                    if (result.getResultCode() != Activity.RESULT_CANCELED) {
                        showManualGmailDialog();
                    }
                });
    }

    public void startGoogleSignIn() {
        try {
            Intent intent = AccountManager.newChooseAccountIntent(
                    null,
                    null,
                    new String[]{"com.google"},
                    null,
                    null,
                    null,
                    null
            );
            pickerLauncher.launch(intent);
        } catch (Exception e) {
            showManualGmailDialog();
        }
    }

    private void showManualGmailDialog() {
        LinearLayout box = new LinearLayout(activity);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (20 * activity.getResources().getDisplayMetrics().density);
        box.setPadding(pad, pad / 2, pad, 0);

        EditText etGmail = new EditText(activity);
        etGmail.setHint("contoh: nama@gmail.com");
        etGmail.setInputType(InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        box.addView(etGmail);

        new AlertDialog.Builder(activity)
                .setTitle("Masuk dengan Gmail")
                .setMessage("Pilih atau masukkan akun Gmail Anda (1 email hanya untuk 1 akun):")
                .setView(box)
                .setPositiveButton("Lanjutkan", (dialog, which) -> {
                    String email = etGmail.getText() == null ? "" : etGmail.getText().toString().trim();
                    if (TextUtils.isEmpty(email) || !Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                        Toast.makeText(activity, "Masukkan alamat Gmail yang valid.", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    authenticateGmail(email, null);
                })
                .setNegativeButton("Batal", null)
                .show();
    }

    private void authenticateGmail(String email, String fullName) {
        if (loadingListener != null) loadingListener.onLoadingChanged(true);
        AuthApi.loginWithGoogle(email, fullName, new ApiCallback<AuthResponse>() {
            @Override
            public void onSuccess(AuthResponse data) {
                if (loadingListener != null) loadingListener.onLoadingChanged(false);
                SessionManager.save(
                        activity,
                        data.accessToken,
                        data.fighter.id,
                        data.fighter.username,
                        data.fighter.fullName);

                boolean needsSetup = data.fighter == null || !data.fighter.isProfileComplete();
                if (needsSetup) {
                    Toast.makeText(activity,
                            "Lengkapi data diri petarung terlebih dahulu.",
                            Toast.LENGTH_SHORT).show();
                }

                Intent next = new Intent(activity, needsSetup ? ProfileSetupActivity.class : MainActivity.class);
                next.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                activity.startActivity(next);
                activity.finish();
            }

            @Override
            public void onError(String message) {
                if (loadingListener != null) loadingListener.onLoadingChanged(false);
                Toast.makeText(activity, message, Toast.LENGTH_LONG).show();
            }
        });
    }
}
