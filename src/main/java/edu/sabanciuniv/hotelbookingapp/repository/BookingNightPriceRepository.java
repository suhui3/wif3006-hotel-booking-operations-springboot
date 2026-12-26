package edu.sabanciuniv.hotelbookingapp.repository;

import edu.sabanciuniv.hotelbookingapp.model.BookingNightPrice;
import edu.sabanciuniv.hotelbookingapp.model.dto.RoomTypeRevenueDTO;
import edu.sabanciuniv.hotelbookingapp.model.enums.BookingStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

@Repository
public interface BookingNightPriceRepository extends JpaRepository<BookingNightPrice, Long> {

    List<BookingNightPrice> findByBooking_IdOrderById(Long bookingId);

    // The "to" date is not included. Room types without night prices are left out.
    @Query("SELECT new edu.sabanciuniv.hotelbookingapp.model.dto.RoomTypeRevenueDTO(" +
            "p.roomType, SUM(p.quantity), SUM(p.amount)) " +
            "FROM BookingNightPrice p JOIN p.booking b " +
            "WHERE b.hotel.id = :hotelId AND b.status IN :statuses AND p.night >= :from AND p.night < :to " +
            "GROUP BY p.roomType")
    List<RoomTypeRevenueDTO> sumByRoomType(@Param("hotelId") Long hotelId, @Param("statuses") Collection<BookingStatus> statuses,
                                           @Param("from") LocalDate from, @Param("to") LocalDate to);

}
