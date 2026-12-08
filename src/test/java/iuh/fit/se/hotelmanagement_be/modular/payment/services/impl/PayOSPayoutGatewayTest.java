package iuh.fit.se.hotelmanagement_be.modular.payment.services.impl;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PayOSPayoutGatewayTest {
    @Test
    void reportsMissingPayoutCredentialsBeforeCallingPayOs() {
        PayOSPayoutGateway gateway = new PayOSPayoutGateway("", "api-key", "");

        IllegalStateException error = assertThrows(
                IllegalStateException.class,
                () -> gateway.create("refund-1", 1000, "Refund", "123456", "12345678"));

        assertEquals(
                "PayOS payout credentials are missing: CLIENT_ID_CHI, CHECKSUM_KEY_CHI.",
                error.getMessage());
    }

    @Test
    void checksCredentialsBeforeLookingUpPayoutStatus() {
        PayOSPayoutGateway gateway = new PayOSPayoutGateway("client-id", "", "checksum-key");

        IllegalStateException error = assertThrows(
                IllegalStateException.class,
                () -> gateway.get("payout-1"));

        assertEquals(
                "PayOS payout credentials are missing: API_KEY_CHI.",
                error.getMessage());
    }
}
