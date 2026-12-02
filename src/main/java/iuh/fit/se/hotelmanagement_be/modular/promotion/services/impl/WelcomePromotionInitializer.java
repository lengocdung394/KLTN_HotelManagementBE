package iuh.fit.se.hotelmanagement_be.modular.promotion.services.impl;

import iuh.fit.se.hotelmanagement_be.modular.promotion.entities.Promotion;
import iuh.fit.se.hotelmanagement_be.modular.promotion.enums.PromotionDiscountType;
import iuh.fit.se.hotelmanagement_be.modular.promotion.enums.PromotionScope;
import iuh.fit.se.hotelmanagement_be.modular.promotion.enums.PromotionStatus;
import iuh.fit.se.hotelmanagement_be.modular.promotion.repositories.PromotionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.Month;

@Component
@RequiredArgsConstructor
@Slf4j
public class WelcomePromotionInitializer implements ApplicationRunner {
    private final PromotionRepository promotionRepository;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (promotionRepository.findByCode(Promotion.SIGNUP_WELCOME_CODE).isPresent()) {
            return;
        }

        promotionRepository.save(Promotion.builder()
                .code(Promotion.SIGNUP_WELCOME_CODE)
                .name("Ưu đãi mừng đăng ký")
                .description("Giảm 100.000đ cho toàn booking trên 100.000đ. Voucher được tự động cấp cho tài khoản mới.")
                .type(PromotionScope.TOTAL)
                .discountType(PromotionDiscountType.FIXED_AMOUNT)
                .discountValue(new BigDecimal("100000"))
                .minBookingValue(new BigDecimal("100000"))
                .startDate(LocalDateTime.now().minusMinutes(1))
                .endDate(LocalDateTime.of(2099, Month.DECEMBER, 31, 23, 59, 59))
                .status(PromotionStatus.ACTIVE)
                .claimedCount(0)
                .usedCount(0)
                .build());
        log.info("Đã khởi tạo chương trình voucher đăng ký {}", Promotion.SIGNUP_WELCOME_CODE);
    }
}
