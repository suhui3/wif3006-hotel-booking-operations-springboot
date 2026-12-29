package edu.sabanciuniv.hotelbookingapp.controller;

import edu.sabanciuniv.hotelbookingapp.model.Hotel;
import edu.sabanciuniv.hotelbookingapp.model.Payment;
import edu.sabanciuniv.hotelbookingapp.model.dto.BookingDTO;
import edu.sabanciuniv.hotelbookingapp.model.enums.BookingStatus;
import edu.sabanciuniv.hotelbookingapp.model.enums.PaymentMethod;
import edu.sabanciuniv.hotelbookingapp.model.enums.PaymentStatus;
import edu.sabanciuniv.hotelbookingapp.model.enums.RoomType;
import edu.sabanciuniv.hotelbookingapp.repository.BookingNightPriceRepository;
import edu.sabanciuniv.hotelbookingapp.repository.BookingRepository;
import edu.sabanciuniv.hotelbookingapp.repository.CustomerRepository;
import edu.sabanciuniv.hotelbookingapp.repository.HotelRepository;
import edu.sabanciuniv.hotelbookingapp.repository.PaymentRepository;
import edu.sabanciuniv.hotelbookingapp.service.AvailabilityService;
import edu.sabanciuniv.hotelbookingapp.service.LoyaltyService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

/**
 * UC-12: paying by card, FPX or e-wallet. Not rolled back, because a declined payment is saved in its own transaction,
 * so each test deletes the payments and bookings it made.
 */
@SpringBootTest
@AutoConfigureMockMvc
class PaymentPagesTest {

    private static final RequestPostProcessor CUSTOMER = user("loyalty@hotel.com").roles("CUSTOMER");
    private static final String PAYMENT = "/booking/payment";

    private final LocalDate checkin = LocalDate.now().plusDays(200);
    private final MockHttpSession session = new MockHttpSession();

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private HotelRepository hotelRepository;
    @Autowired
    private BookingRepository bookingRepository;
    @Autowired
    private PaymentRepository paymentRepository;
    @Autowired
    private BookingNightPriceRepository bookingNightPriceRepository;
    @Autowired
    private CustomerRepository customerRepository;
    @Autowired
    private AvailabilityService availabilityService;
    @Autowired
    private LoyaltyService loyaltyService;

    private Hotel hotel;
    private Long customerId;
    private Set<Long> paymentsBefore;
    private Set<Long> nightPricesBefore;
    private long bookingsBefore;

    @BeforeEach
    void selectARoom() throws Exception {
        hotel = hotelRepository.findByName("Hotel Adlon Kempinski Berlin").orElseThrow();
        customerId = customerRepository.findByUsername("loyalty@hotel.com").orElseThrow().getId();
        paymentsBefore = paymentRepository.findAll().stream().map(Payment::getId).collect(Collectors.toSet());
        nightPricesBefore = bookingNightPriceRepository.findAll().stream().map(price -> price.getId()).collect(Collectors.toSet());
        bookingsBefore = bookingRepository.count();
        selectARoom(checkin);
    }

    private void selectARoom(LocalDate checkinDate) throws Exception {
        mockMvc.perform(post("/booking/initiate").with(CUSTOMER).session(session)
                        .param("hotelId", hotel.getId().toString())
                        .param("checkinDate", checkinDate.toString()).param("checkoutDate", checkinDate.plusDays(2).toString())
                        .param("roomSelections[0].roomType", "SUITE").param("roomSelections[0].count", "1"))
                .andExpect(redirectedUrl(PAYMENT));
    }

    @AfterEach
    void deleteNewPaymentsAndBookings() {
        List<Payment> payments = newPayments();
        paymentRepository.deleteAll(payments);
        bookingNightPriceRepository.deleteAll(bookingNightPriceRepository.findAll().stream()
                .filter(price -> !nightPricesBefore.contains(price.getId())).toList());
        bookingRepository.deleteAllById(payments.stream().filter(payment -> payment.getBooking() != null)
                .map(payment -> payment.getBooking().getId()).toList());
    }

