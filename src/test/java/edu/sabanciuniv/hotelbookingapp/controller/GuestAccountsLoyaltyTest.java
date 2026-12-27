package edu.sabanciuniv.hotelbookingapp.controller;

import edu.sabanciuniv.hotelbookingapp.domain.LoyaltyRules;
import edu.sabanciuniv.hotelbookingapp.model.Booking;
import edu.sabanciuniv.hotelbookingapp.model.dto.BookingDTO;
import edu.sabanciuniv.hotelbookingapp.model.enums.BookingStatus;
import edu.sabanciuniv.hotelbookingapp.model.enums.LoyaltyTier;
import edu.sabanciuniv.hotelbookingapp.model.enums.LoyaltyTransactionType;
import edu.sabanciuniv.hotelbookingapp.repository.BookingRepository;
import edu.sabanciuniv.hotelbookingapp.repository.CustomerRepository;
import edu.sabanciuniv.hotelbookingapp.repository.HotelRepository;
import edu.sabanciuniv.hotelbookingapp.repository.LoyaltyTransactionRepository;
import edu.sabanciuniv.hotelbookingapp.repository.UserRepository;
import edu.sabanciuniv.hotelbookingapp.service.EmailService;
import edu.sabanciuniv.hotelbookingapp.service.LoyaltyService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.unauthenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:guest_loyalty_test;MODE=MySQL;NON_KEYWORDS=USER;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
class GuestAccountsLoyaltyTest {
    private static final String LOYALTY_GUEST = "loyalty@hotel.com";
    private static final String CUSTOMER_ONE = "customer1@hotel.com";
    private static final String CUSTOMER_TWO = "customer2@hotel.com";
    private static final String ADMIN = "admin@hotel.com";
    private static final String MANAGER = "manager1@hotel.com";
    private static final String PAYMENT = "/booking/payment";

    @Autowired private MockMvc mvc;
    @Autowired private UserRepository users;
    @Autowired private CustomerRepository customers;
    @Autowired private BookingRepository bookings;
    @Autowired private HotelRepository hotels;
    @Autowired private LoyaltyTransactionRepository transactions;
    @Autowired private LoyaltyService loyalty;
    @Autowired private JdbcTemplate jdbc;

    @MockBean private EmailService email;

    @Test
    void adminCanDeactivateAndReactivateWithoutDeletingTheAccount() throws Exception {
        Long id = users.findByUsername(MANAGER).getId();
        String route = "/admin/users/" + id + "/status";
        mvc.perform(get("/admin/users").with(user(ADMIN).roles("ADMIN")))
                .andExpect(status().isOk()).andExpect(content().string(containsString(route)));
        mvc.perform(post(route).with(user(ADMIN).roles("ADMIN")).param("active", "false"))
                .andExpect(status().isForbidden());
        mvc.perform(post(route).with(csrf()).with(user(CUSTOMER_ONE).roles("CUSTOMER")).param("active", "false"))
                .andExpect(status().isForbidden());
        mvc.perform(post(route).with(csrf()).with(user(ADMIN).roles("ADMIN")).param("active", "false"))
                .andExpect(redirectedUrl("/admin/users"));
        assertNotNull(users.findById(id).orElseThrow().getDeactivatedAt());
        login(MANAGER, "1").andExpect(redirectedUrl("/login?deactivated=true")).andExpect(unauthenticated());
        login(MANAGER, "wrong").andExpect(redirectedUrl("/login?error")).andExpect(unauthenticated());
        mvc.perform(get("/login?deactivated=true"))
                .andExpect(status().isOk()).andExpect(content().string(containsString("This account is deactivated.")));

        mvc.perform(post(route).with(csrf()).with(user(ADMIN).roles("ADMIN")).param("active", "true"))
                .andExpect(redirectedUrl("/admin/users"));
        assertNull(users.findById(id).orElseThrow().getDeactivatedAt());
        login(MANAGER, "1").andExpect(authenticated());
        mvc.perform(post("/admin/users/" + users.findByUsername(ADMIN).getId() + "/status")
                        .with(csrf()).with(user(ADMIN).roles("ADMIN")).param("active", "false"))
                .andExpect(flash().attributeExists("errorMessage"));
        assertTrue(users.findByUsername(ADMIN).isActive());
    }

