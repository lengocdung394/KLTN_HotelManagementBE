package iuh.fit.se.hotelmanagement_be.modular.booking.services.impl;

import iuh.fit.se.hotelmanagement_be.exception.AppException;
import iuh.fit.se.hotelmanagement_be.modular.booking.entities.Booking;
import iuh.fit.se.hotelmanagement_be.modular.booking.entities.BookingDetail;
import iuh.fit.se.hotelmanagement_be.modular.booking.entities.enums.BookingStatus;
import iuh.fit.se.hotelmanagement_be.modular.booking.entities.enums.BookingStatusType;
import iuh.fit.se.hotelmanagement_be.modular.booking.repositories.BookingRepository;
import iuh.fit.se.hotelmanagement_be.modular.booking.requests.CheckoutPreparationRequest;
import iuh.fit.se.hotelmanagement_be.modular.booking.requests.CheckoutSurchargeRequest;
import iuh.fit.se.hotelmanagement_be.modular.booking.responses.BookingResponse;
import iuh.fit.se.hotelmanagement_be.modular.booking.services.BookingService;
import iuh.fit.se.hotelmanagement_be.modular.booking.services.impl.BookingSocketEmitter;
import iuh.fit.se.hotelmanagement_be.modular.payment.entities.Order;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CheckInOutServiceImplCheckoutPreparationTest {
    @Mock BookingRepository bookingRepository;
    @Mock BookingService bookingService;
    @Mock BookingSocketEmitter bookingSocketEmitter;

    @InjectMocks CheckInOutServiceImpl checkInOutService;

    private Booking booking;
    private BookingDetail detail;
    private Order order;

    @BeforeEach
    void setUp() {
        detail = BookingDetail.builder()
                .id("detail-1")
                .status(BookingStatusType.CHECKED_IN)
                .checkoutTime(LocalDateTime.now().plusDays(1))
                .roomSubTotal(1_000.0)
                .build();
        order = new Order();
        order.setRoomTotalAmount(BigDecimal.valueOf(1_000));
        order.setPaidAmount(BigDecimal.valueOf(1_000));
        booking = Booking.builder()
                .id("booking-1")
                .bookingStatus(BookingStatus.CONFIRMED)
                .bookingDetails(List.of(detail))
                .order(order)
                .build();

        when(bookingRepository.findByIdForUpdate("booking-1")).thenReturn(Optional.of(booking));
    }

    @Test
    void savesReasonAndReplacesSurchargeWithoutDoubleChargingOnRetry() {
        CheckoutPreparationRequest request = CheckoutPreparationRequest.builder()
                .bookingDetailIds(List.of("detail-1"))
                .surcharges(List.of(CheckoutSurchargeRequest.builder()
                        .bookingDetailId("detail-1")
                        .amount(BigDecimal.valueOf(150))
                        .reason("Bể ly thủy tinh")
                        .build()))
                .build();
        when(bookingRepository.save(any(Booking.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(bookingService.toBookingResponse(booking)).thenReturn(new BookingResponse());

        checkInOutService.prepareBulkCheckOut("booking-1", request);
        checkInOutService.prepareBulkCheckOut("booking-1", request);

        assertEquals(BigDecimal.valueOf(150), detail.getOtherSurcharges());
        assertEquals("Bể ly thủy tinh", detail.getOtherSurchargeReason());
        assertEquals(BigDecimal.valueOf(150), order.getSurchargeTotalAmount());
        assertEquals(0, order.getTotalAmount().compareTo(BigDecimal.valueOf(1_150)));
        assertEquals(0, order.getRemainingAmount().compareTo(BigDecimal.valueOf(150)));
    }

    @Test
    void rejectsPositiveSurchargeWithoutReasonBeforeSaving() {
        CheckoutPreparationRequest request = CheckoutPreparationRequest.builder()
                .bookingDetailIds(List.of("detail-1"))
                .surcharges(List.of(CheckoutSurchargeRequest.builder()
                        .bookingDetailId("detail-1")
                        .amount(BigDecimal.valueOf(150))
                        .reason(" ")
                        .build()))
                .build();

        assertThrows(AppException.class, () -> checkInOutService.prepareBulkCheckOut("booking-1", request));
        verify(bookingRepository, never()).save(any(Booking.class));
    }
}
