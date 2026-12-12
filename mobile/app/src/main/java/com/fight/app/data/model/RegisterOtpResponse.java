package com.fight.app.data.model;

import com.google.gson.annotations.SerializedName;

/** Response from POST /api/auth/register or POST /api/auth/resend-otp. */
public class RegisterOtpResponse {
    public String message;
    public String email;

    @SerializedName("requires_verification")
    public boolean requiresVerification;

    @SerializedName("email_sent")
    public boolean emailSent;

    @SerializedName("dev_otp")
    public String devOtp;
}
