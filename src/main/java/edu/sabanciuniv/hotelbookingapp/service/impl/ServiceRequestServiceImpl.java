package edu.sabanciuniv.hotelbookingapp.service.impl;

import edu.sabanciuniv.hotelbookingapp.model.Booking;
import edu.sabanciuniv.hotelbookingapp.model.ServiceRequest;
import edu.sabanciuniv.hotelbookingapp.model.Staff;
import edu.sabanciuniv.hotelbookingapp.model.dto.ServiceRequestDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.ServiceRequestSubmissionDTO;
import edu.sabanciuniv.hotelbookingapp.model.enums.BookingStatus;
import edu.sabanciuniv.hotelbookingapp.model.enums.ServiceRequestStatus;
import edu.sabanciuniv.hotelbookingapp.repository.BookingRepository;
import edu.sabanciuniv.hotelbookingapp.repository.ServiceRequestRepository;
import edu.sabanciuniv.hotelbookingapp.repository.StaffRepository;
import edu.sabanciuniv.hotelbookingapp.service.ServiceRequestService;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class ServiceRequestServiceImpl implements ServiceRequestService {

    private final ServiceRequestRepository serviceRequestRepository;
    private final BookingRepository bookingRepository;
    private final StaffRepository staffRepository;

    @Override
    @Transactional(readOnly = true)
    public List<ServiceRequestDTO> findByBookingForCustomer(Long bookingId, Long customerId) {
        Booking booking = findOwnedBooking(bookingId, customerId);
        return serviceRequestRepository.findByBookingIdOrderByCreatedAtDesc(booking.getId())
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

        Booking booking = findOwnedBooking(bookingId, customerId);
        if (booking.getStatus() != BookingStatus.CHECKED_IN) {
            throw new IllegalStateException("Service requests require an active checked-in booking.");
        }

        ServiceRequest request = ServiceRequest.builder()
                .booking(booking)
                .hotel(booking.getHotel())
                .type(submission.getType())
                .description(submission.getDescription().trim())
                .status(ServiceRequestStatus.PENDING)
                .build();

        return mapToDto(serviceRequestRepository.saveAndFlush(request));
    }

    @Override
    @Transactional(readOnly = true)
    public List<ServiceRequestDTO> findByStaffHotel(Long staffUserId) {
        Staff staff = findStaff(staffUserId);
        return serviceRequestRepository.findByHotelIdOrderByCreatedAtDesc(staff.getHotel().getId())
                .stream()
                .map(this::mapToDto)
                .toList();
    }

    @Override
    @Transactional
    public ServiceRequestDTO updateStatus(
            Long requestId, Long staffUserId, ServiceRequestStatus newStatus) {
        if (newStatus == null) {
            throw new IllegalArgumentException("A new status is required.");
        }

        Staff staff = findStaff(staffUserId);
        ServiceRequest request = serviceRequestRepository.findById(requestId)
                .orElseThrow(() -> new EntityNotFoundException("Service request not found."));
        if (!request.getHotel().getId().equals(staff.getHotel().getId())) {
            throw new IllegalStateException("You cannot update a request for another hotel.");
        }
        if (!request.getStatus().canChangeTo(newStatus)) {
            throw new IllegalStateException("This service request status transition is not allowed.");
        }

        request.setStatus(newStatus);
        request.setHandledBy(staff);
        return mapToDto(serviceRequestRepository.saveAndFlush(request));
    }

    private Booking findOwnedBooking(Long bookingId, Long customerId) {
        return bookingRepository.findBookingByIdAndCustomerId(bookingId, customerId)
                .orElseThrow(() -> new EntityNotFoundException(
                        "Booking not found or does not belong to the customer."));
    }

    private Staff findStaff(Long staffUserId) {
        return staffRepository.findByUserId(staffUserId)
                .orElseThrow(() -> new EntityNotFoundException(
                        "The staff account is not assigned to a hotel."));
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
