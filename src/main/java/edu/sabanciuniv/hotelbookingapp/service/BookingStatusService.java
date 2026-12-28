package edu.sabanciuniv.hotelbookingapp.service;

import edu.sabanciuniv.hotelbookingapp.model.dto.BookingDTO;
import edu.sabanciuniv.hotelbookingapp.model.enums.BookingStatus;

public interface BookingStatusService {

    /**
     * update booking status by manager
     */
    BookingDTO updateStatusByManager(Long bookingId, Long managerId, BookingStatus newStatus);

    /**
     * available next status
     */
    java.util.List<BookingStatus> getAllowedNextStatuses(BookingStatus currentStatus);

    boolean markNoShowByScheduler(Long bookingId);
}