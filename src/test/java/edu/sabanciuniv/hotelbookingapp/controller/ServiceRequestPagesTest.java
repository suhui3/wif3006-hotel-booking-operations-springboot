package edu.sabanciuniv.hotelbookingapp.controller;

import edu.sabanciuniv.hotelbookingapp.model.dto.ServiceRequestDTO;
import edu.sabanciuniv.hotelbookingapp.model.enums.ServiceRequestStatus;
import edu.sabanciuniv.hotelbookingapp.model.enums.ServiceRequestType;
import edu.sabanciuniv.hotelbookingapp.service.ServiceRequestService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class ServiceRequestPagesTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private ServiceRequestService serviceRequestService;

    @Test
    @WithMockUser(username = "staff1@hotel.com", roles = "HOTEL_STAFF")
    void staffQueueShowsAnEmptyState() throws Exception {
        when(serviceRequestService.findByStaffHotel(anyLong())).thenReturn(List.of());

        mockMvc.perform(get("/staff/service-requests"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("There are no service requests")));
    }

    @Test
    @WithMockUser(username = "staff1@hotel.com", roles = "HOTEL_STAFF")
    void staffQueueShowsRequests() throws Exception {
        when(serviceRequestService.findByStaffHotel(anyLong())).thenReturn(List.of(
                ServiceRequestDTO.builder()
                        .id(1L)
                        .type(ServiceRequestType.TOWELS)
                        .description("Please bring towels")
                        .status(ServiceRequestStatus.PENDING)
                        .createdAt(LocalDateTime.now())
                        .updatedAt(LocalDateTime.now())
                        .build()));

        mockMvc.perform(get("/staff/service-requests"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Please bring towels")));
    }
}
