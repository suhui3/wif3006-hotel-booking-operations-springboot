package edu.sabanciuniv.hotelbookingapp.repository;

import edu.sabanciuniv.hotelbookingapp.model.BookingNightPrice;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface BookingNightPriceRepository extends JpaRepository<BookingNightPrice, Long> {

    List<BookingNightPrice> findByBooking_IdOrderById(Long bookingId);

}
