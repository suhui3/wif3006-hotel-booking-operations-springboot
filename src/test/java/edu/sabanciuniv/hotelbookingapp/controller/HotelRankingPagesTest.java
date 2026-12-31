package edu.sabanciuniv.hotelbookingapp.controller;

import edu.sabanciuniv.hotelbookingapp.model.dto.HotelAvailabilityDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.HotelReviewAggregateDTO;
import edu.sabanciuniv.hotelbookingapp.repository.ReviewRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.SpyBean;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Runs the search pages against the seed hotels, with chosen review results.
 */
@SpringBootTest
@AutoConfigureMockMvc
@WithMockUser(username = "customer1@hotel.com", roles = "CUSTOMER")
class HotelRankingPagesTest {

    private final LocalDate checkin = LocalDate.now().plusDays(30);

    @Autowired
    private MockMvc mockMvc;
    // Not a mock: the demo data must still be saved, because other tests use the same database
    @SpyBean
    private ReviewRepository reviewRepository;

    @Test
    void recommendedSortPutsTheBestScoreFirst() throws Exception {
        List<Long> existingOrder = search(null);
        assertTrue(existingOrder.size() > 1, "The seed data must have several hotels in Istanbul");
        Long last = existingOrder.get(existingOrder.size() - 1);
        when(reviewRepository.findHotelReviewAggregates()).thenReturn(List.of(
                new HotelReviewAggregateDTO(existingOrder.get(0), 5.0, 1L),
                new HotelReviewAggregateDTO(last, 4.8, 200L)));

        List<Long> recommended = search("recommended");

        assertEquals(List.of(last, existingOrder.get(0)), recommended.subList(0, 2));
        assertEquals(existingOrder.size(), recommended.size());
        assertEquals(existingOrder, search(null));
    }

    @Test
    void searchAndDetailsStillWorkWhenTheReviewsCannotBeLoaded() throws Exception {
        List<Long> existingOrder = search(null);
        when(reviewRepository.findHotelReviewAggregates())
                .thenThrow(new DataAccessResourceFailureException("No connection"));

        assertEquals(existingOrder, search(null));
        assertEquals(existingOrder, search("recommended"));
        mockMvc.perform(withDates(get("/hotel-details/{id}", existingOrder.get(0)))).andExpect(status().isOk());
    }

    @SuppressWarnings("unchecked")
    private List<Long> search(String sort) throws Exception {
        MockHttpServletRequestBuilder request = withDates(get("/search-results")).param("city", "Istanbul");
        if (sort != null) {
            request.param("sort", sort);
        }
        List<HotelAvailabilityDTO> hotels = (List<HotelAvailabilityDTO>) mockMvc.perform(request)
                .andExpect(status().isOk())
                .andReturn().getModelAndView().getModel().get("hotels");
        return hotels.stream().map(HotelAvailabilityDTO::getId).toList();
    }

    private MockHttpServletRequestBuilder withDates(MockHttpServletRequestBuilder request) {
        return request.param("checkinDate", checkin.toString()).param("checkoutDate", checkin.plusDays(2).toString());
    }

}
