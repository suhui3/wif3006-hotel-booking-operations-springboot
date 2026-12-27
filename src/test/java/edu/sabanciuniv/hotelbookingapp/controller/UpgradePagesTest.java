package edu.sabanciuniv.hotelbookingapp.controller;

import edu.sabanciuniv.hotelbookingapp.model.BookedRoom;
import edu.sabanciuniv.hotelbookingapp.model.Booking;
import edu.sabanciuniv.hotelbookingapp.model.Hotel;
import edu.sabanciuniv.hotelbookingapp.model.enums.RoomType;
import edu.sabanciuniv.hotelbookingapp.repository.BookingRepository;
import edu.sabanciuniv.hotelbookingapp.repository.CustomerRepository;
import edu.sabanciuniv.hotelbookingapp.repository.HotelRepository;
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
import java.time.LocalDate;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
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
 * The upgrade offer for a sold-out room type, from the hotel page to the payment. Uses the seed hotel with 25 singles
 * at 120, 15 doubles at 250 and 3 suites. Each test is rolled back.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class UpgradePagesTest {

    private static final RequestPostProcessor CUSTOMER = user("customer1@hotel.com").roles("CUSTOMER");

    private final LocalDate checkin = LocalDate.now().plusDays(60);
    private final LocalDate checkout = checkin.plusDays(2);
    private final MockHttpSession session = new MockHttpSession();

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private HotelRepository hotelRepository;
    @Autowired
    private BookingRepository bookingRepository;
    @Autowired
    private CustomerRepository customerRepository;

    private Hotel hotel;
    private String hotelPage;

    @BeforeEach
    void findSeedHotel() {
        hotel = hotelRepository.findByName("Hotel Adlon Kempinski Berlin").orElseThrow();
        hotelPage = "/hotel-details/" + hotel.getId() + "?checkinDate=" + checkin + "&checkoutDate=" + checkout;
    }

    @Test
    void onlySoldOutTypesHaveAnUpgradeButton() throws Exception {
        mockMvc.perform(get(hotelPage).with(CUSTOMER)).andExpect(content().string(not(containsString("See upgrade"))));

        book(RoomType.SINGLE, 25);

        mockMvc.perform(get(hotelPage).with(CUSTOMER))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("See upgrade")))
                .andExpect(content().string(containsString("form=\"upgrade-form-SINGLE\"")))
                .andExpect(content().string(containsString("id=\"upgrade-form-SINGLE\"")))
                .andExpect(content().string(not(containsString("upgrade-form-DOUBLE"))));
    }

    @Test
    void acceptedUpgradeIsBookedAtItsOwnPrice() throws Exception {
        book(RoomType.SINGLE, 25);

        mockMvc.perform(upgrade("SINGLE", "2"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("2 x Double")))
                .andExpect(content().string(containsString("$ 480.00")))
                .andExpect(content().string(containsString("$ 1,000.00")))
                .andExpect(content().string(containsString("+ $ 520.00")))
                .andExpect(content().string(containsString("name=\"roomSelections[0].roomType\" value=\"DOUBLE\"")))
                .andExpect(content().string(containsString("name=\"roomSelections[0].count\" value=\"2\"")))
                .andExpect(content().string(containsString(hotelPage.replace("&", "&amp;"))));

        mockMvc.perform(accept("DOUBLE", "2")).andExpect(redirectedUrl("/booking/payment"));
        mockMvc.perform(pay()).andExpect(redirectedUrl("/booking/confirmation"));

        List<Booking> bookings = bookingRepository.findBookingsByHotelId(hotel.getId());
        Booking booking = bookings.get(bookings.size() - 1);
        assertEquals(0, new BigDecimal("1000").compareTo(booking.getPayment().getTotalPrice()));
        assertEquals(List.of(RoomType.DOUBLE), booking.getBookedRooms().stream().map(BookedRoom::getRoomType).toList());
    }

    @Test
    void upgradeThatSellsOutBeforeConfirmationReturnsToTheHotelPage() throws Exception {
        book(RoomType.SINGLE, 25);
        mockMvc.perform(accept("DOUBLE", "1")).andExpect(redirectedUrl("/booking/payment"));
        book(RoomType.DOUBLE, 15);
        long bookings = bookingRepository.count();

        mockMvc.perform(pay())
                .andExpect(redirectedUrl(hotelPage))
                .andExpect(flash().attribute("errorMessage", containsString("Double rooms are sold out")));
        assertEquals(bookings, bookingRepository.count());
    }

    @Test
    void noUpgradeShowsTheMessage() throws Exception {
        book(RoomType.SUITE, 3);

        mockMvc.perform(upgrade("SUITE", "1"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("No upgrade available for these dates")))
                .andExpect(content().string(containsString("Back to hotel")))
                .andExpect(content().string(not(containsString("/booking/initiate"))));
    }

    @Test
    void invalidRequestIsRedirectedWithAMessage() throws Exception {
        // Not sold out
        mockMvc.perform(upgrade("SINGLE", "1")).andExpect(redirectedUrl(hotelPage)).andExpect(flash().attributeExists("errorMessage"));

        book(RoomType.SINGLE, 25);
        mockMvc.perform(upgrade("SINGLE", "0")).andExpect(redirectedUrl(hotelPage)).andExpect(flash().attributeExists("errorMessage"));
        for (MockHttpServletRequestBuilder request : List.of(
                upgrade("SINGLE", "many"), upgrade("CASTLE", "1"),
                upgrade(hotel.getId(), "SINGLE", "1", LocalDate.now().minusDays(1).toString(), checkout.toString()),
                upgrade(hotel.getId(), "SINGLE", "1", checkin.toString(), checkin.toString()),
                upgrade(hotel.getId(), "SINGLE", "1", "soon", checkout.toString()),
                upgrade(-1L, "SINGLE", "1", checkin.toString(), checkout.toString()),
                get("/hotel-details/" + hotel.getId() + "/upgrade").with(CUSTOMER))) {
            mockMvc.perform(request).andExpect(redirectedUrl("/search")).andExpect(flash().attributeExists("errorMessage"));
        }
    }

    private MockHttpServletRequestBuilder upgrade(String roomType, String quantity) {
        return upgrade(hotel.getId(), roomType, quantity, checkin.toString(), checkout.toString());
    }

    private MockHttpServletRequestBuilder upgrade(Long hotelId, String roomType, String quantity, String from, String to) {
        return get("/hotel-details/" + hotelId + "/upgrade").with(CUSTOMER)
                .param("roomType", roomType).param("quantity", quantity)
                .param("checkinDate", from).param("checkoutDate", to);
    }

    private MockHttpServletRequestBuilder accept(String roomType, String count) {
        return post("/booking/initiate").with(CUSTOMER).session(session)
                .param("hotelId", hotel.getId().toString())
                .param("checkinDate", checkin.toString()).param("checkoutDate", checkout.toString())
                .param("roomSelections[0].roomType", roomType).param("roomSelections[0].count", count);
    }

    private MockHttpServletRequestBuilder pay() {
        return post("/booking/payment").with(csrf()).with(CUSTOMER).session(session)
                .param("cardholderName", "Test User").param("cardNumber", "4111111111111111")
                .param("expirationDate", "12/40").param("cvc", "123");
    }

    private void book(RoomType roomType, int count) {
        Booking booking = Booking.builder().hotel(hotel).customer(customerRepository.findAll().get(0))
                .checkinDate(checkin).checkoutDate(checkout).build();
        booking.getBookedRooms().add(BookedRoom.builder().booking(booking).roomType(roomType).count(count).build());
        bookingRepository.save(booking);
    }

}
