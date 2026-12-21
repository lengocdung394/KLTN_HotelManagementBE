package iuh.fit.se.hotelmanagement_be.modular.booking.services;

import iuh.fit.se.hotelmanagement_be.modular.booking.entities.BookingDetail;
import iuh.fit.se.hotelmanagement_be.modular.booking.entities.enums.BookingStatus;
import iuh.fit.se.hotelmanagement_be.modular.booking.entities.enums.BookingStatusType;
import iuh.fit.se.hotelmanagement_be.modular.booking.requests.CheckoutPreparationRequest;
import iuh.fit.se.hotelmanagement_be.modular.booking.requests.CheckoutRequest;
import iuh.fit.se.hotelmanagement_be.modular.booking.responses.BookingDetailForCheckInOutResponse;
import iuh.fit.se.hotelmanagement_be.modular.booking.responses.BookingDetailResponse;
import iuh.fit.se.hotelmanagement_be.modular.booking.responses.BookingResponse;
import iuh.fit.se.hotelmanagement_be.modular.booking.responses.CheckInOutSummaryResponse;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.math.BigDecimal;
import java.util.List;

public interface CheckInOutService {
    CheckInOutSummaryResponse getSummary(Long hotelId, LocalDate date);

    // lây danh sach check in checkout
    List<BookingDetailForCheckInOutResponse> getTodayCheckInList(Long hotelId, LocalDate date, BookingStatusType status, BookingStatus bookingStatus);

    List<BookingDetailForCheckInOutResponse> getTodayCheckOutList(Long hotelId, LocalDate date, BookingStatusType status, BookingStatus bookingStatus);

    List<BookingDetailForCheckInOutResponse> getEarlyCheckInsByDate(Long hotelId, LocalDate date);

    List<BookingDetailForCheckInOutResponse> mapToBookingDetailResponseList(List<BookingDetail> details);

    // ham checkin checkout

    BookingResponse processBulkCheckIn(String bookingId, List<String> bookingDetailIds, String employeeId);

    BookingResponse prepareBulkCheckOut(String bookingId, CheckoutPreparationRequest request);

    BigDecimal previewLateCheckOutFee(BookingDetail detail, LocalDateTime actualCheckOut);

    void cancelUnusedServicesBeforeCheckout(String bookingId, List<String> bookingDetailIds, String employeeId);

    BookingResponse processBulkCheckOut(String bookingId, CheckoutRequest request, String employeeId);
}
