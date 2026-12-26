package edu.sabanciuniv.hotelbookingapp.model.enums;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RoomTypeTest {

    @Test
    void nextHigherTypesStartsWithTheNearestUpgrade() {
        assertEquals(List.of(RoomType.DOUBLE, RoomType.DELUXE, RoomType.SUITE), RoomType.SINGLE.nextHigherTypes());
        assertEquals(List.of(RoomType.SUITE), RoomType.DELUXE.nextHigherTypes());
    }

    @Test
    void suiteHasNoHigherType() {
        assertEquals(List.of(), RoomType.SUITE.nextHigherTypes());
    }

    @Test
    void capacityMatchesTheUseCases() {
        assertEquals(1, RoomType.SINGLE.getCapacity());
        assertEquals(2, RoomType.DOUBLE.getCapacity());
        assertEquals(2, RoomType.DELUXE.getCapacity());
        assertEquals(4, RoomType.SUITE.getCapacity());
    }

}
