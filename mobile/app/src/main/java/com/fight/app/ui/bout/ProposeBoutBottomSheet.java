package com.fight.app.ui.bout;

import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.fight.app.R;
import com.fight.app.data.SessionManager;
import com.fight.app.data.api.ApiCallback;
import com.fight.app.data.api.ApiClient;
import com.fight.app.data.api.BoutApi;
import com.fight.app.data.model.BoutItem;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.gson.reflect.TypeToken;

import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.List;

/**
 * Bottom sheet to propose a bout: date, time, location, weight target. Rules are MMA.
 * Submits the bout to /api/bout and seamlessly transitions to DepositCheckoutActivity (FR-011, FR-013).
 */
public class ProposeBoutBottomSheet extends BottomSheetDialogFragment {

    public static class GymRecommendation {
        public String name;
        public String city;
        public String address;
    }

    public interface OnProposedListener {
        void onBoutProposed();
    }

    private int opponentId = 2;
    private String opponentName = "Lawan";
    private OnProposedListener proposedListener;

    public void setOnProposedListener(OnProposedListener listener) {
        this.proposedListener = listener;
    }

    public static ProposeBoutBottomSheet newInstance(int opponentId, String opponentName) {
        ProposeBoutBottomSheet sheet = new ProposeBoutBottomSheet();
        Bundle args = new Bundle();
        args.putInt("opponent_id", opponentId);
        args.putString("opponent_name", opponentName);
        sheet.setArguments(args);
        return sheet;
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (getArguments() != null) {
            opponentId = getArguments().getInt("opponent_id", 2);
            opponentName = getArguments().getString("opponent_name", "Lawan");
        }
    }

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.bottom_sheet_propose_bout, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        TextInputEditText etDate = view.findViewById(R.id.etDate);
        TextInputEditText etTime = view.findViewById(R.id.etTime);
        TextInputEditText etLocation = view.findViewById(R.id.etLocation);
        TextInputEditText etWeight = view.findViewById(R.id.etWeight);
        MaterialButton btnPickGym = view.findViewById(R.id.btnPickGym);
        MaterialButton btnPropose = view.findViewById(R.id.btnPropose);

        // Nilai default realistis agar user bisa langsung klik "Kirim Ajuan" atau edit bebas
        if (etDate != null && TextUtils.isEmpty(etDate.getText())) {
            etDate.setText("Sabtu, 28 Nov 2026");
        }
        if (etTime != null && TextUtils.isEmpty(etTime.getText())) {
            etTime.setText("19:00 WIB");
        }
        if (etLocation != null && TextUtils.isEmpty(etLocation.getText())) {
            etLocation.setText("Lokasi Bebas / Kesepakatan Bersama");
        }
        if (etWeight != null && TextUtils.isEmpty(etWeight.getText())) {
            etWeight.setText("65.0 kg");
        }

        if (btnPickGym != null) {
            btnPickGym.setOnClickListener(v -> showGymRecommendationPicker(etLocation));
        }

