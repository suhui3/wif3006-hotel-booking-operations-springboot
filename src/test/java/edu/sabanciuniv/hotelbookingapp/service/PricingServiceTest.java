package edu.sabanciuniv.hotelbookingapp.service;

import edu.sabanciuniv.hotelbookingapp.exception.InvalidPricingException;
import edu.sabanciuniv.hotelbookingapp.model.Hotel;
import edu.sabanciuniv.hotelbookingapp.model.dto.PeakSeasonDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.PricingSettingsDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.RoomSelectionDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.StayQuoteDTO;
import edu.sabanciuniv.hotelbookingapp.model.enums.RoomType;
import edu.sabanciuniv.hotelbookingapp.repository.HotelRepository;
import edu.sabanciuniv.hotelbookingapp.repository.PeakSeasonRepository;
import edu.sabanciuniv.hotelbookingapp.repository.PricingPolicyRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Uses the seed hotel with single rooms at 120 and double rooms at 250. Each test is rolled back.
 */
@SpringBootTest
@Transactional
class PricingServiceTest {

    // Friday 1 to Monday 4 January
    private final LocalDate checkin = LocalDate.of(2027, 1, 1);
    private final LocalDate checkout = LocalDate.of(2027, 1, 4);

    @Autowired
    private PricingService pricingService;
    @Autowired
    private PricingSettingsService pricingSettingsService;
    @Autowired
    private HotelRepository hotelRepository;
    @Autowired
    private PricingPolicyRepository pricingPolicyRepository;
    @Autowired
    private PeakSeasonRepository peakSeasonRepository;
    @Autowired
    private EntityManager entityManager;

    private Long hotelId;
    private Long managerId;
    // The demo data has pricing rules for another hotel
    private long seedPolicies;
    private long seedSeasons;

    @BeforeEach
    void findSeedHotel() {
        Hotel hotel = hotelRepository.findByName("Hotel Adlon Kempinski Berlin").orElseThrow();
        hotelId = hotel.getId();
        managerId = hotel.getHotelManager().getId();
        seedPolicies = pricingPolicyRepository.count();
        seedSeasons = peakSeasonRepository.count();
    }

    @Test
    void hotelWithoutRulesChargesTheBasePrice() {
        assertEquals(new BigDecimal("360.00"), quote(new RoomSelectionDTO(RoomType.SINGLE, 1)).getTotal());
    }

    @Test
    void savedRulesArePartOfTheQuote() {
        save(exampleSettings());

        assertEquals(new BigDecimal("530.40"), quote(new RoomSelectionDTO(RoomType.SINGLE, 1)).getTotal());
        assertEquals(new BigDecimal("799.20"), pricingService.quote(hotelId, LocalDate.of(2027, 1, 11), LocalDate.of(2027, 1, 18),
                List.of(new RoomSelectionDTO(RoomType.SINGLE, 1))).getTotal());
    }

    @Test
    void quoteAddsUpAllRoomTypes() {
        save(exampleSettings());

        // 2 singles, sent as two selections, and 1 double at (390 + 390 + 325)
        StayQuoteDTO quote = quote(new RoomSelectionDTO(RoomType.DOUBLE, 1), new RoomSelectionDTO(RoomType.SINGLE, 1),
                new RoomSelectionDTO(RoomType.SUITE, 0), new RoomSelectionDTO(RoomType.SINGLE, 1));

        assertEquals(6, quote.getLines().size());
        assertEquals(RoomType.SINGLE, quote.getLines().get(0).getRoomType());
        assertEquals(2, quote.getLines().get(0).getQuantity());
        assertEquals(new BigDecimal("374.40"), quote.getLines().get(0).getAmount());
        assertEquals(new BigDecimal("2165.80"), quote.getTotal());
    }

    @Test
    void quoteRejectsWhatItCannotPrice() {
        assertThrows(IllegalArgumentException.class, () -> quote(new RoomSelectionDTO(RoomType.SINGLE, -1)));
        assertThrows(IllegalArgumentException.class, () -> pricingService.quote(hotelId, checkin, checkin, List.of()));

        Long hotelWithoutSuites = hotelRepository.findByName("InterContinental Berlin").orElseThrow().getId();
        assertThrows(IllegalArgumentException.class, () -> pricingService.quote(hotelWithoutSuites, checkin, checkout,
                List.of(new RoomSelectionDTO(RoomType.SUITE, 1))));
    }

