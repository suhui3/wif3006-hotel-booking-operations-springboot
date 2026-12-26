package edu.sabanciuniv.hotelbookingapp.service;

import edu.sabanciuniv.hotelbookingapp.initialize.RoomPricingDemoData;
import edu.sabanciuniv.hotelbookingapp.model.Booking;
import edu.sabanciuniv.hotelbookingapp.model.Hotel;
import edu.sabanciuniv.hotelbookingapp.model.RoomAssignment;
import edu.sabanciuniv.hotelbookingapp.model.dto.RoomBoardDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.RoomBoardRowDTO;
import edu.sabanciuniv.hotelbookingapp.model.enums.BookingStatus;
import edu.sabanciuniv.hotelbookingapp.model.enums.RoomStatus;
import edu.sabanciuniv.hotelbookingapp.model.enums.RoomType;
import edu.sabanciuniv.hotelbookingapp.repository.BookingRepository;
import edu.sabanciuniv.hotelbookingapp.repository.CustomerRepository;
import edu.sabanciuniv.hotelbookingapp.repository.HotelRepository;
import edu.sabanciuniv.hotelbookingapp.repository.RoomAssignmentRepository;
import edu.sabanciuniv.hotelbookingapp.repository.RoomUnitRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Uses the demo hotel with 11 rooms, of which 102, 203 and 301 are dirty. Each test is rolled back.
 */
@SpringBootTest
@Transactional
class HousekeepingServiceTest {

    private final LocalDate today = LocalDate.now();

    @Autowired
    private HousekeepingService housekeepingService;
    @Autowired
    private OutOfOrderService outOfOrderService;
    @Autowired
    private HotelRepository hotelRepository;
    @Autowired
    private RoomUnitRepository roomUnitRepository;
    @Autowired
    private RoomAssignmentRepository roomAssignmentRepository;
    @Autowired
    private BookingRepository bookingRepository;
    @Autowired
    private CustomerRepository customerRepository;

    private Hotel hotel;

    @BeforeEach
    void findDemoHotel() {
        hotel = hotelRepository.findByName(RoomPricingDemoData.HOTEL_NAME).orElseThrow();
    }

    @Test
    void boardCountsTheRoomsInEveryStatus() {
        RoomBoardDTO board = housekeepingService.board(hotel.getId(), null, null);

        assertEquals(11, board.getTotalRooms());
        assertEquals(11, board.getRooms().size());
        assertEquals(Map.of(RoomStatus.CLEAN, 8, RoomStatus.DIRTY, 3, RoomStatus.OCCUPIED, 0, RoomStatus.OUT_OF_ORDER, 0),
                board.getRoomsPerStatus());
    }

    @Test
    void filterHidesRoomsButKeepsTheTotals() {
        RoomBoardDTO board = housekeepingService.board(hotel.getId(), RoomStatus.DIRTY, RoomType.SINGLE);

        assertEquals(List.of("102"), board.getRooms().stream().map(RoomBoardRowDTO::getRoomNumber).toList());
        assertEquals(11, board.getTotalRooms());
        assertEquals(3, board.getRoomsPerStatus().get(RoomStatus.DIRTY));
    }

    @Test
    void roomThatIsBlockedTodayAndDirtyIsOutOfOrder() {
        outOfOrderService.blockRoom(hotel.getId(), hotel.getHotelManager().getId(), unitId("301"),
                today, today.plusDays(1), "Water leak");

        assertEquals(RoomStatus.OUT_OF_ORDER, statusOf("301"));
    }

    @Test
    void roomBlockedFromTomorrowKeepsItsStatus() {
        outOfOrderService.blockRoom(hotel.getId(), hotel.getHotelManager().getId(), unitId("301"),
                today.plusDays(1), today.plusDays(2), "Water leak");

        assertEquals(RoomStatus.DIRTY, statusOf("301"));
    }

    @Test
    void roomIsOccupiedOnlyWhileTheGuestIsCheckedIn() {
        Booking booking = bookingRepository.save(Booking.builder().hotel(hotel).customer(customerRepository.findAll().get(0))
                .checkinDate(today).checkoutDate(today.plusDays(1)).status(BookingStatus.CHECKED_IN).build());
        roomAssignmentRepository.save(RoomAssignment.builder().booking(booking)
                .roomUnit(roomUnitRepository.findById(unitId("401")).orElseThrow()).build());
        assertEquals(RoomStatus.OCCUPIED, statusOf("401"));

        booking.setStatus(BookingStatus.CHECKED_OUT);
        bookingRepository.flush();
        assertEquals(RoomStatus.CLEAN, statusOf("401"));
    }

    @Test
    void secondStaffMemberIsToldThatTheRoomIsAlreadyClean() {
        assertEquals("102", housekeepingService.markClean(hotel.getId(), unitId("102")));
        assertEquals(RoomStatus.CLEAN, statusOf("102"));

        assertEquals("Room 102 is no longer Dirty. Its status is now Clean.", assertThrows(IllegalArgumentException.class,
                () -> housekeepingService.markClean(hotel.getId(), unitId("102"))).getMessage());
    }

    @Test
    void staffOfAnotherHotelCannotMarkTheRoom() {
        Long otherHotelId = hotelRepository.findByName("Hotel Adlon Kempinski Berlin").orElseThrow().getId();

        assertThrows(IllegalArgumentException.class, () -> housekeepingService.markClean(otherHotelId, unitId("102")));
        assertEquals(RoomStatus.DIRTY, statusOf("102"));
    }

    private RoomStatus statusOf(String roomNumber) {
        return findRoom(roomNumber).getStatus();
    }

    private Long unitId(String roomNumber) {
        return findRoom(roomNumber).getUnitId();
    }

    private RoomBoardRowDTO findRoom(String roomNumber) {
        return housekeepingService.board(hotel.getId(), null, null).getRooms().stream()
                .filter(room -> room.getRoomNumber().equals(roomNumber)).findFirst().orElseThrow();
    }

}
