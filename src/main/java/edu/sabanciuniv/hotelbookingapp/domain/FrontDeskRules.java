package edu.sabanciuniv.hotelbookingapp.domain;

import edu.sabanciuniv.hotelbookingapp.model.dto.RoomSelectionDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.RoomUnitDTO;
import edu.sabanciuniv.hotelbookingapp.model.enums.RoomType;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * The rules for arrivals, departures and choosing rooms at check-in. Plain Java, so the same class can be used in
 * the OSGi version. Who may change a booking status, and when, is in {@link BookingStatusRules}.
 */
public class FrontDeskRules {

    /**
     * Whether a confirmed booking is in the arrivals list of a date. The list of today also has the late arrivals:
     * guests who should have come earlier and whose stay has not ended yet (UC-17 A2.1).
     */
    public boolean arrivesOn(LocalDate checkinDate, LocalDate checkoutDate, LocalDate date, LocalDate today) {
        return checkinDate.equals(date)
                || (date.equals(today) && checkinDate.isBefore(today) && checkoutDate.isAfter(today));
    }

    /**
     * Whether a checked-in booking is in the departures list of a date. The list of today also has the guests who
     * should have left earlier.
     */
    public boolean departsOn(LocalDate checkoutDate, LocalDate date, LocalDate today) {
        return checkoutDate.equals(date) || (date.equals(today) && isOverdue(checkoutDate, today));
    }

    public boolean isOverdue(LocalDate checkoutDate, LocalDate today) {
        return checkoutDate.isBefore(today);
    }

    /**
     * Nights between the actual check-in and the actual check-out, for the loyalty points (UC-03).
     */
    public long nightsStayed(LocalDate checkedInOn, LocalDate checkedOutOn) {
        return ChronoUnit.DAYS.between(checkedInOn, checkedOutOn);
    }

    /**
     * Number of booked rooms of each type. Types that are not booked are left out.
     */
    public Map<RoomType, Integer> roomsPerType(List<RoomSelectionDTO> roomSelections) {
        Map<RoomType, Integer> rooms = new EnumMap<>(RoomType.class);
        roomSelections.stream().filter(selection -> selection.getCount() > 0)
                .forEach(selection -> rooms.merge(selection.getRoomType(), selection.getCount(), Integer::sum));
        return rooms;
    }

    /**
     * A message for the first room type with too few ready rooms, or null if there are enough.
     */
    public String findShortage(Map<RoomType, Integer> bookedRooms, List<RoomUnitDTO> readyRooms) {
        for (Map.Entry<RoomType, Integer> booked : bookedRooms.entrySet()) {
            long ready = readyRooms.stream().filter(room -> room.getRoomType() == booked.getKey()).count();
            if (ready < booked.getValue()) {
                return "Not enough " + booked.getKey().getDisplayName() + " rooms are ready: "
                        + booked.getValue() + " needed, " + ready + " ready";
            }
        }
        return null;
    }

    /**
     * Checks that staff chose one different ready room of the right type for every booked room.
     *
     * @throws IllegalArgumentException if not. The message can be shown to the user.
     */
    public void checkChosenRooms(Map<RoomType, Integer> bookedRooms, List<RoomUnitDTO> readyRooms, List<Long> chosenUnitIds) {
        String shortage = findShortage(bookedRooms, readyRooms);
        if (shortage != null) {
            throw new IllegalArgumentException(shortage);
        }
        int roomCount = bookedRooms.values().stream().mapToInt(Integer::intValue).sum();
        if (chosenUnitIds == null || chosenUnitIds.size() != roomCount || chosenUnitIds.stream().anyMatch(Objects::isNull)) {
            throw new IllegalArgumentException("Choose a room number for every booked room");
        }
        if (new HashSet<>(chosenUnitIds).size() != roomCount) {
            throw new IllegalArgumentException("Choose a different room number for every booked room");
        }

        Map<RoomType, Integer> chosenRooms = new EnumMap<>(RoomType.class);
        for (Long unitId : chosenUnitIds) {
            RoomUnitDTO room = readyRooms.stream().filter(ready -> ready.getId().equals(unitId)).findFirst()
                    .orElseThrow(() -> new IllegalArgumentException("A chosen room is no longer available. Choose again."));
            chosenRooms.merge(room.getRoomType(), 1, Integer::sum);
        }
        if (!chosenRooms.equals(bookedRooms)) {
            throw new IllegalArgumentException("The chosen rooms do not match the booked room types");
        }
    }

}