    @Test
    void savingAgainReplacesTheRules() {
        save(exampleSettings());
        save(PricingSettingsDTO.builder().weekendSurchargePercent(new BigDecimal("15"))
                .peakSeasons(List.of(season("Summer", "2027-07-01", "2027-08-31"), season("Easter", "2027-03-26", "2027-03-29"))).build());

        PricingSettingsDTO saved = pricingSettingsService.findSettings(hotelId);
        assertEquals(0, saved.getWeekendSurchargePercent().compareTo(new BigDecimal("15")));
        assertEquals(0, saved.getLongStayDiscountPercent().signum());
        assertEquals(List.of("Easter", "Summer"), saved.getPeakSeasons().stream().map(PeakSeasonDTO::getName).toList());
        assertEquals(1, pricingPolicyRepository.count() - seedPolicies);
        assertEquals(2, peakSeasonRepository.count() - seedSeasons);
    }

    @Test
    void invalidRulesSaveNothing() {
        save(exampleSettings());

        PricingSettingsDTO overlapping = PricingSettingsDTO.builder().weekendSurchargePercent(new BigDecimal("50"))
                .peakSeasons(List.of(season("A", "2027-07-01", "2027-07-10"), season("B", "2027-07-10", "2027-07-20"))).build();
        InvalidPricingException e = assertThrows(InvalidPricingException.class, () -> save(overlapping));

        assertTrue(e.getFieldErrors().containsKey("peakSeasons[1].startDate"));
        assertEquals(new BigDecimal("530.40"), quote(new RoomSelectionDTO(RoomType.SINGLE, 1)).getTotal());
    }

    @Test
    void onlyTheHotelsManagerCanSaveRules() {
        Long otherManagerId = hotelRepository.findByName("Four Seasons Hotel Istanbul").orElseThrow().getHotelManager().getId();

        assertThrows(EntityNotFoundException.class, () -> pricingSettingsService.saveSettings(hotelId, otherManagerId, exampleSettings()));
        assertEquals(0, pricingPolicyRepository.count() - seedPolicies);
    }

    @Test
    void rulesOfOneHotelDoNotChangeAnother() {
        save(exampleSettings());
        Long otherHotelId = hotelRepository.findByName("The Ritz-Carlton Berlin").orElseThrow().getId();

        assertEquals(new BigDecimal("900.00"), pricingService.quote(otherHotelId, checkin, checkout,
                List.of(new RoomSelectionDTO(RoomType.SINGLE, 1))).getTotal());
    }

    @Test
    void deletingAHotelDeletesItsRules() {
        save(exampleSettings());
        entityManager.flush();
        entityManager.clear();

        hotelRepository.deleteById(hotelId);
        hotelRepository.flush();

        assertEquals(0, pricingPolicyRepository.count() - seedPolicies);
        assertEquals(0, peakSeasonRepository.count() - seedSeasons);
    }

    private StayQuoteDTO quote(RoomSelectionDTO... selections) {
        return pricingService.quote(hotelId, checkin, checkout, List.of(selections));
    }

    // Writes to the database and forgets the loaded objects, so that the test reads what was really saved
    private void save(PricingSettingsDTO settings) {
        pricingSettingsService.saveSettings(hotelId, managerId, settings);
        entityManager.flush();
        entityManager.clear();
    }

    private PricingSettingsDTO exampleSettings() {
        return PricingSettingsDTO.builder()
                .weekendSurchargePercent(new BigDecimal("20"))
                .longStayDiscountPercent(new BigDecimal("10"))
                .peakSeasons(List.of(season("Christmas", "2026-12-20", "2027-01-03")))
                .build();
    }

    private PeakSeasonDTO season(String name, String start, String end) {
        return new PeakSeasonDTO(name, LocalDate.parse(start), LocalDate.parse(end), new BigDecimal("30"));
    }

}
