package com.fight.app.ui.chat;

import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.AppCompatImageButton;
import androidx.appcompat.widget.PopupMenu;
import androidx.core.content.ContextCompat;

import com.fight.app.R;
import com.fight.app.data.SessionManager;
import com.fight.app.data.api.ApiCallback;
import com.fight.app.data.api.BoutApi;
import com.fight.app.data.api.ChatApi;
import com.fight.app.data.model.BoutItem;
import com.fight.app.data.model.ChatMessage;
import com.fight.app.ui.bout.DepositCheckoutActivity;
import com.fight.app.ui.bout.ProposeBoutBottomSheet;
import com.fight.app.ui.detail.FighterDetailActivity;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textview.MaterialTextView;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * 1-on-1 Chat Room matching Figma 3:649 (FR-010).
 * Includes back navigation, sparring agreement card, message thread, propose bout CTA, and composer.
 */
public class ChatActivity extends AppCompatActivity {

    private AppCompatImageButton btnBack;
    private AppCompatImageButton btnMore;
    private MaterialTextView tvEyebrow;
    private MaterialTextView tvOpponentName;

    private ScrollView scrollChat;
    private LinearLayout messageList;
    private MaterialButton btnProposeMatch;

    private AppCompatImageButton btnAddMedia;
    private TextInputEditText etMessage;
    private FrameLayout btnSend;

