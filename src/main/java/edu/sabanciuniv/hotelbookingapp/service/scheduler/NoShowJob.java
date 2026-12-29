package edu.sabanciuniv.hotelbookingapp.service.scheduler;

import java.time.LocalDate;

import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import edu.sabanciuniv.hotelbookingapp.model.Booking;
import edu.sabanciuniv.hotelbookingapp.model.enums.BookingStatus;
import edu.sabanciuniv.hotelbookingapp.repository.BookingRepository;
import edu.sabanciuniv.hotelbookingapp.service.BookingService;
import jakarta.persistence.EntityNotFoundException;
import java.util.List;
import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
@Slf4j
public class NoShowJob {
    private final BookingRepository bookingRepository;
    private final BookingService bookingService;

    // Every day at 12:00 in the time zone of the server, which LocalDate.now() uses too. Not at night, so that
    // guests who arrive after midnight can still check in (UC-17 A2.1).
    // Set booking.no-show.cron to run it at another time, for example in a demo.
    @Scheduled(cron = "${booking.no-show.cron:0 0 12 * * ?}")
    public void detectAndMarkNoShowBookings(){
        List<Booking> overdueBookings = bookingRepository.findByStatusAndCheckinDateBefore(BookingStatus.CONFIRMED, LocalDate.now());
        if(overdueBookings.isEmpty()){
            log.info("No-show scan completed: 0 no-show bookings were identified");
            return;
        }
        int processed = overdueBookings.size();
        int updated = 0;
        int skipped = 0;
        int failed = 0;
        for (Booking booking: overdueBookings){
            try{
                // Each call has its own transaction, because this method has none
                bookingService.markNoShow(booking.getId(), null);
                updated++;
            }catch(IllegalStateException | EntityNotFoundException | OptimisticLockingFailureException error){
                // The booking was changed or deleted after the query above, for example by a check-in
                skipped++;
                log.info("Skipped booking ID : {}: {}", booking.getId(), error.getMessage());
            }catch(Exception error){
                failed++;
                log.error("Failed to mark booking ID : {} as NO_SHOW: {}", booking.getId(), error.getMessage());

            }
        }
        log.info("No-Show scan summary - processed: {}, updated: {}, skipped: {}, failed: {}", processed, updated, skipped, failed);
    }
}
