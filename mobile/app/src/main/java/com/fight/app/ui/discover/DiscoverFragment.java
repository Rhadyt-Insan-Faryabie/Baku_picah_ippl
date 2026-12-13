package com.fight.app.ui.discover;

import android.app.AlertDialog;
import android.app.Dialog;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.Base64;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.ArrayAdapter;
import android.widget.CheckBox;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.Spinner;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.widget.AppCompatImageButton;
import androidx.appcompat.widget.AppCompatImageView;
import androidx.fragment.app.Fragment;

import com.fight.app.R;
import com.fight.app.data.SessionManager;
import com.fight.app.data.api.ApiCallback;
import com.fight.app.data.api.BoutApi;
import com.fight.app.data.api.MatchApi;
import com.fight.app.data.model.BoutItem;
import com.fight.app.data.model.Fighter;
import com.fight.app.data.model.OpponentCard;
import com.fight.app.data.model.SwipeResult;
import com.fight.app.ui.chat.ChatActivity;
import com.fight.app.ui.detail.FighterDetailActivity;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.Chip;
import com.google.android.material.textview.MaterialTextView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * AI-powered fighter discovery feed (Figma 3:356).
 * Shows interactive fighter swipe card with compatibility score, reasons, and like/pass actions.
 * Displays mutual match popup (Figma 3:514) on successful reciprocal match.
 */
public class DiscoverFragment extends Fragment {

    private MaterialTextView tvDiscoveryLocation;
    private AppCompatImageButton btnFilter;
    private Chip chipFilterSameClass;
    private Chip chipFilterMMA;
    private Chip chipFilterLevel;

    private ProgressBar progressBarDiscovery;
    private LinearLayout layoutEmpty;
    private MaterialButton btnReload;

    private FrameLayout flCardContainer;
    private AppCompatImageView ivOpponentPortrait;
    private MaterialTextView tvMatchScore;
    private MaterialTextView tvOpponentNickname;
    private MaterialTextView tvOpponentName;
    private MaterialTextView tvOpponentMeta;
    private MaterialTextView tvOpponentLocation;
    private MaterialTextView tvOpponentRecord;
    private MaterialTextView tvOpponentWeight;

    private LinearLayout layoutAiReason;
    private MaterialTextView tvMatchReasons;

    private LinearLayout layoutActionButtons;
    private AppCompatImageButton btnPass;
    private AppCompatImageButton btnChallenge;
    private AppCompatImageButton btnViewDetail;

