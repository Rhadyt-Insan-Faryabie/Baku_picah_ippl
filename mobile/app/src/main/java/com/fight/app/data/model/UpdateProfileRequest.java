package com.fight.app.data.model;

import com.google.gson.annotations.SerializedName;

import java.util.List;

/** Request body for PUT /fighters/me (all fields optional). */
public class UpdateProfileRequest {

    @SerializedName("full_name")
    public final String fullName;

    public final String phone;

    public final String city;

    @SerializedName("weight_kg")
    public final Double weightKg;

    @SerializedName("height_cm")
    public final Double heightCm;

    @SerializedName("martial_arts")
    public final List<String> martialArts;

    @SerializedName("payout_method")
    public final String payoutMethod;

    @SerializedName("payout_account")
    public final String payoutAccount;

    @SerializedName("ktp_image_url")
    public final String ktpImageUrl;

    public final Integer wins;
    public final Integer losses;
    public final Integer draws;

    public UpdateProfileRequest(String fullName, String city, Double weightKg,
                                Double heightCm, List<String> martialArts) {
        this(fullName, city, weightKg, heightCm, martialArts, null, null, null, null, null);
    }

    public UpdateProfileRequest(String fullName, String city, Double weightKg,
                                Double heightCm, List<String> martialArts,
                                Integer wins, Integer losses, Integer draws) {
        this(fullName, city, weightKg, heightCm, martialArts, wins, losses, draws, null, null);
    }

    public UpdateProfileRequest(String fullName, String city, Double weightKg,
                                Double heightCm, List<String> martialArts,
                                Integer wins, Integer losses, Integer draws,
                                String payoutMethod, String payoutAccount) {
        this(fullName, city, weightKg, heightCm, martialArts, wins, losses, draws,
                payoutMethod, payoutAccount, null);
    }

    public UpdateProfileRequest(String fullName, String city, Double weightKg,
                                Double heightCm, List<String> martialArts,
                                Integer wins, Integer losses, Integer draws,
                                String payoutMethod, String payoutAccount, String ktpImageUrl) {
        this(fullName, city, weightKg, heightCm, martialArts, wins, losses, draws,
                payoutMethod, payoutAccount, ktpImageUrl, null);
    }

    public UpdateProfileRequest(String fullName, String city, Double weightKg,
                                Double heightCm, List<String> martialArts,
                                Integer wins, Integer losses, Integer draws,
                                String payoutMethod, String payoutAccount,
                                String ktpImageUrl, String phone) {
        this.fullName = fullName;
        this.phone = phone;
        this.city = city;
        this.weightKg = weightKg;
        this.heightCm = heightCm;
        this.martialArts = martialArts;
        this.wins = wins;
        this.losses = losses;
        this.draws = draws;
        this.payoutMethod = payoutMethod;
        this.payoutAccount = payoutAccount;
        this.ktpImageUrl = ktpImageUrl;
    }
}
