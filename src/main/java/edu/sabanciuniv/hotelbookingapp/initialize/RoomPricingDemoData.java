package edu.sabanciuniv.hotelbookingapp.initialize;

import edu.sabanciuniv.hotelbookingapp.model.Address;
import edu.sabanciuniv.hotelbookingapp.model.BookedRoom;
import edu.sabanciuniv.hotelbookingapp.model.Booking;
import edu.sabanciuniv.hotelbookingapp.model.Customer;
import edu.sabanciuniv.hotelbookingapp.model.Hotel;
import edu.sabanciuniv.hotelbookingapp.model.HotelManager;
import edu.sabanciuniv.hotelbookingapp.model.Room;
import edu.sabanciuniv.hotelbookingapp.model.dto.BookingInitiationDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.PeakSeasonDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.PricingSettingsDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.RoomSelectionDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.RoomUnitDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.StayQuoteDTO;
import edu.sabanciuniv.hotelbookingapp.model.enums.BookingStatus;
import edu.sabanciuniv.hotelbookingapp.model.enums.BookingStatusTrigger;
import edu.sabanciuniv.hotelbookingapp.model.enums.RoomType;
import edu.sabanciuniv.hotelbookingapp.repository.AddressRepository;
import edu.sabanciuniv.hotelbookingapp.repository.BookingRepository;
import edu.sabanciuniv.hotelbookingapp.repository.HotelRepository;
import edu.sabanciuniv.hotelbookingapp.service.OutOfOrderService;
import edu.sabanciuniv.hotelbookingapp.service.PaymentService;
import edu.sabanciuniv.hotelbookingapp.service.PricingService;
import edu.sabanciuniv.hotelbookingapp.service.PricingSettingsService;
import edu.sabanciuniv.hotelbookingapp.service.RoomUnitService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;

/**
 * Demo data for Module 2 (UC-06 to UC-10): one small hotel, so that a room type sells out with a few bookings.
 * TestDataInitializer calls it once, in its transaction. All dates are in the month before or after the month
 * in which the database was created.
 */
@Component
@RequiredArgsConstructor
public class RoomPricingDemoData {

    public static final String HOTEL_NAME = "Camel Boutique Hotel Berlin";

    private static final Map<RoomType, Integer> ROOM_COUNTS = Map.of(
            RoomType.SINGLE, 4, RoomType.DOUBLE, 4, RoomType.DELUXE, 2, RoomType.SUITE, 1);
    private static final Map<RoomType, Integer> PRICES = Map.of(
            RoomType.SINGLE, 100, RoomType.DOUBLE, 160, RoomType.DELUXE, 240, RoomType.SUITE, 400);

    private final AddressRepository addressRepository;
    private final HotelRepository hotelRepository;
    private final BookingRepository bookingRepository;
    private final RoomUnitService roomUnitService;
    private final PricingSettingsService pricingSettingsService;
    private final PricingService pricingService;
    private final OutOfOrderService outOfOrderService;
    private final PaymentService paymentService;

