package edu.sabanciuniv.hotelbookingapp.service.scheduler;

import java.time.LocalDate;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import edu.sabanciuniv.hotelbookingapp.model.Booking;
import edu.sabanciuniv.hotelbookingapp.model.enums.BookingStatus;
import edu.sabanciuniv.hotelbookingapp.repository.BookingRepository;
import edu.sabanciuniv.hotelbookingapp.service.BookingStatusService;
import java.util.List;
import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
@Slf4j
public class noShowScheduler {
    private final BookingRepository bookingRepository;
    private final BookingStatusService bookingStatusService;

    @Scheduled(cron = "0 0 1 * * ?", zone = "Asia/Kuala_Lumpur")
    //@Scheduled(fixedRate = 15000)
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
                boolean success = bookingStatusService.markNoShowByScheduler(booking.getId());
                if(success){
                    updated++;
                }else{
                    skipped++;
                }
            }catch(Exception error){
                failed++;
                log.error("Failed to mark booking ID : {} as NO_SHOW: {}", booking.getId(), error.getMessage());

            }
        }
        log.info("No-Show scan summary - processed: {}, updated: {}, skipped: {}, failed: {}", processed, updated, skipped, failed);
    }
}
