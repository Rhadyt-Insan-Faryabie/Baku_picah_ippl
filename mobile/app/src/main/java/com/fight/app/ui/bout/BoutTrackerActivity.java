package com.fight.app.ui.bout;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.AppCompatImageButton;
import androidx.appcompat.widget.PopupMenu;

import com.fight.app.R;
import com.fight.app.ui.chat.ChatActivity;
import com.google.android.material.button.MaterialButton;

/**
 * Bout status tracker matching Figma 3:935.
 * Visualizes the 5-step lifecycle:
 * Pending Opponent → Opponent Accepted → Awaiting Admin Verification → Confirmed → Completed.
 */
public class BoutTrackerActivity extends AppCompatActivity {

    private AppCompatImageButton btnBackTracker;
    private AppCompatImageButton btnTrackerMore;
    private MaterialButton btnContactOpponentTracker;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_bout_tracker);

        btnBackTracker = findViewById(R.id.btnBackTracker);
        btnTrackerMore = findViewById(R.id.btnTrackerMore);
        btnContactOpponentTracker = findViewById(R.id.btnContactOpponentTracker);

        int boutId = getIntent().getIntExtra("bout_id", 1);
        int opponentId = getIntent().getIntExtra("opponent_id", 0);
        String opponentName = getIntent().getStringExtra("opponent_name");
        String opponentUsername = getIntent().getStringExtra("opponent_username");
        String opponentMeta = getIntent().getStringExtra("opponent_meta");
        String schedule = getIntent().getStringExtra("schedule");
        String venue = getIntent().getStringExtra("venue");
        String status = getIntent().getStringExtra("status");
        boolean userPaid = getIntent().getBooleanExtra("user_paid", false);
        boolean isConfirmed = "approved".equalsIgnoreCase(status) || "confirmed".equalsIgnoreCase(status);

        TextView tvCode = findViewById(R.id.tvTrackerCode);
        TextView tvOppName = findViewById(R.id.tvTrackerOpponentName);
        TextView tvOppMeta = findViewById(R.id.tvTrackerOpponentMeta);
        TextView tvSchedule = findViewById(R.id.tvTrackerSchedule);
        TextView tvVenue = findViewById(R.id.tvTrackerVenue);
        TextView tvStatus = findViewById(R.id.tvTrackerStatus);

        if (tvCode != null) tvCode.setText("BOUT #" + boutId);
        if (tvOppName != null && !TextUtils.isEmpty(opponentName)) tvOppName.setText(opponentName);
        if (tvOppMeta != null && !TextUtils.isEmpty(opponentMeta)) tvOppMeta.setText(opponentMeta);
        if (tvSchedule != null && !TextUtils.isEmpty(schedule)) tvSchedule.setText(schedule);
        if (tvVenue != null && !TextUtils.isEmpty(venue)) tvVenue.setText(venue);
        if (tvStatus != null && !TextUtils.isEmpty(status)) {
            tvStatus.setText(isConfirmed ? "CONFIRMED · SIAP TANDING" : status.toUpperCase());
        }

        btnBackTracker.setOnClickListener(v -> finish());

        btnContactOpponentTracker.setOnClickListener(v -> {
            Intent intent = new Intent(this, ChatActivity.class);
            if (opponentId > 0) intent.putExtra("opponent_id", opponentId);
            if (!TextUtils.isEmpty(opponentName)) intent.putExtra("opponent_name", opponentName);
            if (!TextUtils.isEmpty(opponentUsername)) intent.putExtra("opponent_username", opponentUsername);
            startActivity(intent);
        });

        btnTrackerMore.setOnClickListener(v -> {
            PopupMenu popup = new PopupMenu(this, v);
            if (!userPaid && !isConfirmed) {
                popup.getMenu().add(0, 1, 0, "Bayar Deposit Escrow (Rp55.000)");
            }
            popup.getMenu().add(0, 2, 1, "Ketentuan Escrow & Jaminan");
            popup.getMenu().add(0, 3, 2, "Hubungi Layanan Bantuan Admin");
            popup.getMenu().add(0, 4, 3, "Batalkan / No Contest (Berat Tidak Sesuai)");

            popup.setOnMenuItemClickListener(item -> {
                if (item.getItemId() == 1) {
                    Intent intent = new Intent(this, DepositCheckoutActivity.class);
                    intent.putExtra("bout_id", boutId);
                    startActivity(intent);
                } else if (item.getItemId() == 4) {
                    new android.app.AlertDialog.Builder(this)
                            .setTitle("Batalkan Laga (No Contest / NC)")
                            .setMessage("Laga akan dicatat sebagai No Contest (NC). Deposit Rp50.000 dikembalikan ke masing-masing petarung (biaya admin Rp5.000 tetap terpotong).")
                            .setPositiveButton("Ya, Batalkan (NC)", (d, w) -> {
                                String token = com.fight.app.data.SessionManager.getToken(this);
                                com.fight.app.data.api.BoutApi.cancelNoContest(token, boutId, "Berat badan tidak sesuai kesepakatan (No Contest)", new com.fight.app.data.api.ApiCallback<com.fight.app.data.model.BoutItem>() {
                                    @Override
                                    public void onSuccess(com.fight.app.data.model.BoutItem data) {
                                        Toast.makeText(BoutTrackerActivity.this, "Laga dicatat sebagai No Contest (NC). Deposit Rp50.000 dikembalikan.", Toast.LENGTH_LONG).show();
                                        finish();
                                    }

                                    @Override
                                    public void onError(String message) {
                                        Toast.makeText(BoutTrackerActivity.this, "Gagal memproses NC: " + message, Toast.LENGTH_LONG).show();
                                    }
                                });
                            })
                            .setNegativeButton("Kembali", null)
                            .show();
                } else {
                    Toast.makeText(this, "Fitur " + item.getTitle() + " aktif.", Toast.LENGTH_SHORT).show();
                }
                return true;
            });
            popup.show();
        });
    }
}
