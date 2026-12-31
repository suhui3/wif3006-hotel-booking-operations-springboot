package edu.sabanciuniv.hotelbookingapp.repository;

import edu.sabanciuniv.hotelbookingapp.model.Booking;
import edu.sabanciuniv.hotelbookingapp.model.Review;
import edu.sabanciuniv.hotelbookingapp.model.dto.HotelReviewAggregateDTO;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Pageable;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@Transactional
class ReviewRepositoryTest {

    @Autowired
    private ReviewRepository reviewRepository;

    @Autowired
    private BookingRepository bookingRepository;

    @Autowired
    private EntityManager entityManager;

    private Booking booking;

    @BeforeEach
    void findBooking() {
        // Rolled back after each test. Keeps the tests independent of demo reviews.
        reviewRepository.deleteAllInBatch();
        booking = bookingRepository.findAll().stream()
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("Test data must contain a booking"));
    }

    @Test
    void persistsAValidReview() {
        Review review = review(booking, 5, "Excellent stay");

        Review saved = reviewRepository.saveAndFlush(review);

        assertTrue(saved.getId() > 0);
        assertEquals(booking.getId(), saved.getBooking().getId());
        assertEquals(booking.getCustomer().getId(), saved.getCustomer().getId());
        assertEquals(booking.getHotel().getId(), saved.getHotel().getId());
    }

    @Test
    void rejectsAMissingRequiredRelationship() {
        Review review = Review.builder()
                .rating(5)
                .comment("Excellent stay")
                .build();

        assertThrows(RuntimeException.class, () -> reviewRepository.saveAndFlush(review));
    }

    @Test
    void rejectsAnInvalidRating() {
        Review review = review(booking, 6, "Too high");

        assertThrows(RuntimeException.class, () -> reviewRepository.saveAndFlush(review));
    }

    @Test
    void rejectsASecondReviewForTheSameBooking() {
        reviewRepository.saveAndFlush(review(booking, 5, "Excellent stay"));

        assertThrows(DataIntegrityViolationException.class,
                () -> reviewRepository.saveAndFlush(review(booking, 4, "Duplicate")));
    }

    @Test
    void findsReviewsForAHotelNewestFirst() {
        Booking secondBooking = bookingRepository.saveAndFlush(Booking.builder()
                .customer(booking.getCustomer())
                .hotel(booking.getHotel())
                .checkinDate(booking.getCheckinDate())
                .checkoutDate(booking.getCheckoutDate())
                .build());
        Long first = saveReviewFrom(booking, LocalDateTime.of(2026, 12, 10, 9, 0));
        Long second = saveReviewFrom(secondBooking, LocalDateTime.of(2026, 12, 20, 9, 0));

        assertEquals(List.of(second, first), reviewIdsOf(booking.getHotel().getId()));

        // Swap the dates, so that the order cannot come from the ids
        setCreatedAt(second, LocalDateTime.of(2026, 12, 1, 9, 0));
        assertEquals(List.of(first, second), reviewIdsOf(booking.getHotel().getId()));
    }

    @Test
    void returnsNoReviewsForAHotelWithNoReviewRecords() {
        List<Long> reviews = reviewIdsOf(
                bookingRepository.findAll().stream()
                        .map(Booking::getHotel)
                        .filter(hotel -> !hotel.getId().equals(booking.getHotel().getId()))
                        .findFirst()
                        .orElseThrow()
                        .getId());

        assertTrue(reviews.isEmpty());
    }

    @Test
    void returnsTheAverageAndCountOfAHotel() {
        reviewRepository.saveAndFlush(review(booking, 4, "Good stay"));

        List<HotelReviewAggregateDTO> aggregates = reviewRepository.findHotelReviewAggregates();
        HotelReviewAggregateDTO aggregate = aggregates.stream()
                .filter(item -> item.getHotelId().equals(booking.getHotel().getId()))
                .findFirst()
                .orElseThrow();

        assertEquals(1L, aggregate.getReviewCount());
        assertEquals(4.0, aggregate.getAverageRating());
        // The hotel page and the search results show the same numbers
        assertEquals(aggregate, reviewRepository.findHotelReviewAggregate(booking.getHotel().getId()).orElseThrow());
    }

    private Long saveReviewFrom(Booking booking, LocalDateTime createdAt) {
        Long id = reviewRepository.saveAndFlush(review(booking, 5, "Excellent stay")).getId();
        setCreatedAt(id, createdAt);
        return id;
    }

    // createdAt is set by Hibernate and cannot be updated through the entity
    private void setCreatedAt(Long reviewId, LocalDateTime createdAt) {
        entityManager.createNativeQuery("UPDATE hotel_review SET created_at = :createdAt WHERE id = :id")
                .setParameter("createdAt", createdAt)
                .setParameter("id", reviewId)
                .executeUpdate();
    }

    private List<Long> reviewIdsOf(Long hotelId) {
        return reviewRepository.findByHotelIdOrderByCreatedAtDescIdDesc(hotelId, Pageable.unpaged()).stream().map(Review::getId).toList();
    }

    private Review review(Booking booking, int rating, String comment) {
        return Review.builder()
                .booking(booking)
                .customer(booking.getCustomer())
                .hotel(booking.getHotel())
                .rating(rating)
                .comment(comment)
                .build();
    }
}