        btnPropose.setOnClickListener(v -> {
            String location = etLocation != null && etLocation.getText() != null
                    ? etLocation.getText().toString().trim() : "";
            if (TextUtils.isEmpty(location)) {
                Toast.makeText(requireContext(), "Masukkan lokasi tanding atau pilih rekomendasi gym.", Toast.LENGTH_SHORT).show();
                return;
            }
            String dateVal = etDate != null && etDate.getText() != null ? etDate.getText().toString().trim() : "";
            String timeVal = etTime != null && etTime.getText() != null ? etTime.getText().toString().trim() : "";
            String notes = "Jadwal: " + dateVal + " " + timeVal;

            String token = SessionManager.getToken(requireContext());

            btnPropose.setEnabled(false);
            btnPropose.setText("Mengajukan Pertandingan...");

            // If token is missing, langsung ke checkout untuk demo flow
            if (TextUtils.isEmpty(token)) {
                Toast.makeText(requireContext(), "Ajuan laga dibuat! Melanjutkan ke pembayaran...", Toast.LENGTH_SHORT).show();
                Intent intent = new Intent(requireContext(), DepositCheckoutActivity.class);
                intent.putExtra("bout_id", 1);
                startActivity(intent);
                dismiss();
                return;
            }

            int targetOpponentId = opponentId > 0 ? opponentId : 2;

            BoutApi.createBout(token, targetOpponentId, location, location, notes, false, new ApiCallback<BoutItem>() {
                @Override
                public void onSuccess(BoutItem bout) {
                    if (isAdded()) {
                        int myId = SessionManager.getFighterId(requireContext());
                        boolean myPaid = bout != null && ((bout.opponentId == myId)
                                ? bout.opponentDepositPaid : bout.challengerDepositPaid);
                        if (myPaid) {
                            Toast.makeText(requireContext(),
                                    "Jadwal sparring diperbarui & dikirim ke chat!",
                                    Toast.LENGTH_SHORT).show();
                            if (proposedListener != null) {
                                proposedListener.onBoutProposed();
                            }
                        } else if (bout != null && ("accepted".equalsIgnoreCase(bout.status) || bout.opponentAccepted)) {
                            Toast.makeText(requireContext(), "Laga siap! Silakan bayar deposit escrow.", Toast.LENGTH_SHORT).show();
                            Intent intent = new Intent(requireContext(), DepositCheckoutActivity.class);
                            intent.putExtra("bout_id", bout.id);
                            startActivity(intent);
                        } else {
                            Toast.makeText(requireContext(),
                                    "Ajuan rematch/laga terkirim ke " + opponentName + ". Menunggu konfirmasi lawan sebelum bayar deposit.",
                                    Toast.LENGTH_LONG).show();
                            if (proposedListener != null) {
                                proposedListener.onBoutProposed();
                            }
                        }
                        dismiss();
                    }
                }

                @Override
                public void onError(String message) {
                    if (isAdded()) {
                        btnPropose.setEnabled(true);
                        btnPropose.setText("Kirim Ajuan Laga");
                        Toast.makeText(requireContext(), message != null ? message : "Gagal mengajukan laga.", Toast.LENGTH_LONG).show();
                    }
                }
            });
        });
    }

    private void showGymRecommendationPicker(TextInputEditText etLocation) {
        Type listType = new TypeToken<List<GymRecommendation>>() {}.getType();
        ApiClient.get("/master/locations", null, listType, new ApiCallback<List<GymRecommendation>>() {
            @Override
            public void onSuccess(List<GymRecommendation> data) {
                if (!isAdded()) return;
                List<String> labels = new ArrayList<>();
                List<String> values = new ArrayList<>();
                if (data != null) {
                    for (GymRecommendation g : data) {
                        String val = g.name + " (" + g.city + ")";
                        labels.add(val + "\n" + g.address);
                        values.add(val);
                    }
                }
                if (labels.isEmpty()) {
                    showFallbackGymDialog(etLocation);
                    return;
                }
                new AlertDialog.Builder(requireContext())
                        .setTitle("Rekomendasi Gym / Sasana (Sewa Mandiri)")
                        .setItems(labels.toArray(new String[0]), (d, idx) -> {
                            if (etLocation != null) {
                                etLocation.setText(values.get(idx));
                            }
                        })
                        .setNegativeButton("Ketik Lokasi Sendiri", null)
                        .show();
            }

            @Override
            public void onError(String message) {
                if (isAdded()) {
                    showFallbackGymDialog(etLocation);
                }
            }
        });
    }

    private void showFallbackGymDialog(TextInputEditText etLocation) {
        String[] gyms = new String[]{
                "Baku Picah Neutral Octagon (Bandung)",
                "Tiger MMA Center (Jakarta)",
                "Surabaya Fight Dome (Surabaya)",
                "Balikpapan Combat Hub (Balikpapan)",
                "Medan Striker Gym (Medan)",
                "Dewata Fight Arena (Denpasar)",
                "Celebes Octagon Center (Makassar)"
        };
        new AlertDialog.Builder(requireContext())
                .setTitle("Rekomendasi Gym / Sasana (Sewa Mandiri)")
                .setItems(gyms, (d, idx) -> {
                    if (etLocation != null) {
                        etLocation.setText(gyms[idx]);
                    }
                })
                .setNegativeButton("Ketik Lokasi Sendiri", null)
                .show();
    }
}
