package edu.sabanciuniv.hotelbookingapp.service.impl;

import edu.sabanciuniv.hotelbookingapp.domain.BookingStatusRules;
import edu.sabanciuniv.hotelbookingapp.domain.FrontDeskRules;
import edu.sabanciuniv.hotelbookingapp.domain.RoomStatusRules;
import edu.sabanciuniv.hotelbookingapp.exception.BillGenerationException;
import edu.sabanciuniv.hotelbookingapp.model.Booking;
import edu.sabanciuniv.hotelbookingapp.model.RoomAssignment;
import edu.sabanciuniv.hotelbookingapp.model.RoomUnit;
import edu.sabanciuniv.hotelbookingapp.model.dto.AssignedRoomDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.BookingDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.CheckOutResultDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.FrontDeskDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.FrontDeskRowDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.RoomSlotDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.RoomUnitDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.StaffBookingDTO;
import edu.sabanciuniv.hotelbookingapp.model.enums.BookingStatus;
import edu.sabanciuniv.hotelbookingapp.model.enums.BookingStatusTrigger;
import edu.sabanciuniv.hotelbookingapp.model.enums.HousekeepingStatus;
import edu.sabanciuniv.hotelbookingapp.model.enums.RoomStatus;
import edu.sabanciuniv.hotelbookingapp.model.enums.RoomType;
import edu.sabanciuniv.hotelbookingapp.repository.RoomAssignmentRepository;
import edu.sabanciuniv.hotelbookingapp.service.BillService;
import edu.sabanciuniv.hotelbookingapp.service.BookingService;
import edu.sabanciuniv.hotelbookingapp.service.FrontDeskService;
import edu.sabanciuniv.hotelbookingapp.service.LoyaltyService;
import edu.sabanciuniv.hotelbookingapp.service.OutOfOrderService;
import edu.sabanciuniv.hotelbookingapp.service.RoomUnitService;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class FrontDeskServiceImpl implements FrontDeskService {

    private final BookingService bookingService;
    private final RoomUnitService roomUnitService;
    private final OutOfOrderService outOfOrderService;
    private final LoyaltyService loyaltyService;
    private final BillService billService;
    private final RoomAssignmentRepository roomAssignmentRepository;
    private final EntityManager entityManager;
    private final TransactionTemplate transactionTemplate;

    private final FrontDeskRules frontDeskRules = new FrontDeskRules();
    private final RoomStatusRules roomStatusRules = new RoomStatusRules();
    private final BookingStatusRules bookingStatusRules = new BookingStatusRules();

    @Override
    @Transactional(readOnly = true)
    public FrontDeskDTO arrivalsAndDepartures(Long hotelId, LocalDate date) {
        LocalDate today = LocalDate.now();
        List<BookingDTO> arrivals = bookingService.findByHotelAndStatus(hotelId, BookingStatus.CONFIRMED).stream()
                .filter(booking -> frontDeskRules.arrivesOn(booking.getCheckinDate(), booking.getCheckoutDate(), date, today))
                .sorted(Comparator.comparing(BookingDTO::getCheckinDate).thenComparing(BookingDTO::getCustomerName))
                .toList();
        List<BookingDTO> departures = bookingService.findByHotelAndStatus(hotelId, BookingStatus.CHECKED_IN).stream()
                .filter(booking -> frontDeskRules.departsOn(booking.getCheckoutDate(), date, today))
                .sorted(Comparator.comparing(BookingDTO::getCheckoutDate).thenComparing(BookingDTO::getCustomerName))
                .toList();

        Map<Long, List<String>> roomNumbers = findRoomNumbers(departures.stream().map(BookingDTO::getId).toList());

        return FrontDeskDTO.builder()
                .date(date)
                .arrivals(arrivals.stream().map(booking -> new FrontDeskRowDTO(booking, List.of(), false)).toList())
                .departures(departures.stream().map(booking -> new FrontDeskRowDTO(booking,
                        roomNumbers.getOrDefault(booking.getId(), List.of()),
                        frontDeskRules.isOverdue(booking.getCheckoutDate(), today))).toList())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public Map<Long, List<String>> findRoomNumbers(Collection<Long> bookingIds) {
        if (bookingIds.isEmpty()) {
            return Map.of();
        }
        return roomAssignmentRepository.findRoomsOfBookings(bookingIds).stream()
                .collect(Collectors.groupingBy(AssignedRoomDTO::getBookingId,
                        Collectors.mapping(AssignedRoomDTO::getRoomNumber, Collectors.toList())));
    }

    @Override
    @Transactional(readOnly = true)
    public StaffBookingDTO findBooking(Long hotelId, Long bookingId) {
        LocalDate today = LocalDate.now();
        BookingDTO booking = requireBooking(hotelId, bookingId);

        StaffBookingDTO result = StaffBookingDTO.builder()
                .booking(booking)
                .roomNumbers(findRoomNumbers(bookingId))
                .roomSlots(List.of())
                .build();
        if (booking.getStatus() == BookingStatus.CONFIRMED) {
            result.setCheckInProblem(findProblem(booking, BookingStatus.CHECKED_IN));
            result.setCheckInAllowed(result.getCheckInProblem() == null);
            if (result.isCheckInAllowed()) {
                Map<RoomType, Integer> bookedRooms = frontDeskRules.roomsPerType(booking.getRoomSelections());
                List<RoomUnitDTO> readyRooms = findReadyRooms(hotelId, today, booking.getCheckoutDate());
                result.setRoomShortage(frontDeskRules.findShortage(bookedRooms, readyRooms));
                result.setRoomSlots(createSlots(bookedRooms, readyRooms));
            }
        } else if (booking.getStatus() == BookingStatus.CHECKED_IN) {
            result.setCheckOutAllowed(findProblem(booking, BookingStatus.CHECKED_OUT) == null);
            result.setEarlyCheckOut(today.isBefore(booking.getCheckoutDate()));
            result.setOverdue(frontDeskRules.isOverdue(booking.getCheckoutDate(), today));
            result.setNightsStayed(nightsStayed(booking, today));
        } else if (booking.getStatus() == BookingStatus.CHECKED_OUT && booking.getCheckedOutAt() != null) {
            result.setNightsStayed(nightsStayed(booking, booking.getCheckedOutAt().toLocalDate()));
        }
        if (booking.getStatus() == BookingStatus.CHECKED_IN || booking.getStatus() == BookingStatus.CHECKED_OUT) {
            addBill(result, hotelId);
        }
        return result;
    }

    // E3.1: without a bill the booking is still shown, but the guest cannot be checked out
    private void addBill(StaffBookingDTO result, Long hotelId) {
        Long bookingId = result.getBooking().getId();
        try {
            result.setBill(billService.generateBillForHotel(bookingId, hotelId));
        } catch (BillGenerationException e) {
            log.error("The bill of booking ID {} could not be generated: {}", bookingId, e.getMessage());
            result.setBillProblem(e.getMessage());
            result.setCheckOutAllowed(false);
        }
    }

    @Override
    @Transactional
    public List<String> checkIn(Long hotelId, Long bookingId, Long staffUserId, List<Long> unitIds) {
        // Must be the first query of the transaction
        roomUnitService.lockRooms(hotelId);

        BookingDTO booking = requireBooking(hotelId, bookingId);
        requireAllowed(booking, BookingStatus.CHECKED_IN);
        List<RoomUnitDTO> readyRooms = findReadyRooms(hotelId, LocalDate.now(), booking.getCheckoutDate());
        frontDeskRules.checkChosenRooms(frontDeskRules.roomsPerType(booking.getRoomSelections()), readyRooms, unitIds);

        bookingService.changeStatus(bookingId, BookingStatus.CHECKED_IN, staffUserId);
        roomAssignmentRepository.saveAll(unitIds.stream()
                .map(unitId -> RoomAssignment.builder()
                        .booking(entityManager.getReference(Booking.class, bookingId))
                        .roomUnit(entityManager.getReference(RoomUnit.class, unitId))
                        .build())
                .toList());

        List<String> roomNumbers = readyRooms.stream()
                .filter(room -> unitIds.contains(room.getId()))
                .map(RoomUnitDTO::getRoomNumber)
                .toList();
        log.info("Booking ID {} is checked in to rooms {} of hotel ID {}", bookingId, roomNumbers, hotelId);
        return roomNumbers;
    }

    // Not @Transactional: the points are awarded after the check-out is saved
    @Override
    public CheckOutResultDTO checkOut(Long hotelId, Long bookingId, Long staffUserId) {
        BookingDTO booking = transactionTemplate.execute(status -> saveCheckOut(hotelId, bookingId, staffUserId));
        Long nights = nightsStayed(booking, booking.getCheckedOutAt().toLocalDate());

        return CheckOutResultDTO.builder()
                .roomNumbers(findRoomNumbers(bookingId))
                .nightsStayed(nights)
                .pointsEarned(awardPoints(booking, nights))
                .build();
    }

    private BookingDTO saveCheckOut(Long hotelId, Long bookingId, Long staffUserId) {
        requireAllowed(requireBooking(hotelId, bookingId), BookingStatus.CHECKED_OUT);
        List<AssignedRoomDTO> rooms = roomAssignmentRepository.findRoomsOfBookings(List.of(bookingId));
        if (rooms.isEmpty()) {
            throw new IllegalStateException("No room is assigned to this booking");
        }
        // E3.1: throws BillGenerationException if there is no bill, so the booking stays checked in
        billService.generateBillForHotel(bookingId, hotelId);

        BookingDTO booking = bookingService.changeStatus(bookingId, BookingStatus.CHECKED_OUT, staffUserId);
        rooms.forEach(room -> roomUnitService.updateHousekeepingStatus(room.getUnitId(), HousekeepingStatus.DIRTY));
        log.info("Booking ID {} of hotel ID {} is checked out", bookingId, hotelId);
        return booking;
    }

    // E7.1: the check-out is complete, so an error here is only logged and shown to staff
    private Long awardPoints(BookingDTO booking, Long nights) {
        if (nights == null) {
            log.error("The loyalty points of booking ID {} were not awarded: the check-in time is unknown", booking.getId());
            return null;
        }
        try {
            return loyaltyService.awardForStay(booking.getCustomerId(), booking.getId(), nights);
        } catch (RuntimeException e) {
            log.error("The loyalty points of booking ID {} were not awarded", booking.getId(), e);
            return null;
        }
    }

    private BookingDTO requireBooking(Long hotelId, Long bookingId) {
        BookingDTO booking = bookingService.findBookingById(bookingId);
        if (!booking.getHotelId().equals(hotelId)) {
            throw new EntityNotFoundException("Booking ID " + bookingId + " is not at hotel ID " + hotelId);
        }
        return booking;
    }

    private void requireAllowed(BookingDTO booking, BookingStatus newStatus) {
        bookingStatusRules.checkChange(booking.getStatus(), newStatus, BookingStatusTrigger.STAFF,
                booking.getCheckinDate(), booking.getCheckoutDate(), LocalDate.now());
    }

    private String findProblem(BookingDTO booking, BookingStatus newStatus) {
        try {
            requireAllowed(booking, newStatus);
            return null;
        } catch (IllegalStateException e) {
            return e.getMessage();
        }
    }

    // Clean, not occupied, and not out of order on any remaining night
    private List<RoomUnitDTO> findReadyRooms(Long hotelId, LocalDate today, LocalDate checkoutDate) {
        Set<Long> blocked = outOfOrderService.blockedUnitIds(hotelId, today, checkoutDate);
        Set<Long> occupied = roomAssignmentRepository.findUnitIdsByBookingStatus(hotelId, BookingStatus.CHECKED_IN);
        return roomUnitService.findUnits(hotelId).stream()
                .filter(unit -> roomStatusRules.statusOf(blocked.contains(unit.getId()), occupied.contains(unit.getId()),
                        unit.getHousekeepingStatus()) == RoomStatus.CLEAN)
                .toList();
    }

    private List<RoomSlotDTO> createSlots(Map<RoomType, Integer> bookedRooms, List<RoomUnitDTO> readyRooms) {
        List<RoomSlotDTO> slots = new ArrayList<>();
        bookedRooms.forEach((roomType, count) -> {
            List<RoomUnitDTO> choices = readyRooms.stream().filter(room -> room.getRoomType() == roomType).toList();
            for (int i = 0; i < count; i++) {
                slots.add(new RoomSlotDTO(roomType, choices));
            }
        });
        return slots;
    }

    private List<String> findRoomNumbers(Long bookingId) {
        return roomAssignmentRepository.findRoomsOfBookings(List.of(bookingId)).stream()
                .map(AssignedRoomDTO::getRoomNumber)
                .toList();
    }

    // Null for a booking from before the check-in time was recorded
    private Long nightsStayed(BookingDTO booking, LocalDate checkedOutOn) {
        if (booking.getCheckedInAt() == null) {
            return null;
        }
        return frontDeskRules.nightsStayed(booking.getCheckedInAt().toLocalDate(), checkedOutOn);
    }

}
