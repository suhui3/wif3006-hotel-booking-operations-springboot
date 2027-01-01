package edu.sabanciuniv.hotelbookingapp.controller;

import edu.sabanciuniv.hotelbookingapp.model.Hotel;
import edu.sabanciuniv.hotelbookingapp.model.Room;
import edu.sabanciuniv.hotelbookingapp.model.enums.RoomType;
import edu.sabanciuniv.hotelbookingapp.repository.HotelRepository;
import edu.sabanciuniv.hotelbookingapp.service.RoomUnitService;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Editing and deleting hotels, and the CSRF check of the admin, manager and staff forms. Each test is rolled back.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class HotelManagementPagesTest {

    // Manages the Berlin hotels
    private static final RequestPostProcessor MANAGER = user("manager2@hotel.com").roles("HOTEL_MANAGER");
    private static final RequestPostProcessor ADMIN = user("admin@hotel.com").roles("ADMIN");

    private static final String OWN_HOTEL = "Hotel Adlon Kempinski Berlin";
    private static final String OTHER_MANAGERS_HOTEL = "Swissotel The Bosphorus Istanbul";
    private static final String OWN_HOTEL_WITH_BOOKINGS = "Camel Boutique Hotel Berlin";

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private HotelRepository hotelRepository;
    @Autowired
    private RoomUnitService roomUnitService;
    @Autowired
    private EntityManager entityManager;

    @Test
    void managerCannotChangeThePriceOfAnotherManagersRoom() throws Exception {
        Room otherRoom = singleRoom(OTHER_MANAGERS_HOTEL);
        double price = otherRoom.getPricePerNight();

        mockMvc.perform(edit(hotel(OWN_HOTEL), hotel(OWN_HOTEL).getAddress().getId(), otherRoom.getId(), "1"))
                .andExpect(status().isOk());

        assertEquals(price, singleRoom(OTHER_MANAGERS_HOTEL).getPricePerNight());
    }

    @Test
    void managerCannotChangeTheAddressOfAnotherManagersHotel() throws Exception {
        String otherAddress = hotel(OTHER_MANAGERS_HOTEL).getAddress().getAddressLine();

        mockMvc.perform(edit(hotel(OWN_HOTEL), hotel(OTHER_MANAGERS_HOTEL).getAddress().getId(), singleRoom(OWN_HOTEL).getId(), "150"))
                .andExpect(redirectedUrl("/manager/hotels"));

        assertEquals(otherAddress, hotel(OTHER_MANAGERS_HOTEL).getAddress().getAddressLine());
        assertEquals("New Street 1", hotel(OWN_HOTEL).getAddress().getAddressLine());
        assertEquals(150, singleRoom(OWN_HOTEL).getPricePerNight());
    }

    @Test
    void aHotelWithBookingsIsNotDeleted() throws Exception {
        Long id = hotel(OWN_HOTEL_WITH_BOOKINGS).getId();
        String message = OWN_HOTEL_WITH_BOOKINGS + " cannot be deleted, because it has bookings";

        mockMvc.perform(post("/manager/hotels/delete/" + id).with(csrf()).with(MANAGER))
                .andExpect(redirectedUrl("/manager/hotels"))
                .andExpect(flash().attribute("errorMessage", message));
        mockMvc.perform(post("/admin/hotels/delete/" + id).with(csrf()).with(ADMIN))
                .andExpect(redirectedUrl("/admin/hotels"))
                .andExpect(flash().attribute("errorMessage", message));
        mockMvc.perform(get("/admin/hotels").with(ADMIN).flashAttr("errorMessage", message))
                .andExpect(content().string(containsString(message)));

        assertTrue(hotelRepository.existsById(id));
    }

    @Test
    void managerCannotDeleteAnotherManagersHotel() throws Exception {
        Long id = hotel(OTHER_MANAGERS_HOTEL).getId();

        mockMvc.perform(post("/manager/hotels/delete/" + id).with(csrf()).with(MANAGER))
                .andExpect(flash().attribute("errorMessage", "Hotel not found"));

        assertTrue(hotelRepository.existsById(id));
    }

    @ParameterizedTest
    @CsvSource({"/manager/hotels, manager2@hotel.com, HOTEL_MANAGER", "/admin/hotels, admin@hotel.com, ADMIN"})
    void aHotelWithoutBookingsIsDeletedWithItsPricingAndBlocks(String url, String username, String role) throws Exception {
        mockMvc.perform(post("/manager/hotels/add").with(csrf()).with(MANAGER)
                .param("name", "Short Lived Hotel")
                .param("addressDTO.addressLine", "Main Street 1")
                .param("addressDTO.city", "Munich")
                .param("addressDTO.country", "Germany")
                .param("roomDTOs[0].roomType", "SINGLE")
                .param("roomDTOs[0].roomCount", "2")
                .param("roomDTOs[0].pricePerNight", "100"));
        Long id = hotel("Short Lived Hotel").getId();
        String hotelUrl = "/manager/hotels/" + id;
        mockMvc.perform(post(hotelUrl + "/pricing").with(csrf()).with(MANAGER)
                        .param("weekendSurchargePercent", "20").param("longStayDiscountPercent", "10"))
                .andExpect(flash().attributeExists("message"));
        mockMvc.perform(post(hotelUrl + "/rooms/blocks").with(csrf()).with(MANAGER)
                        .param("unitId", roomUnitService.findUnits(id).get(0).getId().toString())
                        .param("startDate", LocalDate.now().toString())
                        .param("endDate", LocalDate.now().plusDays(2).toString())
                        .param("reason", "Painting"))
                .andExpect(flash().attributeExists("message"));
        entityManager.flush();
        entityManager.clear();

        mockMvc.perform(post(url + "/delete/" + id).with(csrf()).with(user(username).roles(role)))
                .andExpect(redirectedUrl(url))
                .andExpect(flash().attributeExists("message"));
        entityManager.flush();

        assertTrue(hotelRepository.findByName("Short Lived Hotel").isEmpty());
    }

    @ParameterizedTest
    @CsvSource({
            "/manager/hotels/add, HOTEL_MANAGER", "/manager/hotels/edit/1, HOTEL_MANAGER",
            "/manager/hotels/delete/1, HOTEL_MANAGER", "/manager/hotels/1/rooms, HOTEL_MANAGER",
            "/manager/hotels/1/rooms/blocks, HOTEL_MANAGER", "/manager/hotels/1/rooms/blocks/1/remove, HOTEL_MANAGER",
            "/manager/hotels/1/pricing, HOTEL_MANAGER", "/manager/account/edit, HOTEL_MANAGER",
            "/admin/users/edit/1, ADMIN", "/admin/hotels/edit/1, ADMIN", "/admin/hotels/delete/1, ADMIN",
            "/staff/front-desk/bookings/1/check-in, HOTEL_STAFF", "/staff/front-desk/bookings/1/check-out, HOTEL_STAFF",
            "/staff/rooms/1/clean, HOTEL_STAFF", "/customer/account/edit, CUSTOMER"})
    void aFormWithoutACsrfTokenIsRefused(String url, String role) throws Exception {
        mockMvc.perform(post(url).with(user("someone@hotel.com").roles(role))).andExpect(status().isForbidden());
    }

    private MockHttpServletRequestBuilder edit(Hotel hotel, Long addressId, Long roomId, String price) {
        return post("/manager/hotels/edit/" + hotel.getId()).with(csrf()).with(MANAGER)
                .param("name", hotel.getName())
                .param("addressDTO.id", addressId.toString())
                .param("addressDTO.addressLine", "New Street 1")
                .param("addressDTO.city", "Berlin")
                .param("addressDTO.country", "Germany")
                .param("roomDTOs[0].id", roomId.toString())
                .param("roomDTOs[0].roomType", "SINGLE")
                .param("roomDTOs[0].roomCount", "5")
                .param("roomDTOs[0].pricePerNight", price);
    }

    private Hotel hotel(String name) {
        return hotelRepository.findByName(name).orElseThrow();
    }

    private Room singleRoom(String hotelName) {
        return hotel(hotelName).getRooms().stream()
                .filter(room -> room.getRoomType() == RoomType.SINGLE).findFirst().orElseThrow();
    }

}
