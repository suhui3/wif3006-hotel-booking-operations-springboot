package edu.sabanciuniv.hotelbookingapp.controller;

import edu.sabanciuniv.hotelbookingapp.initialize.FrontDeskDemoData;
import edu.sabanciuniv.hotelbookingapp.model.dto.FrontDeskDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.FrontDeskRowDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.RoomSlotDTO;
import edu.sabanciuniv.hotelbookingapp.repository.BookingRepository;
import edu.sabanciuniv.hotelbookingapp.repository.CustomerRepository;
import edu.sabanciuniv.hotelbookingapp.repository.HotelRepository;
import edu.sabanciuniv.hotelbookingapp.repository.PaymentRepository;
import edu.sabanciuniv.hotelbookingapp.service.FrontDeskService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.stream.Stream;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The front desk pages with the demo data of staff8. Each test is rolled back.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class FrontDeskPagesTest {

    private static final RequestPostProcessor STAFF = user("staff8@hotel.com").roles("HOTEL_STAFF");
    private static final RequestPostProcessor OTHER_HOTEL_STAFF = user("staff1@hotel.com").roles("HOTEL_STAFF");

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private FrontDeskService frontDeskService;
    @Autowired
    private HotelRepository hotelRepository;
    @Autowired
    private BookingRepository bookingRepository;
    @Autowired
    private CustomerRepository customerRepository;
    @Autowired
    private PaymentRepository paymentRepository;

    private Long hotelId;
    private FrontDeskDTO lists;

    @BeforeEach
    void findDemoBookings() {
        hotelId = hotelRepository.findByName(FrontDeskDemoData.HOTEL_NAME).orElseThrow().getId();
        lists = frontDeskService.arrivalsAndDepartures(hotelId, LocalDate.now());
    }

    @Test
    void frontDeskShowsArrivalsAndDeparturesOfToday() throws Exception {
        mockMvc.perform(get("/staff/front-desk").with(STAFF))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Arrivals (2)")))
                .andExpect(content().string(containsString("Aisha Rahman")))
                .andExpect(content().string(containsString("Departures (2)")))
                .andExpect(content().string(containsString("Overdue")))
                .andExpect(content().string(containsString(bookingUrl("Daniel Lee"))));
    }

    @Test
    void anotherDateCanBeSelected() throws Exception {
        mockMvc.perform(get("/staff/front-desk").param("date", LocalDate.now().plusDays(1).toString()).with(STAFF))
                .andExpect(content().string(containsString("Arrivals (1)")))
                .andExpect(content().string(containsString("No departures")));
        mockMvc.perform(get("/staff/front-desk").param("date", LocalDate.now().plusDays(60).toString()).with(STAFF))
                .andExpect(content().string(containsString("No arrivals")));
    }

    @Test
    void staffChecksInAGuestWithTwoRooms() throws Exception {
        String url = bookingUrl("Daniel Lee");
        mockMvc.perform(get(url).with(STAFF))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Single room")))
                .andExpect(content().string(containsString("Double room")));

        String[] unitIds = firstReadyRooms("Daniel Lee");
        mockMvc.perform(post(url + "/check-in").with(csrf()).param("unitIds", unitIds).with(STAFF))
                .andExpect(redirectedUrl(url))
                .andExpect(flash().attribute("errorMessage", "Check the guest's identity before the check-in"));
        mockMvc.perform(post(url + "/check-in").with(csrf()).param("unitIds", unitIds).param("identityChecked", "true").with(STAFF))
                .andExpect(redirectedUrl(url))
                .andExpect(flash().attribute("message", "The guest is checked in. Room: 101, 201"));

        mockMvc.perform(get(url).with(STAFF))
                .andExpect(content().string(containsString("CHECKED_IN")))
                .andExpect(content().string(containsString("101, 201")))
                .andExpect(content().string(containsString("This is an early check-out.")));
    }

    @Test
    void checkInWithoutARoomShowsAnError() throws Exception {
        String url = bookingUrl("Aisha Rahman");
        for (String unitId : List.of("", "-1")) {
            mockMvc.perform(post(url + "/check-in").with(csrf()).param("unitIds", unitId).param("identityChecked", "true").with(STAFF))
                    .andExpect(redirectedUrl(url))
                    .andExpect(flash().attributeExists("errorMessage"));
        }
        mockMvc.perform(get(url).with(STAFF)).andExpect(content().string(containsString("CONFIRMED")));
    }

    @Test
    void staffChecksOutAGuest() throws Exception {
        String url = bookingUrl("Priya Nair");
        mockMvc.perform(get(url).with(STAFF))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Nights stayed: <strong>2</strong>")))
                .andExpect(content().string(containsString("Base price</th>")))
                .andExpect(content().string(containsString("Total paid")))
                .andExpect(content().string(containsString("Prices include tax.")))
                .andExpect(content().string(not(containsString("This is an early check-out."))));

        mockMvc.perform(post(url + "/check-out").with(csrf()).with(STAFF))
                .andExpect(redirectedUrl(url))
                .andExpect(flash().attribute("message", "The guest is checked out after 2 night(s). Now Dirty: room 205."
                        + " Loyalty points earned: 200."));
        mockMvc.perform(get(url).with(STAFF))
                .andExpect(content().string(containsString("Final bill")))
                .andExpect(content().string(containsString("Total paid")))
                .andExpect(content().string(not(containsString("/check-out\""))));
        mockMvc.perform(get("/staff/rooms").param("status", "DIRTY").with(STAFF))
                .andExpect(content().string(containsString("Dirty: 1")));
        // A second click on an old page
        mockMvc.perform(post(url + "/check-out").with(csrf()).with(STAFF))
                .andExpect(flash().attribute("errorMessage", "This booking is already checked-out"));
    }

    @Test
    void staffCanViewFinalBillForALegacyLoyaltyStayWithoutTimestamps() throws Exception {
        Long customerId = customerRepository.findByUsername("loyalty@hotel.com").orElseThrow().getId();
        var booking = bookingRepository.findBookingsByCustomerId(customerId).get(0);
        booking.setCheckedInAt(null);
        booking.setCheckedOutAt(null);
        bookingRepository.saveAndFlush(booking);

        mockMvc.perform(get("/staff/front-desk/bookings/" + booking.getId())
                        .with(user("staff6@hotel.com").roles("HOTEL_STAFF")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Final bill")))
                .andExpect(content().string(not(containsString("Nights stayed"))));
    }

    @Test
    void guestWithoutACheckInTimeCanStillCheckOut() throws Exception {
        String url = bookingUrl("Priya Nair");
        Long bookingId = Long.valueOf(url.substring(url.lastIndexOf('/') + 1));
        var booking = bookingRepository.findById(bookingId).orElseThrow();
        booking.setCheckedInAt(null);
        bookingRepository.saveAndFlush(booking);

        mockMvc.perform(get(url).with(STAFF))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("/check-out\"")))
                .andExpect(content().string(not(containsString("Nights stayed"))));
        mockMvc.perform(post(url + "/check-out").with(csrf()).with(STAFF))
                .andExpect(redirectedUrl(url))
                .andExpect(flash().attribute("message", "The guest is checked out. Now Dirty: room 205."))
                .andExpect(flash().attribute("warningMessage", containsString("because the check-in time was not recorded")));
        mockMvc.perform(get(url).with(STAFF))
                .andExpect(content().string(containsString("Final bill")))
                .andExpect(content().string(not(containsString("Nights stayed"))));
    }

    @Test
    void staffSeesAnErrorIfTheBillCannotBeGenerated() throws Exception {
        String url = bookingUrl("Priya Nair");
        var booking = bookingRepository.findById(bookingId("Priya Nair")).orElseThrow();
        var payment = booking.getPayment();
        booking.setPayment(null);
        paymentRepository.delete(payment);
        paymentRepository.flush();

        mockMvc.perform(get("/staff/front-desk").with(STAFF))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Priya Nair")));
        mockMvc.perform(get(url).with(STAFF))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("The bill could not be generated")))
                .andExpect(content().string(containsString("stays checked in")))
                .andExpect(content().string(not(containsString("/check-out\""))));

        // Sent from a page that was opened earlier
        mockMvc.perform(post(url + "/check-out").with(csrf()).with(STAFF))
                .andExpect(redirectedUrl(url))
                .andExpect(flash().attribute("errorMessage", containsString("The bill could not be generated")));
        mockMvc.perform(get(url).with(STAFF)).andExpect(content().string(containsString("CHECKED_IN")));
        mockMvc.perform(get("/staff/rooms").with(STAFF)).andExpect(content().string(containsString("Dirty: 0")));
    }

    @Test
    void staffOfAnotherHotelIsRejected() throws Exception {
        String url = bookingUrl("Priya Nair");
        mockMvc.perform(get(url).with(OTHER_HOTEL_STAFF))
                .andExpect(redirectedUrl("/staff/front-desk"))
                .andExpect(flash().attribute("errorMessage", "This booking was not found at your hotel"));
        mockMvc.perform(post(url + "/check-out").with(csrf()).with(OTHER_HOTEL_STAFF)).andExpect(redirectedUrl("/staff/front-desk"));
        mockMvc.perform(get(url).with(STAFF)).andExpect(content().string(containsString("CHECKED_IN")));
    }

    @Test
    void managerAndCustomerCannotOpenTheFrontDesk() throws Exception {
        for (RequestPostProcessor other : List.of(user("manager1@hotel.com").roles("HOTEL_MANAGER"),
                user("guest1@hotel.com").roles("CUSTOMER"))) {
            mockMvc.perform(get("/staff/front-desk").with(other)).andExpect(status().isForbidden());
        }
    }

    private String bookingUrl(String guest) {
        return "/staff/front-desk/bookings/" + bookingId(guest);
    }

    private Long bookingId(String guest) {
        return Stream.concat(lists.getArrivals().stream(), lists.getDepartures().stream())
                .map(FrontDeskRowDTO::getBooking)
                .filter(booking -> booking.getCustomerName().equals(guest))
                .findFirst().orElseThrow().getId();
    }

    // Single room 101 and double room 201
    private String[] firstReadyRooms(String guest) {
        return frontDeskService.findBooking(hotelId, bookingId(guest)).getRoomSlots().stream()
                .map(RoomSlotDTO::getReadyRooms)
                .map(rooms -> rooms.get(0).getId().toString())
                .toArray(String[]::new);
    }

}