    // Recommendation Queue
    private final List<OpponentCard> queue = new ArrayList<>();
    private boolean isLoading = false;
    private boolean sameWeightClassOnly = false;
    private boolean sameCityOnly = true;
    private boolean mmaOnly = false;
    private String selectedCity = "";

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState
    ) {
        return inflater.inflate(R.layout.fragment_discover, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        initViews(view);
        setupListeners();
        loadRecommendations();
    }

    private void initViews(View view) {
        tvDiscoveryLocation = view.findViewById(R.id.tvDiscoveryLocation);
        btnFilter = view.findViewById(R.id.btnFilter);
        chipFilterSameClass = view.findViewById(R.id.chipFilterSameClass);
        chipFilterMMA = view.findViewById(R.id.chipFilterMMA);
        chipFilterLevel = view.findViewById(R.id.chipFilterLevel);

        progressBarDiscovery = view.findViewById(R.id.progressBarDiscovery);
        layoutEmpty = view.findViewById(R.id.layoutEmpty);
        btnReload = view.findViewById(R.id.btnReload);

        flCardContainer = view.findViewById(R.id.flCardContainer);
        ivOpponentPortrait = view.findViewById(R.id.ivOpponentPortrait);
        tvMatchScore = view.findViewById(R.id.tvMatchScore);
        tvOpponentNickname = view.findViewById(R.id.tvOpponentNickname);
        tvOpponentName = view.findViewById(R.id.tvOpponentName);
        tvOpponentMeta = view.findViewById(R.id.tvOpponentMeta);
        tvOpponentLocation = view.findViewById(R.id.tvOpponentLocation);
        tvOpponentRecord = view.findViewById(R.id.tvOpponentRecord);
        tvOpponentWeight = view.findViewById(R.id.tvOpponentWeight);

        layoutAiReason = view.findViewById(R.id.layoutAiReason);
        tvMatchReasons = view.findViewById(R.id.tvMatchReasons);

        layoutActionButtons = view.findViewById(R.id.layoutActionButtons);
        btnPass = view.findViewById(R.id.btnPass);
        btnChallenge = view.findViewById(R.id.btnChallenge);
        btnViewDetail = view.findViewById(R.id.btnViewDetail);
    }

    private void setupListeners() {
        btnPass.setOnClickListener(v -> act("pass"));
        btnChallenge.setOnClickListener(v -> act("like"));
        btnViewDetail.setOnClickListener(v -> openDetail());

        btnReload.setOnClickListener(v -> loadRecommendations());

        chipFilterSameClass.setOnCheckedChangeListener((buttonView, isChecked) -> {
            sameWeightClassOnly = isChecked;
            loadRecommendations();
        });

        chipFilterMMA.setOnCheckedChangeListener((buttonView, isChecked) -> {
            mmaOnly = isChecked;
            loadRecommendations();
        });

        chipFilterLevel.setOnCheckedChangeListener((buttonView, isChecked) -> {
            sameCityOnly = isChecked;
            loadRecommendations();
        });

        View btnLeaderboard = requireView().findViewById(R.id.btnLeaderboard);
        if (btnLeaderboard != null) {
            btnLeaderboard.setOnClickListener(v ->
                    startActivity(new Intent(requireContext(), LeaderboardActivity.class)));
        }

        btnFilter.setOnClickListener(v -> showFilterDialog());
    }

    private void showFilterDialog() {
        if (!isAdded()) return;
        float d = getResources().getDisplayMetrics().density;
        LinearLayout box = new LinearLayout(requireContext());
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding((int) (20 * d), (int) (16 * d), (int) (20 * d), (int) (8 * d));

        List<String> cityItems = new ArrayList<>();
        cityItems.add("Semua Kota (Seluruh Indonesia)");
        String[] allCities = getResources().getStringArray(R.array.bp_cities);
        for (String c : allCities) cityItems.add(c);

        Spinner spFilterCity = new Spinner(requireContext());
        ArrayAdapter<String> adapter = new ArrayAdapter<>(requireContext(), R.layout.item_spinner_dark, cityItems);
        adapter.setDropDownViewResource(R.layout.item_spinner_dark);
        spFilterCity.setPopupBackgroundResource(R.color.bp_surface);
        spFilterCity.setAdapter(adapter);
        if (!selectedCity.isEmpty()) {
            int idx = cityItems.indexOf(selectedCity);
            if (idx >= 0) spFilterCity.setSelection(idx);
        }
        box.addView(spFilterCity);

        CheckBox cbSameClass = new CheckBox(requireContext());
        cbSameClass.setText("Hanya kelas berat yang sama");
        cbSameClass.setChecked(sameWeightClassOnly);
        cbSameClass.setPadding(0, (int) (12 * d), 0, 0);
        box.addView(cbSameClass);

        new AlertDialog.Builder(requireContext())
                .setTitle("Filter Pencarian Lawan")
                .setView(box)
                .setPositiveButton("Terapkan", (dialog, which) -> {
                    int pos = spFilterCity.getSelectedItemPosition();
                    selectedCity = pos > 0 ? cityItems.get(pos) : "";
                    sameWeightClassOnly = cbSameClass.isChecked();
                    chipFilterSameClass.setChecked(sameWeightClassOnly);
                    if (tvDiscoveryLocation != null) {
                        tvDiscoveryLocation.setText(selectedCity.isEmpty()
                                ? "Seluruh Indonesia"
                                : selectedCity + " · Sekitar");
                    }
                    loadRecommendations();
                })
                .setNeutralButton("Reset", (dialog, which) -> {
                    selectedCity = "";
                    sameWeightClassOnly = false;
                    chipFilterSameClass.setChecked(false);
                    if (tvDiscoveryLocation != null) {
                        tvDiscoveryLocation.setText("Seluruh Indonesia");
                    }
                    loadRecommendations();
                })
                .setNegativeButton("Batal", null)
                .show();
    }

    private void loadRecommendations() {
        String token = SessionManager.getToken(requireContext());
        if (token == null || token.isEmpty()) {
            showEmptyState();
            return;
        }

        setLoadingState(true);
        MatchApi.getRecommendations(token, sameWeightClassOnly, sameCityOnly, mmaOnly, selectedCity, 20, new ApiCallback<List<OpponentCard>>() {
            @Override
            public void onSuccess(List<OpponentCard> data) {
                if (!isAdded()) return;
                setLoadingState(false);
                queue.clear();
                if (data != null && !data.isEmpty()) {
                    queue.addAll(data);
                    showCurrentCard();
                } else {
                    showEmptyState();
                }
            }

            @Override
            public void onError(String message) {
                if (!isAdded()) return;
                setLoadingState(false);
                if (queue.isEmpty()) {
                    showEmptyState();
                }
                Toast.makeText(requireContext(), "Gagal memuat daftar petarung: " + message, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void showCurrentCard() {
        if (queue.isEmpty()) {
            showEmptyState();
            return;
        }

        OpponentCard current = queue.get(0);
        Fighter fighter = current.fighter;

        flCardContainer.setVisibility(View.VISIBLE);
        layoutAiReason.setVisibility(View.VISIBLE);
        layoutActionButtons.setVisibility(View.VISIBLE);
        layoutEmpty.setVisibility(View.GONE);

        // Portrait photo from fighter profile (fallback to default training image)
        applyOpponentPhoto(fighter.profilePhotoUrl);

        // Header location update
        if (fighter.city != null && !fighter.city.isEmpty()) {
            tvDiscoveryLocation.setText(fighter.city.toUpperCase(Locale.ROOT) + " · RADIUS 15 KM");
        } else {
            tvDiscoveryLocation.setText("SELURUH KOTA · SEMUA KELAS");
        }

        // Match Score
        tvMatchScore.setText(current.displayScore());

        // Name & Nickname
        String displayName = fighter.displayName().toUpperCase(Locale.ROOT);
        tvOpponentName.setText(displayName);
        tvOpponentNickname.setText("THE CONTENDER");

        // Subline: Age · Martial Arts · Weight Class
        StringBuilder meta = new StringBuilder();
        if (fighter.martialArts != null && !fighter.martialArts.isEmpty()) {
            meta.append(String.join(", ", fighter.martialArts)).append(" · ");
        }
        meta.append(fighter.weightClass != null ? fighter.weightClass : "Catchweight");
        tvOpponentMeta.setText(meta.toString());

        // Location
        String cityText = fighter.city != null ? fighter.city : "Indonesia";
        tvOpponentLocation.setText(cityText + " · Sekitar kotamu");

        // Record & Weight Badges
        tvOpponentRecord.setText(fighter.wins + " W / " + fighter.losses + " L / " + fighter.draws + " D");
        if (fighter.weightKg != null) {
            tvOpponentWeight.setText(String.format(Locale.getDefault(), "%.1f kg · MMA", fighter.weightKg));
        } else {
            tvOpponentWeight.setText("MMA Division");
        }

        // AI Match Reason
        tvMatchReasons.setText(current.displayReasons());

        // Animate card appearance smoothly
        flCardContainer.setAlpha(0.6f);
        flCardContainer.animate().alpha(1.0f).setDuration(200).start();
    }

    private void applyOpponentPhoto(@Nullable String dataUrl) {
        if (ivOpponentPortrait == null) return;
        if (!TextUtils.isEmpty(dataUrl)) {
            try {
                String b64 = dataUrl;
                int commaIdx = b64.indexOf(',');
                if (commaIdx >= 0) b64 = b64.substring(commaIdx + 1);
                byte[] bytes = Base64.decode(b64, Base64.DEFAULT);
                Bitmap bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
                if (bmp != null) {
                    ivOpponentPortrait.setImageBitmap(bmp);
                    return;
                }
            } catch (Exception ignored) {
            }
        }
        ivOpponentPortrait.setImageResource(R.drawable.bp_welcome_training);
    }

    private void act(String action) {
        if (queue.isEmpty() || isLoading) return;
        if ("like".equals(action) && SessionManager.isSuspended(requireContext())) {
            Toast.makeText(requireContext(), "Akun sedang disuspend, tidak dapat menantang lawan.", Toast.LENGTH_LONG).show();
            return;
        }

        OpponentCard current = queue.get(0);
        String name = current.fighter.displayName();
        String token = SessionManager.getToken(requireContext());

        // Card exit animation
        float translationX = "like".equals(action) ? 400f : -400f;
        flCardContainer.animate()
                .translationX(translationX)
                .alpha(0f)
                .setDuration(180)
                .withEndAction(() -> {
                    flCardContainer.setTranslationX(0f);
                    flCardContainer.setAlpha(1f);
                    queue.remove(0);
                    if (queue.isEmpty()) {
                        loadRecommendations();
                    } else {
                        showCurrentCard();
                    }
                })
                .start();

        if (token == null || token.isEmpty()) {
            if ("like".equals(action)) {
                Toast.makeText(requireContext(), "Kamu menantang " + name + "!", Toast.LENGTH_SHORT).show();
            } else {
                Toast.makeText(requireContext(), name + " dilewati.", Toast.LENGTH_SHORT).show();
            }
            return;
        }

        if ("like".equals(action)) {
            MatchApi.like(token, current.fighter.id, new ApiCallback<SwipeResult>() {
                @Override
                public void onSuccess(SwipeResult data) {
                    if (!isAdded()) return;
                    if (data != null && data.matched) {
                        BoutApi.createBout(token, current.fighter.id, null, null, "Laga resmi Mutual Match Baku Picah", true, new ApiCallback<BoutItem>() {
                            @Override
                            public void onSuccess(BoutItem bout) {
                                if (isAdded()) showMutualMatchDialog(current.fighter);
                            }

                            @Override
                            public void onError(String err) {
                                if (isAdded()) showMutualMatchDialog(current.fighter);
                            }
                        });
                    } else {
                        Toast.makeText(requireContext(), "Kamu menantang " + name + ". Menunggu respons mereka.", Toast.LENGTH_SHORT).show();
                    }
                }

                @Override
                public void onError(String message) {
                    if (isAdded() && message != null) {
                        Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show();
                    }
                }
            });
        } else {
            MatchApi.pass(token, current.fighter.id, new ApiCallback<SwipeResult>() {
                @Override
                public void onSuccess(SwipeResult data) {
                    if (!isAdded()) return;
                    Toast.makeText(requireContext(), name + " dilewati.", Toast.LENGTH_SHORT).show();
                }

                @Override
                public void onError(String message) {
                    if (isAdded() && message != null) {
                        Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show();
                    }
                }
            });
        }
    }

    private void showMutualMatchDialog(Fighter opponent) {
        if (!isAdded() || opponent == null) return;
        String opponentName = opponent.displayName();
        Dialog dialog = new Dialog(requireContext());
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setContentView(R.layout.dialog_mutual_match);

        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        }

        MaterialTextView tvMatchOpponent = dialog.findViewById(R.id.tvMatchOpponent);
        MaterialButton btnOpenChat = dialog.findViewById(R.id.btnOpenChat);
        MaterialButton btnContinueDiscovery = dialog.findViewById(R.id.btnContinueDiscovery);

        tvMatchOpponent.setText("Kamu dan " + opponentName + " siap tanding!");

        btnOpenChat.setOnClickListener(v -> {
            dialog.dismiss();
            Intent intent = new Intent(requireContext(), ChatActivity.class);
            intent.putExtra("opponent_id", opponent.id);
            intent.putExtra("opponent_name", opponentName);
            intent.putExtra("opponent_username", opponent.username);
            startActivity(intent);
        });

        btnContinueDiscovery.setOnClickListener(v -> dialog.dismiss());

        dialog.show();
    }

    private void openDetail() {
        if (queue.isEmpty()) return;
        OpponentCard current = queue.get(0);
        Intent intent = new Intent(requireContext(), FighterDetailActivity.class);
        if (current.fighter != null) {
            intent.putExtra("fighter_id", current.fighter.id);
            intent.putExtra("full_name", current.fighter.displayName());
            intent.putExtra("username", current.fighter.username);
            if (!TextUtils.isEmpty(current.fighter.nickname)) {
                intent.putExtra("nickname", current.fighter.nickname);
            }
            intent.putExtra("city", current.fighter.city);
            if (!TextUtils.isEmpty(current.fighter.gym)) {
                intent.putExtra("gym", current.fighter.gym);
            }
            if (!TextUtils.isEmpty(current.fighter.bio)) {
                intent.putExtra("bio", current.fighter.bio);
            }
            if (current.fighter.weightKg != null) intent.putExtra("weight_kg", current.fighter.weightKg);
            if (current.fighter.heightCm != null) intent.putExtra("height_cm", current.fighter.heightCm);
            intent.putExtra("weight_class", current.fighter.weightClass);
            intent.putExtra("wins", current.fighter.wins);
            intent.putExtra("losses", current.fighter.losses);
            intent.putExtra("draws", current.fighter.draws);
            if (current.fighter.martialArts != null) {
                intent.putStringArrayListExtra("martial_arts", new ArrayList<>(current.fighter.martialArts));
            }
            if (!TextUtils.isEmpty(current.fighter.profilePhotoUrl)) {
                intent.putExtra("profile_photo_url", current.fighter.profilePhotoUrl);
            }
        }
        intent.putExtra("match_score", (int) Math.round(current.score * 100));
        startActivity(intent);
    }

    private void setLoadingState(boolean loading) {
        isLoading = loading;
        progressBarDiscovery.setVisibility(loading ? View.VISIBLE : View.GONE);
        if (loading) {
            flCardContainer.setVisibility(View.GONE);
            layoutAiReason.setVisibility(View.GONE);
            layoutActionButtons.setVisibility(View.GONE);
            layoutEmpty.setVisibility(View.GONE);
        }
    }

    private void showEmptyState() {
        flCardContainer.setVisibility(View.GONE);
        layoutAiReason.setVisibility(View.GONE);
        layoutActionButtons.setVisibility(View.GONE);
        layoutEmpty.setVisibility(View.VISIBLE);
    }

    private void showSampleFallback() {
        queue.clear();

        OpponentCard sample = new OpponentCard();
        sample.fighter = new Fighter();
        sample.fighter.id = 1;
        sample.fighter.username = "ardi_saputra";
        sample.fighter.fullName = "Ardi Saputra";
        sample.fighter.city = "Bandung";
        sample.fighter.weightKg = 64.5;
        sample.fighter.heightCm = 172.0;
        sample.fighter.weightClass = "Lightweight";
        sample.fighter.wins = 5;
        sample.fighter.losses = 2;
        sample.fighter.draws = 0;
        sample.fighter.martialArts = new ArrayList<>();
        sample.fighter.martialArts.add("Boxing");
        sample.fighter.martialArts.add("Muay Thai");

        sample.score = 0.92;
        sample.reasons = new ArrayList<>();
        sample.reasons.add("Sama kelas Lightweight");
        sample.reasons.add("Satu kota (Bandung)");
        sample.reasons.add("Kesamaan: Boxing");

        queue.add(sample);
        showCurrentCard();
    }
}
