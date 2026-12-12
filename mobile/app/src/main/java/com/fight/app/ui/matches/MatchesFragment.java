package com.fight.app.ui.matches;

import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.util.Base64;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.widget.AppCompatImageButton;
import androidx.appcompat.widget.AppCompatImageView;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.fight.app.R;
import com.fight.app.data.SessionManager;
import com.fight.app.data.api.ApiCallback;
import com.fight.app.data.api.BoutApi;
import com.fight.app.data.api.MatchApi;
import com.fight.app.data.model.BoutItem;
import com.fight.app.data.model.Fighter;
import com.fight.app.data.model.MatchItem;
import com.fight.app.ui.chat.ChatActivity;
import com.fight.app.ui.detail.FighterDetailActivity;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textview.MaterialTextView;

import java.util.ArrayList;
import java.util.List;

/**
 * Match & Messages Inbox matching Figma 3:563.
 * Shows incoming challenges, mutual matches, conversation status, and unread badges.
 */
public class MatchesFragment extends Fragment {

    private AppCompatImageButton btnSearchMatches;
    private MaterialTextView chipFilterAll;
    private MaterialTextView chipFilterUnread;
    private MaterialTextView chipFilterChallenges;

    private LinearLayout layoutIncomingChallenge;
    private MaterialTextView tvIncomingCount;
    private AppCompatImageView ivIncomingAvatar;
    private MaterialTextView tvIncomingName;
    private MaterialTextView tvIncomingSpecs;
    private MaterialButton btnViewChallenge;
    private MaterialButton btnDismissChallenge;

    private ProgressBar progressBarMatches;
    private RecyclerView rvConversations;
    private LinearLayout layoutEmptyMatches;

