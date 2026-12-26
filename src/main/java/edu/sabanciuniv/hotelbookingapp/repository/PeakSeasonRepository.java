package edu.sabanciuniv.hotelbookingapp.repository;

import edu.sabanciuniv.hotelbookingapp.model.PeakSeason;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface PeakSeasonRepository extends JpaRepository<PeakSeason, Long> {

    List<PeakSeason> findByHotel_IdOrderByStartDate(Long hotelId);

}
