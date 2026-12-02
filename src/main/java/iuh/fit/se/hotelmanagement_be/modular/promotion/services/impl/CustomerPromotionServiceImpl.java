package iuh.fit.se.hotelmanagement_be.modular.promotion.services.impl;

import iuh.fit.se.hotelmanagement_be.exception.AppException;
import iuh.fit.se.hotelmanagement_be.exception.ErrorCode;
import iuh.fit.se.hotelmanagement_be.modular.auth.entities.Account;
import iuh.fit.se.hotelmanagement_be.modular.auth.entities.Customer;
import iuh.fit.se.hotelmanagement_be.modular.promotion.entities.CustomerPromotion;
import iuh.fit.se.hotelmanagement_be.modular.promotion.entities.Promotion;
import iuh.fit.se.hotelmanagement_be.modular.promotion.enums.PromotionDiscountType;
import iuh.fit.se.hotelmanagement_be.modular.promotion.enums.PromotionScope;
import iuh.fit.se.hotelmanagement_be.modular.promotion.enums.PromotionStatus;
import iuh.fit.se.hotelmanagement_be.modular.promotion.repositories.CustomerPromotionRepository;
import iuh.fit.se.hotelmanagement_be.modular.promotion.repositories.PromotionRepository;
import iuh.fit.se.hotelmanagement_be.modular.promotion.requests.ClaimPromotionRequest;
import iuh.fit.se.hotelmanagement_be.modular.promotion.responses.CustomerPromotionResponse;
import iuh.fit.se.hotelmanagement_be.modular.promotion.responses.PromotionGetListByCustomerResponse;
import iuh.fit.se.hotelmanagement_be.modular.promotion.services.CustomerPromotionService;
import iuh.fit.se.hotelmanagement_be.modular.promotion.services.PromotionUsageLimit;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
@Slf4j
@Transactional(readOnly = true)
public class CustomerPromotionServiceImpl implements CustomerPromotionService {
     PromotionRepository promotionRepository;
     CustomerPromotionRepository customerPromotionRepository;
     // Đảm bảo class của bạn đã có annotation này để sử dụng biến `log`
    @Override
    @Transactional
    public List<PromotionGetListByCustomerResponse> getPromotionsByCustomerId(String customerId) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()
                || !(authentication.getPrincipal() instanceof Account account)) {
            throw new AppException(ErrorCode.UNAUTHENTICATED);
        }
        if (account.getCustomer() == null || !customerId.equals(account.getCustomer().getId())) {
            throw new AppException(ErrorCode.UNAUTHORIZED);
        }

        log.info("==> [API] Đang lấy danh sách mã khuyến mãi cho khách hàng có ID: {}...", customerId);

        List<CustomerPromotion> customerPromotions = customerPromotionRepository.findByCustomerId(customerId);
        LocalDateTime now = LocalDateTime.now();
        List<CustomerPromotion> expiredToDelete = new java.util.ArrayList<>();

        List<PromotionGetListByCustomerResponse> activeResponses = customerPromotions.stream().map(cp -> {
                    Promotion p = cp.getPromotion();

                    // Kiểm tra an toàn tránh lỗi NullPointerException nếu Promotion bị null
                    if (p == null) {
                        log.warn("Cảnh báo: CustomerPromotion [ID: {}] có liên kết đến Promotion bị null!", cp.getId());
                        return null;
                    }

                    boolean isExpired = p.isDeleted()
                            || p.getStatus() != PromotionStatus.ACTIVE
                            || (p.getEndDate() != null && now.isAfter(p.getEndDate()));
                    if (isExpired) {
                        if (!cp.isUsed()) {
                            expiredToDelete.add(cp);
                        }
                        return null;
                    }

                    log.debug("Mapping khuyến mãi [ID: {}, Code riêng biệt: {}, Tên: {}] cho khách hàng ID: {}",
                            p.getId(), cp.getUniqueCode(), p.getName(), customerId);

                    return PromotionGetListByCustomerResponse.builder()
                            .id(cp.getId())
                            .promotionId(p.getId())
                            .promotionCode(p.getCode())
                            .code(cp.getUniqueCode()) // mã riêng biệt nè
                            .name(p.getName())
                            .description(p.getDescription()) // Đảm bảo truyền mô tả ở đây
                            .type(p.getType() != null ? p.getType().name() : "TOTAL")
                            .discountType(p.getDiscountType() != null ? p.getDiscountType().name() : "PERCENTAGE")
                            .discountValue(p.getDiscountValue())
                            .maxDiscountAmount(p.getMaxDiscountAmount())
                            .isUsed(cp.isUsed())
                            .usedAt(cp.getUsedAt())
                            .minBookingValue(p.getMinBookingValue())
                            .minRoomValue(p.getMinRoomValue())
                            .minServiceValue(p.getMinServiceValue())
                            .hotelId(p.getHotel() != null ? p.getHotel().getId() : null)
                            .hotelName(p.getHotel() != null ? p.getHotel().getName() : "Toàn hệ thống")
                            .startDate(p.getStartDate())
                            .endDate(p.getEndDate())
                            .exclusive(p.getIsExclusive() != null ? p.getIsExclusive() : false)
                            .build();
                })
                .filter(response -> response != null)
                .toList();

        if (!expiredToDelete.isEmpty()) {
            customerPromotionRepository.deleteAll(expiredToDelete);
            log.info("==> [CLEANUP] Đã tự động xóa {} voucher đã hết hạn của khách hàng [ID: {}].",
                    expiredToDelete.size(), customerId);
        }

        return activeResponses;
    }

    @Override
    @Transactional
    public List<PromotionGetListByCustomerResponse> getMySavedPromotions() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()
                || !(authentication.getPrincipal() instanceof Account account)) {
            throw new AppException(ErrorCode.UNAUTHENTICATED);
        }
        Customer customer = account.getCustomer();
        if (customer == null) {
            throw new AppException(ErrorCode.USER_NOT_FOUND);
        }
        return getPromotionsByCustomerId(customer.getId());
    }

    @Override
    @Transactional
    public void grantSignupWelcomePromotion(Customer customer) {
        Promotion candidate = promotionRepository
                .findByCodeAndDeletedFalse(Promotion.SIGNUP_WELCOME_CODE)
                .orElseThrow(() -> {
                    log.error("Không tìm thấy chương trình ưu đãi đăng ký {}", Promotion.SIGNUP_WELCOME_CODE);
                    return new AppException(ErrorCode.PROMOTION_NOT_FOUND);
                });

        Promotion promotion = promotionRepository
                .findByIdAndDeletedFalseForUpdate(candidate.getId())
                .orElseThrow(() -> {
                    log.error("Chương trình ưu đãi đăng ký {} đã bị xóa", Promotion.SIGNUP_WELCOME_CODE);
                    return new AppException(ErrorCode.PROMOTION_NOT_FOUND);
                });

        LocalDateTime now = LocalDateTime.now();
        if (promotion.getStatus() != PromotionStatus.ACTIVE) {
            throw new AppException(ErrorCode.PROMOTION_INACTIVE);
        }
        if ((promotion.getStartDate() != null && now.isBefore(promotion.getStartDate()))
                || (promotion.getEndDate() != null && now.isAfter(promotion.getEndDate()))) {
            throw new AppException(ErrorCode.PROMOTION_EXPIRED);
        }

        if (customerPromotionRepository.existsByCustomerIdAndPromotionId(customer.getId(), promotion.getId())) {
            return;
        }

        if (promotion.getUsageLimit() != null
                && PromotionUsageLimit.isExhausted(
                        promotion.getUsageLimit(),
                        customerPromotionRepository.countByPromotionId(promotion.getId()),
                        promotion.getUsedCount() != null ? promotion.getUsedCount() : 0,
                        customerPromotionRepository.countUsedByPromotionId(promotion.getId()))) {
            throw new AppException(ErrorCode.PROMOTION_USAGE_LIMIT_EXCEEDED);
        }

        int claimedCount = promotion.getClaimedCount() != null ? promotion.getClaimedCount() : 0;
        promotion.setClaimedCount(claimedCount + 1);
        promotionRepository.save(promotion);
        customerPromotionRepository.save(CustomerPromotion.builder()
                .customer(customer)
                .promotion(promotion)
                .isUsed(false)
                .createdAt(now)
                .build());
        log.info("Đã tự động cấp voucher đăng ký cho khách hàng {}", customer.getId());
    }


    @Override
    @Transactional
    public CustomerPromotionResponse claimPromotion(ClaimPromotionRequest request) {
        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();

        if (authentication == null || !authentication.isAuthenticated()
                || !(authentication.getPrincipal() instanceof Account account)) {
            throw new AppException(ErrorCode.UNAUTHENTICATED);
        }

        Customer customer = account.getCustomer();
        if (customer == null) {
            throw new AppException(ErrorCode.USER_NOT_FOUND);
        }

        // Khóa promotion đến khi transaction hoàn tất để tránh lưu vượt quota.
        Promotion promotion = promotionRepository
                .findByIdAndDeletedFalseForUpdate(request.getPromotionId())
                .orElseThrow(() -> new AppException(ErrorCode.PROMOTION_NOT_FOUND));
        if (Promotion.SIGNUP_WELCOME_CODE.equalsIgnoreCase(promotion.getCode())) {
            throw new IllegalStateException("Voucher đăng ký được tự động cấp vào ví khách hàng.");
        }

        LocalDateTime now = LocalDateTime.now();

        if (promotion.getStatus() != PromotionStatus.ACTIVE
                || now.isBefore(promotion.getStartDate())
                || now.isAfter(promotion.getEndDate())) {
            throw new AppException(ErrorCode.PROMOTION_EXPIRED);
        }

        boolean alreadyClaimed = customerPromotionRepository
                .existsByCustomerIdAndPromotionId(
                        customer.getId(),
                        promotion.getId()
                );

        if (alreadyClaimed) {
            throw new IllegalArgumentException(
                    "Bạn đã lưu mã khuyến mãi này trước đó rồi!"
            );
        }
        int claimedCount = promotion.getClaimedCount() != null ? promotion.getClaimedCount() : 0;
        if (promotion.getUsageLimit() != null) {
            long savedVoucherCount = customerPromotionRepository.countByPromotionId(promotion.getId());
            long usedSavedVoucherCount = customerPromotionRepository.countUsedByPromotionId(promotion.getId());
            int usedCount = promotion.getUsedCount() != null ? promotion.getUsedCount() : 0;

            if (PromotionUsageLimit.isExhausted(
                    promotion.getUsageLimit(),
                    savedVoucherCount,
                    usedCount,
                    usedSavedVoucherCount
            )) {
                throw new AppException(ErrorCode.PROMOTION_USAGE_LIMIT_EXCEEDED);
            }
        }

        promotion.setClaimedCount(claimedCount + 1); // so luot tang len mot

        CustomerPromotion customerPromotion = CustomerPromotion.builder()
                .customer(customer)
                .promotion(promotion)
                .isUsed(false)
                .createdAt(now)
                .build();

        promotionRepository.save(promotion);
        customerPromotionRepository.save(customerPromotion);

        log.info(
                "Khách hàng ID {} đã lưu khuyến mãi ID {}. Đã lưu: {}/{}",
                customer.getId(),
                promotion.getId(),
                promotion.getClaimedCount(),
                promotion.getUsageLimit()
        );

        return toCustomerPromotionResponse(customerPromotion);
    }

    @Override
    @Transactional
    public void unsavePromotion(String promotionOrCustomerPromoId) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()
                || !(authentication.getPrincipal() instanceof Account account)) {
            throw new AppException(ErrorCode.UNAUTHENTICATED);
        }
        Customer customer = account.getCustomer();
        if (customer == null) {
            throw new AppException(ErrorCode.USER_NOT_FOUND);
        }

        CustomerPromotion cp = customerPromotionRepository
                .findByCustomerIdAndPromotionId(customer.getId(), promotionOrCustomerPromoId)
                .or(() -> customerPromotionRepository.findByIdAndCustomerIdForUpdate(promotionOrCustomerPromoId, customer.getId()))
                .orElseThrow(() -> new AppException(ErrorCode.PROMOTION_NOT_FOUND));

        if (cp.isUsed() || cp.getBooking() != null) {
            throw new IllegalStateException("Mã khuyến mãi này đã được sử dụng hoặc đang áp dụng cho đơn đặt phòng, không thể bỏ lưu!");
        }

        Promotion promotion = cp.getPromotion();
        if (promotion != null) {
            int claimedCount = promotion.getClaimedCount() != null ? promotion.getClaimedCount() : 0;
            promotion.setClaimedCount(Math.max(0, claimedCount - 1));
            promotionRepository.save(promotion);
        }

        customerPromotionRepository.delete(cp);
        log.info("Khách hàng ID {} đã bỏ lưu khuyến mãi [ID: {}]", customer.getId(), promotionOrCustomerPromoId);
    }

    private CustomerPromotionResponse toCustomerPromotionResponse(CustomerPromotion cp) {
        Promotion promotion = cp.getPromotion();

        return CustomerPromotionResponse.builder()
                .id(cp.getId())
                .voucherCode(cp.getUniqueCode())
                .isUsed(cp.isUsed())
                .savedAt(cp.getCreatedAt())
                .usedAt(cp.getUsedAt())
                // Information from Promotion
                .promotionId(promotion.getId())
                .name(promotion.getName())
                .description(promotion.getDescription())
                .type(promotion.getType())
                .discountValue(promotion.getDiscountValue())
                .maxDiscountAmount(promotion.getMaxDiscountAmount())
                .minBookingValue(promotion.getMinBookingValue())
                .startDate(promotion.getStartDate())
                .endDate(promotion.getEndDate())
                .hotelId(promotion.getHotel() != null ? promotion.getHotel().getId() : null)
                .hotelName(promotion.getHotel() != null ? promotion.getHotel().getName() : "Toàn hệ thống")
                .build();
    }

}
