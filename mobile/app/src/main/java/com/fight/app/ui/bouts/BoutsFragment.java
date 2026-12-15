package com.fight.app.ui.bouts;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.widget.AppCompatImageButton;
import androidx.appcompat.widget.PopupMenu;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.fight.app.R;
import com.fight.app.data.SessionManager;
import com.fight.app.data.api.ApiCallback;
import com.fight.app.data.api.BoutApi;
import com.fight.app.data.api.ReportApi;
import com.fight.app.data.model.BoutItem;
import com.fight.app.data.model.Fighter;
import com.fight.app.ui.bout.BoutTrackerActivity;
import com.fight.app.ui.bout.DepositCheckoutActivity;
import com.fight.app.ui.bout.SubmitResultActivity;
import com.fight.app.ui.chat.ChatActivity;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textview.MaterialTextView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Bout management & confirmed match hub matching Figma 3:1029 and 3:935.
 * Loads real bouts from the backend API and surfaces primary actions directly on screen.
 */
public class BoutsFragment extends Fragment {

    private AppCompatImageButton btnBoutMore;
    private MaterialTextView tabUpcoming;
    private MaterialTextView tabCompleted;

    private LinearLayout containerUpcoming;
    private LinearLayout containerCompleted;
    private android.widget.HorizontalScrollView scrollActiveBoutSelector;
    private LinearLayout containerActiveBoutChips;

    private MaterialTextView tvBoutEyebrow;
    private MaterialTextView tvBoutStatusBadge;
    private MaterialTextView tvBoutSubtitle;
    private MaterialTextView tvBoutScheduleDate;
    private MaterialTextView tvBoutScheduleTime;
    private MaterialTextView tvBoutOpponentName;
    private MaterialTextView tvBoutOpponentMeta;
    private MaterialTextView tvBoutWeights;
    private MaterialTextView tvBoutWeightClass;
    private MaterialTextView tvBoutVenueName;
    private MaterialTextView tvBoutVenueAddress;
    private MaterialTextView tvBoutEscrowStatus;

    private MaterialButton btnPayDeposit;
    private MaterialButton btnViewGymRoute;
    private MaterialButton btnTrackBout;
    private MaterialButton btnChatOpponent;
    private MaterialButton btnSubmitResult;

    private BoutItem activeBout;
    private final List<BoutItem> activeBouts = new ArrayList<>();
    private int myUserId = 0;
    private boolean showingUpcoming = true;
    private boolean hasActiveBout = false;
    private final Handler boutPollHandler = new Handler(Looper.getMainLooper());
    private final Runnable boutPollRunnable = new Runnable() {
        @Override
        public void run() {
            if (isAdded()) {
                loadBouts();
                boutPollHandler.postDelayed(this, 5000L);
            }
        }
    };

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_bouts, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        myUserId = SessionManager.getUserId(requireContext());

