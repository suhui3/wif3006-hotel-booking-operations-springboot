package edu.sabanciuniv.hotelbookingapp.service;

import edu.sabanciuniv.hotelbookingapp.TestPayments;
import edu.sabanciuniv.hotelbookingapp.model.BookedRoom;
import edu.sabanciuniv.hotelbookingapp.model.Booking;
import edu.sabanciuniv.hotelbookingapp.model.Customer;
import edu.sabanciuniv.hotelbookingapp.model.Hotel;
import edu.sabanciuniv.hotelbookingapp.model.dto.BookingInitiationDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.OccupancyFiguresDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.OccupancyReportDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.PricingSettingsDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.RoomSelectionDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.RoomUnitDTO;
import edu.sabanciuniv.hotelbookingapp.model.enums.BookingStatus;
import edu.sabanciuniv.hotelbookingapp.model.enums.RoomType;
import edu.sabanciuniv.hotelbookingapp.repository.BookingRepository;
import edu.sabanciuniv.hotelbookingapp.repository.CustomerRepository;
import edu.sabanciuniv.hotelbookingapp.repository.HotelRepository;
import edu.sabanciuniv.hotelbookingapp.repository.RoomUnitRepository;
import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Uses the seed hotel with 25 singles at 120, 15 doubles at 250, 8 deluxe rooms at 380 and 3 suites at 750, and
 * January of next year. Each test is rolled back.
 */
@SpringBootTest
@Transactional
class OccupancyReportServiceTest {

    private final YearMonth january = YearMonth.of(LocalDate.now().getYear() + 1, 1);

    @Autowired
    private OccupancyReportService occupancyReportService;
    @Autowired
    private BookingService bookingService;
    @Autowired
    private PricingService pricingService;
    @Autowired
    private PricingSettingsService pricingSettingsService;
    @Autowired
    private OutOfOrderService outOfOrderService;
    @Autowired
    private RoomUnitService roomUnitService;
    @Autowired
    private HotelRepository hotelRepository;
    @Autowired
    private RoomUnitRepository roomUnitRepository;
    @Autowired
    private BookingRepository bookingRepository;
    @Autowired
    private CustomerRepository customerRepository;

    private Hotel hotel;
    private Long managerId;
    private Customer customer;

    @BeforeEach
    void findSeedData() {
        hotel = hotelRepository.findByName("Hotel Adlon Kempinski Berlin").orElseThrow();
        managerId = hotel.getHotelManager().getId();
        customer = customerRepository.findAll().get(0);
    }

    @Test
    void hotelWithoutBookings() {
        OccupancyReportDTO report = report(january);

        assertEquals("Hotel Adlon Kempinski Berlin", report.getHotelName());
        assertEquals(List.of(RoomType.SINGLE, RoomType.DOUBLE, RoomType.DELUXE, RoomType.SUITE),
                report.getRows().stream().map(OccupancyReportDTO.Row::getRoomType).toList());
        assertEquals(51 * 31, report.getHotelFigures().getRoomNightsAvailable());
        assertEquals(new BigDecimal("0.0"), report.getHotelFigures().getOccupancyPercent());
        assertNull(report.getHotelFigures().getAverageDailyRate());
        assertEquals(new BigDecimal("0.00"), report.getHotelFigures().getRevenuePerAvailableRoom());
    }

    @Test
    void bookingOverTwoMonthsIsSplitByNight() {
        // Nights of 30 and 31 January and 1 February
        book(january.atDay(30), january.plusMonths(1).atDay(2), RoomType.SUITE, 2);

        assertFigures(3 * 31, 4, "3000.00", figures(january, RoomType.SUITE));
        assertFigures(3 * january.plusMonths(1).lengthOfMonth(), 2, "1500.00", figures(january.plusMonths(1), RoomType.SUITE));
        assertEquals(0, report(january.plusMonths(2)).getHotelFigures().getRoomNightsSold());
        assertEquals(0, report(january.minusMonths(1)).getHotelFigures().getRoomNightsSold());
    }

    @Test
    void revenueOfTheMonthsAddsUpToThePayment() {
        pricingSettingsService.saveSettings(hotel.getId(), managerId, PricingSettingsDTO.builder()
                .weekendSurchargePercent(new BigDecimal("20")).longStayDiscountPercent(new BigDecimal("10")).build());
        Long bookingId = book(january.atDay(25), january.plusMonths(1).atDay(5), RoomType.SINGLE, 2);

        BigDecimal paid = bookingService.findBookingById(bookingId).getTotalPrice();
        assertEquals(paid, report(january).getHotelFigures().getRoomRevenue()
                .add(report(january.plusMonths(1)).getHotelFigures().getRoomRevenue()));
        // Prices changed later do not change the revenue
        BigDecimal before = report(january).getHotelFigures().getRoomRevenue();
        pricingSettingsService.saveSettings(hotel.getId(), managerId,
                PricingSettingsDTO.builder().weekendSurchargePercent(new BigDecimal("90")).build());
        assertEquals(before, report(january).getHotelFigures().getRoomRevenue());
    }

