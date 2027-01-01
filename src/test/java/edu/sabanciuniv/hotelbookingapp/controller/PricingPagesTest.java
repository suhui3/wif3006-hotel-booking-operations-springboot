package edu.sabanciuniv.hotelbookingapp.controller;

import edu.sabanciuniv.hotelbookingapp.model.dto.PricingSettingsDTO;
import edu.sabanciuniv.hotelbookingapp.repository.HotelRepository;
import edu.sabanciuniv.hotelbookingapp.service.PricingSettingsService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The manager's pricing settings page. Each test is rolled back.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class PricingPagesTest {

    private static final RequestPostProcessor MANAGER = user("manager2@hotel.com").roles("HOTEL_MANAGER");
    private static final RequestPostProcessor OTHER_MANAGER = user("manager1@hotel.com").roles("HOTEL_MANAGER");
    private static final RequestPostProcessor CUSTOMER = user("customer1@hotel.com").roles("CUSTOMER");

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private HotelRepository hotelRepository;
    @Autowired
    private PricingSettingsService pricingSettingsService;

    private Long hotelId;
    private String url;

    @BeforeEach
    void findSeedHotel() {
        hotelId = hotelRepository.findByName("Hotel Adlon Kempinski Berlin").orElseThrow().getId();
        url = "/manager/hotels/" + hotelId + "/pricing";
    }

    @Test
    void managerSavesRulesAndSeesThemAgain() throws Exception {
        mockMvc.perform(get("/manager/hotels").with(MANAGER)).andExpect(content().string(containsString(url)));
        mockMvc.perform(get(url).with(MANAGER)).andExpect(status().isOk());

        mockMvc.perform(form("20", "10", "2026-12-20", "2027-01-03", "30").with(MANAGER).param("longStayMinNights", "1"))
                .andExpect(redirectedUrl(url))
                .andExpect(flash().attribute("message", "Pricing rules saved"));

        mockMvc.perform(get(url).with(MANAGER))
                .andExpect(content().string(containsString("value=\"Christmas\"")))
                .andExpect(content().string(containsString("value=\"2026-12-20\"")))
                .andExpect(content().string(containsString("value=\"2027-01-03\"")))
                .andExpect(content().string(containsString("7 nights or more")));
        assertEquals(7, pricingSettingsService.findSettings(hotelId).getLongStayMinNights());
    }

    @Test
    void managerRemovesAllSeasons() throws Exception {
        mockMvc.perform(form("20", "10", "2026-12-20", "2027-01-03", "30").with(MANAGER));
        mockMvc.perform(post(url).with(csrf()).with(MANAGER).param("weekendSurchargePercent", "20").param("longStayDiscountPercent", "10"))
                .andExpect(redirectedUrl(url));

        assertEquals(0, pricingSettingsService.findSettings(hotelId).getPeakSeasons().size());
    }

    @Test
    void invalidValuesAreShownAndNothingIsSaved() throws Exception {
        mockMvc.perform(form("101", "10", "2027-01-03", "2026-12-20", "-5").with(MANAGER))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Nothing was saved")))
                .andExpect(content().string(containsString("Enter a percentage from 0 to 100")))
                .andExpect(content().string(containsString("The end date cannot be before the start date")))
                .andExpect(content().string(containsString("value=\"101\"")));

        assertEquals(new PricingSettingsDTO(), pricingSettingsService.findSettings(hotelId));
    }

    @Test
    void overlappingSeasonsAreRejected() throws Exception {
        mockMvc.perform(form("20", "10", "2026-12-20", "2027-01-03", "30").with(MANAGER)
                        .param("peakSeasons[1].name", "New Year").param("peakSeasons[1].startDate", "2027-01-03")
                        .param("peakSeasons[1].endDate", "2027-01-05").param("peakSeasons[1].increasePercent", "10"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("These dates overlap with 2026-12-20 to 2027-01-03")));

        assertEquals(new PricingSettingsDTO(), pricingSettingsService.findSettings(hotelId));
    }

    @Test
    void textInANumberOrDateFieldGetsAReadableError() throws Exception {
        mockMvc.perform(form("abc", "", "yesterday", "2027-01-03", "30").with(MANAGER))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Enter a percentage from 0 to 100")))
                .andExpect(content().string(containsString("Enter a valid date")));

        assertEquals(new PricingSettingsDTO(), pricingSettingsService.findSettings(hotelId));
    }

    @Test
    void anotherManagerCannotSeeOrSaveRules() throws Exception {
        mockMvc.perform(get(url).with(OTHER_MANAGER)).andExpect(redirectedUrl("/manager/hotels"));
        mockMvc.perform(form("20", "10", "2026-12-20", "2027-01-03", "30").with(OTHER_MANAGER))
                .andExpect(redirectedUrl("/manager/hotels"));
        // Invalid values must not open the page either
        mockMvc.perform(form("abc", "10", "2026-12-20", "2027-01-03", "30").with(OTHER_MANAGER))
                .andExpect(redirectedUrl("/manager/hotels"));
        mockMvc.perform(get(url).with(CUSTOMER)).andExpect(status().isForbidden());

        assertEquals(new PricingSettingsDTO(), pricingSettingsService.findSettings(hotelId));
    }

    private MockHttpServletRequestBuilder form(String weekend, String longStay, String start, String end, String increase) {
        return post(url).with(csrf())
                .param("weekendSurchargePercent", weekend)
                .param("longStayDiscountPercent", longStay)
                .param("peakSeasons[0].name", "Christmas")
                .param("peakSeasons[0].startDate", start)
                .param("peakSeasons[0].endDate", end)
                .param("peakSeasons[0].increasePercent", increase);
    }

}
