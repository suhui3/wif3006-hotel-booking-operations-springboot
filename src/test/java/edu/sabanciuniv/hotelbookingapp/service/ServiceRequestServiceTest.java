package edu.sabanciuniv.hotelbookingapp.service;

import edu.sabanciuniv.hotelbookingapp.model.Booking;
import edu.sabanciuniv.hotelbookingapp.model.Customer;
import edu.sabanciuniv.hotelbookingapp.model.Hotel;
import edu.sabanciuniv.hotelbookingapp.model.ServiceRequest;
import edu.sabanciuniv.hotelbookingapp.model.Staff;
import edu.sabanciuniv.hotelbookingapp.model.dto.ServiceRequestDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.ServiceRequestSubmissionDTO;
import edu.sabanciuniv.hotelbookingapp.model.enums.BookingStatus;
import edu.sabanciuniv.hotelbookingapp.model.enums.ServiceRequestStatus;
import edu.sabanciuniv.hotelbookingapp.model.enums.ServiceRequestType;
import edu.sabanciuniv.hotelbookingapp.repository.BookingRepository;
import edu.sabanciuniv.hotelbookingapp.repository.ServiceRequestRepository;
import edu.sabanciuniv.hotelbookingapp.repository.StaffRepository;
import edu.sabanciuniv.hotelbookingapp.service.impl.ServiceRequestServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ServiceRequestServiceTest {

    private final ServiceRequestRepository requestRepository = mock(ServiceRequestRepository.class);
    private final BookingRepository bookingRepository = mock(BookingRepository.class);
    private final StaffRepository staffRepository = mock(StaffRepository.class);
    private final ServiceRequestService service = new ServiceRequestServiceImpl(
            requestRepository, bookingRepository, staffRepository);

    private Booking booking;
    private Hotel hotel;
    private Staff staff;

    @BeforeEach
    void setUp() {
        hotel = Hotel.builder().id(20L).build();
        Customer customer = Customer.builder().id(10L).build();
        booking = Booking.builder()
                .id(30L)
                .customer(customer)
                .hotel(hotel)
                .status(BookingStatus.CHECKED_IN)
                .build();
        staff = Staff.builder()
                .id(40L)
                .hotel(hotel)
                .build();
        when(bookingRepository.findBookingByIdAndCustomerId(30L, 10L))
                .thenReturn(Optional.of(booking));
        when(staffRepository.findByUserId(50L)).thenReturn(Optional.of(staff));
    }

    @Test
    void checkedInCustomerCanCreateARequest() {
        when(requestRepository.saveAndFlush(any(ServiceRequest.class))).thenAnswer(invocation -> {
            ServiceRequest request = invocation.getArgument(0);
            request.setId(60L);
            request.setCreatedAt(java.time.LocalDateTime.now());
            request.setUpdatedAt(request.getCreatedAt());
            return request;
        });

        ServiceRequestDTO result = service.createForCustomer(
                30L, 10L, ServiceRequestSubmissionDTO.builder()
                        .type(ServiceRequestType.TOWELS)
                        .description("Please bring towels")
                        .build());

        assertEquals(ServiceRequestStatus.PENDING, result.getStatus());
        assertEquals(ServiceRequestType.TOWELS, result.getType());
    }

    @Test
    void inactiveOrUnownedBookingCannotCreateARequest() {
        booking.setStatus(BookingStatus.CHECKED_OUT);
        assertThrows(IllegalStateException.class,
                () -> service.createForCustomer(30L, 10L,
                        ServiceRequestSubmissionDTO.builder()
                                .type(ServiceRequestType.REPAIR)
                                .description("Broken lamp")
                                .build()));

        when(bookingRepository.findBookingByIdAndCustomerId(30L, 11L))
                .thenReturn(Optional.empty());
        assertThrows(jakarta.persistence.EntityNotFoundException.class,
                () -> service.createForCustomer(30L, 11L,
                        ServiceRequestSubmissionDTO.builder()
                                .type(ServiceRequestType.REPAIR)
                                .description("Broken lamp")
                                .build()));
    }

    @Test
    void staffCanUpdateARequestForTheirHotel() {
        ServiceRequest request = ServiceRequest.builder()
                .id(60L)
                .booking(booking)
                .hotel(hotel)
                .type(ServiceRequestType.REPAIR)
                .description("Broken lamp")
                .status(ServiceRequestStatus.PENDING)
                .build();
        when(requestRepository.findById(60L)).thenReturn(Optional.of(request));
        when(requestRepository.saveAndFlush(any(ServiceRequest.class))).thenAnswer(invocation -> {
            ServiceRequest saved = invocation.getArgument(0);
            saved.setUpdatedAt(java.time.LocalDateTime.now());
            return saved;
        });

        ServiceRequestDTO result = service.updateStatus(
                60L, 50L, ServiceRequestStatus.IN_PROGRESS);

        assertEquals(ServiceRequestStatus.IN_PROGRESS, result.getStatus());
        assertEquals(40L, result.getHandledByStaffId());
    }

    @Test
    void staffCannotUpdateAnotherHotelRequest() {
        Hotel otherHotel = Hotel.builder().id(21L).build();
        ServiceRequest request = ServiceRequest.builder()
                .id(60L)
                .booking(booking)
                .hotel(otherHotel)
                .type(ServiceRequestType.REPAIR)
                .description("Broken lamp")
                .status(ServiceRequestStatus.PENDING)
                .build();
        when(requestRepository.findById(60L)).thenReturn(Optional.of(request));

        assertThrows(IllegalStateException.class,
                () -> service.updateStatus(60L, 50L, ServiceRequestStatus.IN_PROGRESS));
    }

    @Test
    void invalidStatusTransitionIsRejected() {
        ServiceRequest request = ServiceRequest.builder()
                .id(60L)
                .booking(booking)
                .hotel(hotel)
                .type(ServiceRequestType.REPAIR)
                .description("Broken lamp")
                .status(ServiceRequestStatus.RESOLVED)
                .build();
        when(requestRepository.findById(60L)).thenReturn(Optional.of(request));

        assertThrows(IllegalStateException.class,
                () -> service.updateStatus(60L, 50L, ServiceRequestStatus.PENDING));
    }
}
