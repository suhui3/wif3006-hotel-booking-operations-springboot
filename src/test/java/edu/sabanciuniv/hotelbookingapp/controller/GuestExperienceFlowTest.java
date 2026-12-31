package edu.sabanciuniv.hotelbookingapp.controller;

import edu.sabanciuniv.hotelbookingapp.initialize.GuestExperienceDemoData;
import edu.sabanciuniv.hotelbookingapp.model.Booking;
import edu.sabanciuniv.hotelbookingapp.model.ServiceRequest;
import edu.sabanciuniv.hotelbookingapp.model.enums.BookingStatus;
import edu.sabanciuniv.hotelbookingapp.model.enums.ServiceRequestStatus;
import edu.sabanciuniv.hotelbookingapp.repository.BookingRepository;
import edu.sabanciuniv.hotelbookingapp.repository.CustomerRepository;
import edu.sabanciuniv.hotelbookingapp.repository.HotelRepository;
import edu.sabanciuniv.hotelbookingapp.repository.ReviewRepository;
import edu.sabanciuniv.hotelbookingapp.repository.ServiceRequestRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Reviews and service requests from page to database, with the demo data of Module 5. Each test is rolled back.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@WithMockUser(username = "customer1@hotel.com", roles = "CUSTOMER")
class GuestExperienceFlowTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private BookingRepository bookingRepository;
    @Autowired
    private CustomerRepository customerRepository;
    @Autowired
    private HotelRepository hotelRepository;
    @Autowired
    private ReviewRepository reviewRepository;
    @Autowired
    private ServiceRequestRepository serviceRequestRepository;

    @Test
    void aCheckedOutStayIsReviewedOnce() throws Exception {
        Long id = booking("customer1@hotel.com", BookingStatus.CHECKED_OUT).getId();
        mockMvc.perform(get("/customer/bookings/" + id)).andExpect(content().string(containsString("Submit review")));

        mockMvc.perform(post("/customer/bookings/" + id + "/review").with(csrf()).param("rating", "4").param("comment", "Nice stay"))
                .andExpect(flash().attributeExists("successMessage"));
        mockMvc.perform(post("/customer/bookings/" + id + "/review").with(csrf()).param("rating", "1").param("comment", "Again"))
                .andExpect(flash().attribute("errorMessage", containsString("already reviewed")));

        assertEquals("Nice stay", reviewRepository.findByBookingId(id).orElseThrow().getComment());
        mockMvc.perform(get("/customer/bookings/" + id))
                .andExpect(content().string(allOf(containsString("Nice stay"), not(containsString("Submit review")))));
    }

    @Test
    void anotherCustomersBookingIsReportedAsNotFound() throws Exception {
        Long reviewed = booking("guest2@hotel.com", BookingStatus.CHECKED_OUT).getId();
        Long checkedIn = booking("guest3@hotel.com", BookingStatus.CHECKED_IN).getId();

        mockMvc.perform(post("/customer/bookings/" + reviewed + "/review").with(csrf()).param("rating", "4").param("comment", "x"))
                .andExpect(redirectedUrl("/customer/bookings")).andExpect(flash().attribute("errorMessage", "Booking not found."));
        mockMvc.perform(post("/customer/bookings/" + checkedIn + "/service-requests").with(csrf()).param("type", "TOWELS").param("description", "x"))
                .andExpect(redirectedUrl("/customer/bookings")).andExpect(flash().attribute("errorMessage", "Booking not found."));
    }

    @Test
    void theFormsNeedACsrfToken() throws Exception {
        Long id = booking("customer1@hotel.com", BookingStatus.CHECKED_IN).getId();

        mockMvc.perform(post("/customer/bookings/" + id + "/review").param("rating", "4").param("comment", "x")).andExpect(status().isForbidden());
        mockMvc.perform(post("/customer/bookings/" + id + "/service-requests").param("type", "TOWELS").param("description", "x")).andExpect(status().isForbidden());

        String page = mockMvc.perform(get("/customer/bookings/" + id)).andReturn().getResponse().getContentAsString();
        String form = page.substring(page.indexOf("Request hotel service"), page.indexOf("Submit request"));
        assertEquals(form.indexOf("name=\"_csrf\""), form.lastIndexOf("name=\"_csrf\""));
        assertTrue(form.contains("name=\"_csrf\""));
    }

    @Test
    @WithMockUser(username = "staff6@hotel.com", roles = "HOTEL_STAFF")
    void theStatusFormNeedsACsrfToken() throws Exception {
        mockMvc.perform(post("/staff/service-requests/1/status").param("status", "IN_PROGRESS")).andExpect(status().isForbidden());
    }

    @Test
    void onlyACheckedInGuestCanSendARequest() throws Exception {
        Long confirmed = booking("customer1@hotel.com", BookingStatus.CONFIRMED).getId();
        Long checkedIn = booking("customer1@hotel.com", BookingStatus.CHECKED_IN).getId();

        mockMvc.perform(post("/customer/bookings/" + confirmed + "/service-requests").with(csrf()).param("type", "TOWELS").param("description", "Too early"))
                .andExpect(flash().attributeExists("errorMessage"));
        mockMvc.perform(post("/customer/bookings/" + checkedIn + "/service-requests").with(csrf()).param("type", "TOWELS").param("description", "A pillow"))
                .andExpect(flash().attributeExists("successMessage"));

        assertTrue(serviceRequestRepository.findByBookingIdOrderByCreatedAtDesc(confirmed).isEmpty());
        mockMvc.perform(get("/customer/bookings/" + checkedIn)).andExpect(content().string(containsString("A pillow")));
    }

    @Test
    @WithMockUser(username = "staff6@hotel.com", roles = "HOTEL_STAFF")
    void staffSeeTheRoomAndGuestAndTheHandlerIsSaved() throws Exception {
        Booking booking = booking("customer1@hotel.com", BookingStatus.CHECKED_IN);
        ServiceRequest pending = serviceRequestRepository.findByBookingIdOrderByCreatedAtDesc(booking.getId()).stream()
                .filter(request -> request.getStatus() == ServiceRequestStatus.PENDING).findFirst().orElseThrow();

        mockMvc.perform(get("/staff/service-requests")).andExpect(content().string(allOf(
                containsString("Room 101"), containsString("Kaya Alp Koker"), containsString(booking.getConfirmationNumber()),
                not(containsString("late breakfast")), containsString("/staff/service-requests\">Service Requests</a>"))));

        mockMvc.perform(post("/staff/service-requests/" + pending.getId() + "/status").with(csrf()).param("status", "IN_PROGRESS"))
                .andExpect(flash().attributeExists("successMessage"));
        assertEquals("staff6@hotel.com", pending.getHandledBy().getUser().getUsername());
    }

    @Test
    void longReviewListsAreShownInPages() throws Exception {
        Long hotelId = hotelRepository.findByName(GuestExperienceDemoData.MANY_REVIEWS_HOTEL_NAME).orElseThrow().getId();
        LocalDate checkin = LocalDate.now().plusDays(60);
        String url = "/hotel-details/" + hotelId + "?checkinDate=" + checkin + "&checkoutDate=" + checkin.plusDays(1);

        String first = page(url);
        String second = page(url + "&reviewPage=2");

        assertTrue(first.contains("(6 reviews)") && first.contains("4.7") && first.contains("Page 1 of 2") && first.contains("reviewPage=2#reviews"));
        assertEquals(5, first.split("<article", -1).length - 1);
        assertEquals(1, second.split("<article", -1).length - 1);
        assertTrue(second.contains("Newer reviews") && second.contains("view of the Bosphorus"));
        assertFalse(second.contains("Older reviews"));
        // A page that does not exist gives the nearest one
        assertTrue(page(url + "&reviewPage=99").contains("Page 2 of 2"));
        assertTrue(page(url + "&reviewPage=-3").contains("Page 1 of 2"));
    }

    private String page(String url) throws Exception {
        return mockMvc.perform(get(url)).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
    }

    private Booking booking(String username, BookingStatus status) {
        return bookingRepository.findBookingsByCustomerId(customerRepository.findByUsername(username).orElseThrow().getId()).stream()
                .filter(booking -> booking.getStatus() == status)
                .findFirst().orElseThrow();
    }

}