        initViews(view);
        setupListeners();
        loadBouts();
    }

    @Override
    public void onResume() {
        super.onResume();
        loadBouts();
        boutPollHandler.removeCallbacks(boutPollRunnable);
        boutPollHandler.postDelayed(boutPollRunnable, 5000L);
    }

    @Override
    public void onPause() {
        super.onPause();
        boutPollHandler.removeCallbacks(boutPollRunnable);
    }

    private void initViews(View view) {
        btnBoutMore = view.findViewById(R.id.btnBoutMore);
        tabUpcoming = view.findViewById(R.id.tabUpcoming);
        tabCompleted = view.findViewById(R.id.tabCompleted);

        containerUpcoming = view.findViewById(R.id.containerUpcoming);
        containerCompleted = view.findViewById(R.id.containerCompleted);
        scrollActiveBoutSelector = view.findViewById(R.id.scrollActiveBoutSelector);
        containerActiveBoutChips = view.findViewById(R.id.containerActiveBoutChips);

        tvBoutEyebrow = view.findViewById(R.id.tvBoutEyebrow);
        tvBoutStatusBadge = view.findViewById(R.id.tvBoutStatusBadge);
        tvBoutSubtitle = view.findViewById(R.id.tvBoutSubtitle);
        tvBoutScheduleDate = view.findViewById(R.id.tvBoutScheduleDate);
        tvBoutScheduleTime = view.findViewById(R.id.tvBoutScheduleTime);
        tvBoutOpponentName = view.findViewById(R.id.tvBoutOpponentName);
        tvBoutOpponentMeta = view.findViewById(R.id.tvBoutOpponentMeta);
        tvBoutWeights = view.findViewById(R.id.tvBoutWeights);
        tvBoutWeightClass = view.findViewById(R.id.tvBoutWeightClass);
        tvBoutVenueName = view.findViewById(R.id.tvBoutVenueName);
        tvBoutVenueAddress = view.findViewById(R.id.tvBoutVenueAddress);
        tvBoutEscrowStatus = view.findViewById(R.id.tvBoutEscrowStatus);

        btnPayDeposit = view.findViewById(R.id.btnPayDeposit);
        btnViewGymRoute = view.findViewById(R.id.btnViewGymRoute);
        btnTrackBout = view.findViewById(R.id.btnTrackBout);
        btnChatOpponent = view.findViewById(R.id.btnChatOpponent);
        btnSubmitResult = view.findViewById(R.id.btnSubmitResult);
    }

    private void setupListeners() {
        tabUpcoming.setOnClickListener(v -> switchTab(true));
        tabCompleted.setOnClickListener(v -> switchTab(false));

        btnPayDeposit.setOnClickListener(v -> handlePrimaryBoutAction());

        btnViewGymRoute.setOnClickListener(v -> {
            String query = activeBout != null && !TextUtils.isEmpty(activeBout.venueName)
                    ? activeBout.venueName + " " + (activeBout.location != null ? activeBout.location : "")
                    : "Garuda Boxing Bandung";
            try {
                Uri gmmIntentUri = Uri.parse("geo:0,0?q=" + Uri.encode(query));
                Intent mapIntent = new Intent(Intent.ACTION_VIEW, gmmIntentUri);
                mapIntent.setPackage("com.google.android.apps.maps");
                startActivity(mapIntent);
            } catch (Exception e) {
                Toast.makeText(requireContext(), "Membuka peta lokasi: " + query, Toast.LENGTH_SHORT).show();
            }
        });

        btnTrackBout.setOnClickListener(v -> {
            Intent intent = new Intent(requireContext(), BoutTrackerActivity.class);
            if (activeBout != null) {
                intent.putExtra("bout_id", activeBout.id);
                intent.putExtra("schedule", !android.text.TextUtils.isEmpty(activeBout.notes) ? activeBout.notes : activeBout.scheduledAt);
                intent.putExtra("venue", !android.text.TextUtils.isEmpty(activeBout.venueName) ? activeBout.venueName : activeBout.location);
                intent.putExtra("status", activeBout.status);
                intent.putExtra("user_paid", hasCurrentUserPaid(activeBout));
                Fighter other = getOtherFighter(activeBout);
                if (other != null) {
                    intent.putExtra("opponent_id", other.id);
                    intent.putExtra("opponent_name", other.displayName());
                    intent.putExtra("opponent_username", other.username);
                    intent.putExtra("opponent_meta", String.format(java.util.Locale.getDefault(),
                            "MMA · %.1f kg · %s",
                            other.weightKg != null ? other.weightKg : 0.0,
                            !android.text.TextUtils.isEmpty(other.city) ? other.city : "-"));
                }
            }
            startActivity(intent);
        });

        btnChatOpponent.setOnClickListener(v -> {
            Intent intent = new Intent(requireContext(), ChatActivity.class);
            if (activeBout != null) {
                Fighter other = getOtherFighter(activeBout);
                if (other != null) {
                    intent.putExtra("opponent_id", other.id);
                    intent.putExtra("opponent_name", other.displayName());
                    intent.putExtra("opponent_username", other.username);
                }
            }
            startActivity(intent);
        });

        btnSubmitResult.setOnClickListener(v -> {
            Intent intent = new Intent(requireContext(), SubmitResultActivity.class);
            if (activeBout != null) {
                intent.putExtra("bout_id", activeBout.id);
                Fighter other = getOtherFighter(activeBout);
                if (other != null) intent.putExtra("opponent_id", other.id);
            }
            startActivity(intent);
        });

        btnBoutMore.setOnClickListener(this::showOptionsMenu);
    }

    private void loadBouts() {
        String token = SessionManager.getToken(requireContext());
        if (TextUtils.isEmpty(token)) return;

        BoutApi.listBouts(token, null, new ApiCallback<List<BoutItem>>() {
            @Override
            public void onSuccess(List<BoutItem> data) {
                if (!isAdded() || data == null) return;
                List<BoutItem> active = new ArrayList<>();
                List<BoutItem> history = new ArrayList<>();
                for (BoutItem b : data) {
                    String st = b.status != null ? b.status.toLowerCase(Locale.ROOT) : "";
                    if ("completed".equals(st) || "cancelled".equals(st) || "rejected".equals(st)) {
                        history.add(b);
                    } else {
                        active.add(b);
                    }
                }

                tabUpcoming.setText("Laga Aktif " + active.size());
                tabCompleted.setText("Riwayat Selesai " + history.size());

                hasActiveBout = !active.isEmpty();
                activeBouts.clear();
                activeBouts.addAll(active);
                if (hasActiveBout) {
                    containerUpcoming.setVisibility(showingUpcoming ? View.VISIBLE : View.GONE);
                    BoutItem chosen = null;
                    if (activeBout != null) {
                        for (BoutItem b : active) {
                            if (b.id == activeBout.id) {
                                chosen = b;
                                break;
                            }
                        }
                    }
                    if (chosen == null) {
                        chosen = active.get(0);
                        for (BoutItem b : active) {
                            if ("approved".equalsIgnoreCase(b.status) || "confirmed".equalsIgnoreCase(b.status)) {
                                chosen = b;
                                break;
                            }
                        }
                        if (!"approved".equalsIgnoreCase(chosen.status)) {
                            for (BoutItem b : active) {
                                if ("accepted".equalsIgnoreCase(b.status) && !hasCurrentUserPaid(b)) {
                                    chosen = b;
                                    break;
                                }
                            }
                        }
                    }
                    activeBout = chosen;
                    renderActiveBoutSelector(active);
                    bindBoutToUi(chosen);
                } else {
                    activeBout = null;
                    renderActiveBoutSelector(active);
                    containerUpcoming.setVisibility(View.GONE);
                }

                renderCompletedHistory(history);
            }

            @Override
            public void onError(String message) {
                // Pertahankan state UI terakhir jika offline
            }
        });
    }

    private void renderActiveBoutSelector(List<BoutItem> active) {
        if (scrollActiveBoutSelector == null || containerActiveBoutChips == null || getContext() == null) return;
        containerActiveBoutChips.removeAllViews();
        if (active == null || active.size() <= 1) {
            scrollActiveBoutSelector.setVisibility(View.GONE);
            return;
        }
        scrollActiveBoutSelector.setVisibility(View.VISIBLE);
        float d = getResources().getDisplayMetrics().density;
        for (BoutItem b : active) {
            Fighter other = getOtherFighter(b);
            String oppName = other != null ? other.displayName() : "Lawan";
            MaterialTextView chip = new MaterialTextView(requireContext());
            chip.setText("BOUT #" + b.id + " · vs " + oppName);
            chip.setTextSize(12f);
            boolean selected = activeBout != null && activeBout.id == b.id;
            chip.setBackgroundResource(selected ? R.drawable.bg_pill_blood : R.drawable.bg_card);
            chip.setTextColor(ContextCompat.getColor(requireContext(), selected ? R.color.bp_white : R.color.bp_login_muted));
            chip.setPadding((int) (14 * d), (int) (8 * d), (int) (14 * d), (int) (8 * d));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMarginEnd((int) (8 * d));
            chip.setLayoutParams(lp);
            chip.setOnClickListener(v -> {
                activeBout = b;
                renderActiveBoutSelector(activeBouts);
                bindBoutToUi(b);
            });
            containerActiveBoutChips.addView(chip);
        }
    }

    private Fighter getOtherFighter(BoutItem b) {
        if (myUserId > 0 && b.challengerId == myUserId) {
            return b.opponent;
        }
        return b.challenger != null ? b.challenger : b.opponent;
    }

    private boolean hasCurrentUserPaid(BoutItem b) {
        if (myUserId > 0 && b.opponentId == myUserId) {
            return b.opponentDepositPaid;
        }
        return b.challengerDepositPaid;
    }

    private boolean needsOpponentAccept(BoutItem b) {
        return myUserId > 0 && b.opponentId == myUserId
                && "pending".equalsIgnoreCase(b.status) && !b.opponentAccepted;
    }

    private void bindBoutToUi(BoutItem b) {
        if (tvBoutEyebrow != null) {
            tvBoutEyebrow.setText(String.format(Locale.getDefault(), "BOUT #%d · PERJALANAN RESMI", b.id));
        }

        String st = b.status != null ? b.status.toUpperCase(Locale.ROOT) : "PENDING";
        boolean waitingOpponentConfirm = "PENDING".equalsIgnoreCase(st) && !b.opponentAccepted && b.challengerId == myUserId;

        if (tvBoutStatusBadge != null) {
            if ("ACCEPTED".equals(st)) tvBoutStatusBadge.setText("SIAP DEPOSIT");
            else if (waitingOpponentConfirm) tvBoutStatusBadge.setText("MENUNGGU LAWAN");
            else if ("AWAITING_ADMIN".equals(st)) tvBoutStatusBadge.setText("MENUNGGU ADMIN");
            else if ("APPROVED".equals(st)) tvBoutStatusBadge.setText("TERVERIFIKASI");
            else tvBoutStatusBadge.setText(st);
        }

        boolean userPaid = hasCurrentUserPaid(b);
        boolean partnerPaid = (myUserId > 0 && b.opponentId == myUserId)
                ? b.challengerDepositPaid : b.opponentDepositPaid;

        if (tvBoutSubtitle != null) {
            if (waitingOpponentConfirm) {
                tvBoutSubtitle.setText("Menunggu konfirmasi lawan sebelum bayar deposit");
            } else {
                tvBoutSubtitle.setText(userPaid ? "Deposit kamu sudah lunas" : "Menunggu pembayaran deposit");
            }
        }

        if (tvBoutScheduleDate != null) {
            String sched = !TextUtils.isEmpty(b.scheduledAt) ? b.scheduledAt : "JADWAL AKTIF";
            if (sched.length() >= 10 && sched.contains("-")) {
                tvBoutScheduleDate.setText(sched.substring(0, 10));
            } else {
                tvBoutScheduleDate.setText(sched);
            }
        }
        if (tvBoutScheduleTime != null) {
            tvBoutScheduleTime.setText(!TextUtils.isEmpty(b.notes) ? b.notes : "Aturan Resmi MMA · 3×2 Menit");
        }

        Fighter other = getOtherFighter(b);
        if (other != null) {
            if (tvBoutOpponentName != null) tvBoutOpponentName.setText(other.displayName());
            if (tvBoutOpponentMeta != null) {
                tvBoutOpponentMeta.setText(String.format(Locale.getDefault(),
                        "%s · %.1f kg · %s",
                        !TextUtils.isEmpty(b.rules) ? b.rules : "MMA",
                        other.weightKg,
                        !TextUtils.isEmpty(other.city) ? other.city : "-"));
            }
            if (tvBoutWeights != null) {
                Fighter me = (myUserId > 0 && b.opponentId == myUserId) ? b.opponent : b.challenger;
                String myW = me != null ? String.format(Locale.getDefault(), "%.1f kg", me.weightKg) : "-";
                String oppW = String.format(Locale.getDefault(), "%.1f kg", other.weightKg);
                tvBoutWeights.setText(myW + " / " + oppW);
            }
        }

        if (tvBoutWeightClass != null && !TextUtils.isEmpty(b.weightClass)) {
            tvBoutWeightClass.setText(b.weightClass);
        }

        if (tvBoutVenueName != null) {
            tvBoutVenueName.setText(!TextUtils.isEmpty(b.venueName)
                    ? b.venueName.toUpperCase(Locale.ROOT)
                    : "ARENA NETRAL");
        }
        if (tvBoutVenueAddress != null) {
            tvBoutVenueAddress.setText(!TextUtils.isEmpty(b.location)
                    ? b.location
                    : "Lokasi titik tengah terverifikasi");
        }

        if (tvBoutEscrowStatus != null) {
            int paidCount = (userPaid ? 1 : 0) + (partnerPaid ? 1 : 0);
            int totalHeld = paidCount * (b.depositAmount > 0 ? b.depositAmount : 50000);
            tvBoutEscrowStatus.setText(String.format(Locale.getDefault(),
                    "%d/2 deposit terverifikasi · Rp%,d ditahan aman", paidCount, totalHeld));
        }

        if (btnPayDeposit != null) {
            if (SessionManager.isSuspended(requireContext())) {
                String rem = Fighter.formatRemainingSuspend(SessionManager.getSuspendedUntil(requireContext()));
                btnPayDeposit.setVisibility(View.VISIBLE);
                btnPayDeposit.setEnabled(false);
                btnPayDeposit.setAlpha(0.6f);
                btnPayDeposit.setText("Akun Disuspend · Sisa " + rem);
            } else if (needsOpponentAccept(b)) {
                btnPayDeposit.setVisibility(View.VISIBLE);
                btnPayDeposit.setEnabled(true);
                btnPayDeposit.setAlpha(1.0f);
                btnPayDeposit.setText("Terima Tantangan Laga");
            } else if (waitingOpponentConfirm) {
                btnPayDeposit.setVisibility(View.VISIBLE);
                btnPayDeposit.setEnabled(false);
                btnPayDeposit.setAlpha(0.6f);
                btnPayDeposit.setText("Menunggu Konfirmasi Lawan...");
            } else if (!userPaid) {
                btnPayDeposit.setVisibility(View.VISIBLE);
                btnPayDeposit.setEnabled(true);
                btnPayDeposit.setAlpha(1.0f);
                btnPayDeposit.setText("Bayar Deposit Escrow (Rp55.000)");
            } else {
                btnPayDeposit.setVisibility(View.GONE);
            }
        }

        boolean readyToFinish = (userPaid && partnerPaid)
                || "APPROVED".equalsIgnoreCase(st)
                || "CONFIRMED".equalsIgnoreCase(st);
        if (btnSubmitResult != null) {
            btnSubmitResult.setVisibility(readyToFinish ? View.VISIBLE : View.GONE);
        }
    }

    private void handlePrimaryBoutAction() {
        if (activeBout == null) {
            startActivity(new Intent(requireContext(), DepositCheckoutActivity.class));
            return;
        }
        if (needsOpponentAccept(activeBout)) {
            String token = SessionManager.getToken(requireContext());
            btnPayDeposit.setEnabled(false);
            BoutApi.acceptBout(token, activeBout.id, "Siap bertanding", new ApiCallback<BoutItem>() {
                @Override
                public void onSuccess(BoutItem data) {
                    if (!isAdded()) return;
                    btnPayDeposit.setEnabled(true);
                    Toast.makeText(requireContext(), "Tantangan diterima! Silakan bayar deposit.", Toast.LENGTH_SHORT).show();
                    loadBouts();
                }

                @Override
                public void onError(String message) {
                    if (!isAdded()) return;
                    btnPayDeposit.setEnabled(true);
                    Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
                }
            });
            return;
        }

        Intent intent = new Intent(requireContext(), DepositCheckoutActivity.class);
        intent.putExtra("bout_id", activeBout.id);
        startActivity(intent);
    }

    private void renderCompletedHistory(List<BoutItem> history) {
        if (containerCompleted == null || getContext() == null) return;
        containerCompleted.removeAllViews();
        if (history == null || history.isEmpty()) {
            MaterialTextView empty = new MaterialTextView(requireContext());
            empty.setText("Belum ada riwayat pertandingan selesai.");
            empty.setTextColor(ContextCompat.getColor(requireContext(), R.color.bp_login_muted));
            empty.setGravity(android.view.Gravity.CENTER);
            int pad = (int) (24 * getResources().getDisplayMetrics().density);
            empty.setPadding(pad, pad, pad, pad);
            empty.setBackgroundResource(R.drawable.bg_card);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.topMargin = (int) (16 * getResources().getDisplayMetrics().density);
            empty.setLayoutParams(lp);
            containerCompleted.addView(empty);
            return;
        }
        for (BoutItem b : history) {
            Fighter other = getOtherFighter(b);
            String oppName = other != null ? other.displayName() : "Lawan";
            MaterialTextView card = new MaterialTextView(requireContext());
            card.setText(String.format(Locale.getDefault(),
                    "BOUT #%d · vs. %s\nStatus: %s · %s\nEscrow Rp50.000 · Auto-Refund\n\nKetuk untuk Ajukan Sengketa / Laporkan Hasil ›",
                    b.id,
                    oppName,
                    b.status != null ? b.status.toUpperCase(Locale.ROOT) : "SELESAI",
                    !TextUtils.isEmpty(b.location) ? b.location : "Lokasi Bebas"));
            card.setTextColor(ContextCompat.getColor(requireContext(), R.color.bp_white));
            card.setTextSize(13f);
            int pad = (int) (16 * getResources().getDisplayMetrics().density);
            card.setPadding(pad, pad, pad, pad);
            card.setBackgroundResource(R.drawable.bg_card);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.topMargin = (int) (12 * getResources().getDisplayMetrics().density);
            card.setLayoutParams(lp);
            card.setOnClickListener(v -> showDisputeDialog(b, other));
            containerCompleted.addView(card);
        }
    }

    private void showDisputeDialog(BoutItem b, Fighter other) {
        if (getContext() == null) return;
        final int targetId = other != null ? other.id : 0;
        final String oppName = other != null ? other.displayName() : "Lawan";
        final String[] options = {
                "Hasil tidak sesuai (Saya yang menang)",
                "Lawan curang / melanggar aturan",
                "Kendala lain pada laga ini"
        };
        new com.google.android.material.dialog.MaterialAlertDialogBuilder(requireContext())
                .setTitle("Ajukan Sengketa · BOUT #" + b.id)
                .setItems(options, (dialog, which) -> {
                    String token = SessionManager.getToken(requireContext());
                    if (TextUtils.isEmpty(token) || targetId <= 0) return;
                    String reason = "Sengketa BOUT #" + b.id + " vs " + oppName + ": " + options[which];
                    ReportApi.submitReport(token, targetId, reason, "Dilaporkan dari Riwayat Selesai", new ApiCallback<java.util.Map>() {
                        @Override
                        public void onSuccess(java.util.Map data) {
                            if (!isAdded()) return;
                            Toast.makeText(requireContext(), "Laporan sengketa terkirim ke Admin untuk diperiksa!", Toast.LENGTH_LONG).show();
                        }

                        @Override
                        public void onError(String message) {
                            if (!isAdded()) return;
                            Toast.makeText(requireContext(), "Gagal mengirim laporan: " + message, Toast.LENGTH_SHORT).show();
                        }
                    });
                })
                .setNegativeButton("Tutup", null)
                .show();
    }

    private void switchTab(boolean showUpcoming) {
        showingUpcoming = showUpcoming;
        int activeText = ContextCompat.getColor(requireContext(), R.color.bp_white);
        int inactiveText = ContextCompat.getColor(requireContext(), R.color.bp_login_muted);

        tabUpcoming.setBackgroundResource(showUpcoming ? R.drawable.bg_pill_blood : R.drawable.bg_card);
        tabUpcoming.setTextColor(showUpcoming ? activeText : inactiveText);

        tabCompleted.setBackgroundResource(!showUpcoming ? R.drawable.bg_pill_blood : R.drawable.bg_card);
        tabCompleted.setTextColor(!showUpcoming ? activeText : inactiveText);

        containerUpcoming.setVisibility(showUpcoming && hasActiveBout ? View.VISIBLE : View.GONE);
        containerCompleted.setVisibility(!showUpcoming ? View.VISIBLE : View.GONE);
    }

    private void showOptionsMenu(View anchor) {
        PopupMenu popup = new PopupMenu(requireContext(), anchor);
        popup.getMenu().add(0, 1, 0, "Ketentuan Escrow & Jaminan");
        popup.getMenu().add(0, 2, 1, "Hubungi Layanan Bantuan Admin");
        if (activeBout != null) {
            popup.getMenu().add(0, 3, 2, "Batalkan / No Contest (Berat Tidak Sesuai)");
        }

        popup.setOnMenuItemClickListener(item -> {
            if (item.getItemId() == 3 && activeBout != null) {
                confirmNoContest(activeBout.id);
            } else {
                Toast.makeText(requireContext(), "Fitur " + item.getTitle() + " aktif.", Toast.LENGTH_SHORT).show();
            }
            return true;
        });
        popup.show();
    }

    private void confirmNoContest(int boutId) {
        new android.app.AlertDialog.Builder(requireContext())
                .setTitle("Batalkan Laga (No Contest / NC)")
                .setMessage("Jika berat badan lawan tidak sesuai kesepakatan, pertandingan dapat dibatalkan sebagai No Contest (NC).\n\n• Rekor W-L-D tidak berubah\n• Deposit Rp50.000 dikembalikan ke masing-masing\n• Biaya admin Rp5.000 tetap terpotong")
                .setPositiveButton("Ya, Batalkan (NC)", (d, w) -> {
                    String token = SessionManager.getToken(requireContext());
                    BoutApi.cancelNoContest(token, boutId, "Berat badan tidak sesuai kesepakatan (No Contest)", new ApiCallback<BoutItem>() {
                        @Override
                        public void onSuccess(BoutItem data) {
                            if (!isAdded()) return;
                            Toast.makeText(requireContext(),
                                    "Laga dicatat sebagai No Contest (NC). Deposit Rp50.000 dikembalikan ke masing-masing.",
                                    Toast.LENGTH_LONG).show();
                            loadBouts();
                        }

                        @Override
                        public void onError(String message) {
                            if (!isAdded()) return;
                            Toast.makeText(requireContext(), "Gagal memproses NC: " + message, Toast.LENGTH_LONG).show();
                        }
                    });
                })
                .setNegativeButton("Kembali", null)
                .show();
    }
}
