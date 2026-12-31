package edu.sabanciuniv.hotelbookingapp.controller;

import edu.sabanciuniv.hotelbookingapp.initialize.GuestExperienceDemoData;
import edu.sabanciuniv.hotelbookingapp.model.dto.HotelAvailabilityDTO;
import edu.sabanciuniv.hotelbookingapp.service.HotelSearchService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.SpyBean;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The filter form of the search results (UC-21), with the seed hotels and reviews.
 */
@SpringBootTest
@AutoConfigureMockMvc
@WithMockUser(username = "customer1@hotel.com", roles = "CUSTOMER")
class HotelSearchFilterPagesTest {

    private final LocalDate checkin = LocalDate.now().plusDays(60);

    @Autowired
    private MockMvc mockMvc;
    @SpyBean
    private HotelSearchService hotelSearchService;

    @Test
    void theFormWorksWithoutChoosingASortOrder() throws Exception {
        List<HotelAvailabilityDTO> all = hotels(search("", "", "", ""));

        assertEquals(3, all.size());
        assertEquals(3, hotels(search("", "1000000", "", "")).size());
        search("", "", "", "").andExpect(content().string(allOf(containsString("From $ "), containsString("for 2 nights"),
                containsString("4.7 / 5 (6 reviews)"), containsString("5.0 / 5 (1 review)"))));
    }

    @Test
    void thePriceRangeKeepsOnlyHotelsInsideIt() throws Exception {
        List<BigDecimal> prices = hotels(search("", "", "", "price-low")).stream().map(HotelAvailabilityDTO::getStayPrice).toList();
        BigDecimal middle = prices.get(1);

        assertEquals(prices.stream().sorted().toList(), prices);
        assertEquals(List.of(middle), hotels(search(middle.toString(), middle.toString(), "", "")).stream()
                .map(HotelAvailabilityDTO::getStayPrice).toList());
    }

    @Test
    void ratingAndRecommendedSortsDifferOnTheDemoReviews() throws Exception {
        assertEquals(GuestExperienceDemoData.FEW_REVIEWS_HOTEL_NAME, hotels(search("", "", "", "rating")).get(0).getName());
        assertEquals(GuestExperienceDemoData.MANY_REVIEWS_HOTEL_NAME, hotels(search("", "", "", "recommended")).get(0).getName());
        assertEquals(2, hotels(search("", "", "4", "")).size());
    }

    @ParameterizedTest
    @CsvSource(value = {
            "-1,'','','',negative",
            "'',0,'','',greater than 0",
            "500,100,'','',higher than the maximum",
            "'','',6,'',between 1 and 5",
            "'','',NaN,'',between 1 and 5",
            "'',abc,'','',as numbers",
            "'','','',name,sort option is invalid"})
    void invalidFiltersShowAMessageAndKeepTheSearch(String minPrice, String maxPrice, String rating, String sort, String message) throws Exception {
        search(minPrice, maxPrice, rating, sort)
                .andExpect(model().attributeDoesNotExist("hotels"))
                .andExpect(content().string(containsString(message)))
                .andExpect(content().string(containsString("name=\"city\" value=\"Istanbul\"")))
                .andExpect(content().string(containsString("name=\"checkinDate\" value=\"" + checkin + "\"")));
    }

    @Test
    void aFailedSearchKeepsTheSearchAndTheFilters() throws Exception {
        doThrow(new DataAccessResourceFailureException("No connection")).when(hotelSearchService)
                .findAvailableHotelsByCityAndDate(anyString(), any(), any(), anyBoolean(), any());

        search("", "750", "", "rating")
                .andExpect(content().string(containsString("could not be loaded")))
                .andExpect(content().string(containsString("name=\"city\" value=\"Istanbul\"")))
                .andExpect(content().string(containsString("value=\"750\"")));
    }

    @Test
    void noMatchesStillShowTheForm() throws Exception {
        search("", "1", "", "")
                .andExpect(model().attribute("noHotelsFound", true))
                .andExpect(content().string(containsString("No hotels found")))
                .andExpect(content().string(containsString("name=\"maxPrice\"")));
    }

    private ResultActions search(String minPrice, String maxPrice, String rating, String sort) throws Exception {
        return mockMvc.perform(get("/search-results").param("city", "Istanbul")
                        .param("checkinDate", checkin.toString()).param("checkoutDate", checkin.plusDays(2).toString())
                        .param("minPrice", minPrice).param("maxPrice", maxPrice)
                        .param("minimumRating", rating).param("sort", sort))
                .andExpect(status().isOk());
    }

    @SuppressWarnings("unchecked")
    private List<HotelAvailabilityDTO> hotels(ResultActions result) {
        List<HotelAvailabilityDTO> hotels = (List<HotelAvailabilityDTO>) result.andReturn().getModelAndView().getModel().get("hotels");
        assertTrue(hotels.stream().allMatch(hotel -> hotel.getStayPrice().signum() > 0));
        return hotels;
    }

}
