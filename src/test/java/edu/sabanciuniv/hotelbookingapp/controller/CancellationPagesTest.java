package edu.sabanciuniv.hotelbookingapp.controller;

import edu.sabanciuniv.hotelbookingapp.initialize.RoomPricingDemoData;
import edu.sabanciuniv.hotelbookingapp.model.BookedRoom;
import edu.sabanciuniv.hotelbookingapp.model.Booking;
import edu.sabanciuniv.hotelbookingapp.model.Customer;
import edu.sabanciuniv.hotelbookingapp.model.Payment;
import edu.sabanciuniv.hotelbookingapp.model.User;
import edu.sabanciuniv.hotelbookingapp.model.dto.PaymentResult;
import edu.sabanciuniv.hotelbookingapp.model.enums.BookingStatus;
import edu.sabanciuniv.hotelbookingapp.model.enums.LoyaltyTransactionType;
import edu.sabanciuniv.hotelbookingapp.model.enums.PaymentMethod;
import edu.sabanciuniv.hotelbookingapp.model.enums.PaymentStatus;
import edu.sabanciuniv.hotelbookingapp.model.enums.RoleType;
import edu.sabanciuniv.hotelbookingapp.model.enums.RoomType;
import edu.sabanciuniv.hotelbookingapp.repository.BookingRepository;
import edu.sabanciuniv.hotelbookingapp.repository.CustomerRepository;
import edu.sabanciuniv.hotelbookingapp.repository.HotelRepository;
import edu.sabanciuniv.hotelbookingapp.repository.LoyaltyTransactionRepository;
import edu.sabanciuniv.hotelbookingapp.repository.PaymentRepository;
import edu.sabanciuniv.hotelbookingapp.repository.RoleRepository;
import edu.sabanciuniv.hotelbookingapp.repository.UserRepository;
import edu.sabanciuniv.hotelbookingapp.service.AvailabilityService;
import edu.sabanciuniv.hotelbookingapp.service.BookingService;
import edu.sabanciuniv.hotelbookingapp.service.LoyaltyService;
import edu.sabanciuniv.hotelbookingapp.service.PaymentService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * UC-13: cancelling a booking of $ 290 for which 200 loyalty points were used. Not rolled back, so that the tests see
 * what is really saved. Each test deletes what it made.
 */
@SpringBootTest
@AutoConfigureMockMvc
class CancellationPagesTest {

    private static final String USERNAME = "cancel-test@hotel.com";
    private static final RequestPostProcessor CUSTOMER = user(USERNAME).roles("CUSTOMER");
    private static final RequestPostProcessor OTHER_CUSTOMER = user("customer2@hotel.com").roles("CUSTOMER");
    private static final RequestPostProcessor MANAGER = user("manager2@hotel.com").roles("HOTEL_MANAGER");
    private static final long POINTS_AT_START = 1000;

    private final List<Long> bookingIds = new ArrayList<>();

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private BookingService bookingService;
    @Autowired
    private PaymentService paymentService;
    @Autowired
    private LoyaltyService loyaltyService;
    @Autowired
    private AvailabilityService availabilityService;
    @Autowired
    private BookingRepository bookingRepository;
    @Autowired
    private PaymentRepository paymentRepository;
    @Autowired
    private LoyaltyTransactionRepository loyaltyTransactionRepository;
    @Autowired
    private CustomerRepository customerRepository;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private RoleRepository roleRepository;
    @Autowired
    private HotelRepository hotelRepository;
    @Autowired
    private PlatformTransactionManager transactionManager;

    private TransactionTemplate newTransaction;
    private Customer customer;

    @BeforeEach
    void createCustomer() {
        newTransaction = new TransactionTemplate(transactionManager);
        newTransaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        customer = customerRepository.save(Customer.builder().loyaltyPoints(POINTS_AT_START).lifetimePoints(POINTS_AT_START)
                .user(User.builder().username(USERNAME).password("-").name("Cancel").lastName("Test")
                        .role(roleRepository.findByRoleType(RoleType.CUSTOMER)).build()).build());
    }

    @AfterEach
    void deleteTestData() {
        for (Long id : bookingIds) {
            for (LoyaltyTransactionType type : LoyaltyTransactionType.values()) {
                loyaltyTransactionRepository.findByBookingIdAndType(id, type).ifPresent(loyaltyTransactionRepository::delete);
            }
            paymentRepository.delete(payment(id));
            bookingRepository.deleteById(id);
        }
        Long userId = customer.getUser().getId();
        customerRepository.deleteById(customer.getId());
        if (userRepository.existsById(userId)) {
            userRepository.deleteById(userId);
        }
    }

