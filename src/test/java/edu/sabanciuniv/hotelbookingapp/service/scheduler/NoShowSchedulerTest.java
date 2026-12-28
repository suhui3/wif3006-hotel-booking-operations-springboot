package edu.sabanciuniv.hotelbookingapp.service.scheduler;

import edu.sabanciuniv.hotelbookingapp.model.Booking;
import edu.sabanciuniv.hotelbookingapp.repository.BookingRepository;
import edu.sabanciuniv.hotelbookingapp.service.BookingService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.dao.OptimisticLockingFailureException;

import java.util.List;
import java.util.stream.LongStream;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(OutputCaptureExtension.class)
class NoShowSchedulerTest {

    private final BookingRepository bookingRepository = mock(BookingRepository.class);
    private final BookingService bookingService = mock(BookingService.class);
    private final noShowScheduler job = new noShowScheduler(bookingRepository, bookingService);

    @Test
    void oneFailureDoesNotStopTheOtherBookings(CapturedOutput output) {
        List<Booking> bookings = LongStream.rangeClosed(1, 4).mapToObj(id -> Booking.builder().id(id).build()).toList();
        when(bookingRepository.findByStatusAndCheckinDateBefore(any(), any())).thenReturn(bookings);
        doThrow(new RuntimeException("Database error")).when(bookingService).markNoShow(1L, null);
        doThrow(new IllegalStateException("Already checked in")).when(bookingService).markNoShow(2L, null);
        doThrow(new OptimisticLockingFailureException("Changed")).when(bookingService).markNoShow(3L, null);

        job.detectAndMarkNoShowBookings();

        verify(bookingService).markNoShow(4L, null);
        assertTrue(output.getOut().contains("processed: 4, updated: 1, skipped: 2, failed: 1"));
    }

}