    @Test
    void adminEditRendersValidationErrorsAndKeepsTheUserFromTheUrl() throws Exception {
        String username = "manager2@hotel.com";
        Long userId = users.findByUsername(username).getId();
        var original = users.findById(userId).orElseThrow();
        Long otherId = users.findByUsername(CUSTOMER_ONE).getId();
        String route = "/admin/users/edit/" + userId;
        var admin = user(ADMIN).roles("ADMIN");

        mvc.perform(get(route).with(admin)).andExpect(status().isOk());
        mvc.perform(post(route).with(admin).param("username", username)
                        .param("name", "Guest123").param("lastName", original.getLastName()))
                .andExpect(status().isOk()).andExpect(view().name("admin/users-edit"))
                .andExpect(content().string(containsString("Name must only contain letters")))
                .andExpect(content().string(containsString("action=\"" + route + "\"")));
        mvc.perform(post(route).with(admin).param("username", CUSTOMER_ONE)
                        .param("name", original.getName()).param("lastName", original.getLastName()))
                .andExpect(status().isOk()).andExpect(view().name("admin/users-edit"))
                .andExpect(content().string(containsString("Username is already registered!")));
        mvc.perform(post(route).with(admin).param("id", otherId.toString()).param("username", username)
                        .param("name", "Updated").param("lastName", original.getLastName()))
                .andExpect(redirectedUrl("/admin/users?success")).andExpect(flash().attribute("updatedUserId", userId));
        assertEquals("Updated", users.findById(userId).orElseThrow().getName());
        assertEquals(CUSTOMER_ONE, users.findById(otherId).orElseThrow().getUsername());
    }

    @Test
    void resetIsGenericSingleUseAndRejectsExpiredLinks() throws Exception {
        mvc.perform(get("/forgot-password")).andExpect(status().isOk());
        requestReset("unknown@hotel.com").andExpect(flash().attribute("resetRequested", true));
        requestReset(MANAGER).andExpect(flash().attribute("resetRequested", true));
        verifyNoInteractions(email);

        requestReset(CUSTOMER_TWO).andExpect(flash().attribute("resetRequested", true));
        String expired = capturedToken(CUSTOMER_TWO);
        jdbc.update("update password_reset_token set expires_at = ? where user_id = ?",
                java.sql.Timestamp.from(java.time.Instant.now().minusSeconds(10)), users.findByUsername(CUSTOMER_TWO).getId());
        mvc.perform(get("/reset-password/" + expired))
                .andExpect(content().string(containsString("invalid, expired or already used")));
        reset(expired, "newpass1", "newpass1").andExpect(status().isOk());
        login(CUSTOMER_TWO, "1").andExpect(authenticated());

        clearInvocations(email);
        requestReset(CUSTOMER_TWO).andExpect(redirectedUrl("/forgot-password"));
        String token = capturedToken(CUSTOMER_TWO);
        mvc.perform(get("/reset-password/" + token))
                .andExpect(status().isOk()).andExpect(header().string("Referrer-Policy", "no-referrer"));
        reset(token, "short", "short").andExpect(content().string(containsString("between 6 and 20")));
        reset(token, "newpass1", "newpass2").andExpect(content().string(containsString("Enter matching passwords.")));
        reset(token, "newpass1", "newpass1").andExpect(redirectedUrl("/login"));
        reset(token, "newpass2", "newpass2").andExpect(content().string(containsString("invalid, expired or already used")));
        login(CUSTOMER_TWO, "newpass1").andExpect(authenticated());
        login(CUSTOMER_TWO, "1").andExpect(unauthenticated());
    }

    @Test
    void completedStaysUseActualNightsAndUpgradeOnlyOnceAtEachThreshold() throws Exception {
        var customer = customers.findByUsername(CUSTOMER_ONE).orElseThrow();
        Long id = customer.getId();
        LocalDate checkin = LocalDate.now().minusMonths(4);
        Booking stay = bookings.save(Booking.builder().customer(customer).status(BookingStatus.CHECKED_OUT)
                .checkinDate(checkin).checkoutDate(checkin.plusDays(7)).build());
        CountDownLatch start = new CountDownLatch(1);
        var executor = Executors.newFixedThreadPool(2);
        try {
            var award = (java.util.concurrent.Callable<Void>) () -> {
                start.await();
                loyalty.awardForStay(id, stay.getId(), 3);
                return null;
            };
            var first = executor.submit(award);
            var second = executor.submit(award);
            start.countDown();
            first.get(10, TimeUnit.SECONDS);
            second.get(10, TimeUnit.SECONDS);
        } finally {
            executor.shutdownNow();
        }
        assertEquals(300, loyalty.getSummary(id).balance());
        assertEquals(LoyaltyTier.STANDARD, loyalty.getTier(id));
        assertEquals(300, transactions.findByBookingIdAndType(stay.getId(), LoyaltyTransactionType.EARN).orElseThrow().getPoints());

        awardAnotherStay(customer, checkin, 1);
        assertEquals(400, loyalty.getSummary(id).lifetimePoints());
        awardAnotherStay(customer, checkin, 1);
        assertEquals(LoyaltyTier.SILVER, loyalty.getTier(id));
        awardAnotherStay(customer, checkin, 5);
        assertEquals(LoyaltyTier.GOLD, loyalty.getTier(id));
        assertEquals(1000, loyalty.getSummary(id).lifetimePoints());

        Booking incomplete = bookings.save(Booking.builder().customer(customer).status(BookingStatus.CONFIRMED)
                .checkinDate(checkin).checkoutDate(checkin.plusDays(1)).build());
        assertThrows(IllegalArgumentException.class, () -> loyalty.awardForStay(id, incomplete.getId(), 1));
        assertEquals(1000, loyalty.getSummary(id).balance());
    }

