package com.fight.app.ui.auth;

import android.app.Activity;
import android.text.InputFilter;
import android.text.InputType;
import android.text.TextUtils;
import android.view.Gravity;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;

import com.fight.app.data.api.ApiCallback;
import com.fight.app.data.api.AuthApi;
import com.fight.app.data.model.AuthResponse;
import com.fight.app.data.model.RegisterOtpResponse;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

/** Shared 6-digit email OTP verification dialog for Register & Login. */
public final class EmailOtpDialogHelper {

    public interface OnVerifiedListener {
        void onVerified(AuthResponse authResponse);
    }

    private EmailOtpDialogHelper() {}

    public static void show(
            Activity activity,
            String email,
            String devOtp,
            OnVerifiedListener listener) {
        if (activity == null || activity.isFinishing()) return;

        float d = activity.getResources().getDisplayMetrics().density;
        LinearLayout container = new LinearLayout(activity);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding((int) (20 * d), (int) (12 * d), (int) (20 * d), (int) (4 * d));

        EditText etOtp = new EditText(activity);
        etOtp.setHint("Masukkan 6 digit kode OTP");
        etOtp.setInputType(InputType.TYPE_CLASS_NUMBER);
        etOtp.setGravity(Gravity.CENTER);
        etOtp.setTextSize(20f);
        etOtp.setFilters(new InputFilter[]{new InputFilter.LengthFilter(6)});
        if (!TextUtils.isEmpty(devOtp)) {
            etOtp.setText(devOtp);
        }
        container.addView(etOtp);

        StringBuilder msg = new StringBuilder("Kami telah mengirim kode OTP 6 digit ke ");
        msg.append(email).append(". Periksa kotak masuk atau folder Spam Gmail kamu.");
        if (!TextUtils.isEmpty(devOtp)) {
            msg.append("\n\n[Mode Dev — Brevo belum dikonfigurasi] Kode OTP: ").append(devOtp);
        }

        AlertDialog dialog = new MaterialAlertDialogBuilder(activity)
                .setTitle("Verifikasi Email")
                .setMessage(msg.toString())
                .setView(container)
                .setCancelable(false)
                .setPositiveButton("Verifikasi", null)
                .setNeutralButton("Kirim Ulang OTP", null)
                .setNegativeButton("Batal", (dlg, which) -> dlg.dismiss())
                .create();

        dialog.setOnShowListener(dlg -> {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
                String code = etOtp.getText() == null ? "" : etOtp.getText().toString().trim();
                if (code.length() < 4) {
                    etOtp.setError("Masukkan kode OTP 6 digit");
                    return;
                }
                dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(false);
                dialog.getButton(AlertDialog.BUTTON_POSITIVE).setText("Memverifikasi...");

                AuthApi.verifyEmailOtp(email, code, new ApiCallback<AuthResponse>() {
                    @Override
                    public void onSuccess(AuthResponse data) {
                        if (activity.isFinishing()) return;
                        dialog.dismiss();
                        Toast.makeText(activity, "Email berhasil diverifikasi!", Toast.LENGTH_SHORT).show();
                        if (listener != null) listener.onVerified(data);
                    }

                    @Override
                    public void onError(String message) {
                        if (activity.isFinishing()) return;
                        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(true);
                        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setText("Verifikasi");
                        Toast.makeText(activity,
                                !TextUtils.isEmpty(message) ? message : "Kode OTP tidak valid",
                                Toast.LENGTH_LONG).show();
                    }
                });
            });

            dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v -> {
                dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setEnabled(false);
                AuthApi.resendOtp(email, new ApiCallback<RegisterOtpResponse>() {
                    @Override
                    public void onSuccess(RegisterOtpResponse data) {
                        if (activity.isFinishing()) return;
                        dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setEnabled(true);
                        if (data != null && !TextUtils.isEmpty(data.devOtp)) {
                            etOtp.setText(data.devOtp);
                        }
                        Toast.makeText(activity,
                                data != null && !TextUtils.isEmpty(data.message)
                                        ? data.message
                                        : "Kode OTP baru dikirim ke " + email,
                                Toast.LENGTH_LONG).show();
                    }

                    @Override
                    public void onError(String message) {
                        if (activity.isFinishing()) return;
                        dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setEnabled(true);
                        Toast.makeText(activity,
                                !TextUtils.isEmpty(message) ? message : "Gagal mengirim ulang OTP",
                                Toast.LENGTH_LONG).show();
                    }
                });
            });
        });

        dialog.show();
    }
}
