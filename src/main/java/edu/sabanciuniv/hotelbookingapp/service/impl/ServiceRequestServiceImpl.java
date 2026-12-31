package edu.sabanciuniv.hotelbookingapp.service.impl;

import edu.sabanciuniv.hotelbookingapp.model.Booking;
import edu.sabanciuniv.hotelbookingapp.model.Hotel;
import edu.sabanciuniv.hotelbookingapp.model.ServiceRequest;
import edu.sabanciuniv.hotelbookingapp.model.Staff;
import edu.sabanciuniv.hotelbookingapp.model.dto.BookingDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.ServiceRequestDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.ServiceRequestSubmissionDTO;
import edu.sabanciuniv.hotelbookingapp.model.enums.BookingStatus;
import edu.sabanciuniv.hotelbookingapp.model.enums.ServiceRequestStatus;
import edu.sabanciuniv.hotelbookingapp.repository.ServiceRequestRepository;
import edu.sabanciuniv.hotelbookingapp.service.BookingService;
import edu.sabanciuniv.hotelbookingapp.service.FrontDeskService;
import edu.sabanciuniv.hotelbookingapp.service.ServiceRequestService;
import edu.sabanciuniv.hotelbookingapp.service.StaffService;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class ServiceRequestServiceImpl implements ServiceRequestService {

    private final ServiceRequestRepository serviceRequestRepository;
    private final BookingService bookingService;
    private final StaffService staffService;
    private final FrontDeskService frontDeskService;
    private final EntityManager entityManager;

    @Override
    @Transactional(readOnly = true)
    public List<ServiceRequestDTO> findByBookingForCustomer(Long bookingId, Long customerId) {
        // Only the owner of the booking may see its requests
        bookingService.findBookingByIdAndCustomerId(bookingId, customerId);
        return serviceRequestRepository.findByBookingIdOrderByCreatedAtDesc(bookingId)
                .stream()
                .map(this::mapToDto)
                .toList();
    }

    @Override
    @Transactional
    public ServiceRequestDTO createForCustomer(
            Long bookingId, Long customerId, ServiceRequestSubmissionDTO submission) {
        if (submission == null
                || submission.getType() == null
                || submission.getDescription() == null
                || submission.getDescription().isBlank()) {
            throw new IllegalArgumentException("Request type and details are required.");
        }
        if (submission.getDescription().length() > 2000) {
            throw new IllegalArgumentException("Request details cannot exceed 2000 characters.");
        }

        BookingDTO booking = bookingService.findBookingByIdAndCustomerId(bookingId, customerId);
        if (booking.getStatus() != BookingStatus.CHECKED_IN) {
            throw new IllegalStateException("Service requests require an active checked-in booking.");
        }

        ServiceRequest request = ServiceRequest.builder()
                .booking(entityManager.getReference(Booking.class, bookingId))
                .hotel(entityManager.getReference(Hotel.class, booking.getHotelId()))
                .type(submission.getType())
                .description(submission.getDescription().trim())
                .status(ServiceRequestStatus.PENDING)
                .build();

        return mapToDto(serviceRequestRepository.saveAndFlush(request));
    }

    @Override
    @Transactional(readOnly = true)
    public List<ServiceRequestDTO> findByStaffHotel(Long staffUserId) {
        List<ServiceRequestDTO> requests = serviceRequestRepository
                .findByHotelIdOrderByCreatedAtDesc(staffService.findHotelIdByUserId(staffUserId))
                .stream()
                .map(this::mapToDto)
                .toList();
        addGuestAndRooms(requests);
        return requests;
    }

    @Override
    @Transactional
    public ServiceRequestDTO updateStatus(
            Long requestId, Long staffUserId, ServiceRequestStatus newStatus) {
        if (newStatus == null) {
            throw new IllegalArgumentException("A new status is required.");
        }

        Long hotelId = staffService.findHotelIdByUserId(staffUserId);
        ServiceRequest request = serviceRequestRepository.findById(requestId)
                .orElseThrow(() -> new EntityNotFoundException("Service request not found."));
        if (!request.getHotel().getId().equals(hotelId)) {
            throw new IllegalStateException("You cannot update a request for another hotel.");
        }
        if (!request.getStatus().canChangeTo(newStatus)) {
            throw new IllegalStateException("This service request status transition is not allowed.");
        }

        request.setStatus(newStatus);
        request.setHandledBy(entityManager.getReference(Staff.class, staffService.findStaffIdByUserId(staffUserId)));
        return mapToDto(serviceRequestRepository.saveAndFlush(request));
    }

    private void addGuestAndRooms(List<ServiceRequestDTO> requests) {
        Set<Long> bookingIds = requests.stream().map(ServiceRequestDTO::getBookingId).collect(Collectors.toSet());
        Map<Long, BookingDTO> bookings = bookingIds.stream()
                .collect(Collectors.toMap(Function.identity(), bookingService::findBookingById));
        Map<Long, List<String>> roomNumbers = frontDeskService.findRoomNumbers(bookingIds);

        for (ServiceRequestDTO request : requests) {
            BookingDTO booking = bookings.get(request.getBookingId());
            request.setGuestName(booking.getCustomerName());
            request.setConfirmationNumber(booking.getConfirmationNumber());
            request.setRoomNumbers(roomNumbers.getOrDefault(request.getBookingId(), List.of()));
        }
    }

    private ServiceRequestDTO mapToDto(ServiceRequest request) {
        return ServiceRequestDTO.builder()
                .id(request.getId())
                .bookingId(request.getBooking().getId())
                .type(request.getType())
                .description(request.getDescription())
                .status(request.getStatus())
                .handledByStaffId(request.getHandledBy() == null ? null : request.getHandledBy().getId())
                .createdAt(request.getCreatedAt())
                .updatedAt(request.getUpdatedAt())
                .build();
    }
}
