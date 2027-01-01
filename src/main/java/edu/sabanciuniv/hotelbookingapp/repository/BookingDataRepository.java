package edu.sabanciuniv.hotelbookingapp.repository;

import edu.sabanciuniv.hotelbookingapp.model.BookedRoom;
import edu.sabanciuniv.hotelbookingapp.model.dto.BookingSummaryDTO;
import edu.sabanciuniv.hotelbookingapp.model.enums.BookingStatus;
import edu.sabanciuniv.hotelbookingapp.model.enums.RoomType;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

/**
 * Read-only queries for the shared Booking Data component. It extends Repository instead of JpaRepository,
 * so it has no save or delete methods. Bookings are written only through BookingRepository.
 */
public interface BookingDataRepository extends Repository<BookedRoom, Long> {

    @Query("SELECT new edu.sabanciuniv.hotelbookingapp.model.dto.BookingSummaryDTO(" +
            "b.id, b.confirmationNumber, CONCAT(u.name, ' ', u.lastName), b.checkinDate, b.checkoutDate, b.status, br.count) " +
            "FROM BookedRoom br " +
            "JOIN br.booking b " +
            "JOIN b.customer.user u " +
            "WHERE b.hotel.id = :hotelId " +
            "AND br.roomType = :roomType " +
            "AND b.status IN :statuses " +
            "AND b.checkinDate < :to AND b.checkoutDate > :from " +
            "ORDER BY b.checkinDate, b.id")
    List<BookingSummaryDTO> findOverlappingBookings(@Param("hotelId") Long hotelId,
                                                    @Param("roomType") RoomType roomType,
                                                    @Param("statuses") Collection<BookingStatus> statuses,
                                                    @Param("from") LocalDate from,
                                                    @Param("to") LocalDate to);

    // Room assignments are written by Module 4 at check-in and stay after check-out, so the status decides
    @Query("SELECT COUNT(a) > 0 FROM RoomAssignment a WHERE a.roomUnit.id = :roomUnitId AND a.booking.status = :status")
    boolean existsAssignmentWithStatus(@Param("roomUnitId") Long roomUnitId, @Param("status") BookingStatus status);

    @Query("SELECT COUNT(b) > 0 FROM Booking b WHERE b.id = :bookingId AND b.customer.id = :customerId AND b.status = :status")
    boolean existsBookingInStatus(@Param("bookingId") Long bookingId, @Param("customerId") Long customerId,
                                   @Param("status") BookingStatus status);

    @Query("SELECT COUNT(b) > 0 FROM Booking b WHERE b.hotel.id = :hotelId")
    boolean existsBookingAtHotel(@Param("hotelId") Long hotelId);

}