    @Test
    void checkoutPreviewsAndRecordsDiscountOnlyWithSuccessfulPayment() throws Exception {
        assertEquals(2100, LoyaltyRules.maxRedeemablePoints(5000, new BigDecimal("530.40")));
        assertEquals(new BigDecimal("105.00"), LoyaltyRules.discountFor(5000, 2100, new BigDecimal("530.40")));
        Long customerId = customers.findByUsername(LOYALTY_GUEST).orElseThrow().getId();
        LocalDate checkin = LocalDate.now().plusMonths(4);
        Long hotelId = hotels.findByName("Hotel Adlon Kempinski Berlin").orElseThrow().getId();
        var guest = user(LOYALTY_GUEST).roles("CUSTOMER");
        var session = new MockHttpSession();

        mvc.perform(get("/customer/account").with(guest))
                .andExpect(status().isOk()).andExpect(content().string(containsString("Silver")));
        mvc.perform(post("/booking/initiate").session(session).with(guest)
                        .param("hotelId", hotelId.toString()).param("checkinDate", checkin.toString())
                        .param("checkoutDate", checkin.plusDays(3).toString())
                        .param("roomSelections[0].roomType", "SINGLE").param("roomSelections[0].count", "1"))
                .andExpect(redirectedUrl(PAYMENT));
        mvc.perform(get(PAYMENT).session(session).with(guest).param("points", "500"))
                .andExpect(status().isOk()).andExpect(model().attribute("selectedPoints", 500L))
                .andExpect(content().string(containsString("$ 25.00")));
        mvc.perform(get(PAYMENT).session(session).with(guest))
                .andExpect(model().attribute("selectedPoints", 0L));
        long bookingCount = bookings.count();
        mvc.perform(pay(session, "1", "500")).andExpect(view().name("booking/payment"));
        mvc.perform(pay(session, "4111111111111111", "600"))
                .andExpect(redirectedUrl(PAYMENT)).andExpect(flash().attributeExists("errorMessage"));
        assertEquals(500, loyalty.getSummary(customerId).balance());
        assertEquals(bookingCount, bookings.count());

        var success = mvc.perform(pay(session, "4111111111111111", "500"))
                .andExpect(redirectedUrl("/booking/confirmation")).andReturn();
        BookingDTO booking = (BookingDTO) success.getFlashMap().get("bookingDTO");
        assertEquals(new BigDecimal("25.00"), booking.getDiscountAmount());
        assertEquals(0, loyalty.getSummary(customerId).balance());
        assertEquals(500, loyalty.getSummary(customerId).lifetimePoints());
        assertEquals(LoyaltyTier.SILVER, loyalty.getTier(customerId));
        assertEquals(500, transactions.findByBookingIdAndType(booking.getId(), LoyaltyTransactionType.REDEEM)
                .orElseThrow().getPoints());
        mvc.perform(pay(session, "4111111111111111", "500")).andExpect(redirectedUrl("/search"));
        assertEquals(bookingCount + 1, bookings.count());

        loyalty.returnPoints(booking.getId());
        loyalty.returnPoints(booking.getId());
        assertEquals(500, loyalty.getSummary(customerId).balance());
        assertEquals(LoyaltyTier.SILVER, loyalty.getTier(customerId));
    }

    private void awardAnotherStay(edu.sabanciuniv.hotelbookingapp.model.Customer customer, LocalDate checkin, int nights) {
        Booking stay = bookings.save(Booking.builder().customer(customer).status(BookingStatus.CHECKED_OUT)
                .checkinDate(checkin).checkoutDate(checkin.plusDays(nights)).build());
        loyalty.awardForStay(customer.getId(), stay.getId(), nights);
    }

    private MockHttpServletRequestBuilder pay(MockHttpSession session, String cardNumber, String points) {
        String expiry = YearMonth.now().plusYears(1).format(DateTimeFormatter.ofPattern("MM/yy"));
        return post(PAYMENT).session(session).with(csrf()).with(user(LOYALTY_GUEST).roles("CUSTOMER"))
                .param("points", points).param("cardNumber", cardNumber).param("expirationDate", expiry)
                .param("cardholderName", "Loyalty Guest").param("cvc", "123");
    }

    private ResultActions login(String emailAddress, String password) throws Exception {
        return mvc.perform(post("/login").param("username", emailAddress).param("password", password));
    }

    private ResultActions requestReset(String emailAddress) throws Exception {
        return mvc.perform(post("/forgot-password").with(csrf()).param("email", emailAddress));
    }

    private ResultActions reset(String token, String password, String confirmation) throws Exception {
        return mvc.perform(post("/reset-password/" + token).with(csrf())
                .param("password", password).param("confirmation", confirmation));
    }

    private String capturedToken(String recipient) {
        ArgumentCaptor<String> token = ArgumentCaptor.forClass(String.class);
        verify(email).sendPasswordReset(eq(recipient), token.capture());
        return token.getValue();
    }
}