    void create(HotelManager manager, Customer customer) {
        YearMonth lastMonth = YearMonth.now().minusMonths(1);
        YearMonth nextMonth = YearMonth.now().plusMonths(1);
        Hotel hotel = createHotel(manager);

        // Before the bookings, because their prices use these rules
        pricingSettingsService.saveSettings(hotel.getId(), manager.getId(), PricingSettingsDTO.builder()
                .weekendSurchargePercent(new BigDecimal("20"))
                .longStayDiscountPercent(new BigDecimal("10"))
                .peakSeasons(List.of(PeakSeasonDTO.builder().name("Festival week").startDate(nextMonth.atDay(18))
                        .endDate(nextMonth.atDay(24)).increasePercent(new BigDecimal("30")).build()))
                .build());

        // Last month, for the occupancy report
        book(hotel, customer, RoomType.SINGLE, 4, lastMonth.atDay(2), lastMonth.atDay(12), BookingStatus.CHECKED_OUT);
        book(hotel, customer, RoomType.DOUBLE, 3, lastMonth.atDay(5), lastMonth.atDay(15), BookingStatus.CHECKED_OUT);
        book(hotel, customer, RoomType.DELUXE, 2, lastMonth.atDay(14), lastMonth.atDay(19), BookingStatus.CHECKED_OUT);
        book(hotel, customer, RoomType.SUITE, 1, lastMonth.atDay(20), lastMonth.atDay(23), BookingStatus.CHECKED_OUT);

        // Next month: single rooms are sold out from the 10th to the 13th, and 2 double rooms are left
        book(hotel, customer, RoomType.SINGLE, 3, nextMonth.atDay(10), nextMonth.atDay(13), BookingStatus.CONFIRMED);
        book(hotel, customer, RoomType.SINGLE, 1, nextMonth.atDay(9), nextMonth.atDay(14), BookingStatus.CONFIRMED);
        book(hotel, customer, RoomType.DOUBLE, 1, nextMonth.atDay(10), nextMonth.atDay(12), BookingStatus.CONFIRMED);
        outOfOrderService.blockRoom(hotel.getId(), manager.getId(), findFirstUnitId(hotel.getId(), RoomType.DOUBLE),
                nextMonth.atDay(9), nextMonth.atDay(13), "Water leak");
        // Both deluxe rooms are booked, so neither can be blocked on these nights
        book(hotel, customer, RoomType.DELUXE, 2, nextMonth.atDay(16), nextMonth.atDay(18), BookingStatus.CONFIRMED);
        // Peak season, a weekend and the long-stay discount in one booking
        book(hotel, customer, RoomType.SUITE, 1, nextMonth.atDay(20), nextMonth.atDay(27), BookingStatus.CONFIRMED);
    }

    private Hotel createHotel(HotelManager manager) {
        Address address = addressRepository.save(Address.builder().addressLine("Rosenthaler Str. 40, Mitte, 10178")
                .city("Berlin").country("Germany").build());
        Hotel hotel = Hotel.builder().name(HOTEL_NAME).address(address).hotelManager(manager).build();
        for (RoomType roomType : RoomType.values()) {
            hotel.getRooms().add(Room.builder().roomType(roomType).pricePerNight(PRICES.get(roomType))
                    .roomCount(ROOM_COUNTS.get(roomType)).hotel(hotel).build());
        }
        hotelRepository.save(hotel);
        roomUnitService.createInitialUnits(hotel.getId(), ROOM_COUNTS);
        return hotel;
    }

    // Not BookingService.confirmBooking, because it rejects check-in dates in the past
    private void book(Hotel hotel, Customer customer, RoomType roomType, int count, LocalDate checkinDate, LocalDate checkoutDate,
                      BookingStatus status) {
        StayQuoteDTO quote = pricingService.quote(hotel.getId(), checkinDate, checkoutDate,
                List.of(new RoomSelectionDTO(roomType, count)));

        Booking booking = Booking.builder().hotel(hotel).customer(customer)
                .checkinDate(checkinDate).checkoutDate(checkoutDate).status(status).build();
        if (status == BookingStatus.CHECKED_OUT) {
            booking.setCheckedInAt(checkinDate.atTime(15, 0));
            booking.setCheckedOutAt(checkoutDate.atTime(11, 0));
            booking.setStatusChangedAt(booking.getCheckedOutAt());
            booking.setLastStatusTrigger(BookingStatusTrigger.STAFF);
        }
        booking.getBookedRooms().add(BookedRoom.builder().booking(booking).roomType(roomType).count(count).build());
        bookingRepository.save(booking);
        booking.setPayment(paymentService.savePayment(
                BookingInitiationDTO.builder().totalPrice(quote.getTotal()).build(), booking));
        pricingService.saveNightPrices(booking.getId(), quote);
    }

    private Long findFirstUnitId(Long hotelId, RoomType roomType) {
        return roomUnitService.findUnits(hotelId).stream()
                .filter(unit -> unit.getRoomType() == roomType)
                .map(RoomUnitDTO::getId)
                .findFirst()
                .orElseThrow();
    }

}
