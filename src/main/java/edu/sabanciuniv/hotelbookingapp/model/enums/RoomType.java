package edu.sabanciuniv.hotelbookingapp.model.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

@Getter
@AllArgsConstructor
public enum RoomType {

    SINGLE("Single", 1, 1),
    DOUBLE("Double", 2, 2),
    DELUXE("Deluxe", 2, 3),
    SUITE("Suite", 4, 4);

    private final String displayName;

    private final int capacity;

    // Position in the upgrade order. A higher rank is a better room.
    private final int rank;

    /**
     * Room types ranked above this one, nearest upgrade first.
     */
    public List<RoomType> nextHigherTypes() {
        return Arrays.stream(values())
                .filter(type -> type.rank > rank)
                .sorted(Comparator.comparingInt(RoomType::getRank))
                .toList();
    }

}
