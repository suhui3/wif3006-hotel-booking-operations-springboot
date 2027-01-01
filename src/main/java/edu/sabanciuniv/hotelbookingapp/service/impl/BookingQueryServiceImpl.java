package edu.sabanciuniv.hotelbookingapp.service.impl;

import edu.sabanciuniv.hotelbookingapp.domain.BookedNightsCounter;
import edu.sabanciuniv.hotelbookingapp.model.dto.BookingSummaryDTO;
import edu.sabanciuniv.hotelbookingapp.model.enums.BookingStatus;
import edu.sabanciuniv.hotelbookingapp.model.enums.RoomType;
import edu.sabanciuniv.hotelbookingapp.repository.BookingDataRepository;
import edu.sabanciuniv.hotelbookingapp.service.BookingQueryService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class BookingQueryServiceImpl implements BookingQueryService {

    private static final List<BookingStatus> STATUSES_HOLDING_ROOMS = Arrays.stream(BookingStatus.values())
            .filter(BookingStatus::holdsRooms)
            .toList();

    private final BookingDataRepository bookingDataRepository;

    private final BookedNightsCounter bookedNightsCounter = new BookedNightsCounter();

    @Override
    public Map<LocalDate, Integer> bookedRoomsPerNight(Long hotelId, RoomType roomType, LocalDate from, LocalDate to) {
        return bookedNightsCounter.count(bookingsHoldingRooms(hotelId, roomType, from, to), from, to);
    }

    @Override
    public List<BookingSummaryDTO> bookingsHoldingRooms(Long hotelId, RoomType roomType, LocalDate from, LocalDate to) {
        return bookingDataRepository.findOverlappingBookings(hotelId, roomType, STATUSES_HOLDING_ROOMS, from, to);
    }

    @Override
    public boolean isRoomOccupied(Long roomUnitId) {
        return bookingDataRepository.existsAssignmentWithStatus(roomUnitId, BookingStatus.CHECKED_IN);
    }

    @Override
    public boolean isBookingInStatus(Long bookingId, Long customerId, BookingStatus status) {
        return bookingDataRepository.existsBookingInStatus(bookingId, customerId, status);
    }

    @Override
    public boolean hasBookings(Long hotelId) {
        return bookingDataRepository.existsBookingAtHotel(hotelId);
    }

}
