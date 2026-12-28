package edu.sabanciuniv.hotelbookingapp.initialize;

import edu.sabanciuniv.hotelbookingapp.model.*;
import edu.sabanciuniv.hotelbookingapp.model.enums.RoleType;
import edu.sabanciuniv.hotelbookingapp.model.enums.RoomType;
import edu.sabanciuniv.hotelbookingapp.repository.*;
import edu.sabanciuniv.hotelbookingapp.service.RoomUnitService;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.dao.DataAccessException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import edu.sabanciuniv.hotelbookingapp.model.enums.BookingStatus;
import edu.sabanciuniv.hotelbookingapp.model.enums.Currency;
import edu.sabanciuniv.hotelbookingapp.model.enums.PaymentMethod;
import edu.sabanciuniv.hotelbookingapp.model.enums.PaymentStatus;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
@Slf4j
public class TestDataInitializer implements CommandLineRunner {

        private final UserRepository userRepository;
        private final RoleRepository roleRepository;
        private final AdminRepository adminRepository;
        private final CustomerRepository customerRepository;
        private final HotelManagerRepository hotelManagerRepository;
        private final PasswordEncoder passwordEncoder;
        private final AddressRepository addressRepository;
        private final HotelRepository hotelRepository;
        private final RoomUnitService roomUnitService;
        private final RoomPricingDemoData roomPricingDemoData;
        private final StaffDemoData staffDemoData;
        private final GuestLoyaltyDemoData guestLoyaltyDemoData;
        private final BookingRepository bookingRepository;
        private final PaymentRepository paymentRepository;
        
