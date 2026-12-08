package iuh.fit.se.hotelmanagement_be.modular.payment.services.impl;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import lombok.extern.slf4j.Slf4j;
import vn.payos.PayOS;
import vn.payos.model.v1.payouts.Payout;
import vn.payos.model.v1.payouts.PayoutRequests;

import java.util.ArrayList;
import java.util.List;

@Service
@Slf4j
public class PayOSPayoutGateway {
    private final PayOS payOS;
    private final List<String> missingConfiguration;

    public PayOSPayoutGateway(
            @Value("${payos.client-id-chi}") String clientId,
            @Value("${payos.api-key-chi}") String apiKey,
            @Value("${payos.checksum-key-chi}") String checksumKey) {
        List<String> missing = new ArrayList<>();
        if (!isPresent(clientId)) missing.add("CLIENT_ID_CHI");
        if (!isPresent(apiKey)) missing.add("API_KEY_CHI");
        if (!isPresent(checksumKey)) missing.add("CHECKSUM_KEY_CHI");
        this.missingConfiguration = List.copyOf(missing);
        log.info(
                "PayOS config loaded: clientIdPresent={}, apiKeyPresent={}, checksumKeyPresent={}",
                isPresent(clientId),
                isPresent(apiKey),
                isPresent(checksumKey));
        this.payOS = new PayOS(clientId, apiKey, checksumKey);
    }

    private boolean isPresent(String value) {
        return value != null && !value.isBlank();
    }

    public Payout create(
            String referenceId,
            long amount,
            String description,
            String bankBin,
            String accountNumber) {
        requireConfiguration();
        PayoutRequests payoutRequest = PayoutRequests.builder()
                .referenceId(referenceId)
                .amount(amount)
                .description(description)
                .toBin(bankBin)
                .toAccountNumber(accountNumber)
                .category(List.of("booking-refund"))
                .build();
        return payOS.payouts().create(payoutRequest, referenceId);
    }

    public Payout get(String payoutId) {
        requireConfiguration();
        return payOS.payouts().get(payoutId);
    }

    private void requireConfiguration() {
        if (!missingConfiguration.isEmpty()) {
            throw new IllegalStateException(
                    "PayOS payout credentials are missing: " + String.join(", ", missingConfiguration) + ".");
        }
    }
}
