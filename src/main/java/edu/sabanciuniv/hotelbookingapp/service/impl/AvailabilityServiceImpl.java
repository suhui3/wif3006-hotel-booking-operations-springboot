package edu.sabanciuniv.hotelbookingapp.service.impl;

import edu.sabanciuniv.hotelbookingapp.domain.AvailabilityCalculator;
import edu.sabanciuniv.hotelbookingapp.exception.RoomsUnavailableException;
import edu.sabanciuniv.hotelbookingapp.model.dto.MonthlyAvailabilityDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.RoomSelectionDTO;
import edu.sabanciuniv.hotelbookingapp.model.enums.RoomType;
import edu.sabanciuniv.hotelbookingapp.repository.HotelRepository;
import edu.sabanciuniv.hotelbookingapp.repository.RoomUnitRepository;
import edu.sabanciuniv.hotelbookingapp.service.AvailabilityService;
import edu.sabanciuniv.hotelbookingapp.service.BookingQueryService;
import jakarta.persistence.EntityNotFoundException;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class AvailabilityServiceImpl implements AvailabilityService {

    private final HotelRepository hotelRepository;
    private final RoomUnitRepository roomUnitRepository;
    private final BookingQueryService bookingQueryService;

    private final AvailabilityCalculator availabilityCalculator = new AvailabilityCalculator();

    @Override
    public int availableUnits(Long hotelId, RoomType roomType, LocalDate night) {
        return availableForStay(hotelId, roomType, night, night.plusDays(1));
    }

    @Override
    public int availableForStay(Long hotelId, RoomType roomType, LocalDate checkinDate, LocalDate checkoutDate) {
        if (!checkoutDate.isAfter(checkinDate)) {
            throw new IllegalArgumentException("Check-out date must be after check-in date");
        }
        int numberedRooms = roomUnitRepository.countByHotel_IdAndRoomType(hotelId, roomType);
        return availabilityCalculator.freeRoomsForStay(
                freeRoomsPerNight(hotelId, roomType, numberedRooms, checkinDate, checkoutDate));
    }

    @Override
    public MonthlyAvailabilityDTO monthlyAvailability(Long hotelId, Long managerId, YearMonth month) {
        if (hotelRepository.findByIdAndHotelManager_Id(hotelId, managerId).isEmpty()) {
            throw new EntityNotFoundException("Hotel not found");
        }

        LocalDate from = month.atDay(1);
        LocalDate to = month.plusMonths(1).atDay(1);
        List<MonthlyAvailabilityDTO.Row> rows = new ArrayList<>();
        for (RoomType roomType : RoomType.values()) {
            int numberedRooms = roomUnitRepository.countByHotel_IdAndRoomType(hotelId, roomType);
            if (numberedRooms > 0) {
                rows.add(new MonthlyAvailabilityDTO.Row(roomType, numberedRooms,
                        List.copyOf(freeRoomsPerNight(hotelId, roomType, numberedRooms, from, to).values())));
            }
        }
        return new MonthlyAvailabilityDTO(month, from.datesUntil(to).toList(), rows);
    }

    @Override
    @Transactional(Transactional.TxType.MANDATORY)
    public void requireAvailable(Long hotelId, LocalDate checkinDate, LocalDate checkoutDate, List<RoomSelectionDTO> roomSelections) {
        hotelRepository.findByIdForUpdate(hotelId)
                .orElseThrow(() -> new EntityNotFoundException("Hotel not found"));

        // Add up the selections first, in case the same room type was sent twice
        Map<RoomType, Long> requestedRooms = roomSelections.stream()
                .filter(selection -> selection.getCount() > 0)
                .collect(Collectors.groupingBy(RoomSelectionDTO::getRoomType, TreeMap::new,
                        Collectors.summingLong(RoomSelectionDTO::getCount)));

        requestedRooms.forEach((roomType, requested) -> {
            int available = availableForStay(hotelId, roomType, checkinDate, checkoutDate);
            if (requested > available) {
                log.info("Hotel ID {} has {} {} room(s) free from {} to {}, but {} were requested",
                        hotelId, available, roomType, checkinDate, checkoutDate, requested);
                throw new RoomsUnavailableException(available == 0
                        ? roomType.getDisplayName() + " rooms are sold out for these dates. Please choose another room type or other dates."
                        : "Only " + available + " " + roomType.getDisplayName() + " room(s) left for these dates. Please choose again.");
            }
        });
    }

    private Map<LocalDate, Integer> freeRoomsPerNight(Long hotelId, RoomType roomType, int numberedRooms, LocalDate from, LocalDate to) {
        // UC-08 will add the out-of-order rooms here
        return availabilityCalculator.freeRoomsPerNight(numberedRooms, Map.of(),
                bookingQueryService.bookedRoomsPerNight(hotelId, roomType, from, to));
    }

}
