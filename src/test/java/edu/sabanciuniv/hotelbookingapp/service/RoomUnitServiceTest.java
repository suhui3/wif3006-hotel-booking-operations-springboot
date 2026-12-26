package edu.sabanciuniv.hotelbookingapp.service;

import edu.sabanciuniv.hotelbookingapp.model.Hotel;
import edu.sabanciuniv.hotelbookingapp.model.Room;
import edu.sabanciuniv.hotelbookingapp.model.dto.RoomUnitDTO;
import edu.sabanciuniv.hotelbookingapp.model.enums.HousekeepingStatus;
import edu.sabanciuniv.hotelbookingapp.model.enums.RoomType;
import edu.sabanciuniv.hotelbookingapp.repository.HotelRepository;
import edu.sabanciuniv.hotelbookingapp.repository.RoomUnitRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Uses the seed hotel with 45 single, 25 double, 10 deluxe and 0 suite rooms. Each test is rolled back.
 */
@SpringBootTest
@Transactional
class RoomUnitServiceTest {

    @Autowired
    private RoomUnitService roomUnitService;
    @Autowired
    private RoomUnitRepository roomUnitRepository;
    @Autowired
    private HotelRepository hotelRepository;
    @Autowired
    private EntityManager entityManager;

    private Long hotelId;
    private Long managerId;

    @BeforeEach
    void findSeedHotel() {
        Hotel hotel = hotelRepository.findByName("InterContinental Berlin").orElseThrow();
        hotelId = hotel.getId();
        managerId = hotel.getHotelManager().getId();
    }

    @Test
    void seedHotelHasOneCleanUnitPerRoomInOrder() {
        List<RoomUnitDTO> units = roomUnitService.findUnits(hotelId);

        assertEquals(80, units.size());
        assertEquals("101", units.get(0).getRoomNumber());
        assertEquals("145", units.get(44).getRoomNumber());
        assertEquals("201", units.get(45).getRoomNumber());
        assertEquals("310", units.get(79).getRoomNumber());
        assertTrue(units.stream().allMatch(unit -> unit.getHousekeepingStatus() == HousekeepingStatus.CLEAN));
    }

    @Test
    void addedUnitsRaiseTheRoomCount() {
        List<RoomUnitDTO> added = roomUnitService.addUnits(hotelId, managerId, RoomType.DELUXE, List.of("311", " 12a "));

        assertEquals(List.of("311", "12A"), added.stream().map(RoomUnitDTO::getRoomNumber).toList());
        assertEquals(12, roomCount(RoomType.DELUXE));
    }

    @Test
    void duplicateNumberIsRejectedAndNothingIsSaved() {
        assertRejected(RoomType.DELUXE, List.of("311", "101"));  // 101 is a single room
        assertRejected(RoomType.DELUXE, List.of("12a", "12A"));
        assertEquals(10, roomCount(RoomType.DELUXE));
    }

    @Test
    void theSameNumberMayExistInAnotherHotel() {
        Hotel other = hotelRepository.findByName("The Ritz-Carlton Berlin").orElseThrow();
        assertTrue(roomUnitService.findUnits(other.getId()).stream().anyMatch(unit -> unit.getRoomNumber().equals("101")));
    }

    @Test
    void typeWithoutAPriceOrAnEmptyListIsRejected() {
        assertRejected(RoomType.SUITE, List.of("401"));
        assertRejected(RoomType.DELUXE, List.of());
    }

    @Test
    void anotherManagersHotelIsRejected() {
        Long otherManagerId = hotelRepository.findAll().stream()
                .map(hotel -> hotel.getHotelManager().getId())
                .filter(id -> !id.equals(managerId))
                .findFirst().orElseThrow();

        assertThrows(EntityNotFoundException.class,
                () -> roomUnitService.addUnits(hotelId, otherManagerId, RoomType.DELUXE, List.of("311")));
    }

    @Test
    void housekeepingStatusIsSaved() {
        Long unitId = roomUnitService.findUnits(hotelId).get(0).getId();

        roomUnitService.updateHousekeepingStatus(unitId, HousekeepingStatus.DIRTY);
        entityManager.flush();
        entityManager.clear();

        assertEquals(HousekeepingStatus.DIRTY, roomUnitService.findUnits(hotelId).get(0).getHousekeepingStatus());
    }

    @Test
    void deletingAHotelDeletesItsUnits() {
        assertFalse(roomUnitRepository.findByHotel_Id(hotelId).isEmpty());
        entityManager.clear();

        hotelRepository.deleteById(hotelId);
        entityManager.flush();
        entityManager.clear();

        assertTrue(roomUnitRepository.findByHotel_Id(hotelId).isEmpty());
    }

    private void assertRejected(RoomType roomType, List<String> numbers) {
        assertThrows(IllegalArgumentException.class,
                () -> roomUnitService.addUnits(hotelId, managerId, roomType, numbers));
    }

    // The count as the rest of the app sees it
    private int roomCount(RoomType roomType) {
        entityManager.flush();
        entityManager.clear();
        return hotelRepository.findById(hotelId).orElseThrow().getRooms().stream()
                .filter(room -> room.getRoomType() == roomType)
                .mapToInt(Room::getRoomCount)
                .sum();
    }

}
