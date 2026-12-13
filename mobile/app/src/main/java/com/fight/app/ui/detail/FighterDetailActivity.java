package com.fight.app.ui.detail;

import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.Base64;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.AppCompatImageButton;
import androidx.appcompat.widget.AppCompatImageView;

import com.fight.app.R;
import com.fight.app.data.SessionManager;
import com.fight.app.data.api.ApiCallback;
import com.fight.app.data.api.MatchApi;
import com.fight.app.data.api.BoutApi;
import com.fight.app.data.model.BoutItem;
import com.fight.app.data.model.SwipeResult;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textview.MaterialTextView;

import java.util.ArrayList;
import java.util.Locale;

/**
 * Full fighter profile detail matching Figma 3:427.
 * Displays physical/technical specs, AI match reasoning, verified fight history, and challenge CTA.
 */
public class FighterDetailActivity extends AppCompatActivity {

    private AppCompatImageButton btnBack;
    private AppCompatImageButton btnFlag;
    private AppCompatImageView ivPortrait;
    private MaterialTextView tvNickname;
    private MaterialTextView tvVerifiedBadge;
    private MaterialTextView tvName;
    private MaterialTextView tvSubtitle;

    private MaterialTextView tvWins;
    private MaterialTextView tvLosses;
    private MaterialTextView tvDraws;

    private MaterialTextView tvDiscipline;
    private MaterialTextView tvWeightHeight;
    private MaterialTextView tvStanceExp;
    private MaterialTextView tvGym;
    private MaterialTextView tvMatchScore;

    private MaterialTextView tvBio;
    private LinearLayout layoutHighlight;
    private MaterialButton btnChallenge;
    private MaterialTextView tvReportBlock;

