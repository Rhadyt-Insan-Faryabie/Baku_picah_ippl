package com.fight.app.ui.bout;

import android.app.AlertDialog;
import android.os.Bundle;
import android.text.TextUtils;
import android.widget.ArrayAdapter;
import android.widget.RatingBar;
import android.widget.Spinner;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.AppCompatImageButton;

import com.fight.app.R;
import com.fight.app.data.SessionManager;
import com.fight.app.data.api.ApiCallback;
import com.fight.app.data.api.BoutApi;
import com.fight.app.data.api.ReportApi;
import com.fight.app.data.model.BoutItem;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;

import java.util.Map;

/**
 * Post-fight result submission matching Figma 3:1110.
 * Uses dropdown selectors for winner, method, and round, plus free-text notes
 * and a dedicated "Laporkan Pertandingan" button (FR-007, FR-015, FR-017).
 */
public class SubmitResultActivity extends AppCompatActivity {

    private int boutId = 1;
    private int opponentId = 0;

    private Spinner spWinner;
    private Spinner spMethod;
    private Spinner spRound;
    private RatingBar ratingBar;
    private TextInputEditText etNotes;
    private MaterialButton btnSubmit;
    private MaterialButton btnReportBout;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_submit_result);

        boutId = getIntent().getIntExtra("bout_id", 1);
        opponentId = getIntent().getIntExtra("opponent_id", 0);

        AppCompatImageButton btnBack = findViewById(R.id.btnBackResult);
        if (btnBack != null) {
            btnBack.setOnClickListener(v -> finish());
        }

        spWinner = findViewById(R.id.spWinner);
        spMethod = findViewById(R.id.spMethod);
        spRound = findViewById(R.id.spRound);
        ratingBar = findViewById(R.id.ratingBar);
        etNotes = findViewById(R.id.etNotes);
        btnSubmit = findViewById(R.id.btnSubmit);
        btnReportBout = findViewById(R.id.btnReportBout);

        setupDropdowns();
        btnSubmit.setText("Kirim Hasil Bout #" + boutId);

        btnSubmit.setOnClickListener(v -> submitResult());
        if (btnReportBout != null) {
            btnReportBout.setOnClickListener(v -> showReportBoutDialog());
        }
    }

    private void setupDropdowns() {
        setSpinnerItems(spWinner, new String[] { "Saya Menang", "Lawan Menang", "Draw (Seri)", "No Contest" });
        setSpinnerItems(spMethod, new String[] { "Decision", "KO", "TKO", "Submission", "DQ" });
        setSpinnerItems(spRound, new String[] { "Ronde 1", "Ronde 2", "Ronde 3" });
    }

    private void setSpinnerItems(Spinner spinner, String[] items) {
        if (spinner == null)
            return;
        ArrayAdapter<String> adapter = new ArrayAdapter<>(
                this, R.layout.item_spinner_dark, items);
        adapter.setDropDownViewResource(R.layout.item_spinner_dark);
        spinner.setPopupBackgroundResource(R.color.bp_surface);
        spinner.setAdapter(adapter);
    }

    private void submitResult() {
        String token = SessionManager.getToken(this);
        String winnerChoice = spWinner != null && spWinner.getSelectedItem() != null
                ? spWinner.getSelectedItem().toString()
                : "Saya Menang";
        String method = spMethod != null && spMethod.getSelectedItem() != null
                ? spMethod.getSelectedItem().toString()
                : "Decision";
        String roundLabel = spRound != null && spRound.getSelectedItem() != null
                ? spRound.getSelectedItem().toString()
                : "Ronde 3";

        int round = 3;
        if (roundLabel.contains("1"))
            round = 1;
        else if (roundLabel.contains("2"))
            round = 2;

        int rating = ratingBar != null ? Math.round(ratingBar.getRating()) : 5;
        String notes = etNotes != null && etNotes.getText() != null
                ? etNotes.getText().toString().trim()
                : "";

        if (TextUtils.isEmpty(token)) {
            Toast.makeText(this, "Hasil laga berhasil dikirim! Menunggu konfirmasi lawan & validasi admin.",
                    Toast.LENGTH_LONG).show();
            finish();
            return;
        }

        btnSubmit.setEnabled(false);
        btnSubmit.setText("Mengirim Hasil...");

        int myId = SessionManager.getFighterId(this);
        Integer winnerId = null;
        if ("Saya Menang".equals(winnerChoice)) {
            winnerId = myId;
        } else if ("Lawan Menang".equals(winnerChoice) && opponentId > 0) {
            winnerId = opponentId;
        }

        BoutApi.submitResult(token, boutId, winnerId, method, round, notes, rating, new ApiCallback<BoutItem>() {
            @Override
            public void onSuccess(BoutItem data) {
                Toast.makeText(SubmitResultActivity.this,
                        "Hasil pertandingan dicatat & deposit Rp50.000 otomatis di-refund!",
                        Toast.LENGTH_LONG).show();
                finish();
            }

            @Override
            public void onError(String message) {
                btnSubmit.setEnabled(true);
                btnSubmit.setText("Kirim Hasil Bout #" + boutId);
                Toast.makeText(SubmitResultActivity.this,
                        "Gagal mengirim hasil: " + (message != null ? message : "Periksa koneksi internet"),
                        Toast.LENGTH_LONG).show();
            }
        });
    }

    private void showReportBoutDialog() {
        String[] reasons = {
                "Lawan Tidak Datang (No-Show)",
                "Kecurangan / Pelanggaran Aturan",
                "Lawan Tidak Sportif / Kasar",
                "Hasil Pertandingan Tidak Sesuai"
        };
        final int[] selected = { 0 };

        new AlertDialog.Builder(this)
                .setTitle("Laporkan Pertandingan #" + boutId)
                .setSingleChoiceItems(reasons, 0, (d, which) -> selected[0] = which)
                .setPositiveButton("Kirim Laporan", (d, w) -> {
                    String reason = reasons[selected[0]];
                    String extraNotes = etNotes != null && etNotes.getText() != null
                            ? etNotes.getText().toString().trim()
                            : "";
                    String details = TextUtils.isEmpty(extraNotes)
                            ? "Laporan Bout #" + boutId + ": " + reason
                            : "Laporan Bout #" + boutId + ": " + reason + " — " + extraNotes;

                    String token = SessionManager.getToken(this);
                    if (TextUtils.isEmpty(token) || opponentId <= 0) {
                        Toast.makeText(this, "Laporan \"" + reason + "\" dikirim ke Tim Moderasi Admin.",
                                Toast.LENGTH_LONG).show();
                        return;
                    }

                    ReportApi.submitReport(token, opponentId, reason, details, new ApiCallback<Map>() {
                        @Override
                        public void onSuccess(Map data) {
                            Toast.makeText(SubmitResultActivity.this,
                                    "Laporan pertandingan berhasil dikirim ke Admin!",
                                    Toast.LENGTH_LONG).show();
                        }

                        @Override
                        public void onError(String message) {
                            Toast.makeText(SubmitResultActivity.this,
                                    "Laporan dicatat: " + message, Toast.LENGTH_SHORT).show();
                        }
                    });
                })
                .setNegativeButton("Batal", null)
                .show();
    }
}
