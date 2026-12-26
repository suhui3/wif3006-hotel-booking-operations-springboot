package edu.sabanciuniv.hotelbookingapp.service;

import edu.sabanciuniv.hotelbookingapp.model.BookedRoom;
import edu.sabanciuniv.hotelbookingapp.model.Booking;
import edu.sabanciuniv.hotelbookingapp.model.Hotel;
import edu.sabanciuniv.hotelbookingapp.model.dto.PricingSettingsDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.RoomUnitDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.UpgradeSuggestionDTO;
import edu.sabanciuniv.hotelbookingapp.model.enums.RoomType;
import edu.sabanciuniv.hotelbookingapp.repository.BookingRepository;
import edu.sabanciuniv.hotelbookingapp.repository.CustomerRepository;
import edu.sabanciuniv.hotelbookingapp.repository.HotelRepository;
import edu.sabanciuniv.hotelbookingapp.repository.RoomRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Uses the seed hotel with 25 singles at 120, 15 doubles at 250, 8 deluxe rooms at 380 and 3 suites at 750.
 * Each test is rolled back.
 */
@SpringBootTest
@Transactional
class UpgradeServiceTest {

    // Thursday to Sunday, with 2 weekend nights
    private final LocalDate checkin = LocalDate.now().plusDays(60).with(TemporalAdjusters.next(DayOfWeek.THURSDAY));
    private final LocalDate checkout = checkin.plusDays(3);

    @Autowired
    private UpgradeService upgradeService;
    @Autowired
    private PricingSettingsService pricingSettingsService;
    @Autowired
    private OutOfOrderService outOfOrderService;
    @Autowired
    private RoomUnitService roomUnitService;
    @Autowired
    private HotelRepository hotelRepository;
    @Autowired
    private RoomRepository roomRepository;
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
    void soldOutSingleIsUpgradedToDouble() {
        book(RoomType.SINGLE, 25, checkin, checkout);

        UpgradeSuggestionDTO suggestion = suggest(RoomType.SINGLE, 1).orElseThrow();

        assertEquals(RoomType.SINGLE, suggestion.getRequestedType());
        assertEquals(RoomType.DOUBLE, suggestion.getUpgradeType());
        assertEquals(new BigDecimal("360.00"), suggestion.getRequestedPrice());
        assertEquals(new BigDecimal("750.00"), suggestion.getUpgradePrice());
        assertEquals(new BigDecimal("390.00"), suggestion.getPriceDifference());
    }

    @Test
    void pricesUseThePricingRulesAndTheQuantity() {
        pricingSettingsService.saveSettings(hotel.getId(), hotel.getHotelManager().getId(),
                PricingSettingsDTO.builder().weekendSurchargePercent(new BigDecimal("20")).build());
        book(RoomType.SINGLE, 25, checkin, checkout);

        UpgradeSuggestionDTO suggestion = suggest(RoomType.SINGLE, 2).orElseThrow();

        assertEquals(2, suggestion.getQuantity());
        assertEquals(new BigDecimal("816.00"), suggestion.getRequestedPrice());
        assertEquals(new BigDecimal("1700.00"), suggestion.getUpgradePrice());
        assertEquals(new BigDecimal("884.00"), suggestion.getPriceDifference());
        assertEquals(3, suggestion.getUpgradeNightPrices().size());
        assertEquals(new BigDecimal("500.00"), suggestion.getUpgradeNightPrices().get(0).getAmount());
    }

    @Test
    void soldOutHigherTypeIsSkipped() {
        book(RoomType.SINGLE, 25, checkin, checkout);
        // The doubles are sold out on the last night only
        book(RoomType.DOUBLE, 15, checkout.minusDays(1), checkout);

        assertEquals(RoomType.DELUXE, suggest(RoomType.SINGLE, 1).orElseThrow().getUpgradeType());
    }

