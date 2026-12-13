package com.fight.app.ui.discover;

import android.graphics.Color;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.fight.app.R;
import com.fight.app.data.SessionManager;
import com.fight.app.data.api.ApiCallback;
import com.fight.app.data.api.AuthApi;
import com.fight.app.data.model.Fighter;
import com.google.android.material.textview.MaterialTextView;

import java.util.List;
import java.util.Locale;

/**
 * Fighter Leaderboard ranked by Wins, Draws, and Losses.
 */
public class LeaderboardActivity extends AppCompatActivity {

    private LinearLayout listContainer;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        float d = getResources().getDisplayMetrics().density;
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(ContextCompat.getColor(this, R.color.bp_bg));

        // Top bar
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding((int) (16 * d), (int) (16 * d), (int) (20 * d), (int) (12 * d));

        MaterialTextView btnBack = new MaterialTextView(this);
        btnBack.setText("←");
        btnBack.setTextColor(Color.WHITE);
        btnBack.setTextSize(22f);
        btnBack.setPadding((int) (8 * d), (int) (4 * d), (int) (14 * d), (int) (4 * d));
        btnBack.setOnClickListener(v -> finish());
        header.addView(btnBack);

        LinearLayout titleBox = new LinearLayout(this);
        titleBox.setOrientation(LinearLayout.VERTICAL);
        MaterialTextView eyebrow = new MaterialTextView(this);
        eyebrow.setText("PERINGKAT RESMI BAKU PICAH");
        eyebrow.setTextColor(ContextCompat.getColor(this, R.color.bp_login_accent));
        eyebrow.setTextSize(11f);
        titleBox.addView(eyebrow);

        MaterialTextView title = new MaterialTextView(this);
        title.setText("LEADERBOARD PETARUNG");
        title.setTextColor(Color.WHITE);
        title.setTextSize(22f);
        title.setTypeface(null, android.graphics.Typeface.BOLD);
        titleBox.addView(title);
        header.addView(titleBox);
        root.addView(header);

