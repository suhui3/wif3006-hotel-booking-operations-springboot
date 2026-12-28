package edu.sabanciuniv.hotelbookingapp.controller;

import edu.sabanciuniv.hotelbookingapp.initialize.RoomPricingDemoData;
import edu.sabanciuniv.hotelbookingapp.model.BookedRoom;
import edu.sabanciuniv.hotelbookingapp.model.Booking;
import edu.sabanciuniv.hotelbookingapp.model.dto.BookingInitiationDTO;
import edu.sabanciuniv.hotelbookingapp.model.enums.BookingStatus;
import edu.sabanciuniv.hotelbookingapp.model.enums.RoomType;
import edu.sabanciuniv.hotelbookingapp.repository.BookingRepository;
import edu.sabanciuniv.hotelbookingapp.repository.HotelRepository;
import edu.sabanciuniv.hotelbookingapp.repository.UserRepository;
import edu.sabanciuniv.hotelbookingapp.service.PaymentService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Changing a booking status on the manager's booking page. Each test is rolled back.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class BookingStatusPagesTest {

    private static final RequestPostProcessor MANAGER = user("manager2@hotel.com").roles("HOTEL_MANAGER");
    private static final RequestPostProcessor OTHER_MANAGER = user("manager1@hotel.com").roles("HOTEL_MANAGER");
    private static final String CANCEL_BUTTON = "name=\"newStatus\" value=\"CANCELLED\"";
    private static final String NO_SHOW_BUTTON = "name=\"newStatus\" value=\"NO_SHOW\"";

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private PaymentService paymentService;
    @Autowired
    private BookingRepository bookingRepository;
    @Autowired
    private HotelRepository hotelRepository;
    @Autowired
    private UserRepository userRepository;

    @Test
    void pageOffersOnlyTheChangesAllowedToday() throws Exception {
        mockMvc.perform(get(url(book(BookingStatus.CONFIRMED, 5))).with(MANAGER)).andExpect(status().isOk())
                .andExpect(content().string(containsString(CANCEL_BUTTON)))
                .andExpect(content().string(not(containsString(NO_SHOW_BUTTON))));
        mockMvc.perform(get(url(book(BookingStatus.CONFIRMED, 0))).with(MANAGER)).andExpect(status().isOk())
                .andExpect(content().string(not(containsString(CANCEL_BUTTON))))
                .andExpect(content().string(containsString(NO_SHOW_BUTTON)));
        mockMvc.perform(get(url(book(BookingStatus.CHECKED_OUT, -5))).with(MANAGER)).andExpect(status().isOk())
                .andExpect(content().string(not(containsString("name=\"newStatus\""))));
    }

    @Test
    void managerMarksANoShowOnTheCheckinDate() throws Exception {
        Booking booking = book(BookingStatus.CONFIRMED, 0);

        assertMessageAfterChange(booking, "NO_SHOW", "Booking status updated to NO_SHOW");
        assertEquals(BookingStatus.NO_SHOW, booking.getStatus());
    }

    @Test
    void rejectedChangeShowsTheReason() throws Exception {
        Booking checkedOut = book(BookingStatus.CHECKED_OUT, -5);
        assertMessageAfterChange(checkedOut, "CONFIRMED", "A checked-out booking cannot be changed to confirmed");
        assertEquals(BookingStatus.CHECKED_OUT, checkedOut.getStatus());

        // The page has no button for these, but a request can still be sent
        Booking confirmed = book(BookingStatus.CONFIRMED, 30);
        assertMessageAfterChange(confirmed, "NO_SHOW", "A booking can be marked as no-show only from its check-in date");
        assertMessageAfterChange(confirmed, "CHECKED_IN", "You are not allowed to change a booking to checked-in");
        assertEquals(BookingStatus.CONFIRMED, confirmed.getStatus());
    }

    @Test
    void anotherManagerCannotChangeTheBooking() throws Exception {
        Booking booking = book(BookingStatus.CONFIRMED, 5);

        mockMvc.perform(post(url(booking) + "/status").with(csrf()).with(OTHER_MANAGER).param("newStatus", "CANCELLED"));

        assertEquals(BookingStatus.CONFIRMED, booking.getStatus());
    }

    private void assertMessageAfterChange(Booking booking, String newStatus, String message) throws Exception {
        MvcResult result = mockMvc.perform(post(url(booking) + "/status").with(csrf()).with(MANAGER).param("newStatus", newStatus))
                .andExpect(redirectedUrl(url(booking))).andReturn();
        mockMvc.perform(get(url(booking)).with(MANAGER).flashAttrs(result.getFlashMap()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(message)));
    }

    private String url(Booking booking) {
        return "/manager/bookings/" + booking.getId();
    }

    private Booking book(BookingStatus status, int daysUntilCheckin) {
        LocalDate checkin = LocalDate.now().plusDays(daysUntilCheckin);
        Booking booking = Booking.builder().status(status)
                .hotel(hotelRepository.findByName(RoomPricingDemoData.HOTEL_NAME).orElseThrow())
                .customer(userRepository.findByUsername("customer1@hotel.com").getCustomer())
                .checkinDate(checkin).checkoutDate(checkin.plusDays(3)).build();
        booking.getBookedRooms().add(BookedRoom.builder().booking(booking).roomType(RoomType.SINGLE).count(1).build());
        bookingRepository.save(booking);
        booking.setPayment(paymentService.savePayment(
                BookingInitiationDTO.builder().totalPrice(new BigDecimal("300")).build(), booking));
        return booking;
    }

}
