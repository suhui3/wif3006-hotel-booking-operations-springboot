package edu.sabanciuniv.hotelbookingapp.service.impl;

import edu.sabanciuniv.hotelbookingapp.domain.OutOfOrderRules;
import edu.sabanciuniv.hotelbookingapp.exception.RoomNeededForBookingsException;
import edu.sabanciuniv.hotelbookingapp.model.OutOfOrderBlock;
import edu.sabanciuniv.hotelbookingapp.model.RoomUnit;
import edu.sabanciuniv.hotelbookingapp.model.dto.OutOfOrderBlockDTO;
import edu.sabanciuniv.hotelbookingapp.repository.HotelRepository;
import edu.sabanciuniv.hotelbookingapp.repository.OutOfOrderBlockRepository;
import edu.sabanciuniv.hotelbookingapp.repository.RoomUnitRepository;
import edu.sabanciuniv.hotelbookingapp.service.AvailabilityService;
import edu.sabanciuniv.hotelbookingapp.service.BookingQueryService;
import edu.sabanciuniv.hotelbookingapp.service.OutOfOrderService;
import jakarta.persistence.EntityNotFoundException;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
@RequiredArgsConstructor
@Slf4j
public class OutOfOrderServiceImpl implements OutOfOrderService {

    private final OutOfOrderBlockRepository outOfOrderBlockRepository;
    private final HotelRepository hotelRepository;
    private final RoomUnitRepository roomUnitRepository;
    private final AvailabilityService availabilityService;
    private final BookingQueryService bookingQueryService;

    private final OutOfOrderRules outOfOrderRules = new OutOfOrderRules();

    @Override
    @Transactional
    public OutOfOrderBlockDTO blockRoom(Long hotelId, Long managerId, Long unitId, LocalDate startDate, LocalDate endDate, String reason) {
        // Must be the first query of the transaction (see AvailabilityService.requireAvailable)
        lockHotel(hotelId, managerId);

        RoomUnit unit = roomUnitRepository.findByIdAndHotel_Id(unitId, hotelId)
                .orElseThrow(() -> new IllegalArgumentException("This room does not exist"));
        outOfOrderRules.checkNewBlock(startDate, endDate, reason, LocalDate.now(), outOfOrderBlockRepository.findBlocksOfUnit(unitId));
        if (bookingQueryService.isRoomOccupied(unitId)) {
            throw new IllegalArgumentException("Room " + unit.getRoomNumber() + " cannot be blocked. A guest is checked in to this room.");
        }
        requireSpareRoom(hotelId, unit, startDate, endDate);

        OutOfOrderBlock block = outOfOrderBlockRepository.save(OutOfOrderBlock.builder()
                .roomUnit(unit).startDate(startDate).endDate(endDate).reason(reason.strip()).build());
        log.info("Room {} of hotel ID {} is out of order: {}", unit.getRoomNumber(), hotelId, block);
        return new OutOfOrderBlockDTO(block.getId(), unit.getId(), unit.getRoomNumber(), unit.getRoomType(),
                block.getStartDate(), block.getEndDate(), block.getReason());
    }

    @Override
    @Transactional
    public void removeBlock(Long hotelId, Long managerId, Long blockId) {
        lockHotel(hotelId, managerId);
        LocalDate today = LocalDate.now();

        OutOfOrderBlock block = outOfOrderBlockRepository.findByIdAndRoomUnit_Hotel_Id(blockId, hotelId)
                .filter(found -> found.getEndDate().isAfter(today))
                .orElseThrow(() -> new IllegalArgumentException("This block has already ended or was removed"));

        if (block.getStartDate().isBefore(today)) {
            block.setEndDate(today);
            outOfOrderBlockRepository.save(block);
        } else {
            outOfOrderBlockRepository.delete(block);
        }
        log.info("Removed or ended a block of hotel ID {}: {}", hotelId, block);
    }

    @Override
    public List<OutOfOrderBlockDTO> findCurrentAndLaterBlocks(Long hotelId, Long managerId) {
        if (hotelRepository.findByIdAndHotelManager_Id(hotelId, managerId).isEmpty()) {
            throw new EntityNotFoundException("Hotel not found");
        }
        return outOfOrderBlockRepository.findCurrentAndLaterBlocks(hotelId, LocalDate.now());
    }

    @Override
    public Set<Long> blockedUnitIds(Long hotelId, LocalDate from, LocalDate to) {
        return outOfOrderBlockRepository.findBlockedUnitIds(hotelId, from, to);
    }

    // The room can only be blocked if a room of its type is free on every night
    private void requireSpareRoom(Long hotelId, RoomUnit unit, LocalDate startDate, LocalDate endDate) {
        Map<LocalDate, Integer> freeRooms = availabilityService.freeRoomsPerNight(hotelId, unit.getRoomType(), startDate, endDate);
        List<LocalDate> fullNights = freeRooms.keySet().stream().filter(night -> freeRooms.get(night) == 0).sorted().toList();
        if (fullNights.isEmpty()) {
            return;
        }
        log.info("Room {} of hotel ID {} cannot be blocked, no room is free on {}", unit.getRoomNumber(), hotelId, fullNights);
        throw new RoomNeededForBookingsException("Room " + unit.getRoomNumber() + " cannot be blocked. No "
                + unit.getRoomType().getDisplayName() + " room is free on " + fullNights.size() + " of these nights, the first is "
                + fullNights.get(0) + ".",
                outOfOrderRules.bookingsOnNights(
                        bookingQueryService.bookingsHoldingRooms(hotelId, unit.getRoomType(), startDate, endDate), fullNights));
    }

    private void lockHotel(Long hotelId, Long managerId) {
        hotelRepository.findByIdForUpdate(hotelId)
                .filter(found -> found.getHotelManager().getId().equals(managerId))
                .orElseThrow(() -> new EntityNotFoundException("Hotel not found"));
    }

}
