package edu.sabanciuniv.hotelbookingapp.controller;

import edu.sabanciuniv.hotelbookingapp.model.BookedRoom;
import edu.sabanciuniv.hotelbookingapp.model.Booking;
import edu.sabanciuniv.hotelbookingapp.model.Hotel;
import edu.sabanciuniv.hotelbookingapp.model.Room;
import edu.sabanciuniv.hotelbookingapp.model.dto.HotelAvailabilityDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.RoomTypeAvailabilityDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.RoomUnitDTO;
import edu.sabanciuniv.hotelbookingapp.model.enums.RoomType;
import edu.sabanciuniv.hotelbookingapp.repository.BookingRepository;
import edu.sabanciuniv.hotelbookingapp.repository.CustomerRepository;
import edu.sabanciuniv.hotelbookingapp.repository.HotelRepository;
import edu.sabanciuniv.hotelbookingapp.service.HotelSearchService;
import edu.sabanciuniv.hotelbookingapp.service.RoomUnitService;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Runs the pages that show room types against the seed data. Each test is rolled back.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class RoomTypePagesTest {

    private static final RequestPostProcessor MANAGER = user("manager2@hotel.com").roles("HOTEL_MANAGER");
    private static final RequestPostProcessor ADMIN = user("admin@hotel.com").roles("ADMIN");
    private static final RequestPostProcessor CUSTOMER = user("customer1@hotel.com").roles("CUSTOMER");

    // Seed hotel with 0 suites
    private static final String HOTEL_WITHOUT_SUITES = "InterContinental Berlin";

    private final LocalDate checkin = LocalDate.now().plusDays(30);

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private HotelRepository hotelRepository;
    @Autowired
    private BookingRepository bookingRepository;
    @Autowired
    private CustomerRepository customerRepository;
    @Autowired
    private HotelSearchService hotelSearchService;
    @Autowired
    private RoomUnitService roomUnitService;
    @Autowired
    private EntityManager entityManager;

    @Test
    void addFormShowsAllRoomTypes() throws Exception {
        mockMvc.perform(get("/manager/hotels/add").with(MANAGER))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Single Room Count:")))
                .andExpect(content().string(containsString("Double Room Count:")))
                .andExpect(content().string(containsString("Deluxe Room Count:")))
                .andExpect(content().string(containsString("Suite Room Price ($):")))
                .andExpect(content().string(containsString("name=\"roomDTOs[3].roomType\" value=\"SUITE\"")))
                .andExpect(content().string(not(containsString("readonly"))));
    }

    @Test
    void managerAddsHotelWithFourRoomTypesAndSearchShowsThem() throws Exception {
        mockMvc.perform(addHotel("Four Types Hotel", "900"))
                .andExpect(redirectedUrl("/manager/hotels"));
        entityManager.flush();
        entityManager.clear();

        HotelAvailabilityDTO hotel = search("Munich", 2).get(0);
        assertEquals(List.of(RoomType.SINGLE, RoomType.DOUBLE, RoomType.DELUXE, RoomType.SUITE), typesOf(hotel));
        assertEquals(4, hotel.getRoomTypes().get(3).getAvailableRooms());
        assertEquals(900, hotel.getRoomTypes().get(3).getPricePerNight());
        assertEquals(List.of("401", "402", "403", "404"), roomUnitService.findUnits(hotel.getId()).stream()
                .filter(unit -> unit.getRoomType() == RoomType.SUITE).map(RoomUnitDTO::getRoomNumber).toList());

        mockMvc.perform(get("/search-results").with(CUSTOMER).param("city", "Munich")
                        .param("checkinDate", checkin.toString()).param("checkoutDate", checkin.plusDays(2).toString()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Deluxe")))
                .andExpect(content().string(containsString("$ 900.00")));
    }

    @Test
    void roomTypeWithRoomsButNoPriceIsRejected() throws Exception {
        mockMvc.perform(addHotel("No Price Hotel", "0"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Price per night must be above 0")));

        assertTrue(hotelRepository.findByName("No Price Hotel").isEmpty());
    }

    @Test
    void managerEditFormSavesDeluxePrice() throws Exception {
        Hotel hotel = seedHotel();

        mockMvc.perform(get("/manager/hotels/edit/" + hotel.getId()).with(MANAGER))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Deluxe Room Price ($):")))
                .andExpect(content().string(containsString("readonly")));
        mockMvc.perform(editHotel("/manager/hotels/edit/", hotel, "345.5").with(MANAGER))
                .andExpect(redirectedUrl("/manager/hotels"));

        assertEquals(345.5, room(seedHotel(), RoomType.DELUXE).getPricePerNight());
    }

    @Test
    void adminEditFormSavesDeluxePrice() throws Exception {
        Hotel hotel = seedHotel();

        mockMvc.perform(get("/admin/hotels/edit/" + hotel.getId()).with(ADMIN))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Deluxe Room Price ($):")))
                .andExpect(content().string(containsString("readonly")));
        mockMvc.perform(editHotel("/admin/hotels/edit/", hotel, "355").with(ADMIN))
                .andExpect(redirectedUrl("/admin/hotels?success"));

        assertEquals(355, room(seedHotel(), RoomType.DELUXE).getPricePerNight());
    }

    @Test
    void editFormCannotChangeTheRoomCount() throws Exception {
        Hotel hotel = seedHotel();
        // A changed request, as if the read-only field had been edited in the browser
        room(hotel, RoomType.DELUXE).setRoomCount(99);
        MockHttpServletRequestBuilder request = editHotel("/manager/hotels/edit/", hotel, "340").with(MANAGER);
        entityManager.clear();

        mockMvc.perform(request).andExpect(redirectedUrl("/manager/hotels"));
        entityManager.flush();
        entityManager.clear();

        assertEquals(10, room(seedHotel(), RoomType.DELUXE).getRoomCount());
    }

    @Test
    void managerHotelListMarksTypesThatAreNotOffered() throws Exception {
        mockMvc.perform(get("/manager/hotels").with(MANAGER))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Suite Room Price")))
                .andExpect(content().string(containsString("$ 340.00")))
                .andExpect(content().string(containsString("Not offered")));
    }

    @Test
    void customerDoesNotSeeTypesWithoutRooms() throws Exception {
        mockMvc.perform(get("/hotel-details/" + seedHotel().getId()).with(CUSTOMER)
                        .param("checkinDate", checkin.toString()).param("checkoutDate", checkin.plusDays(2).toString()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("DELUXE")))
                .andExpect(content().string(not(containsString("SUITE"))));
    }

    @Test
    void soldOutTypeIsLabelledAndSoldOutHotelIsNotFound() throws Exception {
        Hotel hotel = seedHotel();
        bookAllRooms(hotel, RoomType.DELUXE);

        mockMvc.perform(get("/hotel-details/" + hotel.getId()).with(CUSTOMER)
                        .param("checkinDate", checkin.toString()).param("checkoutDate", checkin.plusDays(1).toString()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Sold out")));
        assertTrue(search("Berlin", 1).stream().anyMatch(found -> found.getName().equals(HOTEL_WITHOUT_SUITES)));

        bookAllRooms(hotel, RoomType.SINGLE);
        bookAllRooms(hotel, RoomType.DOUBLE);
        assertTrue(search("Berlin", 1).stream().noneMatch(found -> found.getName().equals(HOTEL_WITHOUT_SUITES)));
    }

    private void bookAllRooms(Hotel hotel, RoomType roomType) {
        Booking booking = Booking.builder().hotel(hotel).customer(customerRepository.findAll().get(0))
                .checkinDate(checkin).checkoutDate(checkin.plusDays(1)).build();
        booking.getBookedRooms().add(BookedRoom.builder().booking(booking).roomType(roomType)
                .count(room(hotel, roomType).getRoomCount()).build());
        bookingRepository.save(booking);
    }

    private MockHttpServletRequestBuilder addHotel(String name, String suitePrice) {
        MockHttpServletRequestBuilder request = post("/manager/hotels/add").with(csrf()).with(MANAGER)
                .param("name", name)
                .param("addressDTO.addressLine", "Main Street 1")
                .param("addressDTO.city", "Munich")
                .param("addressDTO.country", "Germany");
        String[] prices = {"100", "200", "300", suitePrice};
        for (RoomType type : RoomType.values()) {
            String path = "roomDTOs[" + type.ordinal() + "].";
            request.param(path + "roomType", type.name())
                    .param(path + "roomCount", "4")
                    .param(path + "pricePerNight", prices[type.ordinal()]);
        }
        return request;
    }

    private MockHttpServletRequestBuilder editHotel(String url, Hotel hotel, String deluxePrice) {
        MockHttpServletRequestBuilder request = post(url + hotel.getId()).with(csrf())
                .param("id", hotel.getId().toString())
                .param("name", hotel.getName())
                .param("addressDTO.id", hotel.getAddress().getId().toString())
                .param("addressDTO.addressLine", hotel.getAddress().getAddressLine())
                .param("addressDTO.city", hotel.getAddress().getCity())
                .param("addressDTO.country", hotel.getAddress().getCountry());
        List<Room> rooms = hotel.getRooms().stream().sorted(Comparator.comparing(Room::getRoomType)).toList();
        for (int i = 0; i < rooms.size(); i++) {
            Room room = rooms.get(i);
            String path = "roomDTOs[" + i + "].";
            request.param(path + "id", room.getId().toString())
                    .param(path + "roomType", room.getRoomType().name())
                    .param(path + "roomCount", String.valueOf(room.getRoomCount()))
                    .param(path + "pricePerNight", room.getRoomType() == RoomType.DELUXE
                            ? deluxePrice : String.valueOf(room.getPricePerNight()));
        }
        return request;
    }

    private Hotel seedHotel() {
        return hotelRepository.findByName(HOTEL_WITHOUT_SUITES).orElseThrow();
    }

    private Room room(Hotel hotel, RoomType type) {
        return hotel.getRooms().stream().filter(room -> room.getRoomType() == type).findFirst().orElseThrow();
    }

    private List<HotelAvailabilityDTO> search(String city, int nights) {
        return hotelSearchService.findAvailableHotelsByCityAndDate(city, checkin, checkin.plusDays(nights));
    }

    private List<RoomType> typesOf(HotelAvailabilityDTO hotel) {
        return hotel.getRoomTypes().stream().map(RoomTypeAvailabilityDTO::getRoomType).toList();
    }

}
