package edu.sabanciuniv.hotelbookingapp.repository;

import edu.sabanciuniv.hotelbookingapp.model.RoomAssignment;
import edu.sabanciuniv.hotelbookingapp.model.enums.BookingStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Set;

@Repository
public interface RoomAssignmentRepository extends JpaRepository<RoomAssignment, Long> {

    // With CHECKED_IN these are the occupied rooms of the hotel
    @Query("SELECT a.roomUnit.id FROM RoomAssignment a " +
            "WHERE a.roomUnit.hotel.id = :hotelId AND a.booking.status = :status")
    Set<Long> findUnitIdsByBookingStatus(@Param("hotelId") Long hotelId, @Param("status") BookingStatus status);

}
