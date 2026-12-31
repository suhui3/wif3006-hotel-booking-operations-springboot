package edu.sabanciuniv.hotelbookingapp.service;

import edu.sabanciuniv.hotelbookingapp.model.Booking;
import edu.sabanciuniv.hotelbookingapp.model.Customer;
import edu.sabanciuniv.hotelbookingapp.model.Hotel;
import edu.sabanciuniv.hotelbookingapp.model.Review;
import edu.sabanciuniv.hotelbookingapp.model.User;
import edu.sabanciuniv.hotelbookingapp.model.dto.BookingDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.ReviewDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.ReviewEligibilityDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.ReviewSubmissionDTO;
import edu.sabanciuniv.hotelbookingapp.model.enums.BookingStatus;
import edu.sabanciuniv.hotelbookingapp.repository.ReviewRepository;
import edu.sabanciuniv.hotelbookingapp.service.impl.ReviewServiceImpl;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ReviewSubmissionServiceTest {

    private final ReviewRepository reviewRepository = mock(ReviewRepository.class);
    private final BookingService bookingService = mock(BookingService.class);
    private final EntityManager entityManager = mock(EntityManager.class);
    private final ReviewService reviewService =
            new ReviewServiceImpl(reviewRepository, bookingService, entityManager);

    private BookingDTO booking;

    @BeforeEach
    void setUp() {
        booking = BookingDTO.builder()
                .id(30L)
                .customerId(10L)
                .hotelId(20L)
                .status(BookingStatus.CHECKED_OUT)
                .checkedOutAt(LocalDateTime.now())
                .checkoutDate(LocalDate.now())
                .build();
        when(bookingService.findBookingByIdAndCustomerId(30L, 10L)).thenReturn(booking);
        when(entityManager.getReference(Booking.class, 30L)).thenReturn(Booking.builder().id(30L).build());
        when(entityManager.getReference(Customer.class, 10L)).thenReturn(customer());
        when(entityManager.getReference(Hotel.class, 20L)).thenReturn(Hotel.builder().id(20L).build());
    }

    @Test
    void aCheckedOutBookingWithinThirtyDaysIsEligible() {
        ReviewEligibilityDTO eligibility = reviewService.getReviewEligibility(30L, 10L);

        assertTrue(eligibility.isEligible());
        assertFalse(eligibility.isAlreadyReviewed());
    }

    @Test
    void exactlyThirtyDaysAfterCheckOutIsStillEligible() {
        booking.setCheckedOutAt(LocalDateTime.now().minusDays(30));

        ReviewEligibilityDTO eligibility = reviewService.getReviewEligibility(30L, 10L);

        assertTrue(eligibility.isEligible());
    }

    @Test
    void aBookingAfterThirtyDaysIsNotEligible() {
        booking.setCheckedOutAt(LocalDateTime.now().minusDays(31));

        ReviewEligibilityDTO eligibility = reviewService.getReviewEligibility(30L, 10L);

        assertFalse(eligibility.isEligible());
        assertTrue(eligibility.getMessage().contains("30-day"));
    }

    @Test
    void aBookingThatIsNotCheckedOutIsNotEligible() {
        booking.setStatus(BookingStatus.CHECKED_IN);

        ReviewEligibilityDTO eligibility = reviewService.getReviewEligibility(30L, 10L);

        assertFalse(eligibility.isEligible());
        assertTrue(eligibility.getMessage().contains("after"));
    }

    @Test
    void anExistingReviewIsShownInsteadOfTheSubmissionForm() {
        Review existing = Review.builder()
                .id(40L)
                .customer(customer())
                .rating(5)
                .comment("Great")
                .createdAt(LocalDateTime.now())
                .build();
        when(reviewRepository.findByBookingId(30L)).thenReturn(Optional.of(existing));

        ReviewEligibilityDTO eligibility = reviewService.getReviewEligibility(30L, 10L);

        assertFalse(eligibility.isEligible());
        assertTrue(eligibility.isAlreadyReviewed());
        assertEquals(40L, eligibility.getExistingReview().getId());
    }

    @Test
    void aDifferentCustomerCannotAccessTheBooking() {
        when(bookingService.findBookingByIdAndCustomerId(30L, 11L))
                .thenThrow(new jakarta.persistence.EntityNotFoundException("Booking not found"));

        assertThrows(jakarta.persistence.EntityNotFoundException.class,
                () -> reviewService.getReviewEligibility(30L, 11L));
    }

    @Test
    void validReviewIsSavedAndReturned() {
        ReviewSubmissionDTO submission = ReviewSubmissionDTO.builder()
                .rating(5)
                .comment("Excellent")
                .build();
        when(reviewRepository.existsByBookingId(30L)).thenReturn(false);
        when(reviewRepository.saveAndFlush(any(Review.class))).thenAnswer(invocation -> {
            Review review = invocation.getArgument(0);
            review.setId(40L);
            review.setCreatedAt(LocalDateTime.now());
            return review;
        });

        ReviewDTO result = reviewService.submitReview(30L, 10L, submission);

        assertEquals(40L, result.getId());
        assertEquals(5, result.getRating());
        assertEquals("Excellent", result.getComment());
    }

    @Test
    void invalidRatingAndTextAreRejected() {
        assertThrows(IllegalArgumentException.class,
                () -> reviewService.submitReview(30L, 10L,
                        ReviewSubmissionDTO.builder().rating(0).comment("Bad").build()));
        assertThrows(IllegalArgumentException.class,
                () -> reviewService.submitReview(30L, 10L,
                        ReviewSubmissionDTO.builder().rating(5).comment(" ").build()));
    }

    @Test
    void anExistingReviewPreventsAnotherSubmission() {
        when(reviewRepository.existsByBookingId(30L)).thenReturn(true);

        assertThrows(IllegalStateException.class,
                () -> reviewService.submitReview(30L, 10L,
                        ReviewSubmissionDTO.builder().rating(5).comment("Duplicate").build()));
    }

    @Test
    void persistenceFailureIsPropagated() {
        when(reviewRepository.existsByBookingId(30L)).thenReturn(false);
        when(reviewRepository.saveAndFlush(any(Review.class)))
                .thenThrow(new org.springframework.dao.DataAccessResourceFailureException("Unavailable"));

        assertThrows(org.springframework.dao.DataAccessResourceFailureException.class,
                () -> reviewService.submitReview(30L, 10L,
                        ReviewSubmissionDTO.builder().rating(5).comment("Excellent").build()));
    }

    private Customer customer() {
        return Customer.builder().id(10L).user(User.builder().name("Ada").lastName("Lovelace").build()).build();
    }
}