        @Override
        @Transactional
        public void run(String... args) {

                try {
                log.warn("Checking if test data persistence is required...");

                if (roleRepository.count() == 0 && userRepository.count() == 0) {
                        log.info("Initiating test data persistence");

                        Role adminRole = new Role(RoleType.ADMIN);
                        Role customerRole = new Role(RoleType.CUSTOMER);
                        Role hotelManagerRole = new Role(RoleType.HOTEL_MANAGER);
                        Role hotelStaffRole = new Role(RoleType.HOTEL_STAFF);

                        roleRepository.save(adminRole);
                        roleRepository.save(customerRole);
                        roleRepository.save(hotelManagerRole);
                        roleRepository.save(hotelStaffRole);
                        log.info("Role data persisted");

                        User user1 = User.builder().username("admin@hotel.com").password(passwordEncoder.encode("1")).name("Admin").lastName("Admin").role(adminRole).build();
                        User user2 = User.builder().username("customer1@hotel.com").password(passwordEncoder.encode("1")).name("Kaya Alp").lastName("Koker").role(customerRole).build();
                        User user3 = User.builder().username("manager1@hotel.com").password(passwordEncoder.encode("1")).name("John").lastName("Doe").role(hotelManagerRole).build();
                        User user4 = User.builder().username("manager2@hotel.com").password(passwordEncoder.encode("1")).name("Max").lastName("Mustermann").role(hotelManagerRole).build();
                        User user5 = User.builder().username("customer2@hotel.com").password(passwordEncoder.encode("1")).name("Erika").lastName("Musterfrau").role(customerRole).build();

                        userRepository.save(user1);
                        userRepository.save(user2);
                        userRepository.save(user3);
                        userRepository.save(user4);
                        userRepository.save(user5);

                        Admin admin1 = Admin.builder().user(user1).build();
                        Customer c1 = Customer.builder().user(user2).build();
                        Customer c2 = Customer.builder().user(user5).build();
                        HotelManager hm1 = HotelManager.builder().user(user3).build();
                        HotelManager hm2 = HotelManager.builder().user(user4).build();

                        adminRepository.save(admin1);
                        customerRepository.save(c1);
                        customerRepository.save(c2);
                        hotelManagerRepository.save(hm1);
                        hotelManagerRepository.save(hm2);
                        log.info("User data persisted");

                        Address addressIst1 = Address.builder().addressLine("Acısu Sokağı No:19, 34357").city("Istanbul")
                                .country("Turkey").build();
                        Address addressIst2 = Address.builder().addressLine("Çırağan Cd. No:28, 34349 Beşiktaş").city("Istanbul")
                                .country("Turkey").build();
                        Address addressIst3 = Address.builder().addressLine("Çırağan Cd. No:32, 34349 Beşiktaş").city("Istanbul")
                                .country("Turkey").build();

                        Address addressBerlin1 = Address.builder().addressLine("Unter den Linden 77").city("Berlin")
                                .country("Germany").build();
                        Address addressBerlin2 = Address.builder().addressLine("Potsdamer Platz 3, Mitte, 10785").city("Berlin")
                                .country("Germany").build();
                        Address addressBerlin3 = Address.builder().addressLine("Budapester Str. 2, Mitte, 10787").city("Berlin")
                                .country("Germany").build();

                        addressRepository.save(addressIst1);
                        addressRepository.save(addressIst2);
                        addressRepository.save(addressIst3);
                        addressRepository.save(addressBerlin1);
                        addressRepository.save(addressBerlin2);
                        addressRepository.save(addressBerlin3);

                        Hotel hotelIst1 = Hotel.builder().name("Swissotel The Bosphorus Istanbul")
                                .address(addressIst1).hotelManager(hm1).build();
                        Hotel hotelIst2 = Hotel.builder().name("Four Seasons Hotel Istanbul")
                                .address(addressIst2).hotelManager(hm1).build();
                        Hotel hotelIst3 = Hotel.builder().name("Ciragan Palace Kempinski Istanbul")
                                .address(addressIst3).hotelManager(hm1).build();

                        Hotel hotelBerlin1 = Hotel.builder().name("Hotel Adlon Kempinski Berlin")
                                .address(addressBerlin1).hotelManager(hm2).build();
                        Hotel hotelBerlin2 = Hotel.builder().name("The Ritz-Carlton Berlin")
                                .address(addressBerlin2).hotelManager(hm2).build();
                        Hotel hotelBerlin3 = Hotel.builder().name("InterContinental Berlin")
                                .address(addressBerlin3).hotelManager(hm2).build();

                        Room singleRoomIst1 = Room.builder().roomType(RoomType.SINGLE)
                                .pricePerNight(370).roomCount(35).hotel(hotelIst1).build();
                        Room doubleRoomIst1 = Room.builder().roomType(RoomType.DOUBLE)
                                .pricePerNight(459).roomCount(45).hotel(hotelIst1).build();
                        Room deluxeRoomIst1 = Room.builder().roomType(RoomType.DELUXE)
                                .pricePerNight(620).roomCount(12).hotel(hotelIst1).build();
                        Room suiteRoomIst1 = Room.builder().roomType(RoomType.SUITE)
                                .pricePerNight(1150).roomCount(5).hotel(hotelIst1).build();

                        Room singleRoomIst2 = Room.builder().roomType(RoomType.SINGLE)
                                .pricePerNight(700).roomCount(25).hotel(hotelIst2).build();
                        Room doubleRoomIst2 = Room.builder().roomType(RoomType.DOUBLE)
                                .pricePerNight(890).roomCount(30).hotel(hotelIst2).build();
                        Room deluxeRoomIst2 = Room.builder().roomType(RoomType.DELUXE)
                                .pricePerNight(1200).roomCount(10).hotel(hotelIst2).build();
                        Room suiteRoomIst2 = Room.builder().roomType(RoomType.SUITE)
                                .pricePerNight(2100).roomCount(4).hotel(hotelIst2).build();

                        Room singleRoomIst3 = Room.builder().roomType(RoomType.SINGLE)
                                .pricePerNight(691).roomCount(30).hotel(hotelIst3).build();
                        Room doubleRoomIst3 = Room.builder().roomType(RoomType.DOUBLE)
                                .pricePerNight(800).roomCount(75).hotel(hotelIst3).build();
                        Room deluxeRoomIst3 = Room.builder().roomType(RoomType.DELUXE)
                                .pricePerNight(1050).roomCount(15).hotel(hotelIst3).build();
                        Room suiteRoomIst3 = Room.builder().roomType(RoomType.SUITE)
                                .pricePerNight(1900).roomCount(6).hotel(hotelIst3).build();

                        Room singleRoomBerlin1 = Room.builder().roomType(RoomType.SINGLE)
                                .pricePerNight(120.0).roomCount(25).hotel(hotelBerlin1).build();
                        Room doubleRoomBerlin1 = Room.builder().roomType(RoomType.DOUBLE)
                                .pricePerNight(250.0).roomCount(15).hotel(hotelBerlin1).build();
                        Room deluxeRoomBerlin1 = Room.builder().roomType(RoomType.DELUXE)
                                .pricePerNight(380).roomCount(8).hotel(hotelBerlin1).build();
                        Room suiteRoomBerlin1 = Room.builder().roomType(RoomType.SUITE)
                                .pricePerNight(750).roomCount(3).hotel(hotelBerlin1).build();

                        Room singleRoomBerlin2 = Room.builder().roomType(RoomType.SINGLE)
                                .pricePerNight(300).roomCount(50).hotel(hotelBerlin2).build();
                        Room doubleRoomBerlin2 = Room.builder().roomType(RoomType.DOUBLE)
                                .pricePerNight(400).roomCount(50).hotel(hotelBerlin2).build();
                        Room deluxeRoomBerlin2 = Room.builder().roomType(RoomType.DELUXE)
                                .pricePerNight(560).roomCount(15).hotel(hotelBerlin2).build();
                        Room suiteRoomBerlin2 = Room.builder().roomType(RoomType.SUITE)
                                .pricePerNight(980).roomCount(5).hotel(hotelBerlin2).build();

                        Room singleRoomBerlin3 = Room.builder().roomType(RoomType.SINGLE)
                                .pricePerNight(179).roomCount(45).hotel(hotelBerlin3).build();
                        Room doubleRoomBerlin3 = Room.builder().roomType(RoomType.DOUBLE)
                                .pricePerNight(256).roomCount(25).hotel(hotelBerlin3).build();
                        Room deluxeRoomBerlin3 = Room.builder().roomType(RoomType.DELUXE)
                                .pricePerNight(340).roomCount(10).hotel(hotelBerlin3).build();
                        // This hotel has no suites
                        Room suiteRoomBerlin3 = Room.builder().roomType(RoomType.SUITE)
                                .pricePerNight(0).roomCount(0).hotel(hotelBerlin3).build();

                        hotelIst1.getRooms().addAll(Arrays.asList(singleRoomIst1, doubleRoomIst1, deluxeRoomIst1, suiteRoomIst1));
                        hotelIst2.getRooms().addAll(Arrays.asList(singleRoomIst2, doubleRoomIst2, deluxeRoomIst2, suiteRoomIst2));
                        hotelIst3.getRooms().addAll(Arrays.asList(singleRoomIst3, doubleRoomIst3, deluxeRoomIst3, suiteRoomIst3));
                        hotelBerlin1.getRooms().addAll(Arrays.asList(singleRoomBerlin1, doubleRoomBerlin1, deluxeRoomBerlin1, suiteRoomBerlin1));
                        hotelBerlin2.getRooms().addAll(Arrays.asList(singleRoomBerlin2, doubleRoomBerlin2, deluxeRoomBerlin2, suiteRoomBerlin2));
                        hotelBerlin3.getRooms().addAll(Arrays.asList(singleRoomBerlin3, doubleRoomBerlin3, deluxeRoomBerlin3, suiteRoomBerlin3));

                        for (Hotel hotel : List.of(hotelIst1, hotelIst2, hotelIst3, hotelBerlin1, hotelBerlin2, hotelBerlin3)) {
                        hotelRepository.save(hotel);
                        roomUnitService.createInitialUnits(hotel.getId(), hotel.getRooms().stream()
                                .collect(Collectors.toMap(Room::getRoomType, Room::getRoomCount)));
                        }
                        log.info("Hotel data persisted");

                        roomPricingDemoData.create(hm2, c2);
                        log.info("Module 2 demo data persisted");

                        staffDemoData.create(hotelStaffRole);
                        log.info("Module 4 demo data persisted");

                        guestLoyaltyDemoData.create(customerRole, hotelIst1);
                        log.info("Module 1 demo data persisted");

                        seedModule3(c1, hotelIst1);
                        log.info("Module 3 demo data persisted");

                } else {
                        log.info("Test data persistence is not required");
                }
                log.warn("App ready");
                } catch (DataAccessException e) {
                log.error("Exception occurred during data persistence: " + e.getMessage());
                } catch (Exception e) {
                log.error("Unexpected exception occurred: " + e.getMessage());
                }
        }
        private void seedModule3(Customer customer, Hotel hotel) {
                LocalDate today = LocalDate.now();
                LocalDateTime now = LocalDateTime.now();

                createSeedBooking(customer, hotel, BookingStatus.CONFIRMED,
                        today.plusDays(5), today.plusDays(7),
                        null, null, null, now);

                createSeedBooking(customer, hotel, BookingStatus.CHECKED_IN,
                        today.minusDays(1), today.plusDays(2),
                        now.minusDays(1), null, null, now.minusDays(1));

                createSeedBooking(customer, hotel, BookingStatus.CHECKED_OUT,
                        today.minusDays(5), today.minusDays(3),
                        now.minusDays(5), now.minusDays(3), null, now.minusDays(3));

                createSeedBooking(customer, hotel, BookingStatus.CANCELLED,
                        today.plusDays(10), today.plusDays(12),
                        null, null, now.minusDays(1), now.minusDays(1));

                createSeedBooking(customer, hotel, BookingStatus.NO_SHOW,
                        today.minusDays(3), today.minusDays(1),
                        null, null, null, now.minusDays(2));
        }

