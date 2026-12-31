package edu.sabanciuniv.hotelbookingapp.service;

import edu.sabanciuniv.hotelbookingapp.model.Customer;
import edu.sabanciuniv.hotelbookingapp.model.Review;
import edu.sabanciuniv.hotelbookingapp.model.User;
import edu.sabanciuniv.hotelbookingapp.model.dto.HotelReviewAggregateDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.HotelReviewSummaryDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.ReviewDTO;
import edu.sabanciuniv.hotelbookingapp.repository.ReviewRepository;
import edu.sabanciuniv.hotelbookingapp.service.impl.ReviewServiceImpl;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ReviewServiceTest {

    private final ReviewRepository reviewRepository = mock(ReviewRepository.class);
    private final ReviewService reviewService = new ReviewServiceImpl(
            reviewRepository, mock(BookingService.class), mock(EntityManager.class));

    @Test
    void calculatesAverageRatingAndReviewCount() {
        when(reviewRepository.findHotelReviewAggregate(1L)).thenReturn(Optional.of(new HotelReviewAggregateDTO(1L, 4.0, 2L)));

        HotelReviewSummaryDTO summary = reviewService.getHotelReviewSummary(1L);

        assertEquals(4.0, summary.getAverageRating());
        assertEquals(2, summary.getReviewCount());
    }

    @Test
    void returnsAZeroSummaryForAHotelWithNoReviews() {
        when(reviewRepository.findHotelReviewAggregate(1L)).thenReturn(Optional.empty());

        HotelReviewSummaryDTO summary = reviewService.getHotelReviewSummary(1L);

        assertEquals(0.0, summary.getAverageRating());
        assertEquals(0, summary.getReviewCount());
    }

    @Test
    void returnsReviewsNewestFirst() {
        LocalDateTime oldest = LocalDateTime.now().minusDays(1);
        LocalDateTime newest = LocalDateTime.now();
        reviewsAre(List.of(
                validReview(2L, 4, "New", newest),
                validReview(1L, 5, "Old", oldest)));

        List<ReviewDTO> reviews = reviewService.getHotelReviews(1L, 1).getReviews();

        assertEquals(List.of(2L, 1L), reviews.stream().map(ReviewDTO::getId).toList());
    }

    @Test
    void ignoresInvalidReviewRecords() {
        Review invalidRating = validReview(2L, 6, "Invalid rating", LocalDateTime.now());
        Review missingAuthor = validReview(3L, 5, "Missing author", LocalDateTime.now());
        missingAuthor.setCustomer(null);
        Review missingText = validReview(4L, 5, " ", LocalDateTime.now());

        reviewsAre(List.of(
                validReview(1L, 5, "Valid", LocalDateTime.now()),
                invalidRating,
                missingAuthor,
                missingText));

        List<ReviewDTO> reviews = reviewService.getHotelReviews(1L, 1).getReviews();

        // UC-22 A6.1: a rating without text is still shown
        assertEquals(List.of(1L, 4L), reviews.stream().map(ReviewDTO::getId).toList());
        assertEquals("Ada Lovelace", reviews.get(0).getReviewerName());
    }

    private void reviewsAre(List<Review> reviews) {
        when(reviewRepository.findByHotelIdOrderByCreatedAtDescIdDesc(eq(1L), any())).thenReturn(new PageImpl<>(reviews));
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