    @Test
    void higherTypeWithTooFewRoomsIsSkipped() {
        book(RoomType.SINGLE, 25, checkin, checkout);
        book(RoomType.DOUBLE, 14, checkin, checkout);

        assertEquals(RoomType.DOUBLE, suggest(RoomType.SINGLE, 1).orElseThrow().getUpgradeType());
        assertEquals(RoomType.DELUXE, suggest(RoomType.SINGLE, 2).orElseThrow().getUpgradeType());
    }

    @Test
    void outOfOrderRoomsAreNotOffered() {
        book(RoomType.DELUXE, 8, checkin, checkout);
        book(RoomType.SUITE, 2, checkin, checkout);
        assertEquals(RoomType.SUITE, suggest(RoomType.DELUXE, 1).orElseThrow().getUpgradeType());

        Long suiteId = roomUnitService.findUnits(hotel.getId()).stream()
                .filter(unit -> unit.getRoomType() == RoomType.SUITE).map(RoomUnitDTO::getId).findFirst().orElseThrow();
        outOfOrderService.blockRoom(hotel.getId(), hotel.getHotelManager().getId(), suiteId,
                checkin.plusDays(1), checkin.plusDays(2), "Water leak");

        assertEquals(Optional.empty(), suggest(RoomType.DELUXE, 1));
    }

    @Test
    void noUpgradeWhenNoHigherTypeHasEnoughRooms() {
        book(RoomType.SUITE, 3, checkin, checkout);
        book(RoomType.DELUXE, 8, checkin, checkout);

        // Suite is the highest type
        assertEquals(Optional.empty(), suggest(RoomType.SUITE, 1));
        assertEquals(Optional.empty(), suggest(RoomType.DELUXE, 1));
        // A cheaper, lower type is never offered, and no type has 1000 rooms
        book(RoomType.SINGLE, 25, checkin, checkout);
        assertEquals(Optional.empty(), suggest(RoomType.SINGLE, 1000));
    }

    @Test
    void typeWithoutAPriceIsNotOffered() {
        book(RoomType.SINGLE, 25, checkin, checkout);
        roomRepository.findByHotel_IdAndRoomType(hotel.getId(), RoomType.DOUBLE).orElseThrow().setPricePerNight(0);

        assertEquals(RoomType.DELUXE, suggest(RoomType.SINGLE, 1).orElseThrow().getUpgradeType());
    }

    @Test
    void cheaperUpgradeHasANegativeDifference() {
        book(RoomType.SINGLE, 25, checkin, checkout);
        roomRepository.findByHotel_IdAndRoomType(hotel.getId(), RoomType.DOUBLE).orElseThrow().setPricePerNight(100);

        assertEquals(new BigDecimal("-60.00"), suggest(RoomType.SINGLE, 1).orElseThrow().getPriceDifference());
    }

    @Test
    void invalidRequestIsRejected() {
        book(RoomType.SINGLE, 24, checkin, checkout);
        // One single is still free
        assertThrows(IllegalArgumentException.class, () -> suggest(RoomType.SINGLE, 2));

        book(RoomType.SINGLE, 1, checkin, checkout);
        assertThrows(IllegalArgumentException.class, () -> suggest(RoomType.SINGLE, 0));
        assertThrows(IllegalArgumentException.class,
                () -> upgradeService.suggest(hotel.getId(), RoomType.SINGLE, 1, checkin, checkin));
        assertThrows(IllegalArgumentException.class,
                () -> upgradeService.suggest(-1L, RoomType.SINGLE, 1, checkin, checkout));
    }

    private Optional<UpgradeSuggestionDTO> suggest(RoomType roomType, int quantity) {
        return upgradeService.suggest(hotel.getId(), roomType, quantity, checkin, checkout);
    }

    private void book(RoomType roomType, int count, LocalDate from, LocalDate to) {
        Booking booking = Booking.builder().hotel(hotel).customer(customerRepository.findAll().get(0))
                .checkinDate(from).checkoutDate(to).build();
        booking.getBookedRooms().add(BookedRoom.builder().booking(booking).roomType(roomType).count(count).build());
        bookingRepository.save(booking);
    }

}