    @Test
    void hotelFiguresAreTheSumOfTheRoomTypes() {
        book(january.atDay(10), january.atDay(12), RoomType.SINGLE, 5);
        book(january.atDay(11), january.atDay(12), RoomType.SUITE, 1);

        assertFigures(25 * 31, 10, "1200.00", figures(january, RoomType.SINGLE));
        OccupancyFiguresDTO total = report(january).getHotelFigures();
        assertFigures(51 * 31, 11, "1950.00", total);
        assertEquals(new BigDecimal("177.27"), total.getAverageDailyRate());
        assertEquals(0, report(january).getRoomNightsWithoutPrice());
    }

    @Test
    void onlyBookingsThatHoldRoomsCount() {
        for (BookingStatus status : BookingStatus.values()) {
            Long id = book(january.atDay(10), january.atDay(11), RoomType.DOUBLE, 1);
            bookingRepository.findById(id).orElseThrow().setStatus(status);
        }

        // Confirmed, checked in and checked out, without cancelled and no-show
        assertFigures(15 * 31, 3, "750.00", figures(january, RoomType.DOUBLE));
        assertEquals(0, report(january).getRoomNightsWithoutPrice());
    }

    @Test
    void outOfOrderNightsWithinTheMonthAreNotAvailable() {
        Long suiteId = roomUnitService.findUnits(hotel.getId()).stream()
                .filter(unit -> unit.getRoomType() == RoomType.SUITE).map(RoomUnitDTO::getId).findFirst().orElseThrow();
        // 2 nights in January and 4 in February
        outOfOrderService.blockRoom(hotel.getId(), managerId, suiteId, january.atDay(30), january.plusMonths(1).atDay(5), "Paint");

        assertEquals(3 * 31 - 2, figures(january, RoomType.SUITE).getRoomNightsAvailable());
        assertEquals(3 * january.plusMonths(1).lengthOfMonth() - 4, figures(january.plusMonths(1), RoomType.SUITE).getRoomNightsAvailable());
        assertEquals(25 * 31, figures(january, RoomType.SINGLE).getRoomNightsAvailable());
    }

    @Test
    void bookingsWithoutNightPricesAreReported() {
        book(january.atDay(10), january.atDay(11), RoomType.SUITE, 1);
        // Made before night prices were stored
        saveBookingWithoutPrices(january.atDay(10), january.atDay(12), RoomType.SUITE, 1);

        assertFigures(3 * 31, 3, "750.00", figures(january, RoomType.SUITE));
        assertEquals(2, report(january).getRoomNightsWithoutPrice());
    }

    @Test
    void hotelWithoutRoomsHasNothingToDivideBy() {
        roomUnitRepository.deleteAll(roomUnitRepository.findByHotel_Id(hotel.getId()));

        OccupancyReportDTO report = report(january);

        assertEquals(List.of(), report.getRows());
        assertNull(report.getHotelFigures().getOccupancyPercent());
        assertNull(report.getHotelFigures().getRevenuePerAvailableRoom());
    }

    @Test
    void onlyFutureMonthsAreOnTheBooks() {
        assertTrue(report(YearMonth.now().plusMonths(1)).isOnTheBooks());
        assertFalse(report(YearMonth.now()).isOnTheBooks());
        assertFalse(report(YearMonth.now().minusMonths(1)).isOnTheBooks());
    }

    @Test
    void otherHotelsAreNotIncludedAndOtherManagersAreRejected() {
        book(january.atDay(10), january.atDay(11), RoomType.SUITE, 1);
        Hotel sameManager = hotelRepository.findByName("InterContinental Berlin").orElseThrow();
        Long otherManagerId = hotelRepository.findByName("Four Seasons Hotel Istanbul").orElseThrow().getHotelManager().getId();

        assertEquals(0, occupancyReportService.monthlyReport(managerId, sameManager.getId(), january)
                .getHotelFigures().getRoomNightsSold());
        assertThrows(EntityNotFoundException.class,
                () -> occupancyReportService.monthlyReport(otherManagerId, hotel.getId(), january));
    }

    private OccupancyReportDTO report(YearMonth month) {
        return occupancyReportService.monthlyReport(managerId, hotel.getId(), month);
    }

    private OccupancyFiguresDTO figures(YearMonth month, RoomType roomType) {
        return report(month).getRows().stream().filter(row -> row.getRoomType() == roomType)
                .findFirst().orElseThrow().getFigures();
    }

    private void assertFigures(long available, long sold, String revenue, OccupancyFiguresDTO figures) {
        assertEquals(available, figures.getRoomNightsAvailable());
        assertEquals(sold, figures.getRoomNightsSold());
        assertEquals(new BigDecimal(revenue), figures.getRoomRevenue());
    }

    private Long book(LocalDate from, LocalDate to, RoomType roomType, int count) {
        List<RoomSelectionDTO> rooms = List.of(new RoomSelectionDTO(roomType, count));
        return bookingService.confirmBooking(BookingInitiationDTO.builder()
                .hotelId(hotel.getId()).checkinDate(from).checkoutDate(to).roomSelections(rooms)
                .totalPrice(pricingService.quote(hotel.getId(), from, to, rooms).getTotal())
                .build(), customer.getUser().getId(), 0, TestPayments.card()).getId();
    }

    private void saveBookingWithoutPrices(LocalDate from, LocalDate to, RoomType roomType, int count) {
        Booking booking = Booking.builder().hotel(hotel).customer(customer).checkinDate(from).checkoutDate(to).build();
        booking.getBookedRooms().add(BookedRoom.builder().booking(booking).roomType(roomType).count(count).build());
        bookingRepository.save(booking);
    }

}
