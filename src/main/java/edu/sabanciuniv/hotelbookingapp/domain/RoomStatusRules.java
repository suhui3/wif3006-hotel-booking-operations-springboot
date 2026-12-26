package edu.sabanciuniv.hotelbookingapp.domain;

import edu.sabanciuniv.hotelbookingapp.model.enums.HousekeepingStatus;
import edu.sabanciuniv.hotelbookingapp.model.enums.RoomStatus;

import java.util.Collection;
import java.util.EnumMap;
import java.util.Map;

/**
 * The rules of the room status board. Plain Java, so the same class can be used in the OSGi version.
 */
public class RoomStatusRules {

    /**
     * The one status shown for a room: Out of Order first, then Occupied, then the saved Clean or Dirty.
     */
    public RoomStatus statusOf(boolean blockedToday, boolean occupied, HousekeepingStatus savedStatus) {
        if (blockedToday) {
            return RoomStatus.OUT_OF_ORDER;
        }
        if (occupied) {
            return RoomStatus.OCCUPIED;
        }
        return savedStatus == HousekeepingStatus.DIRTY ? RoomStatus.DIRTY : RoomStatus.CLEAN;
    }

    /**
     * Number of rooms in every status. A status without rooms has 0.
     */
    public Map<RoomStatus, Integer> countPerStatus(Collection<RoomStatus> statuses) {
        Map<RoomStatus, Integer> counts = new EnumMap<>(RoomStatus.class);
        for (RoomStatus status : RoomStatus.values()) {
            counts.put(status, 0);
        }
        statuses.forEach(status -> counts.merge(status, 1, Integer::sum));
        return counts;
    }

}
