package edu.sabanciuniv.hotelbookingapp.repository;

import edu.sabanciuniv.hotelbookingapp.model.Booking;
import edu.sabanciuniv.hotelbookingapp.model.Review;
import edu.sabanciuniv.hotelbookingapp.model.dto.HotelReviewAggregateDTO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.annotation.Transactional;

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

    private Booking booking;

    @BeforeEach
    void findBooking() {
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
        Review first = reviewRepository.saveAndFlush(review(booking, 5, "Excellent stay"));
        first.setCreatedAt(first.getCreatedAt());

        List<Review> reviews = reviewRepository.findByHotelIdOrderByCreatedAtDesc(booking.getHotel().getId());

        assertEquals(1, reviews.size());
        assertEquals(first.getId(), reviews.get(0).getId());
    }

    @Test
    void returnsNoReviewsForAHotelWithNoReviewRecords() {
        List<Review> reviews = reviewRepository.findByHotelIdOrderByCreatedAtDesc(
                bookingRepository.findAll().stream()
                        .map(Booking::getHotel)
                        .filter(hotel -> !hotel.getId().equals(booking.getHotel().getId()))
                        .findFirst()
                        .orElseThrow()
                        .getId());

        assertTrue(reviews.isEmpty());
    }

    @Test
    void returnsHotelAndGlobalAggregates() {
        reviewRepository.saveAndFlush(review(booking, 4, "Good stay"));

        List<HotelReviewAggregateDTO> aggregates = reviewRepository.findHotelReviewAggregates();
        HotelReviewAggregateDTO aggregate = aggregates.stream()
                .filter(item -> item.getHotelId().equals(booking.getHotel().getId()))
                .findFirst()
                .orElseThrow();

        assertEquals(1L, aggregate.getReviewCount());
        assertEquals(4.0, aggregate.getAverageRating());
        assertEquals(4.0, reviewRepository.findGlobalAverageRating());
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
