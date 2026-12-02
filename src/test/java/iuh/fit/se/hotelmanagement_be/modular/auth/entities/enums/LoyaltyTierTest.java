package iuh.fit.se.hotelmanagement_be.modular.auth.entities.enums;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class LoyaltyTierTest {
    @Test
    void selectsTierAtCumulativeSpendBoundaries() {
        assertEquals(LoyaltyTier.BRONZE, LoyaltyTier.fromTotalSpent(4_999_999));
        assertEquals(LoyaltyTier.SILVER, LoyaltyTier.fromTotalSpent(5_000_000));
        assertEquals(LoyaltyTier.GOLD, LoyaltyTier.fromTotalSpent(15_000_000));
        assertEquals(LoyaltyTier.PLATINUM, LoyaltyTier.fromTotalSpent(40_000_000));
    }
}
