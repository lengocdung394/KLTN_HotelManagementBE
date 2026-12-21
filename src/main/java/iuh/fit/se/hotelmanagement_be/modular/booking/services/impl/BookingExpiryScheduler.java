package iuh.fit.se.hotelmanagement_be.modular.booking.services.impl;

import iuh.fit.se.hotelmanagement_be.modular.booking.entities.Booking;
import iuh.fit.se.hotelmanagement_be.modular.booking.entities.enums.BookingStatus;
import iuh.fit.se.hotelmanagement_be.modular.booking.repositories.BookingRepository;
import iuh.fit.se.hotelmanagement_be.modular.payment.services.impl.BookingCancellationService;
import iuh.fit.se.hotelmanagement_be.modular.payment.services.PaymentService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Component
@RequiredArgsConstructor
@Slf4j
public class BookingExpiryScheduler {

    private final BookingRepository bookingRepository;
    private final BookingCancellationService bookingCancellationService;
    private final PaymentService paymentService;

    @Scheduled(fixedRate = 5000)
    public void releaseExpiredPendingBookings() {
        LocalDateTime now = LocalDateTime.now();
        // Lấy toàn bộ booking PENDING đã tạo từ >= 1 phút trước (mức tối thiểu cho phép) rồi đối chiếu theo timeout riêng từng chi nhánh
        LocalDateTime minThreshold = now.minusMinutes(iuh.fit.se.hotelmanagement_be.modular.branch.entities.Hotel.MIN_PAYMENT_TIMEOUT_MINUTES);

        List<Booking> candidateBookings = bookingRepository.findExpiredPendingBookings(minThreshold, BookingStatus.PENDING);

        if (candidateBookings.isEmpty()) {
            return;
        }

        for (Booking booking : candidateBookings) {
            if (booking.getBookingStatus() != BookingStatus.PENDING) {
                continue;
            }
            if ("CASH".equalsIgnoreCase(booking.getPaymentMethod())) {
                continue;
            }
            int timeoutMinutes = booking.getHotel() != null
                    ? booking.getHotel().getEffectivePaymentTimeoutMinutes()
                    : iuh.fit.se.hotelmanagement_be.modular.branch.entities.Hotel.DEFAULT_PAYMENT_TIMEOUT_MINUTES;
            if (booking.getCreatedAt() == null || !booking.getCreatedAt().isBefore(now.minusMinutes(timeoutMinutes))) {
                continue;
            }
            try {
                if (booking.getOrder() != null) {
                    Map<String, Object> paymentStatus =
                            paymentService.checkOrderStatus(booking.getOrder().getId());
                    if (Boolean.TRUE.equals(paymentStatus.get("isPaid"))) {
                        continue;
                    }
                    if ("UNAVAILABLE".equals(paymentStatus.get("gatewayStatus"))) {
                        int forceReleaseMinutes = timeoutMinutes + 5;
                        if (booking.getCreatedAt().isBefore(now.minusMinutes(forceReleaseMinutes))) {
                            log.warn("Force releasing expired pending booking after {}m timeout even though PayOS status was UNAVAILABLE: bookingId={}", forceReleaseMinutes, booking.getId());
                        } else {
                            log.warn("Deferring expiry because PayOS status could not be verified: bookingId={}, orderId={}",
                                    booking.getId(), booking.getOrder().getId());
                            continue;
                        }
                    }
                }
                bookingCancellationService.expirePendingBooking(booking.getId());
            } catch (RuntimeException exception) {
                log.error("Could not verify or expire pending booking; will retry: bookingId={}, hotelId={}",
                        booking.getId(), booking.getHotel() == null ? null : booking.getHotel().getId(), exception);
            }
        }
    }
}