        private void createSeedBooking(
                Customer customer,
                Hotel hotel,
                BookingStatus status,
                LocalDate checkin,
                LocalDate checkout,
                LocalDateTime checkedInAt,
                LocalDateTime checkedOutAt,
                LocalDateTime cancelledAt,
                LocalDateTime statusChangedAt
        ) {
        Booking booking = Booking.builder()
                .customer(customer)
                .hotel(hotel)
                .checkinDate(checkin)
                .checkoutDate(checkout)
                .status(status)
                .checkedInAt(checkedInAt)
                .checkedOutAt(checkedOutAt)
                .cancelledAt(cancelledAt)
                .statusChangedAt(statusChangedAt)
                .build();

        BookedRoom bookedRoom = BookedRoom.builder()
                .booking(booking)
                .roomType(RoomType.SINGLE)
                .count(1)
                .build();
        booking.getBookedRooms().add(bookedRoom);

        booking = bookingRepository.save(booking);

        Payment payment = Payment.builder()
                .booking(booking)
                .totalPrice(new BigDecimal("240.00"))
                .discountAmount(BigDecimal.ZERO)
                .paymentStatus(PaymentStatus.COMPLETED)
                .paymentMethod(PaymentMethod.CREDIT_CARD)
                .currency(Currency.USD)
                .build();
        payment = paymentRepository.save(payment);

        booking.setPayment(payment);
        bookingRepository.save(booking);
        }
}


