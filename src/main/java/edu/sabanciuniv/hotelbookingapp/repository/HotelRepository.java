package edu.sabanciuniv.hotelbookingapp.repository;

import edu.sabanciuniv.hotelbookingapp.model.Hotel;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface HotelRepository extends JpaRepository<Hotel, Long> {

    Optional<Hotel> findByName(String name);

    List<Hotel> findAllByHotelManager_Id(Long id);

    Optional<Hotel> findByIdAndHotelManager_Id(Long id, Long managerId);

    @Query("SELECT h FROM Hotel h WHERE h.address.city = :city")
    List<Hotel> findHotelsByCity(@Param("city") String city);

    // Locks the hotel row until the transaction ends. Used for the final check when a booking is made.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT h FROM Hotel h WHERE h.id = :id")
    Optional<Hotel> findByIdForUpdate(@Param("id") Long id);

}
