package edu.sabanciuniv.hotelbookingapp.initialize;

import edu.sabanciuniv.hotelbookingapp.model.Hotel;
import edu.sabanciuniv.hotelbookingapp.model.Role;
import edu.sabanciuniv.hotelbookingapp.model.Staff;
import edu.sabanciuniv.hotelbookingapp.model.User;
import edu.sabanciuniv.hotelbookingapp.model.enums.HousekeepingStatus;
import edu.sabanciuniv.hotelbookingapp.repository.HotelRepository;
import edu.sabanciuniv.hotelbookingapp.repository.StaffRepository;
import edu.sabanciuniv.hotelbookingapp.repository.UserRepository;
import edu.sabanciuniv.hotelbookingapp.service.RoomUnitService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.Set;

/**
 * Demo data for Module 4: the Hotel Staff accounts, because there is no staff registration page (D1), and a few
 * dirty rooms for the room status board (UC-19 and UC-20).
 * TestDataInitializer calls it once, in its transaction, after all hotels are saved.
 */
@Component
@RequiredArgsConstructor
public class StaffDemoData {

    private final UserRepository userRepository;
    private final StaffRepository staffRepository;
    private final HotelRepository hotelRepository;
    private final RoomUnitService roomUnitService;
    private final PasswordEncoder passwordEncoder;

    void create(Role staffRole) {
        // The small demo hotel has two, to show two staff members working on the same room
        addStaff("staff1@hotel.com", "Anna", "Schmidt", RoomPricingDemoData.HOTEL_NAME, staffRole);
        addStaff("staff2@hotel.com", "Lukas", "Weber", RoomPricingDemoData.HOTEL_NAME, staffRole);

        addStaff("staff3@hotel.com", "Mia", "Fischer", "Hotel Adlon Kempinski Berlin", staffRole);
        addStaff("staff4@hotel.com", "Jonas", "Wagner", "The Ritz-Carlton Berlin", staffRole);
        addStaff("staff5@hotel.com", "Lena", "Becker", "InterContinental Berlin", staffRole);
        addStaff("staff6@hotel.com", "Elif", "Yilmaz", "Swissotel The Bosphorus Istanbul", staffRole);
        addStaff("staff7@hotel.com", "Emre", "Demir", "Four Seasons Hotel Istanbul", staffRole);
        addStaff("staff8@hotel.com", "Zeynep", "Kaya", "Ciragan Palace Kempinski Istanbul", staffRole);

        markDirty(RoomPricingDemoData.HOTEL_NAME, Set.of("102", "203", "301"));
    }

    private void markDirty(String hotelName, Set<String> roomNumbers) {
        Hotel hotel = hotelRepository.findByName(hotelName).orElseThrow();
        roomUnitService.findUnits(hotel.getId()).stream()
                .filter(unit -> roomNumbers.contains(unit.getRoomNumber()))
                .forEach(unit -> roomUnitService.updateHousekeepingStatus(unit.getId(), HousekeepingStatus.DIRTY));
    }

    private void addStaff(String username, String name, String lastName, String hotelName, Role staffRole) {
        Hotel hotel = hotelRepository.findByName(hotelName).orElseThrow();
        User user = userRepository.save(User.builder().username(username).password(passwordEncoder.encode("1"))
                .name(name).lastName(lastName).role(staffRole).build());
        staffRepository.save(Staff.builder().user(user).hotel(hotel).build());
    }

}
