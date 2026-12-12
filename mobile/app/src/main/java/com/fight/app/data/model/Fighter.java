package com.fight.app.data.model;

import com.google.gson.annotations.SerializedName;

import java.util.List;

/** A fighter profile as returned by the backend. */
public class Fighter {

    public int id;
    public String username;
    public String email;
    public String role;

    @SerializedName("full_name")
    public String fullName;

    public String nickname;
    public String phone;
    public String city;
    public String gym;
    public String bio;

    @SerializedName("weight_kg")
    public Double weightKg;

    @SerializedName("height_cm")
    public Double heightCm;

    @SerializedName("weight_class")
    public String weightClass;

    /** Background martial arts, e.g. ["Boxing", "BJJ"]. Rules are always MMA. */
    @SerializedName("martial_arts")
    public List<String> martialArts;

    @SerializedName("payout_method")
    public String payoutMethod;

    @SerializedName("payout_account")
    public String payoutAccount;

    @SerializedName("profile_photo_url")
    public String profilePhotoUrl;

    @SerializedName("ktp_image_url")
    public String ktpImageUrl;

    @SerializedName("verification_status")
    public String verificationStatus;

    @SerializedName("rejection_reason")
    public String rejectionReason;

    @SerializedName("suspended_until")
    public String suspendedUntil;

    public int wins;
    public int losses;
    public int draws;

    public boolean isSuspended() {
        return "Suspended".equalsIgnoreCase(verificationStatus);
    }

    public String remainingSuspendText() {
        return formatRemainingSuspend(suspendedUntil);
    }

    public static String formatRemainingSuspend(String isoUtc) {
        if (isoUtc == null || isoUtc.trim().isEmpty()) {
            return "7 hari";
        }
        try {
            String clean = isoUtc.trim();
            int dotIdx = clean.indexOf('.');
            if (dotIdx > 0) clean = clean.substring(0, dotIdx);
            if (clean.endsWith("Z")) clean = clean.substring(0, clean.length() - 1);
            int plusIdx = clean.indexOf('+');
            if (plusIdx > 0) clean = clean.substring(0, plusIdx);

            java.text.SimpleDateFormat sdf = new java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", java.util.Locale.US);
            sdf.setTimeZone(java.util.TimeZone.getTimeZone("UTC"));
            java.util.Date target = sdf.parse(clean);
            if (target == null) return "7 hari";

            long diffMs = target.getTime() - System.currentTimeMillis();
            if (diffMs <= 0) return "segera berakhir";

            long days = diffMs / 86_400_000L;
            long hours = (diffMs % 86_400_000L) / 3_600_000L;
            long mins = (diffMs % 3_600_000L) / 60_000L;
            if (days > 0) {
                return days + " hari " + hours + " jam";
            } else if (hours > 0) {
                return hours + " jam " + mins + " menit";
            } else {
                return Math.max(1, mins) + " menit";
            }
        } catch (Exception e) {
            return "7 hari";
        }
    }

    public String displayName() {
        if (fullName != null && !fullName.isEmpty()) {
            return fullName;
        }
        return username;
    }

    public String record() {
        return wins + "-" + losses + "-" + draws;
    }

    public boolean isProfileComplete() {
        return fullName != null && !fullName.trim().isEmpty()
                && phone != null && !phone.trim().isEmpty()
                && city != null && !city.trim().isEmpty()
                && weightKg != null && weightKg > 0
                && heightCm != null && heightCm > 0
                && martialArts != null && !martialArts.isEmpty()
                && payoutAccount != null && !payoutAccount.trim().isEmpty();
    }
}
