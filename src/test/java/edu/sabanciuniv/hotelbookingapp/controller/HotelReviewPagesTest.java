package edu.sabanciuniv.hotelbookingapp.controller;

import edu.sabanciuniv.hotelbookingapp.model.dto.HotelReviewSummaryDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.ReviewDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.ReviewEligibilityDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.ReviewPageDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.ReviewSubmissionDTO;
import edu.sabanciuniv.hotelbookingapp.repository.BookingRepository;
import edu.sabanciuniv.hotelbookingapp.repository.CustomerRepository;
import edu.sabanciuniv.hotelbookingapp.repository.HotelRepository;
import edu.sabanciuniv.hotelbookingapp.service.ReviewService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@WithMockUser(username = "customer1@hotel.com", roles = "CUSTOMER")
class HotelReviewPagesTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private HotelRepository hotelRepository;

    @Autowired
    private CustomerRepository customerRepository;

    @Autowired
    private BookingRepository bookingRepository;

    @MockBean
    private ReviewService reviewService;

    private String hotelPage;

    @BeforeEach
    void setUp() {
        LocalDate checkin = LocalDate.now().plusDays(30);
        Long hotelId = hotelRepository.findAll().get(0).getId();
        hotelPage = "/hotel-details/" + hotelId
                + "?checkinDate=" + checkin
                + "&checkoutDate=" + checkin.plusDays(2);
    }

    @Test
    void hotelDetailsIncludesReviewSummaryAndReviewList() throws Exception {
        when(reviewService.getHotelReviewSummary(org.mockito.ArgumentMatchers.anyLong()))
                .thenReturn(HotelReviewSummaryDTO.builder()
                        .averageRating(4.5)
                        .reviewCount(1)
                        .build());
        when(reviewService.getHotelReviews(anyLong(), anyInt()))
                .thenReturn(new ReviewPageDTO(List.of(ReviewDTO.builder()
                        .id(1L)
                        .rating(5)
                        .comment("A wonderful stay")
                        .reviewerName("Ada Lovelace")
                        .createdAt(LocalDateTime.now())
                        .build()), 1, 1));

        mockMvc.perform(get(hotelPage))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Guest reviews")))
                .andExpect(content().string(containsString("A wonderful stay")))
                .andExpect(content().string(containsString("Ada Lovelace")));
    }

    @Test
    void hotelDetailsShowsNoReviewsState() throws Exception {
        when(reviewService.getHotelReviewSummary(org.mockito.ArgumentMatchers.anyLong()))
                .thenReturn(HotelReviewSummaryDTO.builder()
                        .averageRating(0.0)
                        .reviewCount(0)
                        .build());
        when(reviewService.getHotelReviews(anyLong(), anyInt()))
                .thenReturn(new ReviewPageDTO(List.of(), 1, 0));

        mockMvc.perform(get(hotelPage))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("No reviews yet")));
    }

    @Test
    void hotelDetailsStillLoadsWhenReviewsCannotBeLoaded() throws Exception {
        when(reviewService.getHotelReviewSummary(org.mockito.ArgumentMatchers.anyLong()))
                .thenThrow(new IllegalStateException("Database unavailable"));

        mockMvc.perform(get(hotelPage))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Reviews are temporarily unavailable")))
                .andExpect(content().string(not(containsString("A wonderful stay"))));
    }

    @Test
    void bookingDetailsShowsTheReviewFormWhenEligible() throws Exception {
        Long customerId = customerRepository.findByUsername("customer1@hotel.com")
                .orElseThrow()
                .getId();
        Long bookingId = bookingRepository.findBookingsByCustomerId(customerId).stream()
                .findFirst()
                .orElseThrow()
                .getId();
        when(reviewService.getReviewEligibility(anyLong(), anyLong()))
                .thenReturn(ReviewEligibilityDTO.builder()
                        .eligible(true)
                        .alreadyReviewed(false)
                        .build());

        mockMvc.perform(get("/customer/bookings/" + bookingId))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Review this stay")))
                .andExpect(content().string(containsString("Submit review")));
    }

    @Test
    void reviewSubmissionRedirectsBackToTheBookingWithSuccess() throws Exception {
        Long customerId = customerRepository.findByUsername("customer1@hotel.com")
                .orElseThrow()
                .getId();
        Long bookingId = bookingRepository.findBookingsByCustomerId(customerId).stream()
                .findFirst()
                .orElseThrow()
                .getId();
        when(reviewService.submitReview(anyLong(), anyLong(), any(ReviewSubmissionDTO.class)))
                .thenReturn(ReviewDTO.builder()
                        .id(1L)
                        .rating(5)
                        .comment("Excellent")
                        .build());

        mockMvc.perform(post("/customer/bookings/" + bookingId + "/review")
                        .with(csrf())
                        .param("rating", "5")
                        .param("comment", "Excellent"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/customer/bookings/" + bookingId));
    }
}
