package edu.sabanciuniv.hotelbookingapp.service;

import edu.sabanciuniv.hotelbookingapp.exception.RoomNeededForBookingsException;
import edu.sabanciuniv.hotelbookingapp.exception.RoomsUnavailableException;
import edu.sabanciuniv.hotelbookingapp.model.BookedRoom;
import edu.sabanciuniv.hotelbookingapp.model.Booking;
import edu.sabanciuniv.hotelbookingapp.model.Hotel;
import edu.sabanciuniv.hotelbookingapp.model.OutOfOrderBlock;
import edu.sabanciuniv.hotelbookingapp.model.RoomAssignment;
import edu.sabanciuniv.hotelbookingapp.model.dto.BookingSummaryDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.OutOfOrderBlockDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.RoomSelectionDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.RoomUnitDTO;
import edu.sabanciuniv.hotelbookingapp.model.enums.BookingStatus;
import edu.sabanciuniv.hotelbookingapp.model.enums.RoomType;
import edu.sabanciuniv.hotelbookingapp.repository.BookingRepository;
import edu.sabanciuniv.hotelbookingapp.repository.CustomerRepository;
import edu.sabanciuniv.hotelbookingapp.repository.HotelRepository;
import edu.sabanciuniv.hotelbookingapp.repository.OutOfOrderBlockRepository;
import edu.sabanciuniv.hotelbookingapp.repository.RoomAssignmentRepository;
import edu.sabanciuniv.hotelbookingapp.repository.RoomUnitRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Uses the seed hotel with suites 401, 402 and 403. Each test is rolled back.
 */
@SpringBootTest
@Transactional
class OutOfOrderServiceTest {

    private final LocalDate today = LocalDate.now();
    private final LocalDate start = today.plusDays(30);

    @Autowired
    private OutOfOrderService outOfOrderService;
    @Autowired
    private AvailabilityService availabilityService;
    @Autowired
    private RoomUnitService roomUnitService;
    @Autowired
    private HotelRepository hotelRepository;
    @Autowired
    private RoomUnitRepository roomUnitRepository;
    @Autowired
    private RoomAssignmentRepository roomAssignmentRepository;
    @Autowired
    private OutOfOrderBlockRepository outOfOrderBlockRepository;
    @Autowired
    private BookingRepository bookingRepository;
    @Autowired
    private CustomerRepository customerRepository;
    @Autowired
    private EntityManager entityManager;

    private Hotel hotel;
    private Long managerId;
    private long seedBlocks;

    @BeforeEach
    void findSeedHotel() {
        hotel = hotelRepository.findByName("Hotel Adlon Kempinski Berlin").orElseThrow();
        managerId = hotel.getHotelManager().getId();
        seedBlocks = outOfOrderBlockRepository.count();
    }

    @Test
    void blockedRoomIsNotAvailableUntilItIsBackInService() {
        block("401", start, start.plusDays(2));

        assertEquals(3, freeSuites(start.minusDays(1)));
        assertEquals(2, freeSuites(start));
        assertEquals(2, freeSuites(start.plusDays(1)));
        assertEquals(3, freeSuites(start.plusDays(2)));
        // Other room types and the manager's monthly table
        assertEquals(25, availabilityService.availableUnits(hotel.getId(), RoomType.SINGLE, start));
        assertEquals(2, availabilityService.monthlyAvailability(hotel.getId(), managerId, YearMonth.from(start))
                .getRows().get(3).getFreeRooms().get(start.getDayOfMonth() - 1));
    }

    @Test
    void lastFreeRoomCanBeBlockedAndThenCannotBeBooked() {
        book(start, start.plusDays(2), 2, BookingStatus.CONFIRMED);

        block("403", start, start.plusDays(2));

        assertEquals(0, freeSuites(start));
        assertThrows(RoomsUnavailableException.class, () -> availabilityService.requireAvailable(
                hotel.getId(), start, start.plusDays(1), List.of(new RoomSelectionDTO(RoomType.SUITE, 1))));
    }

