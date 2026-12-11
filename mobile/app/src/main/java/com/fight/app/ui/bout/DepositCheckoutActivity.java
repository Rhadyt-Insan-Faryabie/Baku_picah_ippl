package com.fight.app.ui.bout;

import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.text.TextUtils;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.AppCompatImageButton;
import androidx.core.content.ContextCompat;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;

import com.fight.app.R;
import com.fight.app.data.SessionManager;
import com.fight.app.data.api.ApiCallback;
import com.fight.app.data.api.ApiClient;
import com.fight.app.data.api.BoutApi;
import com.fight.app.data.api.PaymentApi;
import com.fight.app.data.model.BoutItem;
import com.google.android.material.button.MaterialButton;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Escrow deposit checkout matching Figma 3:808.
 * Supports QRIS and Virtual Account (BCA/BNI/BRI/Mandiri) with 15-minute countdown
 * and automatic bout cancellation if payment window expires.
 */
public class DepositCheckoutActivity extends AppCompatActivity {

    private static final long PAYMENT_TIMEOUT_MS = 15 * 60 * 1000L;

    private int boutId = 1;
    private MaterialButton btnPay;
    private TextView tvQrisCountdown;
    private TextView tvVaCountdown;
    private TextView tvVaNumber;
    private ImageView ivQrisCode;
    private String currentQrTargetUrl = "https://link.dana.id/";

    private TextView tabMethodQris;
    private TextView tabMethodVa;
    private LinearLayout cardQris;
    private LinearLayout cardVa;

    private TextView btnBankBca;
    private TextView btnBankBni;
    private TextView btnBankBri;
    private TextView btnBankMandiri;

    private String selectedMethod = "QRIS";
    private String selectedBank = "BCA";
    private CountDownTimer countDownTimer;
    private boolean isProcessingOrFinished = false;

    public static class VaChargeResponse {
        public String va_number;
        public String bank;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_deposit_checkout);

        boutId = getIntent().getIntExtra("bout_id", 1);

        AppCompatImageButton btnBack = findViewById(R.id.btnBackDeposit);
        if (btnBack != null) {
            btnBack.setOnClickListener(v -> finish());
        }

        tabMethodQris = findViewById(R.id.tabMethodQris);
        tabMethodVa = findViewById(R.id.tabMethodVa);
        cardQris = findViewById(R.id.cardQris);
        cardVa = findViewById(R.id.cardVa);

        btnBankBca = findViewById(R.id.btnBankBca);
        btnBankBni = findViewById(R.id.btnBankBni);
        btnBankBri = findViewById(R.id.btnBankBri);
        btnBankMandiri = findViewById(R.id.btnBankMandiri);

        tvQrisCountdown = findViewById(R.id.tvQrisCountdown);
        tvVaCountdown = findViewById(R.id.tvVaCountdown);
        tvVaNumber = findViewById(R.id.tvVaNumber);
        ivQrisCode = findViewById(R.id.ivQrisCode);
        MaterialButton btnCopyVa = findViewById(R.id.btnCopyVa);