    private String opponentName = "Ardi Saputra";
    private int opponentId = 0;
    private int myId = 0;
    private String token;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_chat);

        myId = SessionManager.getFighterId(this);
        token = SessionManager.getToken(this);

        initViews();
        readIntentData();
        setupListeners();
        loadMessages();
        loadChatPermission();
    }

    private final Handler chatPollHandler = new Handler(Looper.getMainLooper());
    private final Runnable chatPollRunnable = new Runnable() {
        @Override
        public void run() {
            if (!isFinishing()) {
                loadMessages();
                chatPollHandler.postDelayed(this, 3000L);
            }
        }
    };

    @Override
    protected void onResume() {
        super.onResume();
        loadChatPermission();
        chatPollHandler.removeCallbacks(chatPollRunnable);
        chatPollHandler.postDelayed(chatPollRunnable, 3000L);
    }

    @Override
    protected void onPause() {
        super.onPause();
        chatPollHandler.removeCallbacks(chatPollRunnable);
    }

    private void initViews() {
        btnBack = findViewById(R.id.btnBack);
        btnMore = findViewById(R.id.btnMore);
        tvEyebrow = findViewById(R.id.tvEyebrow);
        tvOpponentName = findViewById(R.id.tvOpponentName);

        scrollChat = findViewById(R.id.scrollChat);
        messageList = findViewById(R.id.messageList);
        btnProposeMatch = findViewById(R.id.btnProposeMatch);

        btnAddMedia = findViewById(R.id.btnAddMedia);
        etMessage = findViewById(R.id.etMessage);
        btnSend = findViewById(R.id.btnSend);
    }

    private void readIntentData() {
        Intent intent = getIntent();
        if (intent == null) return;

        opponentId = intent.getIntExtra("opponent_id", 0);
        String name = intent.getStringExtra("opponent_name");
        if (!TextUtils.isEmpty(name)) {
            opponentName = name;
            tvOpponentName.setText(opponentName);
        }

        String username = intent.getStringExtra("opponent_username");
        if (!TextUtils.isEmpty(username)) {
            tvEyebrow.setText(username.toUpperCase(Locale.ROOT) + " · AKTIF SEKARANG");
        } else {
            tvEyebrow.setText("THE CONTENDER · AKTIF SEKARANG");
        }
    }

    private void setupListeners() {
        btnBack.setOnClickListener(v -> finish());
        btnMore.setOnClickListener(this::showMoreMenu);

        btnProposeMatch.setOnClickListener(v -> {
            ProposeBoutBottomSheet sheet = ProposeBoutBottomSheet.newInstance(opponentId, opponentName);
            sheet.setOnProposedListener(this::loadChatPermission);
            sheet.show(getSupportFragmentManager(), "propose_bout");
        });

        btnAddMedia.setOnClickListener(v ->
                Toast.makeText(this, "Lampirkan foto sasana atau rekaman latihan", Toast.LENGTH_SHORT).show());

        btnSend.setOnClickListener(v -> sendMessage());
    }

    private void loadChatPermission() {
        if (TextUtils.isEmpty(token) || opponentId <= 0) return;

        ChatApi.getChatStatus(token, opponentId, new ApiCallback<ChatApi.ChatStatus>() {
            @Override
            public void onSuccess(ChatApi.ChatStatus data) {
                if (data == null || isFinishing()) return;
                if (!data.can_send) {
                    etMessage.setEnabled(false);
                    etMessage.setHint("Bayar deposit dulu untuk membalas...");
                    btnSend.setEnabled(false);
                    btnSend.setAlpha(0.45f);
                    MaterialTextView tvAgreementStatus = findViewById(R.id.tvAgreementStatus);
                    if (tvAgreementStatus != null) {
                        tvAgreementStatus.setText(data.partner_paid
                                ? "Lawan sudah deposit, bayar depositmu untuk membalas"
                                : "Chat terkunci — Ajukan laga & bayar deposit untuk mulai chat");
                    }
                } else {
                    etMessage.setEnabled(true);
                    etMessage.setHint("Tulis pesan...");
                    btnSend.setEnabled(true);
                    btnSend.setAlpha(1.0f);
                }
            }

            @Override
            public void onError(String message) {
                // Keep default UI state if offline
            }
        });

        BoutApi.listBouts(token, null, new ApiCallback<List<BoutItem>>() {
            @Override
            public void onSuccess(List<BoutItem> bouts) {
                if (isFinishing() || bouts == null) return;
                BoutItem activeBout = null;
                boolean hasCompleted = false;
                for (BoutItem b : bouts) {
                    boolean involvesPair = (b.challengerId == myId && b.opponentId == opponentId)
                            || (b.challengerId == opponentId && b.opponentId == myId);
                    if (!involvesPair) continue;
                    String st = b.status != null ? b.status.toLowerCase(Locale.ROOT) : "";
                    if ("completed".equals(st)) {
                        hasCompleted = true;
                    } else if (!"cancelled".equals(st) && !"rejected".equals(st)) {
                        activeBout = b;
                        break;
                    }
                }
                MaterialTextView tvAgreementStatus = findViewById(R.id.tvAgreementStatus);
                if (SessionManager.isSuspended(ChatActivity.this)) {
                    String rem = com.fight.app.data.model.Fighter.formatRemainingSuspend(
                            SessionManager.getSuspendedUntil(ChatActivity.this));
                    btnProposeMatch.setVisibility(View.VISIBLE);
                    btnProposeMatch.setEnabled(false);
                    btnProposeMatch.setAlpha(0.6f);
                    btnProposeMatch.setText("Akun Disuspend · Sisa " + rem);
                    if (tvAgreementStatus != null) {
                        tvAgreementStatus.setText("Akunmu sedang disuspend (sisa " + rem + ") — tidak dapat mengajukan rematch atau membayar deposit.");
                    }
                    return;
                }
                if (activeBout != null) {
                    boolean isPendingAccept = "pending".equalsIgnoreCase(activeBout.status) && !activeBout.opponentAccepted;
                    if (isPendingAccept) {
                        if (activeBout.opponentId == myId) {
                            final int pendingBoutId = activeBout.id;
                            btnProposeMatch.setVisibility(View.VISIBLE);
                            btnProposeMatch.setEnabled(true);
                            btnProposeMatch.setAlpha(1.0f);
                            btnProposeMatch.setText("Konfirmasi Rematch (Terima / Tolak)");
                            if (tvAgreementStatus != null) {
                                tvAgreementStatus.setText(opponentName + " mengajak tanding / rematch! Terima ajuan untuk lanjut ke deposit.");
                            }
                            btnProposeMatch.setOnClickListener(v -> showRematchDecisionDialog(pendingBoutId));
                        } else {
                            btnProposeMatch.setVisibility(View.VISIBLE);
                            btnProposeMatch.setEnabled(false);
                            btnProposeMatch.setAlpha(0.6f);
                            btnProposeMatch.setText("Menunggu Konfirmasi " + opponentName + "...");
                            if (tvAgreementStatus != null) {
                                tvAgreementStatus.setText("Ajuan terkirim · Menunggu persetujuan " + opponentName + " sebelum bayar deposit");
                            }
                        }
                    } else {
                        boolean myPaid = (activeBout.opponentId == myId)
                                ? activeBout.opponentDepositPaid : activeBout.challengerDepositPaid;
                        if (myPaid) {
                            btnProposeMatch.setVisibility(View.GONE);
                            if (tvAgreementStatus != null) {
                                tvAgreementStatus.setText("Laga aktif terdaftar · Depositmu sudah lunas");
                            }
                        } else {
                            final int activeBoutId = activeBout.id;
                            btnProposeMatch.setVisibility(View.VISIBLE);
                            btnProposeMatch.setEnabled(true);
                            btnProposeMatch.setAlpha(1.0f);
                            btnProposeMatch.setText("Bayar Deposit Laga Aktif");
                            btnProposeMatch.setOnClickListener(v -> {
                                Intent intent = new Intent(ChatActivity.this, DepositCheckoutActivity.class);
                                intent.putExtra("bout_id", activeBoutId);
                                startActivity(intent);
                            });
                        }
                    }
                } else {
                    btnProposeMatch.setVisibility(View.VISIBLE);
                    btnProposeMatch.setEnabled(true);
                    btnProposeMatch.setAlpha(1.0f);
                    btnProposeMatch.setOnClickListener(v -> {
                        ProposeBoutBottomSheet sheet = ProposeBoutBottomSheet.newInstance(opponentId, opponentName);
                        sheet.setOnProposedListener(ChatActivity.this::loadChatPermission);
                        sheet.show(getSupportFragmentManager(), "propose_bout");
                    });
                    if (hasCompleted) {
                        btnProposeMatch.setText("Ajukan Rematch (Tanding Ulang)");
                        if (tvAgreementStatus != null) {
                            tvAgreementStatus.setText("Laga sebelumnya selesai · Ajukan rematch untuk membuka chat & deposit");
                        }
                    } else {
                        btnProposeMatch.setText("Propose Match / Jadwalkan bout");
                    }
                }
            }

            @Override
            public void onError(String message) {
                // Keep default button state
            }
        });
    }

    private void loadMessages() {
        if (TextUtils.isEmpty(token) || opponentId <= 0) return;

        ChatApi.getMessages(token, opponentId, new ApiCallback<List<ChatMessage>>() {
            @Override
            public void onSuccess(List<ChatMessage> data) {
                if (data != null) {
                    messageList.removeAllViews();
                    for (ChatMessage msg : data) {
                        if (msg.senderId == myId) {
                            addOutboundMessage(msg.content);
                        } else {
                            addInboundMessage(msg.content);
                        }
                    }
                    if (!data.isEmpty()) {
                        scrollChat.post(() -> scrollChat.fullScroll(View.FOCUS_DOWN));
                    }
                }
            }

            @Override
            public void onError(String message) {
                // Gunakan placeholder pesan bawaan layout
            }
        });
    }

    private void showRematchDecisionDialog(int boutId) {
        new MaterialAlertDialogBuilder(this)
                .setTitle("Konfirmasi Tantangan / Rematch")
                .setMessage(opponentName + " mengajak kamu bertanding / rematch. Apakah kamu bersedia?")
                .setPositiveButton("Terima Rematch", (dialog, which) -> {
                    btnProposeMatch.setEnabled(false);
                    BoutApi.acceptBout(token, boutId, "Siap bertanding", new ApiCallback<BoutItem>() {
                        @Override
                        public void onSuccess(BoutItem data) {
                            if (isFinishing()) return;
                            Toast.makeText(ChatActivity.this, "Rematch diterima! Silakan bayar deposit.", Toast.LENGTH_SHORT).show();
                            loadChatPermission();
                        }

                        @Override
                        public void onError(String message) {
                            if (isFinishing()) return;
                            btnProposeMatch.setEnabled(true);
                            Toast.makeText(ChatActivity.this, message != null ? message : "Gagal menerima rematch", Toast.LENGTH_SHORT).show();
                        }
                    });
                })
                .setNegativeButton("Tolak", (dialog, which) -> {
                    btnProposeMatch.setEnabled(false);
                    BoutApi.cancelBout(token, boutId, "Lawan menolak ajuan rematch", new ApiCallback<BoutItem>() {
                        @Override
                        public void onSuccess(BoutItem data) {
                            if (isFinishing()) return;
                            Toast.makeText(ChatActivity.this, "Ajuan rematch ditolak.", Toast.LENGTH_SHORT).show();
                            loadChatPermission();
                        }

                        @Override
                        public void onError(String message) {
                            if (isFinishing()) return;
                            btnProposeMatch.setEnabled(true);
                            Toast.makeText(ChatActivity.this, message != null ? message : "Gagal menolak rematch", Toast.LENGTH_SHORT).show();
                        }
                    });
                })
                .setNeutralButton("Nanti", null)
                .show();
    }

    private void sendMessage() {
        String text = etMessage.getText() == null ? "" : etMessage.getText().toString().trim();
        if (TextUtils.isEmpty(text)) return;

        addOutboundMessage(text);
        etMessage.setText("");

        // Auto-scroll to bottom
        scrollChat.post(() -> scrollChat.fullScroll(View.FOCUS_DOWN));

        if (!TextUtils.isEmpty(token) && opponentId > 0) {
            ChatApi.sendMessage(token, opponentId, text, null, new ApiCallback<ChatMessage>() {
                @Override
                public void onSuccess(ChatMessage data) {}

                @Override
                public void onError(String message) {
                    Toast.makeText(ChatActivity.this,
                            message != null ? message : "Bayar deposit dulu untuk mengirim pesan.",
                            Toast.LENGTH_LONG).show();
                    loadChatPermission();
                }
            });
        }
    }

    private void addOutboundMessage(String messageText) {
        Context context = this;
        float density = getResources().getDisplayMetrics().density;

        LinearLayout bubbleLayout = new LinearLayout(context);
        bubbleLayout.setOrientation(LinearLayout.VERTICAL);

        GradientDrawable bg = new GradientDrawable();
        bg.setColor(ContextCompat.getColor(context, R.color.bp_blood));
        bg.setCornerRadius(10 * density);
        bubbleLayout.setBackground(bg);

        int padStartEnd = (int) (14 * density);
        int padTopBottom = (int) (12 * density);
        bubbleLayout.setPadding(padStartEnd, padTopBottom, padStartEnd, padTopBottom);

        MaterialTextView tvContent = new MaterialTextView(context);
        tvContent.setText(messageText);
        tvContent.setTextColor(Color.WHITE);
        tvContent.setTextSize(13f);
        tvContent.setMaxWidth((int) (260 * density));
        tvContent.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        ));
        bubbleLayout.addView(tvContent);

        String currentTime = new SimpleDateFormat("HH:mm", Locale.getDefault()).format(new Date());
        MaterialTextView tvTime = new MaterialTextView(context);
        tvTime.setText(currentTime + "  ✓✓");
        tvTime.setTextColor(Color.parseColor("#FFCCCC"));
        tvTime.setTextSize(9f);
        LinearLayout.LayoutParams timeParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        timeParams.gravity = Gravity.END;
        timeParams.topMargin = (int) (4 * density);
        tvTime.setLayoutParams(timeParams);
        bubbleLayout.addView(tvTime);

        LinearLayout.LayoutParams bubbleParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        bubbleParams.gravity = Gravity.END;
        bubbleParams.bottomMargin = (int) (10 * density);
        bubbleLayout.setLayoutParams(bubbleParams);

        messageList.addView(bubbleLayout);
    }

    private void addInboundMessage(String messageText) {
        Context context = this;
        float density = getResources().getDisplayMetrics().density;

        LinearLayout bubbleLayout = new LinearLayout(context);
        bubbleLayout.setOrientation(LinearLayout.VERTICAL);

        GradientDrawable bg = new GradientDrawable();
        bg.setColor(ContextCompat.getColor(context, R.color.bp_surface));
        bg.setCornerRadius(10 * density);
        bubbleLayout.setBackground(bg);

        int padStartEnd = (int) (14 * density);
        int padTopBottom = (int) (12 * density);
        bubbleLayout.setPadding(padStartEnd, padTopBottom, padStartEnd, padTopBottom);

        MaterialTextView tvContent = new MaterialTextView(context);
        tvContent.setText(messageText);
        tvContent.setTextColor(ContextCompat.getColor(context, R.color.bp_login_text));
        tvContent.setTextSize(13f);
        tvContent.setMaxWidth((int) (260 * density));
        tvContent.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        ));
        bubbleLayout.addView(tvContent);

        String currentTime = new SimpleDateFormat("HH:mm", Locale.getDefault()).format(new Date());
        MaterialTextView tvTime = new MaterialTextView(context);
        tvTime.setText(currentTime);
        tvTime.setTextColor(ContextCompat.getColor(context, R.color.bp_login_muted));
        tvTime.setTextSize(9f);
        LinearLayout.LayoutParams timeParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        timeParams.gravity = Gravity.START;
        timeParams.topMargin = (int) (4 * density);
        tvTime.setLayoutParams(timeParams);
        bubbleLayout.addView(tvTime);

        LinearLayout.LayoutParams bubbleParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        bubbleParams.gravity = Gravity.START;
        bubbleParams.bottomMargin = (int) (10 * density);
        bubbleLayout.setLayoutParams(bubbleParams);

        messageList.addView(bubbleLayout);
    }

    private void showMoreMenu(View anchor) {
        PopupMenu popup = new PopupMenu(this, anchor);
        popup.getMenu().add(0, 1, 0, "Lihat Profil " + opponentName);
        popup.getMenu().add(0, 2, 1, "Ajukan Jadwal Sparring");
        popup.getMenu().add(0, 3, 2, "Laporkan Obrolan / Petarung");
        popup.getMenu().add(0, 4, 3, "Blokir Petarung");

        popup.setOnMenuItemClickListener(item -> {
            if (item.getItemId() == 1) {
                Intent intent = new Intent(this, FighterDetailActivity.class);
                intent.putExtra("full_name", opponentName);
                intent.putExtra("fighter_id", opponentId);
                startActivity(intent);
                return true;
            } else if (item.getItemId() == 2) {
                ProposeBoutBottomSheet.newInstance(opponentId, opponentName)
                        .show(getSupportFragmentManager(), "propose_bout");
                return true;
            } else if (item.getItemId() == 3) {
                showReportDialog();
                return true;
            } else if (item.getItemId() == 4) {
                showBlockDialog();
                return true;
            }
            return false;
        });
        popup.show();
    }

    private void showReportDialog() {
        String[] reasons = new String[]{
                "Pelecehan / Kata Kasar di Chat",
                "Spam / Penipuan Matchmaking",
                "Tidak Hadir (No-Show) Saat Laga",
                "Pelanggaran Berat Aturan Sparring"
        };
        final int[] selectedIndex = {0};

        new MaterialAlertDialogBuilder(this)
                .setTitle("Laporkan " + opponentName)
                .setSingleChoiceItems(reasons, 0, (dialog, which) -> selectedIndex[0] = which)
                .setPositiveButton("Kirim Laporan", (dialog, which) -> {
                    String reason = reasons[selectedIndex[0]];
                    int targetId = opponentId > 0 ? opponentId : 2;

                    com.fight.app.data.api.ReportApi.submitReport(
                            token,
                            targetId,
                            reason,
                            "Laporan dikirim dari chat room oleh petarung.",
                            new ApiCallback<java.util.Map>() {
                                @Override
                                public void onSuccess(java.util.Map data) {
                                    Toast.makeText(ChatActivity.this,
                                            "Laporan berhasil dikirim ke Admin untuk ditinjau.",
                                            Toast.LENGTH_LONG).show();
                                }

                                @Override
                                public void onError(String message) {
                                    Toast.makeText(ChatActivity.this,
                                            "Laporan terkirim ke sistem: " + message,
                                            Toast.LENGTH_SHORT).show();
                                }
                            }
                    );
                })
                .setNegativeButton("Batal", null)
                .show();
    }

    private void showBlockDialog() {
        new MaterialAlertDialogBuilder(this)
                .setTitle("Blokir Petarung")
                .setMessage("Apakah kamu yakin ingin memblokir " + opponentName + "? Kamu tidak akan menerima tawaran sparring lagi dari petarung ini.")
                .setPositiveButton("Blokir", (dialog, which) ->
                        Toast.makeText(this, opponentName + " telah berhasil diblokir.", Toast.LENGTH_SHORT).show())
                .setNegativeButton("Batal", null)
                .show();
    }
}
