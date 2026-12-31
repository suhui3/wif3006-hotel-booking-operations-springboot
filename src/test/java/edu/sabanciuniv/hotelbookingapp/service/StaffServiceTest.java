package edu.sabanciuniv.hotelbookingapp.service;

import edu.sabanciuniv.hotelbookingapp.initialize.RoomPricingDemoData;
import edu.sabanciuniv.hotelbookingapp.repository.HotelRepository;
import edu.sabanciuniv.hotelbookingapp.repository.UserRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityNotFoundException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Uses the seed staff accounts. Each test is rolled back.
 */
@SpringBootTest
@Transactional
class StaffServiceTest {

    @Autowired
    private StaffService staffService;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private HotelRepository hotelRepository;
    @Autowired
    private EntityManager entityManager;

    @Test
    void findsTheHotelOfAStaffMember() {
        Long demoHotelId = hotelRepository.findByName(RoomPricingDemoData.HOTEL_NAME).orElseThrow().getId();

        assertEquals(demoHotelId, staffService.findHotelIdByUserId(userId("staff1@hotel.com")));
        assertEquals(demoHotelId, staffService.findHotelIdByUserId(userId("staff2@hotel.com")));
    }

    @Test
    void allSevenDemoHotelsHaveStaff() {
        long hotels = IntStream.rangeClosed(1, 8)
                .mapToObj(number -> staffService.findHotelIdByUserId(userId("staff" + number + "@hotel.com")))
                .distinct()
                .count();

        assertEquals(7, hotels);
    }

    @Test
    void otherUsersHaveNoHotel() {
        Long managerUserId = userId("manager2@hotel.com");

        assertThrows(EntityNotFoundException.class, () -> staffService.findHotelIdByUserId(managerUserId));
        assertThrows(EntityNotFoundException.class, () -> staffService.findHotelIdByUserId(-1L));
        assertThrows(EntityNotFoundException.class, () -> staffService.findStaffIdByUserId(managerUserId));
    }

    @Test
    void deletingAHotelKeepsTheAccountWithoutAHotel() {
        Long staffUserId = userId("staff3@hotel.com");
        Long hotelId = staffService.findHotelIdByUserId(staffUserId);
        entityManager.flush();
        entityManager.clear();

        hotelRepository.deleteById(hotelId);
        hotelRepository.flush();

        assertThrows(EntityNotFoundException.class, () -> staffService.findHotelIdByUserId(staffUserId));
        assertTrue(userRepository.existsById(staffUserId));
    }

    @Test
    void deletingAStaffAccountKeepsTheHotel() {
        Long staffUserId = userId("staff3@hotel.com");
        Long hotelId = staffService.findHotelIdByUserId(staffUserId);
        entityManager.flush();
        entityManager.clear();

        userRepository.deleteById(staffUserId);
        userRepository.flush();

        assertThrows(EntityNotFoundException.class, () -> staffService.findHotelIdByUserId(staffUserId));
        assertTrue(hotelRepository.existsById(hotelId));
    }

    private Long userId(String username) {
        return userRepository.findByUsername(username).getId();
    }

}
