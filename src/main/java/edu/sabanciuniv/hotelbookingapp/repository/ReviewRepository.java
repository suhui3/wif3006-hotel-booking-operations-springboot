package edu.sabanciuniv.hotelbookingapp.repository;

import edu.sabanciuniv.hotelbookingapp.model.Review;
import edu.sabanciuniv.hotelbookingapp.model.dto.HotelReviewAggregateDTO;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ReviewRepository extends JpaRepository<Review, Long> {

    boolean existsByBookingId(Long bookingId);

    Optional<Review> findByBookingId(Long bookingId);

    // Newest first. The id keeps the order the same on every page.
    @EntityGraph(attributePaths = "customer.user")
    Page<Review> findByHotelIdOrderByCreatedAtDescIdDesc(Long hotelId, Pageable pageable);

    // Empty if the hotel has no reviews
    @Query("""
            SELECT new edu.sabanciuniv.hotelbookingapp.model.dto.HotelReviewAggregateDTO(
                r.hotel.id, AVG(r.rating), COUNT(r))
            FROM Review r
            WHERE r.hotel.id = :hotelId
            GROUP BY r.hotel.id
            """)
    Optional<HotelReviewAggregateDTO> findHotelReviewAggregate(@Param("hotelId") Long hotelId);

    @Query("""
            SELECT new edu.sabanciuniv.hotelbookingapp.model.dto.HotelReviewAggregateDTO(
                r.hotel.id, AVG(r.rating), COUNT(r))
            FROM Review r
            GROUP BY r.hotel.id
            """)
    List<HotelReviewAggregateDTO> findHotelReviewAggregates();
}