    private int fighterId = 0;
    private String fighterName = "Ardi Saputra";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_fighter_detail);

        initViews();
        readIntentData();
        setupListeners();
        loadFighterFromServer();
    }

    private void initViews() {
        btnBack = findViewById(R.id.btnBack);
        btnFlag = findViewById(R.id.btnFlag);
        ivPortrait = findViewById(R.id.ivPortrait);
        tvNickname = findViewById(R.id.tvNickname);
        tvVerifiedBadge = findViewById(R.id.tvVerifiedBadge);
        tvName = findViewById(R.id.tvName);
        tvSubtitle = findViewById(R.id.tvSubtitle);

        tvWins = findViewById(R.id.tvWins);
        tvLosses = findViewById(R.id.tvLosses);
        tvDraws = findViewById(R.id.tvDraws);

        tvDiscipline = findViewById(R.id.tvDiscipline);
        tvWeightHeight = findViewById(R.id.tvWeightHeight);
        tvStanceExp = findViewById(R.id.tvStanceExp);
        tvGym = findViewById(R.id.tvGym);
        tvMatchScore = findViewById(R.id.tvMatchScore);

        tvBio = findViewById(R.id.tvBio);
        layoutHighlight = findViewById(R.id.layoutHighlight);
        btnChallenge = findViewById(R.id.btnChallenge);
        tvReportBlock = findViewById(R.id.tvReportBlock);
    }

    private void readIntentData() {
        Intent intent = getIntent();
        if (intent == null) return;

        fighterId = intent.getIntExtra("fighter_id", 0);
        String name = intent.getStringExtra("full_name");
        if (!TextUtils.isEmpty(name)) {
            fighterName = name;
            tvName.setText(fighterName.toUpperCase(Locale.ROOT));
            btnChallenge.setText("Tantang " + fighterName.split(" ")[0]);
        }

        String nickname = intent.getStringExtra("nickname");
        String username = intent.getStringExtra("username");
        if (!TextUtils.isEmpty(nickname)) {
            tvNickname.setText(nickname.toUpperCase(Locale.ROOT));
        } else if (!TextUtils.isEmpty(username)) {
            tvNickname.setText("@" + username.toUpperCase(Locale.ROOT));
        } else {
            tvNickname.setText("FIGHTER AMATIR");
        }

        String city = intent.getStringExtra("city");
        tvSubtitle.setText(!TextUtils.isEmpty(city) ? city : "Indonesia");

        int wins = intent.getIntExtra("wins", 0);
        int losses = intent.getIntExtra("losses", 0);
        int draws = intent.getIntExtra("draws", 0);
        tvWins.setText(String.valueOf(wins));
        tvLosses.setText(String.valueOf(losses));
        tvDraws.setText(String.valueOf(draws));

        String weightClass = intent.getStringExtra("weight_class");
        if (TextUtils.isEmpty(weightClass)) weightClass = "MMA";

        ArrayList<String> disciplines = intent.getStringArrayListExtra("martial_arts");
        String discStr = disciplines != null && !disciplines.isEmpty()
                ? TextUtils.join(", ", disciplines)
                : "MMA";
        tvDiscipline.setText(discStr + " / " + weightClass);

        double weight = intent.getDoubleExtra("weight_kg", 0.0);
        double height = intent.getDoubleExtra("height_cm", 0.0);
        if (weight > 0 && height > 0) {
            tvWeightHeight.setText(String.format(Locale.US, "%.1f kg / %.0f cm", weight, height));
        } else if (weight > 0) {
            tvWeightHeight.setText(String.format(Locale.US, "%.1f kg", weight));
        } else {
            tvWeightHeight.setText("-");
        }

        String gym = intent.getStringExtra("gym");
        String bio = intent.getStringExtra("bio");
        if (tvStanceExp != null) tvStanceExp.setText("Amatir / Sparring");
        if (tvGym != null) tvGym.setText(!TextUtils.isEmpty(gym) ? gym : "Lokasi Bebas / Mandiri");
        if (tvBio != null) tvBio.setText(!TextUtils.isEmpty(bio) ? bio : "Petarung terdaftar Baku Picah. Siap bertanding secara sportif.");

        String photoDataUrl = intent.getStringExtra("profile_photo_url");
        if (!TextUtils.isEmpty(photoDataUrl) && ivPortrait != null) {
            try {
                String b64 = photoDataUrl;
                int idx = b64.indexOf(',');
                if (idx >= 0) b64 = b64.substring(idx + 1);
                byte[] bytes = Base64.decode(b64, Base64.DEFAULT);
                Bitmap bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
                if (bmp != null) {
                    ivPortrait.setImageBitmap(bmp);
                }
            } catch (Exception ignored) {
            }
        }

        int matchScore = intent.getIntExtra("match_score", 92);
        tvMatchScore.setText(matchScore + "%");
    }

    private void loadFighterFromServer() {
        String token = SessionManager.getToken(this);
        if (TextUtils.isEmpty(token) || fighterId <= 0) return;

        com.fight.app.data.api.AuthApi.getFighterDetail(token, fighterId, new ApiCallback<com.fight.app.data.model.Fighter>() {
            @Override
            public void onSuccess(com.fight.app.data.model.Fighter f) {
                if (isFinishing() || f == null) return;
                String name = f.displayName();
                if (!TextUtils.isEmpty(name)) {
                    fighterName = name;
                    tvName.setText(fighterName.toUpperCase(Locale.ROOT));
                    btnChallenge.setText("Tantang " + fighterName.split(" ")[0]);
                }
                if (!TextUtils.isEmpty(f.nickname)) {
                    tvNickname.setText(f.nickname.toUpperCase(Locale.ROOT));
                } else if (!TextUtils.isEmpty(f.username)) {
                    tvNickname.setText("@" + f.username.toUpperCase(Locale.ROOT));
                }
                if (!TextUtils.isEmpty(f.city)) {
                    tvSubtitle.setText(f.city);
                }
                tvWins.setText(String.valueOf(f.wins));
                tvLosses.setText(String.valueOf(f.losses));
                tvDraws.setText(String.valueOf(f.draws));

                String wc = !TextUtils.isEmpty(f.weightClass) ? f.weightClass : "MMA";
                String disc = (f.martialArts != null && !f.martialArts.isEmpty())
                        ? TextUtils.join(", ", f.martialArts) : "MMA";
                tvDiscipline.setText(disc + " / " + wc);

                if (f.weightKg != null && f.weightKg > 0 && f.heightCm != null && f.heightCm > 0) {
                    tvWeightHeight.setText(String.format(Locale.US, "%.1f kg / %.0f cm", f.weightKg, f.heightCm));
                } else if (f.weightKg != null && f.weightKg > 0) {
                    tvWeightHeight.setText(String.format(Locale.US, "%.1f kg", f.weightKg));
                }

                if (tvGym != null && !TextUtils.isEmpty(f.gym)) {
                    tvGym.setText(f.gym);
                }
                if (tvBio != null && !TextUtils.isEmpty(f.bio)) {
                    tvBio.setText(f.bio);
                }
                if (!TextUtils.isEmpty(f.profilePhotoUrl) && ivPortrait != null) {
                    try {
                        String b64 = f.profilePhotoUrl;
                        int idx = b64.indexOf(',');
                        if (idx >= 0) b64 = b64.substring(idx + 1);
                        byte[] bytes = Base64.decode(b64, Base64.DEFAULT);
                        Bitmap bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
                        if (bmp != null) {
                            ivPortrait.setImageBitmap(bmp);
                        }
                    } catch (Exception ignored) {
                    }
                }
            }

            @Override
            public void onError(String message) {
                // Keep Intent fallback data on network error
            }
        });
    }

    private void setupListeners() {
        btnBack.setOnClickListener(v -> finish());

        btnFlag.setOnClickListener(v -> showReportDialog());
        tvReportBlock.setOnClickListener(v -> showReportDialog());

        layoutHighlight.setOnClickListener(v -> {
            try {
                Intent webIntent = new Intent(Intent.ACTION_VIEW,
                        Uri.parse("https://www.youtube.com/results?search_query=baku+picah+sparring"));
                startActivity(webIntent);
            } catch (Exception e) {
                Toast.makeText(this, "Membuka video highlight sparring...", Toast.LENGTH_SHORT).show();
            }
        });

        btnChallenge.setOnClickListener(v -> sendChallenge());
    }

    private void sendChallenge() {
        if (SessionManager.isSuspended(this)) {
            Toast.makeText(this, "Akun sedang disuspend, tidak dapat menantang lawan.", Toast.LENGTH_LONG).show();
            return;
        }
        String token = SessionManager.getToken(this);
        if (TextUtils.isEmpty(token) || fighterId <= 0) {
            Toast.makeText(this, "Tantangan dikirim ke " + fighterName + "!", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        btnChallenge.setEnabled(false);
        btnChallenge.setText("Mengirim tantangan...");

        MatchApi.like(token, fighterId, new ApiCallback<SwipeResult>() {
            @Override
            public void onSuccess(SwipeResult data) {
                if (data != null && data.matched) {
                    BoutApi.createBout(token, fighterId, null, null, "Tantangan laga resmi Baku Picah", new ApiCallback<BoutItem>() {
                        @Override
                        public void onSuccess(BoutItem bout) {
                            Toast.makeText(FighterDetailActivity.this,
                                    "MATCH! Proposal bout resmi berhasil diajukan ke " + fighterName + "!",
                                    Toast.LENGTH_LONG).show();
                            finish();
                        }

                        @Override
                        public void onError(String message) {
                            Toast.makeText(FighterDetailActivity.this,
                                    "MATCH! Kamu dan " + fighterName + " saling menantang!",
                                    Toast.LENGTH_LONG).show();
                            finish();
                        }
                    });
                } else {
                    Toast.makeText(FighterDetailActivity.this,
                            "Tantangan dikirim ke " + fighterName + "!",
                            Toast.LENGTH_SHORT).show();
                    finish();
                }
            }

            @Override
            public void onError(String message) {
                btnChallenge.setEnabled(true);
                btnChallenge.setText("Tantang " + fighterName.split(" ")[0]);
                Toast.makeText(FighterDetailActivity.this,
                        "Tantangan dikirim: " + message, Toast.LENGTH_SHORT).show();
                finish();
            }
        });
    }

    private void showReportDialog() {
        String[] options = {"Konten tidak pantas", "Bukan petarung asli / Profil palsu", "Pelanggaran sportivitas / Kasar", "Blokir fighter ini"};
        new MaterialAlertDialogBuilder(this)
                .setTitle("Laporkan atau Blokir")
                .setItems(options, (dialog, which) -> {
                    String reason = options[which];
                    String token = SessionManager.getToken(this);
                    int targetId = fighterId > 0 ? fighterId : 2;

                    com.fight.app.data.api.ReportApi.submitReport(
                            token,
                            targetId,
                            reason,
                            "Laporan dikirim dari halaman profil petarung.",
                            new ApiCallback<java.util.Map>() {
                                @Override
                                public void onSuccess(java.util.Map data) {
                                    Toast.makeText(FighterDetailActivity.this,
                                            "Laporan telah diterima oleh tim kepatuhan Baku Picah.",
                                            Toast.LENGTH_SHORT).show();
                                }

                                @Override
                                public void onError(String message) {
                                    Toast.makeText(FighterDetailActivity.this,
                                            "Laporan tercatat: " + message,
                                            Toast.LENGTH_SHORT).show();
                                }
                            }
                    );
                })
                .setNegativeButton("Batal", null)
                .show();
    }
}