    private ConversationAdapter adapter;
    private final List<MatchItem> allMatches = new ArrayList<>();
    private final List<MatchItem> incomingChallenges = new ArrayList<>();
    private int currentFilter = 0; // 0: Semua, 1: Unread, 2: Tantangan
    private final Handler pollHandler = new Handler(Looper.getMainLooper());
    private final Runnable pollRunnable = new Runnable() {
        @Override
        public void run() {
            if (isAdded()) {
                loadMatches(true);
                pollHandler.postDelayed(this, 5000L);
            }
        }
    };

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_matches, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        initViews(view);
        setupRecyclerView();
        setupListeners();
    }

    @Override
    public void onResume() {
        super.onResume();
        loadMatches(false);
        pollHandler.removeCallbacks(pollRunnable);
        pollHandler.postDelayed(pollRunnable, 5000L);
    }

    @Override
    public void onPause() {
        super.onPause();
        pollHandler.removeCallbacks(pollRunnable);
    }

    private void initViews(View view) {
        btnSearchMatches = view.findViewById(R.id.btnSearchMatches);
        chipFilterAll = view.findViewById(R.id.chipFilterAll);
        chipFilterUnread = view.findViewById(R.id.chipFilterUnread);
        chipFilterChallenges = view.findViewById(R.id.chipFilterChallenges);

        layoutIncomingChallenge = view.findViewById(R.id.layoutIncomingChallenge);
        tvIncomingCount = view.findViewById(R.id.tvIncomingCount);
        ivIncomingAvatar = view.findViewById(R.id.ivIncomingAvatar);
        tvIncomingName = view.findViewById(R.id.tvIncomingName);
        tvIncomingSpecs = view.findViewById(R.id.tvIncomingSpecs);
        btnViewChallenge = view.findViewById(R.id.btnViewChallenge);
        btnDismissChallenge = view.findViewById(R.id.btnDismissChallenge);

        progressBarMatches = view.findViewById(R.id.progressBarMatches);
        rvConversations = view.findViewById(R.id.rvConversations);
        layoutEmptyMatches = view.findViewById(R.id.layoutEmptyMatches);
    }

    private void setupRecyclerView() {
        adapter = new ConversationAdapter(item -> {
            Intent intent = new Intent(requireContext(), ChatActivity.class);
            if (item.fighter != null) {
                intent.putExtra("opponent_id", item.fighter.id);
                intent.putExtra("opponent_name", item.fighter.displayName());
                intent.putExtra("opponent_username", item.fighter.username);
                intent.putExtra("opponent_class", item.fighter.weightClass);
            }
            intent.putExtra("status_label", item.statusLabel);
            startActivity(intent);
        });

        rvConversations.setLayoutManager(new LinearLayoutManager(requireContext()));
        rvConversations.setAdapter(adapter);
    }

    private void setupListeners() {
        btnSearchMatches.setOnClickListener(v ->
                Toast.makeText(getContext(), "Pencarian obrolan petarung...", Toast.LENGTH_SHORT).show());

        chipFilterAll.setOnClickListener(v -> applyFilter(0));
        chipFilterUnread.setOnClickListener(v -> applyFilter(1));
        chipFilterChallenges.setOnClickListener(v -> applyFilter(2));

        btnViewChallenge.setOnClickListener(v -> {
            if (getContext() == null) return;
            if (SessionManager.isSuspended(requireContext())) {
                Toast.makeText(requireContext(), "Akun sedang disuspend, tidak dapat menerima tantangan.", Toast.LENGTH_LONG).show();
                return;
            }
            if (incomingChallenges.isEmpty()) return;
            MatchItem top = incomingChallenges.get(0);
            if (top.fighter == null) return;
            String token = SessionManager.getToken(requireContext());
            if (TextUtils.isEmpty(token)) return;
            btnViewChallenge.setEnabled(false);
            MatchApi.like(token, top.fighter.id, new ApiCallback<com.fight.app.data.model.SwipeResult>() {
                @Override
                public void onSuccess(com.fight.app.data.model.SwipeResult result) {
                    if (!isAdded()) return;
                    BoutApi.createBout(token, top.fighter.id, null, null, "Laga resmi Mutual Match Baku Picah", true, new ApiCallback<BoutItem>() {
                        @Override
                        public void onSuccess(BoutItem bout) {
                            if (!isAdded()) return;
                            btnViewChallenge.setEnabled(true);
                            Toast.makeText(requireContext(), "Match & Laga dibuat! Cek tab Bouts atau Chat dengan " + top.fighter.displayName(), Toast.LENGTH_SHORT).show();
                            loadMatches(true);
                        }

                        @Override
                        public void onError(String err) {
                            if (!isAdded()) return;
                            btnViewChallenge.setEnabled(true);
                            Toast.makeText(requireContext(), "Match! Sekarang kamu bisa chat dengan " + top.fighter.displayName(), Toast.LENGTH_SHORT).show();
                            loadMatches(true);
                        }
                    });
                }

                @Override
                public void onError(String message) {
                    if (!isAdded()) return;
                    btnViewChallenge.setEnabled(true);
                    Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
                }
            });
        });

        btnDismissChallenge.setOnClickListener(v -> {
            if (incomingChallenges.isEmpty() || getContext() == null) {
                layoutIncomingChallenge.setVisibility(View.GONE);
                return;
            }
            MatchItem top = incomingChallenges.get(0);
            String token = SessionManager.getToken(requireContext());
            if (!TextUtils.isEmpty(token) && top.fighter != null) {
                MatchApi.pass(token, top.fighter.id, new ApiCallback<com.fight.app.data.model.SwipeResult>() {
                    @Override
                    public void onSuccess(com.fight.app.data.model.SwipeResult result) {
                        if (!isAdded()) return;
                        Toast.makeText(requireContext(), "Tantangan dilewati.", Toast.LENGTH_SHORT).show();
                        loadMatches(true);
                    }

                    @Override
                    public void onError(String message) {
                        if (!isAdded()) return;
                        layoutIncomingChallenge.setVisibility(View.GONE);
                    }
                });
            } else {
                layoutIncomingChallenge.setVisibility(View.GONE);
            }
        });
    }

    private void applyFilter(int filterIndex) {
        currentFilter = filterIndex;
        int activeBg = ContextCompat.getColor(requireContext(), R.color.bp_blood);
        int inactiveBg = ContextCompat.getColor(requireContext(), R.color.bp_surface);
        int activeText = ContextCompat.getColor(requireContext(), R.color.bp_white);
        int inactiveText = ContextCompat.getColor(requireContext(), R.color.bp_login_muted);

        chipFilterAll.setBackgroundColor(filterIndex == 0 ? activeBg : inactiveBg);
        chipFilterAll.setTextColor(filterIndex == 0 ? activeText : inactiveText);

        chipFilterUnread.setBackgroundColor(filterIndex == 1 ? activeBg : inactiveBg);
        chipFilterUnread.setTextColor(filterIndex == 1 ? activeText : inactiveText);

        chipFilterChallenges.setBackgroundColor(filterIndex == 2 ? activeBg : inactiveBg);
        chipFilterChallenges.setTextColor(filterIndex == 2 ? activeText : inactiveText);

        filterList();
    }

    private void filterList() {
        List<MatchItem> filtered = new ArrayList<>();
        if (currentFilter == 0) {
            filtered.addAll(allMatches);
        } else if (currentFilter == 1) {
            for (MatchItem m : allMatches) {
                if (m.unread) filtered.add(m);
            }
        } else if (currentFilter == 2) {
            if (!incomingChallenges.isEmpty()) {
                bindTopIncomingChallenge();
                layoutIncomingChallenge.setVisibility(View.VISIBLE);
                layoutIncomingChallenge.setAlpha(1f);
            } else {
                layoutIncomingChallenge.setVisibility(View.GONE);
            }
        }

        if (currentFilter != 2) {
            if (!incomingChallenges.isEmpty()) {
                bindTopIncomingChallenge();
                layoutIncomingChallenge.setVisibility(View.VISIBLE);
                layoutIncomingChallenge.setAlpha(1f);
            } else {
                layoutIncomingChallenge.setVisibility(View.GONE);
            }
        }

        adapter.setItems(filtered);
        boolean isEmpty = filtered.isEmpty() && layoutIncomingChallenge.getVisibility() != View.VISIBLE;
        layoutEmptyMatches.setVisibility(isEmpty ? View.VISIBLE : View.GONE);
        rvConversations.setVisibility(filtered.isEmpty() ? View.GONE : View.VISIBLE);
    }

    private void bindTopIncomingChallenge() {
        if (incomingChallenges.isEmpty()) return;
        MatchItem top = incomingChallenges.get(0);
        Fighter f = top.fighter;
        if (f == null) return;

        tvIncomingCount.setText(incomingChallenges.size() + " menunggu");
        tvIncomingName.setText(f.displayName());

        StringBuilder specs = new StringBuilder();
        if (f.martialArts != null && !f.martialArts.isEmpty()) {
            specs.append(TextUtils.join(", ", f.martialArts));
        } else {
            specs.append("MMA");
        }
        if (f.weightKg != null && f.weightKg > 0) {
            specs.append(" · ").append(String.format(java.util.Locale.US, "%.0f kg", f.weightKg));
        }
        if (!TextUtils.isEmpty(f.city)) {
            specs.append(" · ").append(f.city);
        }
        tvIncomingSpecs.setText(specs.toString());
        btnViewChallenge.setText("Terima & Match");

        if (!TextUtils.isEmpty(f.profilePhotoUrl) && ivIncomingAvatar != null) {
            try {
                String b64 = f.profilePhotoUrl;
                int idx = b64.indexOf(',');
                if (idx >= 0) b64 = b64.substring(idx + 1);
                byte[] bytes = Base64.decode(b64, Base64.DEFAULT);
                Bitmap bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.length);
                if (bmp != null) {
                    ivIncomingAvatar.setImageBitmap(bmp);
                }
            } catch (Exception ignored) {
            }
        }
    }

    private void loadMatches(boolean silent) {
        if (getContext() == null) return;
        String token = SessionManager.getToken(requireContext());

        if (TextUtils.isEmpty(token)) {
            showEmptyMatches();
            return;
        }

        if (!silent) {
            progressBarMatches.setVisibility(View.VISIBLE);
        }

        MatchApi.getIncomingChallenges(token, new ApiCallback<List<MatchItem>>() {
            @Override
            public void onSuccess(List<MatchItem> incoming) {
                if (!isAdded()) return;
                incomingChallenges.clear();
                if (incoming != null) {
                    incomingChallenges.addAll(incoming);
                }
                chipFilterChallenges.setText(incomingChallenges.isEmpty()
                        ? "Tantangan"
                        : "Tantangan " + incomingChallenges.size());
                filterList();
            }

            @Override
            public void onError(String message) {
                // Keep previous incoming state on transient error
            }
        });

        MatchApi.getMatches(token, new ApiCallback<List<MatchItem>>() {
            @Override
            public void onSuccess(List<MatchItem> data) {
                if (!isAdded()) return;
                progressBarMatches.setVisibility(View.GONE);

                if (data != null && !data.isEmpty()) {
                    allMatches.clear();
                    allMatches.addAll(data);
                    for (int i = 0; i < allMatches.size(); i++) {
                        MatchItem item = allMatches.get(i);
                        if (TextUtils.isEmpty(item.lastMessage)) {
                            item.lastMessage = "Mutual match · Ketuk untuk mulai obrolan";
                            item.lastMessageTime = "Baru";
                            item.statusLabel = "Mutual match";
                            item.unread = false;
                        }
                    }
                    chipFilterAll.setText("Semua " + allMatches.size());
                    chipFilterUnread.setText("Belum dibaca 0");
                    filterList();
                } else {
                    showEmptyMatches();
                }
            }

            @Override
            public void onError(String message) {
                if (!isAdded()) return;
                progressBarMatches.setVisibility(View.GONE);
                if (!silent) {
                    showEmptyMatches();
                }
            }
        });
    }

    private void showEmptyMatches() {
        allMatches.clear();
        if (incomingChallenges.isEmpty() && layoutIncomingChallenge != null) {
            layoutIncomingChallenge.setVisibility(View.GONE);
        }
        chipFilterAll.setText("Semua 0");
        chipFilterUnread.setText("Belum dibaca 0");
        filterList();
    }
}
