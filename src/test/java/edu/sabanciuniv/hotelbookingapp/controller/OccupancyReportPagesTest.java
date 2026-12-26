package edu.sabanciuniv.hotelbookingapp.controller;

import edu.sabanciuniv.hotelbookingapp.model.BookedRoom;
import edu.sabanciuniv.hotelbookingapp.model.Booking;
import edu.sabanciuniv.hotelbookingapp.model.Hotel;
import edu.sabanciuniv.hotelbookingapp.model.dto.RoomSelectionDTO;
import edu.sabanciuniv.hotelbookingapp.model.enums.RoomType;
import edu.sabanciuniv.hotelbookingapp.repository.BookingRepository;
import edu.sabanciuniv.hotelbookingapp.repository.CustomerRepository;
import edu.sabanciuniv.hotelbookingapp.repository.HotelRepository;
import edu.sabanciuniv.hotelbookingapp.repository.RoomUnitRepository;
import edu.sabanciuniv.hotelbookingapp.service.PricingService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The manager's report page. Uses the seed hotel with 3 suites at 750 and 51 rooms in total. Each test is rolled back.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class OccupancyReportPagesTest {

    private static final RequestPostProcessor MANAGER = user("manager2@hotel.com").roles("HOTEL_MANAGER");
    private static final RequestPostProcessor OTHER_MANAGER = user("manager1@hotel.com").roles("HOTEL_MANAGER");
    private static final RequestPostProcessor CUSTOMER = user("customer1@hotel.com").roles("CUSTOMER");
    private static final String URL = "/manager/reports";

    private final YearMonth january = YearMonth.of(LocalDate.now().getYear() + 1, 1);

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private PricingService pricingService;
    @Autowired
    private HotelRepository hotelRepository;
    @Autowired
    private RoomUnitRepository roomUnitRepository;
    @Autowired
    private BookingRepository bookingRepository;
    @Autowired
    private CustomerRepository customerRepository;

    private Hotel hotel;

    @BeforeEach
    void findSeedHotel() {
        hotel = hotelRepository.findByName("Hotel Adlon Kempinski Berlin").orElseThrow();
    }

    @Test
    void dashboardLinksToTheReport() throws Exception {
        mockMvc.perform(get("/manager/dashboard").with(MANAGER)).andExpect(content().string(containsString("href=\"/manager/reports\"")));
        // The first hotel and this month
        mockMvc.perform(get(URL).with(MANAGER))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("value=\"" + YearMonth.now() + "\"")))
                .andExpect(content().string(containsString("This month is not over")))
                .andExpect(content().string(not(containsString("On the books"))));
    }

    @Test
    void reportShowsTheChosenHotelAndMonth() throws Exception {
        // 10 room-nights at 750. 51 rooms x 31 nights = 1581, 3 suites x 31 nights = 93
        saveBooking(2, january.atDay(4), january.atDay(9), true);

        mockMvc.perform(get(URL).with(MANAGER).param("hotelId", hotel.getId().toString()).param("month", january.toString()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Hotel Adlon Kempinski Berlin, January " + january.getYear())))
                .andExpect(content().string(containsString("On the books")))
                .andExpect(content().string(containsString("month=" + january.plusMonths(1))))
                .andExpect(content().string(containsString("<td>1,581</td>")))
                .andExpect(content().string(containsString("<td>10.8%</td>")))
                .andExpect(content().string(containsString("$ 7,500.00")))
                .andExpect(content().string(containsString("$ 80.65")))
                .andExpect(content().string(containsString("id=\"occupancy\">0.6%<")))
                .andExpect(content().string(containsString("id=\"adr\">$ 750.00<")))
                .andExpect(content().string(containsString("id=\"revpar\">$ 4.74<")))
                .andExpect(content().string(not(containsString("have no stored price"))));
    }

    @Test
    void missingPricesAreShownAsAWarning() throws Exception {
        saveBooking(1, january.atDay(4), january.atDay(6), false);

        mockMvc.perform(get(URL).with(MANAGER).param("hotelId", hotel.getId().toString()).param("month", january.toString()))
                .andExpect(content().string(containsString("2 of the 2 room-nights sold have no stored price")));
    }

    @Test
    void nothingSoldOrNothingAvailableShowsNotAvailable() throws Exception {
        String past = YearMonth.now().minusMonths(1).toString();
        mockMvc.perform(get(URL).with(MANAGER).param("hotelId", hotel.getId().toString()).param("month", past))
                .andExpect(content().string(containsString("id=\"occupancy\">0.0%<")))
                .andExpect(content().string(containsString("id=\"adr\">N/A<")))
                .andExpect(content().string(containsString("id=\"revpar\">$ 0.00<")))
                .andExpect(content().string(not(containsString("bookings made so far"))));

        roomUnitRepository.deleteAll(roomUnitRepository.findByHotel_Id(hotel.getId()));
        mockMvc.perform(get(URL).with(MANAGER).param("hotelId", hotel.getId().toString()).param("month", past))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("id=\"occupancy\">N/A<")))
                .andExpect(content().string(containsString("id=\"revpar\">N/A<")))
                .andExpect(content().string(containsString("This hotel has no rooms yet.")));
    }

    @Test
    void invalidMonthOrHotelShowsAnError() throws Exception {
        mockMvc.perform(get(URL).with(MANAGER).param("hotelId", hotel.getId().toString()).param("month", "soon"))
                .andExpect(redirectedUrl(URL + "?hotelId=" + hotel.getId())).andExpect(flash().attributeExists("errorMessage"));
        mockMvc.perform(get(URL).with(OTHER_MANAGER).param("hotelId", hotel.getId().toString()))
                .andExpect(redirectedUrl(URL)).andExpect(flash().attribute("errorMessage", "Hotel not found"));
        mockMvc.perform(get(URL).with(CUSTOMER)).andExpect(status().isForbidden());
    }

    private void saveBooking(int suites, LocalDate from, LocalDate to, boolean withPrices) {
        Booking booking = Booking.builder().hotel(hotel).customer(customerRepository.findAll().get(0))
                .checkinDate(from).checkoutDate(to).build();
        booking.getBookedRooms().add(BookedRoom.builder().booking(booking).roomType(RoomType.SUITE).count(suites).build());
        bookingRepository.save(booking);
        if (withPrices) {
            pricingService.saveNightPrices(booking.getId(), pricingService.quote(hotel.getId(), from, to,
                    List.of(new RoomSelectionDTO(RoomType.SUITE, suites))));
        }
    }

}