        ScrollView scroll = new ScrollView(this);
        scroll.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));
        listContainer = new LinearLayout(this);
        listContainer.setOrientation(LinearLayout.VERTICAL);
        listContainer.setPadding((int) (20 * d), (int) (8 * d), (int) (20 * d), (int) (24 * d));
        scroll.addView(listContainer);
        root.addView(scroll);

        setContentView(root);
        loadLeaderboard();
    }

    private void loadLeaderboard() {
        String token = SessionManager.getToken(this);
        if (TextUtils.isEmpty(token)) return;

        MaterialTextView loading = new MaterialTextView(this);
        loading.setText("Memuat peringkat petarung...");
        loading.setTextColor(ContextCompat.getColor(this, R.color.bp_login_muted));
        listContainer.addView(loading);

        AuthApi.getLeaderboard(token, new ApiCallback<List<Fighter>>() {
            @Override
            public void onSuccess(List<Fighter> data) {
                if (isFinishing()) return;
                renderFighters(data);
            }

            @Override
            public void onError(String message) {
                if (isFinishing()) return;
                // Fallback to /fighters/list and sort locally if /fighters/leaderboard is not deployed yet
                java.lang.reflect.Type listType = new com.google.gson.reflect.TypeToken<List<Fighter>>() {}.getType();
                com.fight.app.data.api.ApiClient.get("/fighters/list", token, listType, new ApiCallback<List<Fighter>>() {
                    @Override
                    public void onSuccess(List<Fighter> data) {
                        if (isFinishing()) return;
                        if (data != null) {
                            java.util.Collections.sort(data, (a, b) -> {
                                if (b.wins != a.wins) return Integer.compare(b.wins, a.wins);
                                if (b.draws != a.draws) return Integer.compare(b.draws, a.draws);
                                return Integer.compare(a.losses, b.losses);
                            });
                        }
                        renderFighters(data);
                    }

                    @Override
                    public void onError(String err) {
                        if (isFinishing()) return;
                        listContainer.removeAllViews();
                        MaterialTextView tvErr = new MaterialTextView(LeaderboardActivity.this);
                        tvErr.setText("Gagal memuat leaderboard: " + (err != null ? err : message));
                        tvErr.setTextColor(ContextCompat.getColor(LeaderboardActivity.this, R.color.bp_login_muted));
                        listContainer.addView(tvErr);
                    }
                });
            }
        });
    }

    private void renderFighters(List<Fighter> data) {
                listContainer.removeAllViews();
                if (data == null || data.isEmpty()) {
                    MaterialTextView empty = new MaterialTextView(LeaderboardActivity.this);
                    empty.setText("Belum ada data petarung.");
                    empty.setTextColor(ContextCompat.getColor(LeaderboardActivity.this, R.color.bp_login_muted));
                    listContainer.addView(empty);
                    return;
                }

                float d = getResources().getDisplayMetrics().density;
                for (int i = 0; i < data.size(); i++) {
                    Fighter f = data.get(i);
                    int rank = i + 1;

                    LinearLayout card = new LinearLayout(LeaderboardActivity.this);
                    card.setOrientation(LinearLayout.HORIZONTAL);
                    card.setGravity(Gravity.CENTER_VERTICAL);
                    card.setBackgroundResource(R.drawable.bg_card);
                    int pad = (int) (14 * d);
                    card.setPadding(pad, pad, pad, pad);
                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                    lp.bottomMargin = (int) (10 * d);
                    card.setLayoutParams(lp);

                    MaterialTextView tvRank = new MaterialTextView(LeaderboardActivity.this);
                    tvRank.setText("#" + rank);
                    tvRank.setTextSize(18f);
                    tvRank.setTypeface(null, android.graphics.Typeface.BOLD);
                    tvRank.setMinWidth((int) (42 * d));
                    if (rank == 1) tvRank.setTextColor(Color.parseColor("#FACC15"));
                    else if (rank == 2) tvRank.setTextColor(Color.parseColor("#E5E7EB"));
                    else if (rank == 3) tvRank.setTextColor(Color.parseColor("#F97316"));
                    else tvRank.setTextColor(ContextCompat.getColor(LeaderboardActivity.this, R.color.bp_login_muted));
                    card.addView(tvRank);

                    LinearLayout info = new LinearLayout(LeaderboardActivity.this);
                    info.setOrientation(LinearLayout.VERTICAL);
                    info.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

                    MaterialTextView tvName = new MaterialTextView(LeaderboardActivity.this);
                    String nick = !TextUtils.isEmpty(f.nickname) ? " · \"" + f.nickname + "\"" : "";
                    tvName.setText(f.displayName() + nick);
                    tvName.setTextColor(Color.WHITE);
                    tvName.setTextSize(15f);
                    tvName.setTypeface(null, android.graphics.Typeface.BOLD);
                    info.addView(tvName);

                    MaterialTextView tvMeta = new MaterialTextView(LeaderboardActivity.this);
                    tvMeta.setText(String.format(Locale.getDefault(), "%s · %s",
                            !TextUtils.isEmpty(f.weightClass) ? f.weightClass : "MMA",
                            !TextUtils.isEmpty(f.city) ? f.city : "Indonesia"));
                    tvMeta.setTextColor(ContextCompat.getColor(LeaderboardActivity.this, R.color.bp_login_muted));
                    tvMeta.setTextSize(12f);
                    info.addView(tvMeta);
                    card.addView(info);

                    MaterialTextView tvRec = new MaterialTextView(LeaderboardActivity.this);
                    tvRec.setText(f.wins + "W-" + f.losses + "L-" + f.draws + "D");
                    tvRec.setTextColor(Color.parseColor("#4ADE80"));
                    tvRec.setTextSize(13f);
                    tvRec.setTypeface(null, android.graphics.Typeface.BOLD);
                    card.addView(tvRec);

                    listContainer.addView(card);
                }
    }
}
