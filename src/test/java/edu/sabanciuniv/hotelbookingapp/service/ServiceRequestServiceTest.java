package edu.sabanciuniv.hotelbookingapp.service;

import edu.sabanciuniv.hotelbookingapp.model.Booking;
import edu.sabanciuniv.hotelbookingapp.model.Hotel;
import edu.sabanciuniv.hotelbookingapp.model.ServiceRequest;
import edu.sabanciuniv.hotelbookingapp.model.Staff;
import edu.sabanciuniv.hotelbookingapp.model.dto.BookingDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.ServiceRequestDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.ServiceRequestSubmissionDTO;
import edu.sabanciuniv.hotelbookingapp.model.enums.BookingStatus;
import edu.sabanciuniv.hotelbookingapp.model.enums.ServiceRequestStatus;
import edu.sabanciuniv.hotelbookingapp.model.enums.ServiceRequestType;
import edu.sabanciuniv.hotelbookingapp.repository.ServiceRequestRepository;
import edu.sabanciuniv.hotelbookingapp.service.impl.ServiceRequestServiceImpl;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ServiceRequestServiceTest {

    private final ServiceRequestRepository requestRepository = mock(ServiceRequestRepository.class);
    private final BookingService bookingService = mock(BookingService.class);
    private final StaffService staffService = mock(StaffService.class);
    private final FrontDeskService frontDeskService = mock(FrontDeskService.class);
    private final EntityManager entityManager = mock(EntityManager.class);
    private final ServiceRequestService service = new ServiceRequestServiceImpl(
            requestRepository, bookingService, staffService, frontDeskService, entityManager);

    private Booking booking;
    private Hotel hotel;
    private BookingDTO bookingDTO;

    @BeforeEach
    void setUp() {
        hotel = Hotel.builder().id(20L).build();
        booking = Booking.builder().id(30L).build();
        bookingDTO = BookingDTO.builder().id(30L).customerId(10L).hotelId(20L).customerName("Ada Lovelace")
                .confirmationNumber("abc12345").status(BookingStatus.CHECKED_IN).build();
        when(bookingService.findBookingByIdAndCustomerId(30L, 10L)).thenReturn(bookingDTO);
        when(staffService.findHotelIdByUserId(50L)).thenReturn(20L);
        when(staffService.findStaffIdByUserId(50L)).thenReturn(40L);
        when(entityManager.getReference(Booking.class, 30L)).thenReturn(booking);
        when(entityManager.getReference(Hotel.class, 20L)).thenReturn(hotel);
        when(entityManager.getReference(Staff.class, 40L)).thenReturn(Staff.builder().id(40L).build());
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
        // The plan's test case is a Confirmed booking
        for (BookingStatus status : EnumSet.complementOf(EnumSet.of(BookingStatus.CHECKED_IN))) {
            bookingDTO.setStatus(status);
            assertThrows(IllegalStateException.class,
                    () -> service.createForCustomer(30L, 10L,
                            ServiceRequestSubmissionDTO.builder()
                                    .type(ServiceRequestType.REPAIR)
                                    .description("Broken lamp")
                                    .build()));
        }

        when(bookingService.findBookingByIdAndCustomerId(30L, 11L))
                .thenThrow(new jakarta.persistence.EntityNotFoundException("Booking not found"));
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
    void theStaffQueueShowsTheGuestAndTheRooms() {
        when(requestRepository.findByHotelIdOrderByCreatedAtDesc(20L)).thenReturn(List.of(
                ServiceRequest.builder().id(60L).booking(booking).hotel(hotel).build()));
        when(bookingService.findBookingById(30L)).thenReturn(bookingDTO);
        when(frontDeskService.findRoomNumbers(Set.of(30L))).thenReturn(Map.of(30L, List.of("101", "102")));

        ServiceRequestDTO request = service.findByStaffHotel(50L).get(0);

        assertEquals("Ada Lovelace", request.getGuestName());
        assertEquals("abc12345", request.getConfirmationNumber());
        assertEquals(List.of("101", "102"), request.getRoomNumbers());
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
