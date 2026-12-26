package edu.sabanciuniv.hotelbookingapp.controller;

import edu.sabanciuniv.hotelbookingapp.initialize.RoomPricingDemoData;
import edu.sabanciuniv.hotelbookingapp.model.User;
import edu.sabanciuniv.hotelbookingapp.model.enums.RoleType;
import edu.sabanciuniv.hotelbookingapp.repository.RoleRepository;
import edu.sabanciuniv.hotelbookingapp.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Login and access rules for Hotel Staff. Each test is rolled back.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class StaffPagesTest {

    private static final RequestPostProcessor STAFF = user("staff1@hotel.com").roles("HOTEL_STAFF");

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private RoleRepository roleRepository;

    @Test
    void staffLogsInAndLandsOnTheStaffDashboard() throws Exception {
        mockMvc.perform(formLogin("/login").user("staff1@hotel.com").password("1"))
                .andExpect(redirectedUrl("/staff/dashboard"));
        mockMvc.perform(get("/").with(STAFF)).andExpect(redirectedUrl("/staff/dashboard"));
    }

    @Test
    void dashboardShowsTheHotelOfTheStaffMember() throws Exception {
        mockMvc.perform(get("/staff/dashboard").with(STAFF))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(RoomPricingDemoData.HOTEL_NAME)))
                .andExpect(content().string(containsString("href=\"/staff/dashboard\"")));
    }

    @Test
    void onlyStaffCanOpenStaffPages() throws Exception {
        mockMvc.perform(get("/staff/dashboard")).andExpect(redirectedUrlPattern("**/login"));
        for (RequestPostProcessor other : List.of(
                user("customer1@hotel.com").roles("CUSTOMER"),
                user("manager1@hotel.com").roles("HOTEL_MANAGER"),
                user("admin@hotel.com").roles("ADMIN"))) {
            mockMvc.perform(get("/staff/dashboard").with(other)).andExpect(status().isForbidden());
        }
    }

    @Test
    void staffCannotOpenPagesOfOtherRoles() throws Exception {
        for (String url : List.of("/admin/dashboard", "/manager/dashboard", "/customer/dashboard")) {
            mockMvc.perform(get(url).with(STAFF)).andExpect(status().isForbidden());
        }
    }

    @Test
    void staffWithoutAHotelSeesAnError() throws Exception {
        userRepository.save(User.builder().username("nohotel@hotel.com").password("x").name("No").lastName("Hotel")
                .role(roleRepository.findByRoleType(RoleType.HOTEL_STAFF)).build());

        mockMvc.perform(get("/staff/dashboard").with(user("nohotel@hotel.com").roles("HOTEL_STAFF")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Your account is not assigned to a hotel")));
    }

}