    @Test
    void roomThatBookingsNeedIsRejectedWithTheAffectedBookings() {
        book(start, start.plusDays(2), 2, BookingStatus.CONFIRMED);
        Booking first = book(start.plusDays(4), start.plusDays(6), 2, BookingStatus.CHECKED_IN);
        Booking second = book(start.plusDays(5), start.plusDays(7), 1, BookingStatus.CONFIRMED);
        book(start.plusDays(5), start.plusDays(6), 1, BookingStatus.CANCELLED);

        // Only the night of day 5 is full: 2 + 1 suites
        RoomNeededForBookingsException e = assertThrows(RoomNeededForBookingsException.class,
                () -> block("401", start, start.plusDays(10)));

        assertEquals(List.of(first.getId(), second.getId()),
                e.getAffectedBookings().stream().map(BookingSummaryDTO::getBookingId).toList());
        assertEquals("Room 401 cannot be blocked. No Suite room is free on 1 of these nights, the first is "
                + start.plusDays(5) + ".", e.getMessage());
        assertEquals(0, newBlocks());
    }

    @Test
    void otherBlocksCountInTheCheck() {
        Booking booking = book(start, start.plusDays(1), 1, BookingStatus.CONFIRMED);
        block("401", start, start.plusDays(1));
        block("402", start, start.plusDays(1));

        RoomNeededForBookingsException e = assertThrows(RoomNeededForBookingsException.class,
                () -> block("403", start, start.plusDays(1)));
        assertEquals(booking.getId(), e.getAffectedBookings().get(0).getBookingId());
    }

    @Test
    void sameRoomCannotBeBlockedTwiceOnANight() {
        block("401", start, start.plusDays(3));

        assertThrows(IllegalArgumentException.class, () -> block("401", start.plusDays(2), start.plusDays(5)));
        block("401", start.plusDays(3), start.plusDays(5));
        assertEquals(2, newBlocks());
    }

    @Test
    void roomWithACheckedInGuestIsRejectedUntilCheckOut() {
        Booking booking = book(today, today.plusDays(2), 1, BookingStatus.CHECKED_IN);
        roomAssignmentRepository.save(RoomAssignment.builder().booking(booking)
                .roomUnit(roomUnitRepository.findById(unitId("401")).orElseThrow()).build());

        // Two suites are free, so only the guest is in the way
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> block("401", today, today.plusDays(1)));
        assertEquals("Room 401 cannot be blocked. A guest is checked in to this room.", e.getMessage());
        assertEquals(0, newBlocks());
        // The other suites have no guest
        block("402", today, today.plusDays(1));

