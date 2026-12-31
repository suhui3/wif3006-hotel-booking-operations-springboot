package edu.sabanciuniv.hotelbookingapp.service;

import edu.sabanciuniv.hotelbookingapp.model.dto.ServiceRequestDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.ServiceRequestSubmissionDTO;
import edu.sabanciuniv.hotelbookingapp.model.enums.ServiceRequestStatus;

import java.util.List;

public interface ServiceRequestService {

    List<ServiceRequestDTO> findByBookingForCustomer(Long bookingId, Long customerId);

    ServiceRequestDTO createForCustomer(
            Long bookingId, Long customerId, ServiceRequestSubmissionDTO submission);

    List<ServiceRequestDTO> findByStaffHotel(Long staffUserId);

    ServiceRequestDTO updateStatus(
            Long requestId, Long staffUserId, ServiceRequestStatus newStatus);
}
