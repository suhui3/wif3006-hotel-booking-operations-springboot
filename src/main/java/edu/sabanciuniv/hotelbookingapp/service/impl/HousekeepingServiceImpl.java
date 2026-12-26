package edu.sabanciuniv.hotelbookingapp.service.impl;

import edu.sabanciuniv.hotelbookingapp.domain.RoomStatusRules;
import edu.sabanciuniv.hotelbookingapp.model.dto.RoomBoardDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.RoomBoardRowDTO;
import edu.sabanciuniv.hotelbookingapp.model.enums.BookingStatus;
import edu.sabanciuniv.hotelbookingapp.model.enums.HousekeepingStatus;
import edu.sabanciuniv.hotelbookingapp.model.enums.RoomStatus;
import edu.sabanciuniv.hotelbookingapp.model.enums.RoomType;
import edu.sabanciuniv.hotelbookingapp.repository.RoomAssignmentRepository;
import edu.sabanciuniv.hotelbookingapp.service.HousekeepingService;
import edu.sabanciuniv.hotelbookingapp.service.OutOfOrderService;
import edu.sabanciuniv.hotelbookingapp.service.RoomUnitService;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
@Slf4j
public class HousekeepingServiceImpl implements HousekeepingService {

    private final RoomUnitService roomUnitService;
    private final OutOfOrderService outOfOrderService;
    private final RoomAssignmentRepository roomAssignmentRepository;

    private final RoomStatusRules roomStatusRules = new RoomStatusRules();

    @Override
    @Transactional
    public RoomBoardDTO board(Long hotelId, RoomStatus status, RoomType roomType) {
        List<RoomBoardRowDTO> allRooms = findRooms(hotelId);
        return RoomBoardDTO.builder()
                .totalRooms(allRooms.size())
                .roomsPerStatus(roomStatusRules.countPerStatus(allRooms.stream().map(RoomBoardRowDTO::getStatus).toList()))
                .rooms(allRooms.stream()
                        .filter(room -> status == null || room.getStatus() == status)
                        .filter(room -> roomType == null || room.getRoomType() == roomType)
                        .toList())
                .build();
    }

    @Override
    @Transactional
    public String markClean(Long hotelId, Long unitId) {
        RoomBoardRowDTO room = findRooms(hotelId).stream()
                .filter(found -> found.getUnitId().equals(unitId))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("This room does not belong to your hotel"));
        if (room.getStatus() != RoomStatus.DIRTY) {
            throw new IllegalArgumentException("Room " + room.getRoomNumber() + " is no longer Dirty. Its status is now "
                    + room.getStatus().getDisplayName() + ".");
        }

        roomUnitService.updateHousekeepingStatus(unitId, HousekeepingStatus.CLEAN);
        log.info("Room {} of hotel ID {} was cleaned", room.getRoomNumber(), hotelId);
        return room.getRoomNumber();
    }

    private List<RoomBoardRowDTO> findRooms(Long hotelId) {
        LocalDate today = LocalDate.now();
        Set<Long> blocked = outOfOrderService.blockedUnitIds(hotelId, today, today.plusDays(1));
        Set<Long> occupied = roomAssignmentRepository.findUnitIdsByBookingStatus(hotelId, BookingStatus.CHECKED_IN);

        return roomUnitService.findUnits(hotelId).stream()
                .map(unit -> new RoomBoardRowDTO(unit.getId(), unit.getRoomNumber(), unit.getRoomType(),
                        roomStatusRules.statusOf(blocked.contains(unit.getId()), occupied.contains(unit.getId()),
                                unit.getHousekeepingStatus())))
                .toList();
    }

}
