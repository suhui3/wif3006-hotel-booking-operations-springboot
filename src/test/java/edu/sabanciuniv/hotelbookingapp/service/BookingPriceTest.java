package edu.sabanciuniv.hotelbookingapp.service;

import edu.sabanciuniv.hotelbookingapp.TestPayments;
import edu.sabanciuniv.hotelbookingapp.exception.PriceChangedException;
import edu.sabanciuniv.hotelbookingapp.model.Hotel;
import edu.sabanciuniv.hotelbookingapp.model.dto.BookingDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.BookingInitiationDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.NightPriceDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.PricingSettingsDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.RoomSelectionDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.StayQuoteDTO;
import edu.sabanciuniv.hotelbookingapp.model.enums.RoomType;
import edu.sabanciuniv.hotelbookingapp.repository.BookingNightPriceRepository;
import edu.sabanciuniv.hotelbookingapp.repository.BookingRepository;
import edu.sabanciuniv.hotelbookingapp.repository.HotelRepository;
import edu.sabanciuniv.hotelbookingapp.repository.PaymentRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.SpyBean;
import org.springframework.test.util.AopTestUtils;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;

/**
 * The price of a booking is checked and stored when the customer confirms. Uses the seed hotel with single rooms
 * at 120 and double rooms at 250. Each test is rolled back.
 */
@SpringBootTest
@Transactional
class BookingPriceTest {

    // Thursday to Sunday: one normal night and two weekend nights
    private final LocalDate checkin = LocalDate.now().plusDays(60).with(TemporalAdjusters.next(DayOfWeek.THURSDAY));
    private final LocalDate checkout = checkin.plusDays(3);
    private final List<RoomSelectionDTO> selections =
            List.of(new RoomSelectionDTO(RoomType.SINGLE, 2), new RoomSelectionDTO(RoomType.DOUBLE, 1), new RoomSelectionDTO(RoomType.SUITE, 0));

    @Autowired
    private BookingService bookingService;
    @SpyBean
    private PricingService pricingService;
    @Autowired
    private PricingSettingsService pricingSettingsService;
    @Autowired
    private UserService userService;
    @Autowired
    private HotelRepository hotelRepository;
    @Autowired
    private BookingRepository bookingRepository;
    @Autowired
    private PaymentRepository paymentRepository;
    @Autowired
    private BookingNightPriceRepository bookingNightPriceRepository;
    @Autowired
    private EntityManager entityManager;

    private Hotel hotel;
    private Long userId;

    @BeforeEach
    void findSeedData() {
        hotel = hotelRepository.findByName("Hotel Adlon Kempinski Berlin").orElseThrow();
        userId = userService.findUserDTOByUsername("customer1@hotel.com").getId();
    }

    @Test
    void storedNightPricesAddUpToThePayment() {
        setWeekendSurcharge("20");
        StayQuoteDTO quote = quote();

        BookingDTO booking = confirm(quote.getTotal());
        entityManager.flush();
        entityManager.clear();

        List<NightPriceDTO> nightPrices = pricingService.findNightPrices(booking.getId());
        assertEquals(quote.getLines(), nightPrices);
        assertEquals(6, nightPrices.size());
        // Singles 2 x (120 + 144 + 144), double 250 + 300 + 300
        assertEquals(new BigDecimal("1666.00"), nightPrices.stream().map(NightPriceDTO::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add));
        assertEquals(0, new BigDecimal("1666.00").compareTo(bookingRepository.findById(booking.getId()).orElseThrow().getPayment().getTotalPrice()));
    }

    @Test
    void storedNightPricesStayTheSameWhenTheRulesChange() {
        BookingDTO booking = confirm(quote().getTotal());
        List<NightPriceDTO> before = pricingService.findNightPrices(booking.getId());

        setWeekendSurcharge("50");
        entityManager.flush();
        entityManager.clear();

        assertEquals(before, pricingService.findNightPrices(booking.getId()));
    }

    @Test
    void changedPriceMustBeConfirmedAgain() {
        BigDecimal totalSeen = quote().getTotal();
        setWeekendSurcharge("20");
        long bookings = bookingRepository.count();

        PriceChangedException e = assertThrows(PriceChangedException.class, () -> confirm(totalSeen));

        assertEquals(new BigDecimal("1666.00"), e.getNewQuote().getTotal());
        assertEquals(bookings, bookingRepository.count());
        confirm(e.getNewQuote().getTotal());
        assertEquals(bookings + 1, bookingRepository.count());
    }

    @Test
    void missingTotalOrEmptySelectionIsNotBooked() {
        assertThrows(PriceChangedException.class, () -> confirm(null));
        assertThrows(IllegalArgumentException.class, () -> bookingService.confirmBooking(BookingInitiationDTO.builder()
                .hotelId(hotel.getId()).checkinDate(checkin).checkoutDate(checkout)
                .roomSelections(List.of(new RoomSelectionDTO(RoomType.SINGLE, 0))).totalPrice(BigDecimal.ZERO).build(), userId, 0, TestPayments.card()));
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void nothingIsSavedWhenTheLastStepFails() {
        long bookings = bookingRepository.count();
        long payments = paymentRepository.count();
        long nightPrices = bookingNightPriceRepository.count();
        BigDecimal total = quote().getTotal();
        // Set up on the object behind the transaction proxy, which would reject a call without a transaction
        PricingService spy = AopTestUtils.getTargetObject(pricingService);
        doThrow(new IllegalStateException("Test failure")).when(spy).saveNightPrices(any(), any());

        assertThrows(IllegalStateException.class, () -> confirm(total));

        assertEquals(bookings, bookingRepository.count());
        assertEquals(payments, paymentRepository.count());
        assertEquals(nightPrices, bookingNightPriceRepository.count());
    }

    private StayQuoteDTO quote() {
        return pricingService.quote(hotel.getId(), checkin, checkout, selections);
    }

    private BookingDTO confirm(BigDecimal totalSeenByCustomer) {
        return bookingService.confirmBooking(BookingInitiationDTO.builder()
                .hotelId(hotel.getId()).checkinDate(checkin).checkoutDate(checkout)
                .roomSelections(selections).totalPrice(totalSeenByCustomer).build(), userId, 0, TestPayments.card());
    }

    private void setWeekendSurcharge(String percent) {
        pricingSettingsService.saveSettings(hotel.getId(), hotel.getHotelManager().getId(),
                PricingSettingsDTO.builder().weekendSurchargePercent(new BigDecimal(percent)).build());
    }

}
