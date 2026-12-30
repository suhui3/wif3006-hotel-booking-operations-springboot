package edu.sabanciuniv.hotelbookingapp.service;

import edu.sabanciuniv.hotelbookingapp.model.Booking;
import edu.sabanciuniv.hotelbookingapp.model.Customer;
import edu.sabanciuniv.hotelbookingapp.model.Hotel;
import edu.sabanciuniv.hotelbookingapp.model.Review;
import edu.sabanciuniv.hotelbookingapp.model.dto.ReviewDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.ReviewEligibilityDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.ReviewSubmissionDTO;
import edu.sabanciuniv.hotelbookingapp.model.enums.BookingStatus;
import edu.sabanciuniv.hotelbookingapp.repository.BookingRepository;
import edu.sabanciuniv.hotelbookingapp.repository.ReviewRepository;
import edu.sabanciuniv.hotelbookingapp.service.impl.ReviewServiceImpl;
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
    private final BookingRepository bookingRepository = mock(BookingRepository.class);
    private final ReviewService reviewService =
            new ReviewServiceImpl(reviewRepository, bookingRepository);

    private Booking booking;

    @BeforeEach
    void setUp() {
        Customer customer = Customer.builder().id(10L).build();
        Hotel hotel = Hotel.builder().id(20L).build();
        booking = Booking.builder()
                .id(30L)
                .customer(customer)
                .hotel(hotel)
                .status(BookingStatus.CHECKED_OUT)
                .checkedOutAt(LocalDateTime.now())
                .checkoutDate(LocalDate.now())
                .build();
        when(bookingRepository.findBookingByIdAndCustomerId(30L, 10L))
                .thenReturn(Optional.of(booking));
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
                .booking(booking)
                .customer(booking.getCustomer())
                .rating(5)
                .comment("Great")
                .createdAt(LocalDateTime.now())
                .build();
        existing.getCustomer().setUser(edu.sabanciuniv.hotelbookingapp.model.User.builder()
                .name("Ada")
                .lastName("Lovelace")
                .build());
        when(reviewRepository.findByBookingId(30L)).thenReturn(Optional.of(existing));

        ReviewEligibilityDTO eligibility = reviewService.getReviewEligibility(30L, 10L);

        assertFalse(eligibility.isEligible());
        assertTrue(eligibility.isAlreadyReviewed());
        assertEquals(40L, eligibility.getExistingReview().getId());
    }

    @Test
    void aDifferentCustomerCannotAccessTheBooking() {
        when(bookingRepository.findBookingByIdAndCustomerId(30L, 11L))
                .thenReturn(Optional.empty());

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
            review.getCustomer().setUser(edu.sabanciuniv.hotelbookingapp.model.User.builder()
                    .name("Ada")
                    .lastName("Lovelace")
                    .build());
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
}
