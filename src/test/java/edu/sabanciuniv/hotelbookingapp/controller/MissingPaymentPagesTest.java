package edu.sabanciuniv.hotelbookingapp.controller;

import edu.sabanciuniv.hotelbookingapp.initialize.RoomPricingDemoData;
import edu.sabanciuniv.hotelbookingapp.model.BookedRoom;
import edu.sabanciuniv.hotelbookingapp.model.Booking;
import edu.sabanciuniv.hotelbookingapp.model.enums.BookingStatus;
import edu.sabanciuniv.hotelbookingapp.model.enums.RoomType;
import edu.sabanciuniv.hotelbookingapp.repository.BookingRepository;
import edu.sabanciuniv.hotelbookingapp.repository.CustomerRepository;
import edu.sabanciuniv.hotelbookingapp.repository.HotelRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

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
 * The booking pages still work for a booking without a payment record. Rolled back after each test.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class MissingPaymentPagesTest {

    private static final RequestPostProcessor CUSTOMER = user("customer1@hotel.com").roles("CUSTOMER");
    private static final RequestPostProcessor MANAGER = user("manager2@hotel.com").roles("HOTEL_MANAGER");
    private static final RequestPostProcessor ADMIN = user("admin@hotel.com").roles("ADMIN");
    private static final String NO_CANCELLATION = "This booking cannot be cancelled, because it has no payment record";

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private BookingRepository bookingRepository;
    @Autowired
    private CustomerRepository customerRepository;
    @Autowired
    private HotelRepository hotelRepository;

    private Booking booking;

    @BeforeEach
    void bookWithoutAPayment() {
        LocalDate checkin = LocalDate.now().plusDays(40);
        booking = Booking.builder()
                .hotel(hotelRepository.findByName(RoomPricingDemoData.HOTEL_NAME).orElseThrow())
                .customer(customerRepository.findByUsername("customer1@hotel.com").orElseThrow())
                .checkinDate(checkin).checkoutDate(checkin.plusDays(2)).build();
        booking.getBookedRooms().add(BookedRoom.builder().booking(booking).roomType(RoomType.SINGLE).count(1).build());
        bookingRepository.saveAndFlush(booking);
    }

    @Test
    void listsAndDetailsShowThatThePaymentIsNotAvailable() throws Exception {
        assertPagesOpen();
    }

    @Test
    void detailsOfACancelledBookingAlsoOpen() throws Exception {
        booking.setStatus(BookingStatus.CANCELLED);
        bookingRepository.flush();

        assertPagesOpen();
    }

    @Test
    void customerIsToldWhyTheBookingCannotBeCancelled() throws Exception {
        String url = "/customer/bookings/" + booking.getId();

        mockMvc.perform(get(url + "/cancel").with(CUSTOMER))
                .andExpect(redirectedUrl(url)).andExpect(flash().attribute("errorMessage", NO_CANCELLATION));
        mockMvc.perform(post(url + "/cancel").param("expectedRefund", "0").with(CUSTOMER).with(csrf()))
                .andExpect(redirectedUrl(url)).andExpect(flash().attribute("errorMessage", NO_CANCELLATION));
        assertEquals(BookingStatus.CONFIRMED, booking.getStatus());
    }

    @Test
    void managerIsToldWhyTheBookingCannotBeCancelled() throws Exception {
        String url = "/manager/bookings/" + booking.getId();

        mockMvc.perform(post(url + "/status").param("newStatus", "CANCELLED").with(MANAGER).with(csrf()))
                .andExpect(redirectedUrl(url)).andExpect(flash().attribute("errorMessage", NO_CANCELLATION));
        assertEquals(BookingStatus.CONFIRMED, booking.getStatus());
    }

    private void assertPagesOpen() throws Exception {
        assertPageOpens("/customer/bookings", CUSTOMER);
        assertPageOpens("/manager/bookings", MANAGER);
        assertPageOpens("/admin/bookings", ADMIN);
    }

    private void assertPageOpens(String listUrl, RequestPostProcessor user) throws Exception {
        String detailsUrl = listUrl + "/" + booking.getId();
        mockMvc.perform(get(listUrl).with(user)).andExpect(status().isOk())
                .andExpect(content().string(containsString("href=\"" + detailsUrl + "\"")))
                .andExpect(content().string(containsString("Not available")))
                .andExpect(content().string(not(containsString("$ null"))));
        mockMvc.perform(get(detailsUrl).with(user)).andExpect(status().isOk())
                .andExpect(content().string(containsString("Not available")))
                .andExpect(content().string(not(containsString("$ null"))));
    }

}