    @Test
    void fiveDaysBeforeCheckinGivesAFullRefundAndThePointsBack() throws Exception {
        Long id = book(5);
        LocalDate checkin = LocalDate.now().plusDays(5);
        int roomsBefore = freeRooms(checkin);
        mockMvc.perform(get(url(id)).with(CUSTOMER)).andExpect(content().string(containsString(url(id) + "/cancel")));

        mockMvc.perform(get(url(id) + "/cancel").with(CUSTOMER))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("<strong>$ 290.00</strong>")))
                .andExpect(content().string(containsString("You get a full refund")))
                .andExpect(content().string(containsString(checkin.minusDays(2).toString())));
        assertUnchanged(id);

        cancel(id, "290.00").andExpect(redirectedUrl(url(id)))
                .andExpect(flash().attribute("successMessage", "Your booking is cancelled. The refund is recorded."));

        assertEquals(BookingStatus.CANCELLED, bookingRepository.findById(id).orElseThrow().getStatus());
        assertPayment(id, PaymentStatus.REFUNDED, "290");
        assertNotNull(payment(id).getRefundedAt());
        assertEquals(POINTS_AT_START, points());
        assertEquals(roomsBefore + 1, freeRooms(checkin));
        mockMvc.perform(get(url(id)).with(CUSTOMER))
                .andExpect(content().string(containsString("Refund <strong>$ 290.00</strong>")))
                .andExpect(content().string(not(containsString(url(id) + "/cancel"))));
    }

    @Test
    void oneDayBeforeCheckinGivesNoRefundAndNoPoints() throws Exception {
        Long id = book(1);

        mockMvc.perform(get(url(id) + "/cancel").with(CUSTOMER))
                .andExpect(content().string(containsString("no refund applies")))
                .andExpect(content().string(containsString("the loyalty points you used are not returned")));
        cancel(id, "0").andExpect(flash().attribute("successMessage", "Your booking is cancelled. No refund applies."));

        assertEquals(BookingStatus.CANCELLED, bookingRepository.findById(id).orElseThrow().getStatus());
        assertPayment(id, PaymentStatus.COMPLETED, "0");
        assertNull(payment(id).getRefundedAt());
        assertEquals(POINTS_AT_START - 200, points());
        mockMvc.perform(get(url(id)).with(CUSTOMER)).andExpect(content().string(containsString("Refund <strong>None</strong>")));
    }

    @Test
    void managerCancelsOneDayBeforeCheckinWithAFullRefund() throws Exception {
        Long id = book(1);

        mockMvc.perform(post("/manager/bookings/" + id + "/status").with(MANAGER).param("newStatus", "CANCELLED"))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/manager/bookings/" + id + "/status").with(csrf()).with(MANAGER).param("newStatus", "CANCELLED"))
                .andExpect(flash().attribute("successMessage", "Booking status updated to CANCELLED"));

        assertPayment(id, PaymentStatus.REFUNDED, "290");
        assertEquals(POINTS_AT_START, points());
    }

    @Test
    void aBookingThatCannotBeCancelledShowsTheReason() throws Exception {
        Long today = book(0);
        String tooLate = "A booking can be cancelled only before its check-in date";
        mockMvc.perform(get(url(today) + "/cancel").with(CUSTOMER))
                .andExpect(redirectedUrl(url(today))).andExpect(flash().attribute("errorMessage", tooLate));
        cancel(today, "290").andExpect(flash().attribute("errorMessage", tooLate));
        assertUnchanged(today);

        Long twice = book(5);
        cancel(twice, "290");
        cancel(twice, "290").andExpect(flash().attribute("errorMessage", "This booking is already cancelled"));
        assertEquals(POINTS_AT_START - 200, points());  // only the booking of today still has its points
    }

    @Test
    void theCustomerMustSeeTheCurrentRefundFirst() throws Exception {
        Long id = book(1);

        cancel(id, "290").andExpect(flash().attribute("errorMessage", containsString("The refund has changed")));

        assertUnchanged(id);
    }

    @Test
    void anotherCustomerOrAForgedRequestCannotCancel() throws Exception {
        Long id = book(5);

        mockMvc.perform(get(url(id) + "/cancel").with(OTHER_CUSTOMER)).andExpect(redirectedUrl("/customer/bookings"));
        mockMvc.perform(post(url(id) + "/cancel").with(csrf()).with(OTHER_CUSTOMER).param("expectedRefund", "290"))
                .andExpect(redirectedUrl("/customer/bookings"));
        mockMvc.perform(post(url(id) + "/cancel").with(CUSTOMER).param("expectedRefund", "290"))
                .andExpect(status().isForbidden());

        assertUnchanged(id);
    }

    @Test
    void nothingChangesWhenTheLastStepFails() throws Exception {
        Long id = book(5);
        // Returning 200 points no longer fits in the column, so that step fails
        setPoints(Long.MAX_VALUE);

        cancel(id, "290").andExpect(flash().attribute("errorMessage", containsString("nothing has changed")));

        assertEquals(BookingStatus.CONFIRMED, bookingRepository.findById(id).orElseThrow().getStatus());
        assertPayment(id, PaymentStatus.COMPLETED, "0");
        assertEquals(Long.MAX_VALUE, points());
    }

    @Test
    void twoCancellationsAtTheSameTimeRefundOnce() {
        Long id = book(5);
        Long userId = customer.getUser().getId();

        assertThrows(OptimisticLockingFailureException.class, () -> newTransaction.executeWithoutResult(second -> {
            assertEquals(BookingStatus.CONFIRMED, bookingRepository.findById(id).orElseThrow().getStatus());
            newTransaction.executeWithoutResult(first -> bookingService.changeStatus(id, BookingStatus.CANCELLED, userId));
            bookingService.changeStatus(id, BookingStatus.CANCELLED, userId);
        }));

        assertPayment(id, PaymentStatus.REFUNDED, "290");
        assertEquals(POINTS_AT_START, points());
    }

    private ResultActions cancel(Long bookingId, String expectedRefund) throws Exception {
        return mockMvc.perform(post(url(bookingId) + "/cancel").with(csrf()).with(CUSTOMER).param("expectedRefund", expectedRefund));
    }

    private void assertUnchanged(Long bookingId) {
        assertEquals(BookingStatus.CONFIRMED, bookingRepository.findById(bookingId).orElseThrow().getStatus());
        assertPayment(bookingId, PaymentStatus.COMPLETED, "0");
        assertEquals(POINTS_AT_START - 200, points());
    }

    private void assertPayment(Long bookingId, PaymentStatus status, String refund) {
        Payment payment = payment(bookingId);
        assertEquals(status, payment.getPaymentStatus());
        assertEquals(0, new BigDecimal(refund).compareTo(payment.getRefundAmount()));
        assertEquals(0, new BigDecimal("290").compareTo(payment.getTotalPrice()));
    }

    private Payment payment(Long bookingId) {
        return bookingRepository.findById(bookingId).orElseThrow().getPayment();
    }

    private long points() {
        return loyaltyService.getSummary(customer.getId()).balance();
    }

    private void setPoints(long points) {
        newTransaction.executeWithoutResult(status ->
                customerRepository.findById(customer.getId()).orElseThrow().setLoyaltyPoints(points));
    }

    private int freeRooms(LocalDate night) {
        return availabilityService.availableUnits(hotelRepository.findByName(RoomPricingDemoData.HOTEL_NAME).orElseThrow().getId(),
                RoomType.SINGLE, night);
    }

    private String url(Long bookingId) {
        return "/customer/bookings/" + bookingId;
    }

    private Long book(int daysUntilCheckin) {
        LocalDate checkin = LocalDate.now().plusDays(daysUntilCheckin);
        Long id = newTransaction.execute(status -> {
            Booking booking = Booking.builder().customer(customerRepository.findById(customer.getId()).orElseThrow())
                    .hotel(hotelRepository.findByName(RoomPricingDemoData.HOTEL_NAME).orElseThrow())
                    .checkinDate(checkin).checkoutDate(checkin.plusDays(1)).build();
            booking.getBookedRooms().add(BookedRoom.builder().booking(booking).roomType(RoomType.SINGLE).count(1).build());
            bookingRepository.saveAndFlush(booking);
            BigDecimal discount = loyaltyService.redeem(customer.getId(), booking.getId(), 200, new BigDecimal("300"));
            paymentService.savePayment(booking, new BigDecimal("300"), discount, PaymentResult.approved(PaymentMethod.FPX));
            return booking.getId();
        });
        bookingIds.add(id);
        return id;
    }

}
