package com.fight.app.data.api;

import java.util.Collections;

/**
 * Payment gateway API client for Midtrans Snap token generation and transaction verification.
 */
public final class PaymentApi {

    private PaymentApi() {}

    public static class SnapTokenResponse {
        public String token;
        public String redirect_url;
        public String order_id;
        public String mode;
    }

    public static class VerifyResponse {
        public boolean paid;
        public String order_id;
        public String transaction_status;
        public String payment_type;
    }

    public static void createMidtransSnapToken(
            String token,
            int boutId,
            ApiCallback<SnapTokenResponse> callback) {
        ApiClient.post(
                "/payment/midtrans/snap-token/" + boutId,
                Collections.emptyMap(),
                token,
                SnapTokenResponse.class,
                callback);
    }

    public static void verifyMidtransTransaction(
            String token,
            String orderId,
            ApiCallback<VerifyResponse> callback) {
        ApiClient.post(
                "/payment/midtrans/verify/" + orderId,
                Collections.emptyMap(),
                token,
                VerifyResponse.class,
                callback);
    }
}
