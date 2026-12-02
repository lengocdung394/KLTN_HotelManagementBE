package iuh.fit.se.hotelmanagement_be.modular.promotion.services.impl;

import iuh.fit.se.hotelmanagement_be.modular.promotion.entities.Promotion;
import iuh.fit.se.hotelmanagement_be.modular.promotion.enums.PromotionDiscountType;
import iuh.fit.se.hotelmanagement_be.modular.promotion.enums.PromotionScope;
import iuh.fit.se.hotelmanagement_be.modular.promotion.enums.PromotionStatus;
import iuh.fit.se.hotelmanagement_be.modular.promotion.repositories.PromotionRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class WelcomePromotionInitializerTest {
    @Mock
    PromotionRepository promotionRepository;

    @Test
    void createsFixedTotalWelcomePromotionWithMinimumBookingValue() {
        when(promotionRepository.findByCode(Promotion.SIGNUP_WELCOME_CODE))
                .thenReturn(Optional.empty());

        new WelcomePromotionInitializer(promotionRepository).run(null);

        ArgumentCaptor<Promotion> promotionCaptor = ArgumentCaptor.forClass(Promotion.class);
        verify(promotionRepository).save(promotionCaptor.capture());
        Promotion promotion = promotionCaptor.getValue();
        assertEquals(Promotion.SIGNUP_WELCOME_CODE, promotion.getCode());
        assertEquals(PromotionScope.TOTAL, promotion.getType());
        assertEquals(PromotionDiscountType.FIXED_AMOUNT, promotion.getDiscountType());
        assertEquals(new BigDecimal("100000"), promotion.getDiscountValue());
        assertEquals(new BigDecimal("100000"), promotion.getMinBookingValue());
        org.junit.jupiter.api.Assertions.assertTrue(promotion.getDescription().contains("trên 100.000đ"));
        assertEquals(PromotionStatus.ACTIVE, promotion.getStatus());
    }
}