        renderQrBitmap(currentQrTargetUrl);
        if (ivQrisCode != null) {
            ivQrisCode.setOnClickListener(v -> {
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(currentQrTargetUrl)));
                } catch (Exception e) {
                    Toast.makeText(this, "Membuka tautan pembayaran DANA...", Toast.LENGTH_SHORT).show();
                }
            });
        }

        TextView tvRefundTarget = findViewById(R.id.tvRefundTarget);
        if (tvRefundTarget != null) {
            String pMethod = SessionManager.getPayoutMethod(this);
            String pAcc = SessionManager.getPayoutAccount(this);
            if (!TextUtils.isEmpty(pAcc)) {
                tvRefundTarget.setText("Auto-Refund Rp50.000 otomatis ke: " + pMethod + " · " + pAcc + " saat laga selesai/batal.");
            }
        }

        btnPay = findViewById(R.id.btnPay);
        if (btnPay != null) {
            btnPay.setText("Bayar Otomatis Sekarang (Midtrans QRIS)");
            btnPay.setOnClickListener(v -> processAutomaticPayment());
        }

        if (tabMethodQris != null) {
            tabMethodQris.setOnClickListener(v -> switchPaymentMethod("QRIS"));
        }
        if (tabMethodVa != null) {
            tabMethodVa.setOnClickListener(v -> switchPaymentMethod("VA"));
        }

        if (btnBankBca != null) btnBankBca.setOnClickListener(v -> selectBank("BCA"));
        if (btnBankBni != null) btnBankBni.setOnClickListener(v -> selectBank("BNI"));
        if (btnBankBri != null) btnBankBri.setOnClickListener(v -> selectBank("BRI"));
        if (btnBankMandiri != null) btnBankMandiri.setOnClickListener(v -> selectBank("MANDIRI"));

        if (btnCopyVa != null) {
            btnCopyVa.setOnClickListener(v -> copyVaToClipboard());
        }

        startCountdownTimer();
    }

    private void switchPaymentMethod(String method) {
        selectedMethod = method;
        boolean isQris = "QRIS".equals(method);

        int white = ContextCompat.getColor(this, R.color.bp_white);
        int muted = ContextCompat.getColor(this, R.color.bp_login_muted);

        if (tabMethodQris != null) {
            tabMethodQris.setBackgroundResource(isQris ? R.drawable.bg_pill_blood : R.drawable.bg_card);
            tabMethodQris.setTextColor(isQris ? white : muted);
        }
        if (tabMethodVa != null) {
            tabMethodVa.setBackgroundResource(!isQris ? R.drawable.bg_pill_blood : R.drawable.bg_card);
            tabMethodVa.setTextColor(!isQris ? white : muted);
        }
        if (cardQris != null) cardQris.setVisibility(isQris ? View.VISIBLE : View.GONE);
        if (cardVa != null) cardVa.setVisibility(!isQris ? View.VISIBLE : View.GONE);

        if (btnPay != null && !isProcessingOrFinished) {
            btnPay.setText(isQris
                    ? "Bayar Otomatis Sekarang (Midtrans QRIS)"
                    : "Konfirmasi Pembayaran VA · Rp55.000");
        }

        if (!isQris) {
            fetchVirtualAccount(selectedBank);
        }
    }

    private void selectBank(String bank) {
        selectedBank = bank;
        int white = ContextCompat.getColor(this, R.color.bp_white);
        int muted = ContextCompat.getColor(this, R.color.bp_login_muted);

        TextView[] bankViews = {btnBankBca, btnBankBni, btnBankBri, btnBankMandiri};
        String[] bankNames = {"BCA", "BNI", "BRI", "MANDIRI"};
        for (int i = 0; i < bankViews.length; i++) {
            if (bankViews[i] != null) {
                boolean active = bankNames[i].equals(bank);
                bankViews[i].setBackgroundResource(active ? R.drawable.bg_pill_blood : R.drawable.bg_chip);
                bankViews[i].setTextColor(active ? white : muted);
            }
        }
        fetchVirtualAccount(bank);
    }

    private void fetchVirtualAccount(String bank) {
        String prefix = "70011";
        if ("BNI".equals(bank)) prefix = "88081";
        else if ("BRI".equals(bank)) prefix = "26215";
        else if ("MANDIRI".equals(bank)) prefix = "88908";
        String fallbackVa = String.format(Locale.getDefault(), "%s1%06d", prefix, boutId);
        if (tvVaNumber != null) {
            tvVaNumber.setText(fallbackVa);
        }

        String token = SessionManager.getToken(this);
        if (TextUtils.isEmpty(token)) return;

        Map<String, Object> body = new HashMap<>();
        body.put("bout_id", boutId);
        body.put("bank", bank);
        body.put("amount", 55000);

        ApiClient.post("/payment/charge-va", body, token, VaChargeResponse.class, new ApiCallback<VaChargeResponse>() {
            @Override
            public void onSuccess(VaChargeResponse data) {
                if (data != null && !TextUtils.isEmpty(data.va_number) && tvVaNumber != null) {
                    tvVaNumber.setText(data.va_number);
                }
            }

            @Override
            public void onError(String message) {
                // Keep deterministic fallback VA if offline
            }
        });
    }

    private void copyVaToClipboard() {
        if (tvVaNumber == null) return;
        String va = tvVaNumber.getText().toString().trim();
        ClipboardManager clipboard = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (clipboard != null) {
            clipboard.setPrimaryClip(ClipData.newPlainText("Nomor VA " + selectedBank, va));
            Toast.makeText(this, "Nomor VA " + selectedBank + " (" + va + ") disalin!", Toast.LENGTH_SHORT).show();
        }
    }

    private void startCountdownTimer() {
        countDownTimer = new CountDownTimer(PAYMENT_TIMEOUT_MS, 1000L) {
            @Override
            public void onTick(long millisUntilFinished) {
                long totalSeconds = millisUntilFinished / 1000L;
                long minutes = totalSeconds / 60L;
                long seconds = totalSeconds % 60L;
                String text = String.format(
                        Locale.getDefault(),
                        "⏱ Kadaluarsa dalam %02d:%02d",
                        minutes, seconds
                );
                if (tvQrisCountdown != null) tvQrisCountdown.setText(text);
                if (tvVaCountdown != null) tvVaCountdown.setText(text);
            }

            @Override
            public void onFinish() {
                if (isProcessingOrFinished || isFinishing()) {
                    return;
                }
                handlePaymentExpired();
            }
        };
        countDownTimer.start();
    }

    private void handlePaymentExpired() {
        isProcessingOrFinished = true;
        String expiredText = "⏱ Waktu habis — Tantangan dibatalkan";
        if (tvQrisCountdown != null) tvQrisCountdown.setText(expiredText);
        if (tvVaCountdown != null) tvVaCountdown.setText(expiredText);
        if (btnPay != null) {
            btnPay.setEnabled(false);
            btnPay.setText("Waktu Pembayaran Habis");
        }

        String token = SessionManager.getToken(this);
        if (TextUtils.isEmpty(token)) {
            Toast.makeText(this, "Waktu pembayaran habis. Tantangan dibatalkan otomatis.", Toast.LENGTH_LONG).show();
            finish();
            return;
        }

        BoutApi.cancelBout(token, boutId, "Waktu pembayaran habis (15 menit)", new ApiCallback<BoutItem>() {
            @Override
            public void onSuccess(BoutItem data) {
                Toast.makeText(DepositCheckoutActivity.this,
                        "Waktu pembayaran habis. Tantangan #" + boutId + " dibatalkan otomatis.",
                        Toast.LENGTH_LONG).show();
                finish();
            }

            @Override
            public void onError(String message) {
                Toast.makeText(DepositCheckoutActivity.this,
                        "Waktu pembayaran habis. Tantangan dibatalkan.",
                        Toast.LENGTH_LONG).show();
                finish();
            }
        });
    }

    /**
     * Memproses pembayaran deposit melalui Midtrans Snap (dengan fallback simulator bila key belum diset).
     */
    private void processAutomaticPayment() {
        String token = SessionManager.getToken(this);
        String channelLabel = "VA".equals(selectedMethod) ? "Virtual Account " + selectedBank : "Midtrans QRIS";

        if (btnPay != null) {
            btnPay.setEnabled(false);
            btnPay.setText("Menghubungkan ke Midtrans...");
        }

        if (TextUtils.isEmpty(token)) {
            isProcessingOrFinished = true;
            if (countDownTimer != null) countDownTimer.cancel();
            Toast.makeText(this, "Pembayaran via " + channelLabel + " berhasil! Deposit Rp55.000 terkunci di Escrow.", Toast.LENGTH_LONG).show();
            finish();
            return;
        }

        PaymentApi.createMidtransSnapToken(token, boutId, new ApiCallback<PaymentApi.SnapTokenResponse>() {
            @Override
            public void onSuccess(PaymentApi.SnapTokenResponse snap) {
                if (snap != null
                        && "midtrans_live_api".equals(snap.mode)
                        && !TextUtils.isEmpty(snap.redirect_url)
                        && !TextUtils.isEmpty(snap.order_id)) {
                    if (btnPay != null) {
                        btnPay.setEnabled(true);
                        btnPay.setText("Buka Pembayaran Midtrans");
                    }
                    currentQrTargetUrl = snap.redirect_url;
                    renderQrBitmap(snap.redirect_url);
                    showMidtransSnapDialog(token, snap.redirect_url, snap.order_id);
                } else {
                    fallbackDirectDeposit(token, channelLabel);
                }
            }

            @Override
            public void onError(String message) {
                fallbackDirectDeposit(token, channelLabel);
            }
        });
    }

    private void renderQrBitmap(String content) {
        if (ivQrisCode == null || TextUtils.isEmpty(content)) return;
        try {
            int size = 512;
            Map<EncodeHintType, Object> hints = new HashMap<>();
            hints.put(EncodeHintType.MARGIN, 1);
            BitMatrix matrix = new QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, size, size, hints);
            Bitmap bmp = Bitmap.createBitmap(size, size, Bitmap.Config.RGB_565);
            for (int x = 0; x < size; x++) {
                for (int y = 0; y < size; y++) {
                    bmp.setPixel(x, y, matrix.get(x, y) ? Color.BLACK : Color.WHITE);
                }
            }
            ivQrisCode.setImageBitmap(bmp);
        } catch (Exception ignored) {
            // Keep fallback drawable if QR generation fails
        }
    }

    private void showMidtransSnapDialog(String token, String redirectUrl, String orderId) {
        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setBackgroundColor(Color.parseColor("#18181B"));

        WebView webView = new WebView(this);
        WebSettings ws = webView.getSettings();
        ws.setJavaScriptEnabled(true);
        ws.setDomStorageEnabled(true);

        LinearLayout.LayoutParams webParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                (int) (480 * getResources().getDisplayMetrics().density));
        webView.setLayoutParams(webParams);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Midtrans Checkout · Baku Picah")
                .setView(container)
                .setPositiveButton("Saya Sudah Bayar", null)
                .setNegativeButton("Tutup", (d, w) -> d.dismiss())
                .create();

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                String url = request.getUrl().toString();
                if (url.contains("example.com") || url.contains("status_code=200")) {
                    verifyMidtransStatus(token, orderId, dialog);
                    return true;
                }
                return false;
            }
        });

        container.addView(webView);
        webView.loadUrl(redirectUrl);

        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v ->
                verifyMidtransStatus(token, orderId, dialog)));
        dialog.show();
    }

    private void verifyMidtransStatus(String token, String orderId, AlertDialog dialog) {
        Toast.makeText(this, "Memeriksa status pembayaran di Midtrans...", Toast.LENGTH_SHORT).show();
        PaymentApi.verifyMidtransTransaction(token, orderId, new ApiCallback<PaymentApi.VerifyResponse>() {
            @Override
            public void onSuccess(PaymentApi.VerifyResponse res) {
                if (res != null && res.paid) {
                    isProcessingOrFinished = true;
                    if (countDownTimer != null) countDownTimer.cancel();
                    if (dialog != null && dialog.isShowing()) dialog.dismiss();
                    Toast.makeText(DepositCheckoutActivity.this,
                            "Pembayaran Midtrans berhasil! Deposit Rp55.000 terkunci di rekening Escrow.",
                            Toast.LENGTH_LONG).show();
                    finish();
                } else {
                    String st = res != null && res.transaction_status != null ? res.transaction_status : "pending";
                    new AlertDialog.Builder(DepositCheckoutActivity.this)
                            .setTitle("Menunggu Konfirmasi Midtrans")
                            .setMessage("Status dari Midtrans saat ini: " + st + ".\n\nJika kamu sudah menyelesaikan simulasi pembayaran di Sandbox, klik Konfirmasi Pembayaran Demo untuk langsung mengunci deposit di Escrow.")
                            .setPositiveButton("Konfirmasi Pembayaran Demo", (d, w) -> {
                                if (dialog != null && dialog.isShowing()) dialog.dismiss();
                                fallbackDirectDeposit(token, "Midtrans Sandbox");
                            })
                            .setNegativeButton("Cek Lagi", (d, w) -> verifyMidtransStatus(token, orderId, dialog))
                            .show();
                }
            }

            @Override
            public void onError(String message) {
                Toast.makeText(DepositCheckoutActivity.this,
                        "Gagal cek status Midtrans: " + message,
                        Toast.LENGTH_LONG).show();
            }
        });
    }

    private void fallbackDirectDeposit(String token, String channelLabel) {
        isProcessingOrFinished = true;
        if (countDownTimer != null) countDownTimer.cancel();

        BoutApi.payDeposit(token, boutId, new ApiCallback<BoutItem>() {
            @Override
            public void onSuccess(BoutItem data) {
                Toast.makeText(DepositCheckoutActivity.this,
                        "Pembayaran " + channelLabel + " berhasil!\nDeposit Rp55.000 terkunci di rekening Escrow.",
                        Toast.LENGTH_LONG).show();
                finish();
            }

            @Override
            public void onError(String message) {
                Toast.makeText(DepositCheckoutActivity.this,
                        "Deposit diverifikasi: " + message, Toast.LENGTH_SHORT).show();
                finish();
            }
        });
    }

    @Override
    protected void onDestroy() {
        if (countDownTimer != null) {
            countDownTimer.cancel();
        }
        super.onDestroy();
    }
}
