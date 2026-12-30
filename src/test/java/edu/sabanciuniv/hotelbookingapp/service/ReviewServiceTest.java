package edu.sabanciuniv.hotelbookingapp.service;

import edu.sabanciuniv.hotelbookingapp.model.Customer;
import edu.sabanciuniv.hotelbookingapp.model.Review;
import edu.sabanciuniv.hotelbookingapp.model.User;
import edu.sabanciuniv.hotelbookingapp.model.dto.HotelReviewSummaryDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.ReviewDTO;
import edu.sabanciuniv.hotelbookingapp.repository.BookingRepository;
import edu.sabanciuniv.hotelbookingapp.repository.ReviewRepository;
import edu.sabanciuniv.hotelbookingapp.service.impl.ReviewServiceImpl;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ReviewServiceTest {

    private final ReviewRepository reviewRepository = mock(ReviewRepository.class);
    private final BookingRepository bookingRepository = mock(BookingRepository.class);
    private final ReviewService reviewService = new ReviewServiceImpl(reviewRepository, bookingRepository);

    @Test
    void calculatesAverageRatingAndReviewCount() {
        when(reviewRepository.findByHotelIdOrderByCreatedAtDesc(1L)).thenReturn(List.of(
                validReview(1L, 5, "Excellent", LocalDateTime.now()),
                validReview(2L, 3, "Okay", LocalDateTime.now())));

        HotelReviewSummaryDTO summary = reviewService.getHotelReviewSummary(1L);

        assertEquals(4.0, summary.getAverageRating());
        assertEquals(2, summary.getReviewCount());
    }

    @Test
    void returnsAZeroSummaryForAHotelWithNoReviews() {
        when(reviewRepository.findByHotelIdOrderByCreatedAtDesc(1L)).thenReturn(List.of());

        HotelReviewSummaryDTO summary = reviewService.getHotelReviewSummary(1L);

        assertEquals(0.0, summary.getAverageRating());
        assertEquals(0, summary.getReviewCount());
    }

    @Test
    void returnsReviewsNewestFirst() {
        LocalDateTime oldest = LocalDateTime.now().minusDays(1);
        LocalDateTime newest = LocalDateTime.now();
        when(reviewRepository.findByHotelIdOrderByCreatedAtDesc(1L)).thenReturn(List.of(
                validReview(2L, 4, "New", newest),
                validReview(1L, 5, "Old", oldest)));

        List<ReviewDTO> reviews = reviewService.getHotelReviews(1L);

        assertEquals(List.of(2L, 1L), reviews.stream().map(ReviewDTO::getId).toList());
    }

    @Test
    void ignoresInvalidReviewRecords() {
        Review invalidRating = validReview(2L, 6, "Invalid rating", LocalDateTime.now());
        Review missingAuthor = validReview(3L, 5, "Missing author", LocalDateTime.now());
        missingAuthor.setCustomer(null);
        Review missingText = validReview(4L, 5, " ", LocalDateTime.now());

        when(reviewRepository.findByHotelIdOrderByCreatedAtDesc(1L)).thenReturn(List.of(
                validReview(1L, 5, "Valid", LocalDateTime.now()),
                invalidRating,
                missingAuthor,
                missingText));

        List<ReviewDTO> reviews = reviewService.getHotelReviews(1L);

        assertEquals(1, reviews.size());
        assertEquals(1L, reviews.get(0).getId());
        assertEquals("Ada Lovelace", reviews.get(0).getReviewerName());
    }

    @Test
    void summaryIgnoresInvalidRecords() {
        Review invalid = validReview(2L, 6, "Invalid", LocalDateTime.now());
        when(reviewRepository.findByHotelIdOrderByCreatedAtDesc(1L)).thenReturn(List.of(
                validReview(1L, 5, "Valid", LocalDateTime.now()),
                invalid));

        HotelReviewSummaryDTO summary = reviewService.getHotelReviewSummary(1L);

        assertEquals(5.0, summary.getAverageRating());
        assertEquals(1, summary.getReviewCount());
        assertTrue(summary.getReviewCount() >= 0);
    }

    private Review validReview(Long id, int rating, String comment, LocalDateTime createdAt) {
        User user = User.builder()
                .name("Ada")
                .lastName("Lovelace")
                .build();
        Customer customer = Customer.builder()
                .user(user)
                .build();
        return Review.builder()
                .id(id)
                .customer(customer)
                .rating(rating)
                .comment(comment)
                .createdAt(createdAt)
                .build();
    }
}
