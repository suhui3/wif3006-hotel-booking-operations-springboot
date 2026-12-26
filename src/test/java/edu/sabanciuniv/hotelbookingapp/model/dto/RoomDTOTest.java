package edu.sabanciuniv.hotelbookingapp.model.dto;

import edu.sabanciuniv.hotelbookingapp.model.enums.RoomType;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RoomDTOTest {

    private static ValidatorFactory factory;
    private static Validator validator;

    @BeforeAll
    static void createValidator() {
        factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @AfterAll
    static void closeFactory() {
        factory.close();
    }

    @Test
    void typeWithRoomsNeedsAPriceAboveZero() {
        assertEquals(Set.of("priceSetForRooms"), invalidFields(5, 0.0));
        assertEquals(Set.of(), invalidFields(5, 0.01));
    }

    @Test
    void typeWithoutRoomsMayHaveNoPrice() {
        assertEquals(Set.of(), invalidFields(0, 0.0));
    }

    @Test
    void missingOrNegativeValuesAreReportedOnce() {
        assertEquals(Set.of("roomCount", "pricePerNight"), invalidFields(null, null));
        assertEquals(Set.of("roomCount"), invalidFields(-1, 100.0));
    }

    private Set<String> invalidFields(Integer roomCount, Double price) {
        return validator.validate(new RoomDTO(null, null, RoomType.SUITE, roomCount, price)).stream()
                .map(violation -> violation.getPropertyPath().toString())
                .collect(Collectors.toSet());
    }

}
