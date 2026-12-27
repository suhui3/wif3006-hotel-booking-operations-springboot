package edu.sabanciuniv.hotelbookingapp.model.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * What the room status board shows. Only Clean and Dirty are stored (see {@link HousekeepingStatus}), the other
 * two are worked out when the board is read.
 */
@Getter
@AllArgsConstructor
public enum RoomStatus {

    CLEAN("Clean"),
    DIRTY("Dirty"),
    OCCUPIED("Occupied"),
    OUT_OF_ORDER("Out of Order");

    private final String displayName;

}
