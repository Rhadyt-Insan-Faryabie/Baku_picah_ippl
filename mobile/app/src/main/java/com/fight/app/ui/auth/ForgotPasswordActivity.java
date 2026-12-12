package com.fight.app.ui.auth;

import android.content.Intent;
import android.graphics.Rect;
import android.os.Bundle;
import android.text.InputFilter;
import android.text.InputType;
import android.text.TextUtils;
import android.util.Patterns;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.PopupMenu;

import com.fight.app.R;
import com.fight.app.data.api.ApiCallback;
import com.fight.app.data.api.AuthApi;
import com.fight.app.data.model.RegisterOtpResponse;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;

/**
 * Recovery UI only: the backend does not yet provide a password reset endpoint.
 */
public class ForgotPasswordActivity extends AppCompatActivity {

    private static final String STATE_STATUS = "recoveryStatus";

    private TextInputEditText etEmail;
    private TextView tvStatus;
    private int statusResource;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        setContentView(R.layout.activity_forgot_password);

        etEmail = findViewById(R.id.etEmail);
        tvStatus = findViewById(R.id.tvRecoveryStatus);

        findViewById(R.id.btnSend).setOnClickListener(v -> submitRecovery());
        etEmail.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                submitRecovery();
                return true;
            }
            return false;
        });

        findViewById(R.id.btnRecoveryBack).setOnClickListener(v -> navigateToLogin());
        findViewById(R.id.tvBack).setOnClickListener(v -> navigateToLogin());
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                navigateToLogin();
            }
        });
        findViewById(R.id.btnRecoveryMore).setOnClickListener(v -> {
            PopupMenu menu = new PopupMenu(this, v);
            menu.getMenu().add(0, R.id.tvBack, 0, R.string.recovery_menu_login);
            menu.getMenu().add(0, R.id.btnRecoveryMore, 1, R.string.recovery_menu_register);
            menu.setOnMenuItemClickListener(item -> {
                if (item.getItemId() == R.id.tvBack) {
                    navigateToLogin();
                } else {
                    startActivity(new Intent(this, RegisterActivity.class));
                }
                return true;
            });
            menu.show();
        });

        if (savedInstanceState != null) {
            int savedStatus = savedInstanceState.getInt(STATE_STATUS, 0);
            if (savedStatus == R.string.recovery_email_required
                    || savedStatus == R.string.recovery_email_invalid
                    || savedStatus == R.string.recovery_unavailable) {
                showStatus(savedStatus);
            }
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        outState.putInt(STATE_STATUS, statusResource);
        super.onSaveInstanceState(outState);
    }

    private void submitRecovery() {
        String email = etEmail.getText() == null ? "" : etEmail.getText().toString().trim();
        if (TextUtils.isEmpty(email)) {
            etEmail.requestFocus();
            showStatus(R.string.recovery_email_required);
            return;
        }
        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            etEmail.requestFocus();
            showStatus(R.string.recovery_email_invalid);
            return;
        }

        InputMethodManager keyboard = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        if (keyboard != null) {
            keyboard.hideSoftInputFromWindow(etEmail.getWindowToken(), 0);
        }

        MaterialButton btnSend = findViewById(R.id.btnSend);
        btnSend.setEnabled(false);
        btnSend.setText("Mengirim OTP...");

        AuthApi.forgotPassword(email, new ApiCallback<RegisterOtpResponse>() {
            @Override
            public void onSuccess(RegisterOtpResponse data) {
                if (isFinishing()) return;
                btnSend.setEnabled(true);
                btnSend.setText(R.string.recovery_send);
                String targetEmail = data != null && !TextUtils.isEmpty(data.email) ? data.email : email;
                showResetPasswordOtpDialog(targetEmail, data != null ? data.devOtp : null);
            }

            @Override
            public void onError(String message) {
                if (isFinishing()) return;
                btnSend.setEnabled(true);
                btnSend.setText(R.string.recovery_send);
                tvStatus.setText(!TextUtils.isEmpty(message) ? message : getString(R.string.recovery_unavailable));
                tvStatus.setVisibility(View.VISIBLE);
            }
        });
    }

    private void showResetPasswordOtpDialog(String email, String devOtp) {
        float d = getResources().getDisplayMetrics().density;
        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding((int) (20 * d), (int) (12 * d), (int) (20 * d), (int) (4 * d));

        EditText etOtp = new EditText(this);
        etOtp.setHint("Kode OTP 6 digit");
        etOtp.setInputType(InputType.TYPE_CLASS_NUMBER);
        etOtp.setGravity(Gravity.CENTER);
        etOtp.setTextSize(18f);
        etOtp.setFilters(new InputFilter[]{new InputFilter.LengthFilter(6)});
        if (!TextUtils.isEmpty(devOtp)) {
            etOtp.setText(devOtp);
        }
        container.addView(etOtp);

        EditText etNewPassword = new EditText(this);
        etNewPassword.setHint("Password baru (minimal 6 karakter)");
        etNewPassword.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = (int) (12 * d);
        etNewPassword.setLayoutParams(lp);
        container.addView(etNewPassword);

        StringBuilder msg = new StringBuilder("Masukkan kode OTP yang dikirim ke ");
        msg.append(email).append(" dan password baru kamu.");
        if (!TextUtils.isEmpty(devOtp)) {
            msg.append("\n\n[Mode Dev] OTP: ").append(devOtp);
        }

        AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setTitle("Reset Password")
                .setMessage(msg.toString())
                .setView(container)
                .setCancelable(false)
                .setPositiveButton("Simpan Password", null)
                .setNeutralButton("Kirim Ulang OTP", null)
                .setNegativeButton("Batal", (dlg, which) -> dlg.dismiss())
                .create();

        dialog.setOnShowListener(dlg -> {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
                String code = etOtp.getText() == null ? "" : etOtp.getText().toString().trim();
                String newPwd = etNewPassword.getText() == null ? "" : etNewPassword.getText().toString().trim();
                if (code.length() < 4) {
                    etOtp.setError("Masukkan kode OTP 6 digit");
                    return;
                }
                if (newPwd.length() < 6) {
                    etNewPassword.setError("Password minimal 6 karakter");
                    return;
                }
                dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(false);
                dialog.getButton(AlertDialog.BUTTON_POSITIVE).setText("Menyimpan...");

                AuthApi.resetPasswordWithOtp(email, code, newPwd, new ApiCallback<RegisterOtpResponse>() {
                    @Override
                    public void onSuccess(RegisterOtpResponse data) {
                        if (isFinishing()) return;
                        dialog.dismiss();
                        Toast.makeText(ForgotPasswordActivity.this,
                                "Password berhasil diubah! Silakan login dengan password baru.",
                                Toast.LENGTH_LONG).show();
                        navigateToLogin();
                    }

                    @Override
                    public void onError(String message) {
                        if (isFinishing()) return;
                        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(true);
                        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setText("Simpan Password");
                        Toast.makeText(ForgotPasswordActivity.this,
                                !TextUtils.isEmpty(message) ? message : "Gagal mengubah password",
                                Toast.LENGTH_LONG).show();
                    }
                });
            });

            dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v -> {
                dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setEnabled(false);
                AuthApi.forgotPassword(email, new ApiCallback<RegisterOtpResponse>() {
                    @Override
                    public void onSuccess(RegisterOtpResponse data) {
                        if (isFinishing()) return;
                        dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setEnabled(true);
                        if (data != null && !TextUtils.isEmpty(data.devOtp)) {
                            etOtp.setText(data.devOtp);
                        }
                        Toast.makeText(ForgotPasswordActivity.this,
                                "Kode OTP baru dikirim ke " + email, Toast.LENGTH_LONG).show();
                    }

                    @Override
                    public void onError(String message) {
                        if (isFinishing()) return;
                        dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setEnabled(true);
                        Toast.makeText(ForgotPasswordActivity.this,
                                !TextUtils.isEmpty(message) ? message : "Gagal mengirim ulang OTP",
                                Toast.LENGTH_LONG).show();
                    }
                });
            });
        });

        dialog.show();
    }

    private void showStatus(int messageResource) {
        statusResource = messageResource;
        tvStatus.setText(messageResource);
        tvStatus.setVisibility(View.VISIBLE);
        tvStatus.post(() -> tvStatus.requestRectangleOnScreen(
                new Rect(0, 0, tvStatus.getWidth(), tvStatus.getHeight()), false));
    }

    private void navigateToLogin() {
        Intent intent = new Intent(this, LoginActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        startActivity(intent);
        finish();
    }
}
