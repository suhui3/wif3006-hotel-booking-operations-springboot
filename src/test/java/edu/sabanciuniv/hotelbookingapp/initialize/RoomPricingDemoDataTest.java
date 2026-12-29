package edu.sabanciuniv.hotelbookingapp.initialize;

import edu.sabanciuniv.hotelbookingapp.exception.RoomNeededForBookingsException;
import edu.sabanciuniv.hotelbookingapp.model.Booking;
import edu.sabanciuniv.hotelbookingapp.model.Hotel;
import edu.sabanciuniv.hotelbookingapp.model.dto.NightPriceDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.OccupancyReportDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.RoomUnitDTO;
import edu.sabanciuniv.hotelbookingapp.model.enums.BookingStatus;
import edu.sabanciuniv.hotelbookingapp.model.enums.RoomType;
import edu.sabanciuniv.hotelbookingapp.repository.BookingRepository;
import edu.sabanciuniv.hotelbookingapp.repository.HotelRepository;
import edu.sabanciuniv.hotelbookingapp.service.AvailabilityService;
import edu.sabanciuniv.hotelbookingapp.service.OccupancyReportService;
import edu.sabanciuniv.hotelbookingapp.service.OutOfOrderService;
import edu.sabanciuniv.hotelbookingapp.service.PricingService;
import edu.sabanciuniv.hotelbookingapp.service.RoomUnitService;
import edu.sabanciuniv.hotelbookingapp.service.UpgradeService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Checks that the demo data still shows what the README promises.
 */
@SpringBootTest
@Transactional
class RoomPricingDemoDataTest {

    private final YearMonth lastMonth = YearMonth.now().minusMonths(1);
    private final YearMonth nextMonth = YearMonth.now().plusMonths(1);

    @Autowired
    private AvailabilityService availabilityService;
    @Autowired
    private UpgradeService upgradeService;
    @Autowired
    private OutOfOrderService outOfOrderService;
    @Autowired
    private RoomUnitService roomUnitService;
    @Autowired
    private PricingService pricingService;
    @Autowired
    private OccupancyReportService occupancyReportService;
    @Autowired
    private HotelRepository hotelRepository;
    @Autowired
    private BookingRepository bookingRepository;

    private Hotel hotel;

    @BeforeEach
    void findDemoHotel() {
        hotel = hotelRepository.findByName(RoomPricingDemoData.HOTEL_NAME).orElseThrow();
    }

    @Test
    void singleRoomsAreSoldOutAndDoubleIsTheUpgrade() {
        LocalDate checkin = nextMonth.atDay(10);
        LocalDate checkout = nextMonth.atDay(13);

        assertEquals(0, availabilityService.availableForStay(hotel.getId(), RoomType.SINGLE, checkin, checkout));
        assertEquals(2, availabilityService.availableForStay(hotel.getId(), RoomType.DOUBLE, checkin, checkout));
        assertEquals(RoomType.DOUBLE, upgradeService.suggest(hotel.getId(), RoomType.SINGLE, 2, checkin, checkout)
                .orElseThrow().getUpgradeType());
        assertEquals(Optional.empty(), upgradeService.suggest(hotel.getId(), RoomType.SINGLE, 3, checkin, checkout));
    }

    @Test
    void deluxeRoomsCannotBeBlockedWhileBothAreBooked() {
        Long unitId = roomUnitService.findUnits(hotel.getId()).stream()
                .filter(unit -> unit.getRoomNumber().equals("301")).map(RoomUnitDTO::getId).findFirst().orElseThrow();

        assertThrows(RoomNeededForBookingsException.class, () -> outOfOrderService.blockRoom(hotel.getId(),
                hotel.getHotelManager().getId(), unitId, nextMonth.atDay(16), nextMonth.atDay(18), "Paint"));
    }

    @Test
    void reportsOfBothMonthsHaveFigures() {
        OccupancyReportDTO past = report(lastMonth);
        assertEquals(40 + 30 + 10 + 3, past.getHotelFigures().getRoomNightsSold());
        assertEquals(11L * lastMonth.lengthOfMonth(), past.getHotelFigures().getRoomNightsAvailable());

        OccupancyReportDTO future = report(nextMonth);
        assertEquals(9 + 5 + 2 + 4 + 7, future.getHotelFigures().getRoomNightsSold());
        assertEquals(11L * nextMonth.lengthOfMonth() - 4, future.getHotelFigures().getRoomNightsAvailable());
        assertTrue(future.isOnTheBooks());
        assertEquals(0, past.getRoomNightsWithoutPrice() + future.getRoomNightsWithoutPrice());
    }

    @Test
    void everyBookingIsPaidAndHasASensibleStatus() {
        List<Booking> bookings = bookingRepository.findBookingsByHotelId(hotel.getId());

        assertEquals(9, bookings.size());
        for (Booking booking : bookings) {
            assertEquals(0, booking.getPayment().getTotalPrice().compareTo(pricingService.findNightPrices(booking.getId())
                    .stream().map(NightPriceDTO::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add)));
            assertEquals(booking.getCheckoutDate().isAfter(LocalDate.now()) ? BookingStatus.CONFIRMED : BookingStatus.CHECKED_OUT,
                    booking.getStatus());
            assertEquals(booking.getStatus() == BookingStatus.CHECKED_OUT, booking.getCheckedInAt() != null);
            assertEquals(booking.getStatus() == BookingStatus.CHECKED_OUT, booking.getCheckedOutAt() != null);
        }
    }

    private OccupancyReportDTO report(YearMonth month) {
        return occupancyReportService.monthlyReport(hotel.getHotelManager().getId(), hotel.getId(), month);
    }

}