    @Test
    void thePageOffersThreePaymentMethods() throws Exception {
        mockMvc.perform(get(PAYMENT).with(CUSTOMER).session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("value=\"CREDIT_CARD\" checked")))
                .andExpect(content().string(containsString("value=\"FPX\"")))
                .andExpect(content().string(containsString("value=\"E_WALLET\"")));
    }

    @Test
    void thePageShowsTheCancellationRuleBeforePayment() throws Exception {
        LocalDate today = LocalDate.now();
        selectARoom(today.plusDays(2));
        mockMvc.perform(get(PAYMENT).with(CUSTOMER).session(session))
                .andExpect(content().string(containsString("Free cancellation until <span>" + today + "</span>")));

        selectARoom(today.plusDays(1));
        mockMvc.perform(get(PAYMENT).with(CUSTOMER).session(session))
                .andExpect(content().string(containsString("Free cancellation has already ended for these dates")));
    }

    @ParameterizedTest
    @CsvSource({"FPX, FPX", "E_WALLET, E-wallet", "CREDIT_CARD, Card"})
    void eachMethodCreatesAConfirmedBooking(PaymentMethod method, String displayName) throws Exception {
        BookingDTO booking = (BookingDTO) mockMvc.perform(pay(method, false))
                .andExpect(redirectedUrl("/booking/confirmation"))
                .andReturn().getFlashMap().get("bookingDTO");

        assertEquals(BookingStatus.CONFIRMED, booking.getStatus());
        Payment payment = onlyNewPayment();
        assertEquals(booking.getId(), payment.getBooking().getId());
        assertEquals(method, payment.getPaymentMethod());
        assertEquals(PaymentStatus.COMPLETED, payment.getPaymentStatus());
        assertNotNull(payment.getTransactionId());
        assertEquals(0, booking.getTotalPrice().compareTo(payment.getTotalPrice()));
        assertEquals(2, availabilityService.availableUnits(hotel.getId(), RoomType.SUITE, checkin));
        mockMvc.perform(get("/customer/bookings/" + booking.getId()).with(CUSTOMER))
                .andExpect(content().string(containsString(">" + displayName + "</p>")));
    }

    @ParameterizedTest
    @CsvSource({"FPX, Your bank declined the FPX payment.", "E_WALLET, Your e-wallet declined the payment.",
            "CREDIT_CARD, Your card was declined."})
    void aDeclinedPaymentIsRecordedWithoutABooking(PaymentMethod method, String reason) throws Exception {
        long pointsBefore = loyaltyService.getSummary(customerId).balance();

        mockMvc.perform(pay(method, true).param("points", "500").param("previewedPoints", "500"))
                .andExpect(redirectedUrl(PAYMENT + "?points=500"))
                .andExpect(flash().attribute("errorMessage",
                        reason + " You have not been charged. Try again or choose another payment method."));

        assertEquals(bookingsBefore, bookingRepository.count());
        assertEquals(3, availabilityService.availableUnits(hotel.getId(), RoomType.SUITE, checkin));
        assertEquals(pointsBefore, loyaltyService.getSummary(customerId).balance());
        Payment payment = onlyNewPayment();
        assertNull(payment.getBooking());
        assertEquals(method, payment.getPaymentMethod());
        assertEquals(PaymentStatus.FAILED, payment.getPaymentStatus());
        assertEquals(0, new BigDecimal("25").compareTo(payment.getDiscountAmount()));

        // The customer can try again at once, with another method
        mockMvc.perform(pay(method == PaymentMethod.FPX ? PaymentMethod.E_WALLET : PaymentMethod.FPX, false))
                .andExpect(redirectedUrl("/booking/confirmation"));
        assertEquals(bookingsBefore + 1, bookingRepository.count());
    }

    @Test
    void onlyTheFieldsOfTheChosenMethodAreChecked() throws Exception {
        mockMvc.perform(form().param("paymentMethod", "FPX"))
                .andExpect(view().name("booking/payment"))
                .andExpect(content().string(containsString("Choose your bank</p>")))
                .andExpect(content().string(containsString("value=\"FPX\" checked")))
                .andExpect(content().string(not(containsString("Invalid credit card number"))));
        mockMvc.perform(form().param("paymentMethod", "E_WALLET").param("walletPhone", "12"))
                .andExpect(view().name("booking/payment"))
                .andExpect(content().string(containsString("Choose your e-wallet</p>")))
                .andExpect(content().string(containsString("Enter a phone number such as 0123456789")));
        mockMvc.perform(form().param("paymentMethod", "CREDIT_CARD"))
                .andExpect(view().name("booking/payment"))
                .andExpect(content().string(containsString("Invalid credit card number")))
                .andExpect(content().string(containsString("CVC must be 3 digits")))
                .andExpect(content().string(not(containsString("Choose your bank</p>"))));
        for (String method : List.of("", "BITCOIN")) {
            mockMvc.perform(form().param("paymentMethod", method))
                    .andExpect(view().name("booking/payment"))
                    .andExpect(content().string(containsString("Choose a payment method</p>")));
        }
        assertEquals(List.of(), newPayments());
    }

    @Test
    void thePreviewKeepsTheChosenMethod() throws Exception {
        var preview = mockMvc.perform(form().param("preview", "true").param("points", "100").param("paymentMethod", "E_WALLET"))
                .andExpect(redirectedUrl(PAYMENT + "?points=100")).andReturn();

        mockMvc.perform(get(PAYMENT + "?points=100").with(CUSTOMER).session(session).flashAttrs(preview.getFlashMap()))
                .andExpect(content().string(containsString("value=\"E_WALLET\" checked")));
    }

    private MockHttpServletRequestBuilder form() {
        return post(PAYMENT).with(csrf()).with(CUSTOMER).session(session);
    }

    private MockHttpServletRequestBuilder pay(PaymentMethod method, boolean declined) {
        MockHttpServletRequestBuilder form = form().param("paymentMethod", method.name());
        return switch (method) {
            case CREDIT_CARD -> form.param("cardholderName", "Test User").param("expirationDate", "12/40").param("cvc", "123")
                    .param("cardNumber", declined ? "4000000000000002" : "4111111111111111");
            case FPX -> form.param("fpxBank", declined ? "TEST_DECLINE" : "MAYBANK");
            case E_WALLET -> form.param("walletProvider", "TOUCH_N_GO").param("walletPhone", declined ? "0100000000" : "0123456789");
        };
    }

    private List<Payment> newPayments() {
        return paymentRepository.findAll().stream().filter(payment -> !paymentsBefore.contains(payment.getId())).toList();
    }

    private Payment onlyNewPayment() {
        List<Payment> payments = newPayments();
        assertEquals(1, payments.size());
        return payments.get(0);
    }

}
