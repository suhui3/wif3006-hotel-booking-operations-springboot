package edu.sabanciuniv.hotelbookingapp.repository;

import edu.sabanciuniv.hotelbookingapp.model.Staff;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface StaffRepository extends JpaRepository<Staff, Long> {

    @Query("SELECT s.hotel.id FROM Staff s WHERE s.user.id = :userId")
    Optional<Long> findHotelIdByUserId(@Param("userId") Long userId);

    Optional<Staff> findByUserId(Long userId);

}
