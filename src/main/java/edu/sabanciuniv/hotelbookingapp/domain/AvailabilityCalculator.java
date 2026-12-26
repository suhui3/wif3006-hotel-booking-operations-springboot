package edu.sabanciuniv.hotelbookingapp.domain;

import java.time.LocalDate;
import java.util.Map;
import java.util.TreeMap;

/**
 * The availability formula. Plain Java, so the same class can be used in the OSGi version.
 */
public class AvailabilityCalculator {

    /**
     * Free rooms on each night in bookedPerNight: numbered rooms - out of order - booked, and never below 0.
     * A night that is missing from outOfOrderPerNight has no rooms out of order.
     */
    public Map<LocalDate, Integer> freeRoomsPerNight(int numberedRooms, Map<LocalDate, Integer> outOfOrderPerNight,
                                                     Map<LocalDate, Integer> bookedPerNight) {
        Map<LocalDate, Integer> freeRooms = new TreeMap<>();
        bookedPerNight.forEach((night, booked) ->
                freeRooms.put(night, Math.max(0, numberedRooms - outOfOrderPerNight.getOrDefault(night, 0) - booked)));
        return freeRooms;
    }

    /**
     * A guest keeps the same rooms for the whole stay, so the night with the fewest free rooms decides.
     */
    public int freeRoomsForStay(Map<LocalDate, Integer> freeRoomsPerNight) {
        return freeRoomsPerNight.values().stream()
                .mapToInt(Integer::intValue)
                .min()
                .orElseThrow(() -> new IllegalArgumentException("A stay needs at least one night"));
    }

}
