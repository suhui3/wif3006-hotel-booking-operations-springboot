package edu.sabanciuniv.hotelbookingapp.controller;

import edu.sabanciuniv.hotelbookingapp.model.Booking;
import edu.sabanciuniv.hotelbookingapp.model.Hotel;
import edu.sabanciuniv.hotelbookingapp.model.dto.BookingInitiationDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.PricingSettingsDTO;
import edu.sabanciuniv.hotelbookingapp.repository.BookingRepository;
import edu.sabanciuniv.hotelbookingapp.repository.HotelRepository;
import edu.sabanciuniv.hotelbookingapp.service.PricingSettingsService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The price a customer sees and pays, from the hotel page to the confirmation. Uses the seed hotel with single rooms
 * at 120, with a weekend surcharge of 20%. Each test is rolled back.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class BookingPricePagesTest {

    private static final RequestPostProcessor CUSTOMER = user("customer1@hotel.com").roles("CUSTOMER");

    // Thursday to Sunday: 120 + 144 + 144 = 408 for a single room
    private final LocalDate checkin = LocalDate.now().plusDays(60).with(TemporalAdjusters.next(DayOfWeek.THURSDAY));
    private final LocalDate checkout = checkin.plusDays(3);
    private final MockHttpSession session = new MockHttpSession();

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private HotelRepository hotelRepository;
    @Autowired
    private BookingRepository bookingRepository;
    @Autowired
    private PricingSettingsService pricingSettingsService;

    private Hotel hotel;
    private String hotelPage;

    @BeforeEach
    void setUp() {
        hotel = hotelRepository.findByName("Hotel Adlon Kempinski Berlin").orElseThrow();
        hotelPage = "/hotel-details/" + hotel.getId() + "?checkinDate=" + checkin + "&checkoutDate=" + checkout;
        setWeekendSurcharge("20");
    }

    @Test
    void hotelPageShowsThePriceOfEachNight() throws Exception {
        mockMvc.perform(get(hotelPage).with(CUSTOMER))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("$ 408.00")))
                .andExpect(content().string(containsString("+ $ 24.00")))
                .andExpect(content().string(containsString("data-stay-price=\"408.00\"")))
                .andExpect(content().string(not(containsString("name=\"totalPrice\""))));
    }

    @Test
    void priceSentByTheBrowserIsIgnored() throws Exception {
        mockMvc.perform(reserve("SINGLE", "2").param("totalPrice", "1").param("durationDays", "99")
                        .param("nightPrices[0].amount", "1"))
                .andExpect(redirectedUrl("/booking/payment"));

        mockMvc.perform(get("/booking/payment").with(CUSTOMER).session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("$ 816.00")))
                .andExpect(content().string(containsString("2 x Single")))
                .andExpect(content().string(containsString("$ 288.00")));
        assertEquals(3, selectionInSession().getDurationDays());

        mockMvc.perform(pay()).andExpect(redirectedUrl("/booking/confirmation"));
        assertEquals(0, new BigDecimal("816").compareTo(lastBooking().getPayment().getTotalPrice()));
    }

    @Test
    void emptyOrInvalidSelectionReturnsToTheHotelPage() throws Exception {
        for (List<String> selection : List.of(List.of("SINGLE", "0"), List.of("SINGLE", "-1"), List.of("", "1"))) {
            mockMvc.perform(reserve(selection.get(0), selection.get(1)))
                    .andExpect(redirectedUrl(hotelPage))
                    .andExpect(flash().attributeExists("errorMessage"));
        }
        mockMvc.perform(post("/booking/initiate").with(CUSTOMER).session(session).param("hotelId", hotel.getId().toString()))
                .andExpect(redirectedUrl("/search"));
        assertNull(selectionInSession());
    }

    @Test
    void changedPriceIsShownBeforeTheCustomerConfirmsAgain() throws Exception {
        mockMvc.perform(reserve("SINGLE", "1"));
        setWeekendSurcharge("50");
        long bookings = bookingRepository.count();
        String message = "The price has changed from $ 408.00 to $ 480.00. You have not been charged. "
                + "Please check the new price and confirm again.";

        mockMvc.perform(pay())
                .andExpect(redirectedUrl("/booking/payment"))
                .andExpect(flash().attribute("errorMessage", message));
        assertEquals(bookings, bookingRepository.count());

        mockMvc.perform(get("/booking/payment").with(CUSTOMER).session(session).flashAttr("errorMessage", message))
                .andExpect(content().string(containsString(message)))
                .andExpect(content().string(containsString("+ $ 60.00")));
        mockMvc.perform(pay()).andExpect(redirectedUrl("/booking/confirmation"));
        assertEquals(0, new BigDecimal("480").compareTo(lastBooking().getPayment().getTotalPrice()));
    }

    @Test
    void invalidCardKeepsThePriceBreakdown() throws Exception {
        mockMvc.perform(reserve("SINGLE", "1"));

        mockMvc.perform(post("/booking/payment").with(csrf()).with(CUSTOMER).session(session).param("cardNumber", "1"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Invalid credit card number")))
                .andExpect(content().string(containsString("1 x Single")))
                .andExpect(content().string(containsString("$ 408.00")));
    }

    private MockHttpServletRequestBuilder reserve(String roomType, String count) {
        return post("/booking/initiate").with(CUSTOMER).session(session)
                .param("hotelId", hotel.getId().toString())
                .param("checkinDate", checkin.toString()).param("checkoutDate", checkout.toString())
                .param("roomSelections[0].roomType", roomType).param("roomSelections[0].count", count)
                .param("roomSelections[1].roomType", "SUITE");  // sold out: the page sends no count
    }

    private MockHttpServletRequestBuilder pay() {
        return post("/booking/payment").with(csrf()).with(CUSTOMER).session(session)
                .param("cardholderName", "Test User").param("cardNumber", "4111111111111111")
                .param("expirationDate", "12/40").param("cvc", "123");
    }

    private BookingInitiationDTO selectionInSession() {
        return (BookingInitiationDTO) session.getAttribute("bookingInitiationDTO");
    }

    private Booking lastBooking() {
        List<Booking> bookings = bookingRepository.findBookingsByHotelId(hotel.getId());
        return bookings.get(bookings.size() - 1);
    }

    private void setWeekendSurcharge(String percent) {
        pricingSettingsService.saveSettings(hotel.getId(), hotel.getHotelManager().getId(),
                PricingSettingsDTO.builder().weekendSurchargePercent(new BigDecimal(percent)).build());
    }

}
