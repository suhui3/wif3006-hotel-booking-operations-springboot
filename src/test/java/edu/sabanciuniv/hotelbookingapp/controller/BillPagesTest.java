package edu.sabanciuniv.hotelbookingapp.controller;

import edu.sabanciuniv.hotelbookingapp.initialize.RoomPricingDemoData;
import edu.sabanciuniv.hotelbookingapp.model.BookedRoom;
import edu.sabanciuniv.hotelbookingapp.model.Booking;
import edu.sabanciuniv.hotelbookingapp.model.Customer;
import edu.sabanciuniv.hotelbookingapp.model.Hotel;
import edu.sabanciuniv.hotelbookingapp.model.dto.PaymentResult;
import edu.sabanciuniv.hotelbookingapp.model.dto.RoomSelectionDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.StayQuoteDTO;
import edu.sabanciuniv.hotelbookingapp.model.enums.BookingStatus;
import edu.sabanciuniv.hotelbookingapp.model.enums.PaymentMethod;
import edu.sabanciuniv.hotelbookingapp.model.enums.RoomType;
import edu.sabanciuniv.hotelbookingapp.repository.BookingRepository;
import edu.sabanciuniv.hotelbookingapp.repository.CustomerRepository;
import edu.sabanciuniv.hotelbookingapp.repository.HotelRepository;
import edu.sabanciuniv.hotelbookingapp.service.BookingService;
import edu.sabanciuniv.hotelbookingapp.service.PaymentService;
import edu.sabanciuniv.hotelbookingapp.service.PricingService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * UC-14: the bill of a booking with two room types and a loyalty discount of $ 10. Rolled back after each test.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class BillPagesTest {

    private static final RequestPostProcessor CUSTOMER = user("customer1@hotel.com").roles("CUSTOMER");
    private static final RequestPostProcessor OTHER_CUSTOMER = user("customer2@hotel.com").roles("CUSTOMER");
    private static final RequestPostProcessor MANAGER = user("manager2@hotel.com").roles("HOTEL_MANAGER");
    private static final RequestPostProcessor OTHER_MANAGER = user("manager1@hotel.com").roles("HOTEL_MANAGER");
    private static final BigDecimal DISCOUNT = BigDecimal.TEN;

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private BookingService bookingService;
    @Autowired
    private PaymentService paymentService;
    @Autowired
    private PricingService pricingService;
    @Autowired
    private BookingRepository bookingRepository;
    @Autowired
    private CustomerRepository customerRepository;
    @Autowired
    private HotelRepository hotelRepository;

    private StayQuoteDTO quote;

    @Test
    void theCustomerAndTheManagerSeeTheItemisedBill() throws Exception {
        Long id = book(40, true).getId();
        String paid = money(quote.getTotal().subtract(DISCOUNT));

        for (var request : List.of(get(customerUrl(id)).with(CUSTOMER), get(managerUrl(id)).with(MANAGER))) {
            var page = mockMvc.perform(request).andExpect(status().isOk())
                    .andExpect(content().string(containsString(">" + money(quote.getTotal()) + "</td>")))
                    .andExpect(content().string(containsString("- $ 10.00</td>")))
                    .andExpect(content().string(containsString(">" + paid + "</td>")))
                    .andExpect(content().string(containsString("Paid</span>")))
                    .andExpect(content().string(containsString("1 x Single</td>")))
                    .andExpect(content().string(containsString("1 x Suite</td>")))
                    .andExpect(content().string(containsString("Prices include tax.")))
                    .andExpect(content().string(containsString("<nav ")))
                    .andExpect(content().string(containsString("Print Bill")))
                    .andExpect(content().string(not(containsString("<th>Refund</th>"))));
            for (var night : quote.getLines()) {
                page.andExpect(content().string(containsString(">" + money(night.getAmount()) + "</td>")));
            }
        }
    }

    @Test
    void aRefundIsANegativeLine() throws Exception {
        Booking booking = book(40, true);
        cancel(booking);

        mockMvc.perform(get(customerUrl(booking.getId())).with(CUSTOMER))
                .andExpect(content().string(containsString("Cancelled / Refunded</span>")))
                .andExpect(content().string(containsString("- " + money(quote.getTotal().subtract(DISCOUNT)) + "</td>")))
                .andExpect(content().string(containsString(">$ 0.00</td>")));
    }

    @Test
    void aLateCancellationIsNotShownAsRefunded() throws Exception {
        Booking booking = book(1, true);
        cancel(booking);

        mockMvc.perform(get(customerUrl(booking.getId())).with(CUSTOMER))
                .andExpect(content().string(containsString("Cancelled, no refund</span>")))
                .andExpect(content().string(not(containsString("<th>Refund</th>"))))
                .andExpect(content().string(not(containsString(">$ 0.00</td>"))));
    }

    @Test
    void someoneElseGetsAMessage() throws Exception {
        Long id = book(40, true).getId();

        mockMvc.perform(get(customerUrl(id)).with(OTHER_CUSTOMER))
                .andExpect(redirectedUrl("/customer/bookings"))
                .andExpect(flash().attribute("errorMessage", containsString("Access denied")));
        var denied = mockMvc.perform(get(managerUrl(id)).with(OTHER_MANAGER))
                .andExpect(redirectedUrl("/manager/bookings"))
                .andExpect(flash().attribute("errorMessage", containsString("Access denied"))).andReturn();
        mockMvc.perform(get("/manager/bookings").with(OTHER_MANAGER).flashAttrs(denied.getFlashMap()))
                .andExpect(content().string(containsString("Access denied")));
    }

    @Test
    void aBookingWithoutAPaymentHasNoBill() throws Exception {
        Long id = book(40, false).getId();

        mockMvc.perform(get(customerUrl(id)).with(CUSTOMER)).andExpect(status().isOk())
                .andExpect(content().string(containsString("The bill could not be generated")))
                .andExpect(content().string(containsString("href=\"/customer/bookings\"")));
        mockMvc.perform(get(managerUrl(id)).with(MANAGER)).andExpect(status().isOk())
                .andExpect(content().string(containsString("The bill could not be generated")))
                .andExpect(content().string(containsString("href=\"/manager/bookings\"")));
        mockMvc.perform(get(customerUrl(id)).with(OTHER_CUSTOMER))
                .andExpect(flash().attribute("errorMessage", containsString("Access denied")));
    }

    private String money(BigDecimal amount) {
        return String.format(Locale.US, "$ %,.2f", amount);
    }

    private Booking book(int daysUntilCheckin, boolean paid) {
        Hotel hotel = hotelRepository.findByName(RoomPricingDemoData.HOTEL_NAME).orElseThrow();
        Customer customer = customerRepository.findByUsername("customer1@hotel.com").orElseThrow();
        LocalDate checkin = LocalDate.now().plusDays(daysUntilCheckin);
        quote = pricingService.quote(hotel.getId(), checkin, checkin.plusDays(2),
                List.of(new RoomSelectionDTO(RoomType.SINGLE, 1), new RoomSelectionDTO(RoomType.SUITE, 1)));

        Booking booking = Booking.builder().hotel(hotel).customer(customer)
                .checkinDate(checkin).checkoutDate(checkin.plusDays(2)).build();
        for (RoomType roomType : List.of(RoomType.SINGLE, RoomType.SUITE)) {
            booking.getBookedRooms().add(BookedRoom.builder().booking(booking).roomType(roomType).count(1).build());
        }
        bookingRepository.saveAndFlush(booking);
        pricingService.saveNightPrices(booking.getId(), quote);
        if (paid) {
            booking.setPayment(paymentService.savePayment(booking, quote.getTotal(), DISCOUNT,
                    PaymentResult.approved(PaymentMethod.FPX)));
        }
        return booking;
    }

    private void cancel(Booking booking) {
        bookingService.changeStatus(booking.getId(), BookingStatus.CANCELLED, booking.getCustomer().getUser().getId());
    }

    private String customerUrl(Long bookingId) {
        return "/customer/bookings/" + bookingId + "/bill";
    }

    private String managerUrl(Long bookingId) {
        return "/manager/bookings/" + bookingId + "/bill";
    }

}
