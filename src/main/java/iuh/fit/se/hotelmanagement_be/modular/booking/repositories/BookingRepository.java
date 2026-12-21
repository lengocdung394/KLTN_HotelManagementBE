package iuh.fit.se.hotelmanagement_be.modular.booking.repositories;

import iuh.fit.se.hotelmanagement_be.modular.booking.entities.Booking;
import iuh.fit.se.hotelmanagement_be.modular.booking.entities.BookingDetail;
import iuh.fit.se.hotelmanagement_be.modular.booking.entities.enums.BookingStatus;
import iuh.fit.se.hotelmanagement_be.modular.booking.entities.enums.BookingStatusType;
import iuh.fit.se.hotelmanagement_be.modular.room.entities.Room;
import iuh.fit.se.hotelmanagement_be.modular.room.entities.enums.RoomType;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface BookingRepository extends JpaRepository<Booking, String> {
    interface RoomTypeBookingReportProjection {
        RoomType getRoomType();
        Long getBookingCount();
    }

    @Query("""
            SELECT bd.room.roomType AS roomType, COUNT(bd) AS bookingCount
            FROM Booking b
            JOIN b.bookingDetails bd
            WHERE b.hotel.id = :hotelId
              AND b.createdAt >= :start
              AND b.createdAt < :end
              AND (b.bookingStatus IS NULL OR b.bookingStatus NOT IN :cancelledBookingStatuses)
              AND (bd.status IS NULL OR bd.status <> :cancelledDetailStatus)
            GROUP BY bd.room.roomType
            """)
    List<RoomTypeBookingReportProjection> getRoomTypeBookingReport(
            @Param("hotelId") Long hotelId,
            @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end,
            @Param("cancelledBookingStatuses") List<BookingStatus> cancelledBookingStatuses,
            @Param("cancelledDetailStatus") BookingStatusType cancelledDetailStatus
    );

    @Query("""
            SELECT DISTINCT bd
            FROM Booking b
            JOIN b.bookingDetails bd
            WHERE b.hotel.id = :hotelId
              AND COALESCE(bd.actualCheckInTime, bd.checkinTime) >= :start
              AND COALESCE(bd.actualCheckInTime, bd.checkinTime) < :end
              AND bd.status IN :revenueRoomStatuses
            """)
    List<BookingDetail> findRoomRevenueDetailsForPeriod(
            @Param("hotelId") Long hotelId,
            @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end,
            @Param("revenueRoomStatuses") List<BookingStatusType> revenueRoomStatuses
    );

    @Query("""
            SELECT SUM(bd.lateCheckOutFee)
            FROM Booking b
            JOIN b.bookingDetails bd
            WHERE b.hotel.id = :hotelId
              AND COALESCE(bd.actualCheckOutTime, bd.checkoutTime) >= :start
              AND COALESCE(bd.actualCheckOutTime, bd.checkoutTime) < :end
              AND bd.status = :checkedOutStatus
            """)
    BigDecimal sumLateCheckOutFeesForPeriod(
            @Param("hotelId") Long hotelId,
            @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end,
            @Param("checkedOutStatus") BookingStatusType checkedOutStatus
    );

    @Query("""
            SELECT COUNT(b)
            FROM Booking b
            WHERE b.hotel.id = :hotelId
              AND b.createdAt >= :start
              AND b.createdAt < :end
            """)
    long countCreatedBookingsForPeriod(
            @Param("hotelId") Long hotelId,
            @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end
    );

    // Lá»c danh sÃ¡ch booking theo khÃ¡ch sáº¡n (hotelId) thÃ´ng qua chuá»—i quan há»‡ phÃ²ng -> táº§ng -> tÃ²a nhÃ  -> khÃ¡ch sáº¡n
    @Query("""
                SELECT DISTINCT b FROM Booking b
                JOIN b.bookingDetails bd
                JOIN bd.room r
                JOIN r.floor f
                JOIN f.building bu
                JOIN bu.hotel h
                WHERE h.id = :hotelId
            """)
    List<Booking> findAllByHotelId(@Param("hotelId") Long hotelId);

    @Query("""
                select b
                from Booking b
                left join fetch b.hotel
                where b.bookingStatus = :status
                  and b.createdAt < :threshold
            """)
    List<Booking> findExpiredPendingBookings(@Param("threshold") LocalDateTime threshold, @Param("status") BookingStatus status);
    // ham tim kiem booking de phuc vu huy booking
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select booking from Booking booking where booking.id = :bookingId")
    Optional<Booking> findByIdForUpdate(@Param("bookingId") String bookingId);


    @Query("""
            SELECT DISTINCT b FROM Booking b
            WHERE (:customerId IS NOT NULL AND b.customer.id = :customerId)
               OR (:email IS NOT NULL AND b.customer.email IS NOT NULL AND LOWER(b.customer.email) = LOWER(:email))
            ORDER BY b.createdAt DESC
            """)
    List<Booking> findByCustomerIdOrEmail(@Param("customerId") String customerId, @Param("email") String email);

    @Query("""
            SELECT DISTINCT b FROM Booking b
            WHERE (:customerId IS NOT NULL AND b.customer.id = :customerId)
               OR (:email IS NOT NULL AND b.customer.email IS NOT NULL AND LOWER(TRIM(b.customer.email)) = LOWER(TRIM(:email)))
               OR (:phone IS NOT NULL AND b.customer.phone IS NOT NULL AND TRIM(b.customer.phone) = TRIM(:phone))
               OR (:cccd IS NOT NULL AND b.customer.cccd IS NOT NULL AND TRIM(b.customer.cccd) = TRIM(:cccd))
            ORDER BY b.createdAt DESC
            """)
    List<Booking> findByCustomerIdentity(
            @Param("customerId") String customerId,
            @Param("email") String email,
            @Param("phone") String phone,
            @Param("cccd") String cccd
    );

    @Query("""
            SELECT SUM(o.totalAmount)
            FROM Booking b
            JOIN b.order o
            WHERE b.customer.id = :customerId
              AND b.bookingStatus = :completedStatus
            """)
    BigDecimal sumCompletedBookingAmountsByCustomerId(
            @Param("customerId") String customerId,
            @Param("completedStatus") BookingStatus completedStatus
    );
}