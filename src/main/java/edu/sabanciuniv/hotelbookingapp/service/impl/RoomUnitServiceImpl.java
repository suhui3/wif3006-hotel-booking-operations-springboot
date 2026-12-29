package edu.sabanciuniv.hotelbookingapp.service.impl;

import edu.sabanciuniv.hotelbookingapp.domain.RoomNumbering;
import edu.sabanciuniv.hotelbookingapp.model.Hotel;
import edu.sabanciuniv.hotelbookingapp.model.RoomUnit;
import edu.sabanciuniv.hotelbookingapp.model.dto.RoomUnitDTO;
import edu.sabanciuniv.hotelbookingapp.model.enums.HousekeepingStatus;
import edu.sabanciuniv.hotelbookingapp.model.enums.RoomType;
import edu.sabanciuniv.hotelbookingapp.repository.HotelRepository;
import edu.sabanciuniv.hotelbookingapp.repository.RoomUnitRepository;
import edu.sabanciuniv.hotelbookingapp.service.RoomUnitService;
import jakarta.persistence.EntityNotFoundException;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class RoomUnitServiceImpl implements RoomUnitService {

    private final RoomUnitRepository roomUnitRepository;
    private final HotelRepository hotelRepository;

    private final RoomNumbering roomNumbering = new RoomNumbering();

    @Override
    @Transactional
    public void createInitialUnits(Long hotelId, Map<RoomType, Integer> roomCounts) {
        Hotel hotel = hotelRepository.findById(hotelId)
                .orElseThrow(() -> new EntityNotFoundException("Hotel not found"));
        Set<String> usedNumbers = findUsedNumbers(hotelId);

        for (RoomType roomType : RoomType.values()) {
            List<String> numbers = roomNumbering.nextNumbers(roomType, roomCounts.getOrDefault(roomType, 0), usedNumbers);
            saveUnits(hotel, roomType, numbers);
            usedNumbers.addAll(numbers);
        }
        log.info("Created the numbered rooms of hotel ID {}: {}", hotelId, roomCounts);
    }

    @Override
    @Transactional
    public List<RoomUnitDTO> addUnits(Long hotelId, Long managerId, RoomType roomType, List<String> roomNumbers) {
        Hotel hotel = hotelRepository.findByIdAndHotelManager_Id(hotelId, managerId)
                .orElseThrow(() -> new EntityNotFoundException("Hotel not found"));

        boolean hasPrice = hotel.getRooms().stream()
                .anyMatch(room -> room.getRoomType() == roomType && room.getPricePerNight() > 0);
        if (!hasPrice) {
            throw new IllegalArgumentException("Set a price for " + roomType.getDisplayName() + " rooms before adding them");
        }
        if (roomNumbers.isEmpty()) {
            throw new IllegalArgumentException("Enter at least one room number");
        }

        // Check every number before saving, so a rejected number leaves nothing saved
        List<String> numbers = roomNumbers.stream().map(roomNumbering::normalise).toList();
        Set<String> usedNumbers = findUsedNumbers(hotelId);
        for (String number : numbers) {
            if (!usedNumbers.add(number)) {
                throw new IllegalArgumentException("Room number " + number + " is already used in this hotel");
            }
        }

        List<RoomUnit> units = saveUnits(hotel, roomType, numbers);
        log.info("Added {} {} room(s) to hotel ID {}", units.size(), roomType, hotelId);
        return units.stream().map(this::mapRoomUnitToDto).toList();
    }

    @Override
    @Transactional
    public List<RoomUnitDTO> findUnits(Long hotelId) {
        return roomUnitRepository.findByHotel_Id(hotelId).stream()
                .map(this::mapRoomUnitToDto)
                // Shorter numbers first, because as text "1001" comes before "101"
                .sorted(Comparator.comparing(RoomUnitDTO::getRoomType)
                        .thenComparing(unit -> unit.getRoomNumber().length())
                        .thenComparing(RoomUnitDTO::getRoomNumber))
                .toList();
    }

    @Override
    @Transactional
    public void updateHousekeepingStatus(Long unitId, HousekeepingStatus status) {
        RoomUnit unit = roomUnitRepository.findById(unitId)
                .orElseThrow(() -> new EntityNotFoundException("Room not found"));
        unit.setHousekeepingStatus(status);
        roomUnitRepository.save(unit);
        log.info("Room unit ID {} is now {}", unitId, status);
    }

    // Locks the hotel row, the same lock as for a new booking or room block. Without a transaction of the caller the
    // lock would end at once, so that is an error.
    @Override
    @Transactional(Transactional.TxType.MANDATORY)
    public void lockRooms(Long hotelId) {
        hotelRepository.findByIdForUpdate(hotelId)
                .orElseThrow(() -> new EntityNotFoundException("Hotel not found"));
    }

    private Set<String> findUsedNumbers(Long hotelId) {
        return roomUnitRepository.findByHotel_Id(hotelId).stream()
                .map(RoomUnit::getRoomNumber)
                .collect(Collectors.toSet());
    }

    private List<RoomUnit> saveUnits(Hotel hotel, RoomType roomType, List<String> numbers) {
        return roomUnitRepository.saveAll(numbers.stream()
                .map(number -> RoomUnit.builder().hotel(hotel).roomType(roomType).roomNumber(number).build())
                .toList());
    }

    private RoomUnitDTO mapRoomUnitToDto(RoomUnit unit) {
        return RoomUnitDTO.builder()
                .id(unit.getId())
                .hotelId(unit.getHotel().getId())
                .roomType(unit.getRoomType())
                .roomNumber(unit.getRoomNumber())
                .housekeepingStatus(unit.getHousekeepingStatus())
                .build();
    }

}
