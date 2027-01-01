package edu.sabanciuniv.hotelbookingapp.controller;

import edu.sabanciuniv.hotelbookingapp.model.BookedRoom;
import edu.sabanciuniv.hotelbookingapp.model.Booking;
import edu.sabanciuniv.hotelbookingapp.model.Hotel;
import edu.sabanciuniv.hotelbookingapp.model.RoomAssignment;
import edu.sabanciuniv.hotelbookingapp.model.dto.OutOfOrderBlockDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.RoomUnitDTO;
import edu.sabanciuniv.hotelbookingapp.model.enums.BookingStatus;
import edu.sabanciuniv.hotelbookingapp.model.enums.RoomType;
import edu.sabanciuniv.hotelbookingapp.repository.BookingRepository;
import edu.sabanciuniv.hotelbookingapp.repository.CustomerRepository;
import edu.sabanciuniv.hotelbookingapp.repository.HotelRepository;
import edu.sabanciuniv.hotelbookingapp.repository.RoomAssignmentRepository;
import edu.sabanciuniv.hotelbookingapp.repository.RoomUnitRepository;
import edu.sabanciuniv.hotelbookingapp.service.OutOfOrderService;
import edu.sabanciuniv.hotelbookingapp.service.RoomUnitService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Blocking rooms on the manager's rooms page. Each test is rolled back.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class OutOfOrderPagesTest {

    private static final RequestPostProcessor MANAGER = user("manager2@hotel.com").roles("HOTEL_MANAGER");
    private static final RequestPostProcessor OTHER_MANAGER = user("manager1@hotel.com").roles("HOTEL_MANAGER");

    private final LocalDate start = LocalDate.now().plusDays(30);

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private OutOfOrderService outOfOrderService;
    @Autowired
    private RoomUnitService roomUnitService;
    @Autowired
    private HotelRepository hotelRepository;
    @Autowired
    private BookingRepository bookingRepository;
    @Autowired
    private CustomerRepository customerRepository;
    @Autowired
    private RoomUnitRepository roomUnitRepository;
    @Autowired
    private RoomAssignmentRepository roomAssignmentRepository;

    private Hotel hotel;
    private Long suiteId;
    private String url;

    @BeforeEach
    void findSeedHotel() {
        hotel = hotelRepository.findByName("Hotel Adlon Kempinski Berlin").orElseThrow();
        suiteId = roomUnitService.findUnits(hotel.getId()).stream()
                .filter(unit -> unit.getRoomType() == RoomType.SUITE).map(RoomUnitDTO::getId).findFirst().orElseThrow();
        url = "/manager/hotels/" + hotel.getId() + "/rooms";
    }

    @Test
    void managerBlocksARoomAndPutsItBackInService() throws Exception {
        mockMvc.perform(get(url).with(MANAGER)).andExpect(content().string(containsString("No rooms are out of order.")));

        mockMvc.perform(block(start.toString(), start.plusDays(2).toString(), "Water <leak>").with(MANAGER))
                .andExpect(redirectedUrl(url + "?month=" + YearMonth.from(start)))
                .andExpect(flash().attribute("message", "Room 401 is out of order from " + start + " and back in service on " + start.plusDays(2)));
        mockMvc.perform(get(url).with(MANAGER))
                .andExpect(content().string(containsString("401 (Suite)</td>")))
                .andExpect(content().string(containsString("Water &lt;leak&gt;")));

        mockMvc.perform(post(url + "/blocks/" + blocks().get(0).getId() + "/remove").with(csrf()).with(MANAGER))
                .andExpect(redirectedUrl(url))
                .andExpect(flash().attribute("message", "The room is back in service"));
        assertEquals(List.of(), blocks());
        // A second click on an old page
        mockMvc.perform(post(url + "/blocks/1/remove").with(csrf()).with(MANAGER)).andExpect(flash().attributeExists("errorMessage"));
    }

    @Test
    void rejectedBlockListsTheBookingsAndKeepsTheForm() throws Exception {
        Booking booking = Booking.builder().hotel(hotel).customer(customerRepository.findAll().get(0))
                .checkinDate(start).checkoutDate(start.plusDays(1)).build();
        booking.getBookedRooms().add(BookedRoom.builder().booking(booking).roomType(RoomType.SUITE).count(3).build());
        bookingRepository.save(booking);

        MvcResult result = mockMvc.perform(block(start.toString(), start.plusDays(2).toString(), "Water leak").with(MANAGER))
                .andExpect(redirectedUrl(url + "?month=" + YearMonth.from(start)))
                .andExpect(flash().attributeExists("errorMessage", "affectedBookings", "typedBlock"))
                .andReturn();

        mockMvc.perform(get(url).with(MANAGER).flashAttrs(result.getFlashMap()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Room 401 cannot be blocked")))
                .andExpect(content().string(containsString("/manager/bookings/" + booking.getId())))
                .andExpect(content().string(containsString(booking.getConfirmationNumber())))
                .andExpect(content().string(containsString("value=\"Water leak\"")));
        assertEquals(List.of(), blocks());
    }

    @Test
    void roomWithACheckedInGuestShowsAnErrorAndKeepsTheForm() throws Exception {
        LocalDate today = LocalDate.now();
        Booking booking = bookingRepository.save(Booking.builder().hotel(hotel).customer(customerRepository.findAll().get(0))
                .checkinDate(today).checkoutDate(today.plusDays(2)).status(BookingStatus.CHECKED_IN).build());
        roomAssignmentRepository.save(RoomAssignment.builder().booking(booking)
                .roomUnit(roomUnitRepository.findById(suiteId).orElseThrow()).build());

        MvcResult result = mockMvc.perform(block(today.toString(), today.plusDays(1).toString(), "Water leak").with(MANAGER))
                .andExpect(redirectedUrl(url))
                .andExpect(flash().attributeExists("errorMessage", "typedBlock"))
                .andReturn();

        mockMvc.perform(get(url).with(MANAGER).flashAttrs(result.getFlashMap()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Room 401 cannot be blocked. A guest is checked in to this room.")))
                .andExpect(content().string(containsString("value=\"Water leak\"")));
        assertEquals(List.of(), blocks());
    }

    @Test
    void invalidValuesShowAnError() throws Exception {
        for (List<String> values : List.of(
                List.of(start.toString(), start.toString(), "Paint"),
                List.of(LocalDate.now().minusDays(1).toString(), start.toString(), "Paint"),
                List.of("", start.toString(), "Paint"),
                List.of(start.toString(), start.plusDays(1).toString(), " "))) {
            MvcResult result = mockMvc.perform(block(values.get(0), values.get(1), values.get(2)).with(MANAGER))
                    .andExpect(redirectedUrl(url)).andExpect(flash().attributeExists("errorMessage")).andReturn();
            mockMvc.perform(get(url).with(MANAGER).flashAttrs(result.getFlashMap())).andExpect(status().isOk());
        }
        assertEquals(List.of(), blocks());
    }

    @Test
    void anotherManagerCannotBlockOrRemove() throws Exception {
        mockMvc.perform(block(start.toString(), start.plusDays(2).toString(), "Paint").with(OTHER_MANAGER))
                .andExpect(redirectedUrl("/manager/hotels"));
        mockMvc.perform(post(url + "/blocks/1/remove").with(csrf()).with(OTHER_MANAGER)).andExpect(redirectedUrl("/manager/hotels"));

        assertEquals(List.of(), blocks());
    }

    private MockHttpServletRequestBuilder block(String startDate, String endDate, String reason) {
        return post(url + "/blocks").with(csrf()).param("unitId", suiteId.toString())
                .param("startDate", startDate).param("endDate", endDate).param("reason", reason);
    }

    private List<OutOfOrderBlockDTO> blocks() {
        return outOfOrderService.findCurrentAndLaterBlocks(hotel.getId(), hotel.getHotelManager().getId());
    }

}
