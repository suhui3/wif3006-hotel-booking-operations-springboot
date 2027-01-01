package edu.sabanciuniv.hotelbookingapp.controller;

import edu.sabanciuniv.hotelbookingapp.model.BookedRoom;
import edu.sabanciuniv.hotelbookingapp.model.Booking;
import edu.sabanciuniv.hotelbookingapp.model.dto.BookingInitiationDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.RoomSelectionDTO;
import edu.sabanciuniv.hotelbookingapp.model.enums.RoomType;
import edu.sabanciuniv.hotelbookingapp.repository.BookingRepository;
import edu.sabanciuniv.hotelbookingapp.repository.CustomerRepository;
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

import java.math.BigDecimal;
import java.time.LocalDate;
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
 * The manager's rooms page, and what a customer sees when the last room is taken. Each test is rolled back.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class RoomInventoryPagesTest {

    private static final RequestPostProcessor MANAGER = user("manager2@hotel.com").roles("HOTEL_MANAGER");
    private static final RequestPostProcessor OTHER_MANAGER = user("manager1@hotel.com").roles("HOTEL_MANAGER");
    private static final RequestPostProcessor CUSTOMER = user("customer1@hotel.com").roles("CUSTOMER");

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private HotelRepository hotelRepository;
    @Autowired
    private BookingRepository bookingRepository;
    @Autowired
    private CustomerRepository customerRepository;
    @Autowired
    private RoomUnitService roomUnitService;

    private Long hotelId;
    private String url;

    @BeforeEach
    void findSeedHotel() {
        hotelId = hotelRepository.findByName("InterContinental Berlin").orElseThrow().getId();
        url = "/manager/hotels/" + hotelId + "/rooms";
    }

    @Test
    void pageShowsTheChosenMonthAndTheNumberedRooms() throws Exception {
        mockMvc.perform(get(url).with(MANAGER).param("month", "2028-02"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("value=\"2028-02\"")))
                .andExpect(content().string(containsString("month=2028-01")))
                .andExpect(content().string(containsString("month=2028-03")))
                .andExpect(content().string(containsString("Deluxe (10)")))
                .andExpect(content().string(containsString(">310<")));
        mockMvc.perform(get(url).with(MANAGER)).andExpect(status().isOk());
    }

    @Test
    void invalidMonthShowsAnError() throws Exception {
        for (String month : List.of("2028-13", "hello", "", "+999999999-12")) {
            mockMvc.perform(get(url).with(MANAGER).param("month", month))
                    .andExpect(redirectedUrl(url))
                    .andExpect(flash().attributeExists("errorMessage"));
        }
    }

    @Test
    void managerAddsRooms() throws Exception {
        mockMvc.perform(post(url).with(csrf()).with(MANAGER).param("roomType", "DELUXE").param("roomNumbers", " 311, 312  12a "))
                .andExpect(redirectedUrl(url))
                .andExpect(flash().attribute("message", "3 Deluxe room(s) added"));

        assertEquals(83, roomUnitService.findUnits(hotelId).size());
    }

    @Test
    void rejectedNumbersAreKeptInTheForm() throws Exception {
        mockMvc.perform(post(url).with(csrf()).with(MANAGER).param("roomType", "DELUXE").param("roomNumbers", "311, 101"))
                .andExpect(redirectedUrl(url))
                .andExpect(flash().attribute("errorMessage", "Room number 101 is already used in this hotel"))
                .andExpect(flash().attribute("typedRoomNumbers", "311, 101"));

        assertEquals(80, roomUnitService.findUnits(hotelId).size());
    }

    @Test
    void anotherManagerCannotSeeOrAddRooms() throws Exception {
        mockMvc.perform(get(url).with(OTHER_MANAGER)).andExpect(redirectedUrl("/manager/hotels"));
        mockMvc.perform(post(url).with(csrf()).with(OTHER_MANAGER).param("roomType", "DELUXE").param("roomNumbers", "311"))
                .andExpect(redirectedUrl("/manager/hotels"));
        mockMvc.perform(get(url).with(CUSTOMER)).andExpect(status().isForbidden());

        assertEquals(80, roomUnitService.findUnits(hotelId).size());
    }

    @Test
    void customerReturnsToTheHotelWhenTheRoomsWereJustTaken() throws Exception {
        LocalDate checkin = LocalDate.now().plusDays(30);
        Booking booking = Booking.builder().hotel(hotelRepository.findById(hotelId).orElseThrow())
                .customer(customerRepository.findAll().get(0)).checkinDate(checkin).checkoutDate(checkin.plusDays(1)).build();
        booking.getBookedRooms().add(BookedRoom.builder().booking(booking).roomType(RoomType.DELUXE).count(10).build());
        bookingRepository.save(booking);

        BookingInitiationDTO selection = BookingInitiationDTO.builder()
                .hotelId(hotelId).checkinDate(checkin).checkoutDate(checkin.plusDays(1)).durationDays(1)
                .roomSelections(List.of(new RoomSelectionDTO(RoomType.DELUXE, 1))).totalPrice(BigDecimal.valueOf(340)).build();
        String hotelPage = "/hotel-details/" + hotelId + "?checkinDate=" + checkin + "&checkoutDate=" + checkin.plusDays(1);

        mockMvc.perform(post("/booking/payment").with(csrf()).with(CUSTOMER).sessionAttr("bookingInitiationDTO", selection)
                        .param("cardholderName", "Test User").param("cardNumber", "4111111111111111")
                        .param("expirationDate", "12/40").param("cvc", "123"))
                .andExpect(redirectedUrl(hotelPage))
                .andExpect(flash().attribute("errorMessage", containsString("Deluxe rooms are sold out")));
        mockMvc.perform(get(hotelPage).with(CUSTOMER).flashAttr("errorMessage", "Deluxe rooms are sold out"))
                .andExpect(content().string(containsString("alert alert-danger")));
    }

}
