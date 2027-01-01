package edu.sabanciuniv.hotelbookingapp.controller;

import edu.sabanciuniv.hotelbookingapp.initialize.RoomPricingDemoData;
import edu.sabanciuniv.hotelbookingapp.model.dto.RoomUnitDTO;
import edu.sabanciuniv.hotelbookingapp.repository.HotelRepository;
import edu.sabanciuniv.hotelbookingapp.service.RoomUnitService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The room status board and marking rooms as cleaned. Each test is rolled back.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class RoomBoardPagesTest {

    private static final RequestPostProcessor STAFF = user("staff1@hotel.com").roles("HOTEL_STAFF");
    private static final RequestPostProcessor OTHER_HOTEL_STAFF = user("staff3@hotel.com").roles("HOTEL_STAFF");

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private RoomUnitService roomUnitService;
    @Autowired
    private HotelRepository hotelRepository;

    private String cleanUrl;

    @BeforeEach
    void findDirtyRoom() {
        Long hotelId = hotelRepository.findByName(RoomPricingDemoData.HOTEL_NAME).orElseThrow().getId();
        Long unitId = roomUnitService.findUnits(hotelId).stream()
                .filter(unit -> unit.getRoomNumber().equals("102")).map(RoomUnitDTO::getId).findFirst().orElseThrow();
        cleanUrl = "/staff/rooms/" + unitId + "/clean";
    }

    @Test
    void boardShowsTheTotalsAndACleanButtonForDirtyRooms() throws Exception {
        mockMvc.perform(get("/staff/rooms").with(STAFF))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Clean: 8")))
                .andExpect(content().string(containsString("Dirty: 3")))
                .andExpect(content().string(containsString(cleanUrl)))
                .andExpect(content().string(containsString("data-room=\"102\"")));
    }

    @Test
    void filterWithoutMatchesShowsAMessage() throws Exception {
        mockMvc.perform(get("/staff/rooms").param("status", "DIRTY").param("roomType", "SUITE").with(STAFF))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("No rooms found.")));
        // The form sends empty values for "All"
        mockMvc.perform(get("/staff/rooms").param("status", "").param("roomType", "").with(STAFF))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("No rooms found."))));
    }

    @Test
    void staffMarksARoomAsCleanedAndKeepsTheFilter() throws Exception {
        mockMvc.perform(post(cleanUrl).with(csrf()).param("status", "DIRTY").with(STAFF))
                .andExpect(redirectedUrl("/staff/rooms?status=DIRTY"))
                .andExpect(flash().attribute("message", "Room 102 is now Clean"));
        mockMvc.perform(get("/staff/rooms").with(STAFF))
                .andExpect(content().string(containsString("Clean: 9")))
                .andExpect(content().string(not(containsString(cleanUrl))));
        // A second click on an old page
        mockMvc.perform(post(cleanUrl).with(csrf()).with(STAFF))
                .andExpect(redirectedUrl("/staff/rooms"))
                .andExpect(flash().attribute("errorMessage", "Room 102 is no longer Dirty. Its status is now Clean."));
    }

    @Test
    void staffOfAnotherHotelIsRejected() throws Exception {
        mockMvc.perform(post(cleanUrl).with(csrf()).with(OTHER_HOTEL_STAFF))
                .andExpect(redirectedUrl("/staff/rooms"))
                .andExpect(flash().attribute("errorMessage", "This room does not belong to your hotel"));
        mockMvc.perform(get("/staff/rooms").with(STAFF)).andExpect(content().string(containsString("Dirty: 3")));
    }

    @Test
    void managerCannotOpenTheBoard() throws Exception {
        mockMvc.perform(get("/staff/rooms").with(user("manager2@hotel.com").roles("HOTEL_MANAGER")))
                .andExpect(status().isForbidden());
    }

}
