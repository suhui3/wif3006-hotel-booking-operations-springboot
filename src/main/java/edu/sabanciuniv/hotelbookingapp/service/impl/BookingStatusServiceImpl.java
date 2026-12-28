package edu.sabanciuniv.hotelbookingapp.service.impl;

import java.util.List;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import edu.sabanciuniv.hotelbookingapp.model.Booking;
import edu.sabanciuniv.hotelbookingapp.model.dto.BookingDTO;
import edu.sabanciuniv.hotelbookingapp.model.enums.BookingStatus;
import edu.sabanciuniv.hotelbookingapp.model.enums.BookingStatusTrigger;
import edu.sabanciuniv.hotelbookingapp.repository.BookingRepository;
import edu.sabanciuniv.hotelbookingapp.service.BookingService;
import edu.sabanciuniv.hotelbookingapp.service.BookingStatusService;
import lombok.extern.slf4j.Slf4j;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;

/**
 * 
 * BookingStatusServiceImpl
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class BookingStatusServiceImpl implements BookingStatusService {

    private final BookingRepository bookingRepository;
    private final BookingService bookingService;

    @Override
    public BookingDTO updateStatusByManager(Long bookingId, Long managerId, BookingStatus newStatus) {
        if (newStatus == null){
            throw new IllegalArgumentException("New booking status cannot be null");
        }
        Booking booking = bookingRepository.findBookingByIdAndHotel_HotelManagerId(bookingId, managerId)
        .orElseThrow(()->new EntityNotFoundException("Booking not found with ID: "+bookingId+" for manager ID: "+managerId));

        BookingStatus currentStatus = booking.getStatus();
        if(!currentStatus.canChangeTo(newStatus)){
            throw new IllegalStateException();
        }

        booking.setStatus(newStatus);
        booking.setLastStatusTrigger(BookingStatusTrigger.MANAGER);
        booking.setLastStatusUpdatedAt(LocalDateTime.now());

        Booking updatedBooking = bookingRepository.save(booking);

        return bookingService.mapBookingModelToBookingDto(updatedBooking);
    }

    @Override
    public List<BookingStatus> getAllowedNextStatuses(BookingStatus currentStatus) {
        if(currentStatus == null){
            return List.of();
        }
        return Arrays.stream(BookingStatus.values()).filter(currentStatus::canChangeTo).toList();
    }


    @Transactional(propagation = Propagation.REQUIRES_NEW)
    @Override
    public boolean markNoShowByScheduler(Long bookingId) {
        Booking booking = bookingRepository.findById(bookingId).orElse(null);
        // skip if booking not found
        if(booking == null){
            return false;
        }
        // skip if booking status is not confirm or cannot change to noShow
        BookingStatus currentStatus = booking.getStatus();
        if(currentStatus != BookingStatus.CONFIRMED
            || !currentStatus.canChangeTo(BookingStatus.NO_SHOW)
        ){
            return false;
        }

        //update to no_show
        booking.setStatus(BookingStatus.NO_SHOW);
        booking.setLastStatusTrigger(BookingStatusTrigger.SCHEDULER);
        booking.setLastStatusUpdatedAt(LocalDateTime.now());
        bookingRepository.save(booking);
        return true;
    }
}