        booking.setStatus(BookingStatus.CHECKED_OUT);
        bookingRepository.flush();
        block("401", today, today.plusDays(1));
        assertEquals(2, newBlocks());
    }

    @Test
    void removingALaterBlockDeletesIt() {
        OutOfOrderBlockDTO later = block("401", start, start.plusDays(3));
        OutOfOrderBlockDTO fromToday = block("402", today, today.plusDays(3));

        remove(later.getId());
        remove(fromToday.getId());

        assertEquals(0, newBlocks());
        assertEquals(3, freeSuites(start));
        assertEquals(3, freeSuites(today));
    }

    @Test
    void removingAStartedBlockEndsItTodayAndKeepsItsPastNights() {
        OutOfOrderBlock started = saveBlock("401", today.minusDays(2), today.plusDays(5));

        remove(started.getId());

        assertEquals(3, freeSuites(today));
        assertEquals(2, freeSuites(today.minusDays(1)));
        assertEquals(List.of(), outOfOrderService.findCurrentAndLaterBlocks(hotel.getId(), managerId));
        // Once ended, it cannot be removed again
        assertThrows(IllegalArgumentException.class, () -> remove(started.getId()));
        assertEquals(1, newBlocks());
    }

    @Test
    void listShowsBlocksThatHaveNotEndedEarliestFirst() {
        saveBlock("401", today.minusDays(9), today);
        OutOfOrderBlockDTO later = block("401", start, start.plusDays(1));
        OutOfOrderBlock current = saveBlock("402", today.minusDays(1), today.plusDays(1));

        assertEquals(List.of(current.getId(), later.getId()), outOfOrderService.findCurrentAndLaterBlocks(hotel.getId(), managerId)
                .stream().map(OutOfOrderBlockDTO::getId).toList());
    }

    @Test
    void blockedUnitIdsAreTheRoomsBlockedInTheRange() {
        block("401", start, start.plusDays(2));
        block("101", start.plusDays(1), start.plusDays(3));

        assertEquals(Set.of(unitId("401")), outOfOrderService.blockedUnitIds(hotel.getId(), start, start.plusDays(1)));
        assertEquals(Set.of(unitId("101")), outOfOrderService.blockedUnitIds(hotel.getId(), start.plusDays(2), start.plusDays(3)));
        assertEquals(Set.of(unitId("401"), unitId("101")), outOfOrderService.blockedUnitIds(hotel.getId(), start, start.plusDays(9)));
    }

    @Test
    void anotherHotelOrManagerIsRejected() {
        OutOfOrderBlockDTO block = block("401", start, start.plusDays(1));
        Hotel other = hotelRepository.findByName("Four Seasons Hotel Istanbul").orElseThrow();
        Long otherManagerId = other.getHotelManager().getId();

        assertThrows(EntityNotFoundException.class, () -> outOfOrderService.blockRoom(
                hotel.getId(), otherManagerId, unitId("402"), start, start.plusDays(1), "Paint"));
        assertThrows(EntityNotFoundException.class, () -> outOfOrderService.removeBlock(hotel.getId(), otherManagerId, block.getId()));
        assertThrows(EntityNotFoundException.class, () -> outOfOrderService.findCurrentAndLaterBlocks(hotel.getId(), otherManagerId));
        // A manager cannot reach another hotel's room or block through their own hotel
        assertThrows(IllegalArgumentException.class, () -> outOfOrderService.blockRoom(
                other.getId(), otherManagerId, unitId("402"), start, start.plusDays(1), "Paint"));
        assertThrows(IllegalArgumentException.class, () -> outOfOrderService.removeBlock(other.getId(), otherManagerId, block.getId()));
        assertEquals(1, newBlocks());
    }

    @Test
    void deletingAHotelDeletesItsBlocks() {
        block("401", start, start.plusDays(1));
        entityManager.flush();
        entityManager.clear();

        hotelRepository.deleteById(hotel.getId());
        hotelRepository.flush();

        assertEquals(0, newBlocks());
    }

    // Without the blocks of the demo data
    private long newBlocks() {
        return outOfOrderBlockRepository.count() - seedBlocks;
    }

    private int freeSuites(LocalDate night) {
        return availabilityService.availableUnits(hotel.getId(), RoomType.SUITE, night);
    }

    private Long unitId(String roomNumber) {
        return roomUnitService.findUnits(hotel.getId()).stream()
                .filter(unit -> unit.getRoomNumber().equals(roomNumber)).map(RoomUnitDTO::getId).findFirst().orElseThrow();
    }

    private OutOfOrderBlockDTO block(String roomNumber, LocalDate from, LocalDate to) {
        return outOfOrderService.blockRoom(hotel.getId(), managerId, unitId(roomNumber), from, to, "Water leak");
    }

    private void remove(Long blockId) {
        outOfOrderService.removeBlock(hotel.getId(), managerId, blockId);
    }

    // For blocks that started in the past, which the service does not create
    private OutOfOrderBlock saveBlock(String roomNumber, LocalDate from, LocalDate to) {
        return outOfOrderBlockRepository.save(OutOfOrderBlock.builder()
                .roomUnit(roomUnitRepository.findById(unitId(roomNumber)).orElseThrow())
                .startDate(from).endDate(to).reason("Water leak").build());
    }

    private Booking book(LocalDate from, LocalDate to, int suites, BookingStatus status) {
        Booking booking = Booking.builder().hotel(hotel).customer(customerRepository.findAll().get(0))
                .checkinDate(from).checkoutDate(to).status(status).build();
        booking.getBookedRooms().add(BookedRoom.builder().booking(booking).roomType(RoomType.SUITE).count(suites).build());
        return bookingRepository.save(booking);
    }

}
