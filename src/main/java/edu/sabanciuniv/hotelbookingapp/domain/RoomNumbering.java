package edu.sabanciuniv.hotelbookingapp.domain;

import edu.sabanciuniv.hotelbookingapp.model.enums.RoomType;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Rules for room numbers. Plain Java, so the same class can be used in the OSGi version.
 */
public class RoomNumbering {

    private static final String VALID_NUMBER = "[A-Z0-9-]{1,10}";

    /**
     * Numbers for new rooms, counting up from rank x 100 + 1 (Single 101, Double 201, ...).
     * A number in usedNumbers is skipped, so a type with more than 100 rooms can run into the next hundred.
     */
    public List<String> nextNumbers(RoomType roomType, int count, Set<String> usedNumbers) {
        List<String> numbers = new ArrayList<>();
        for (int next = roomType.getRank() * 100 + 1; numbers.size() < count; next++) {
            String number = String.valueOf(next);
            if (!usedNumbers.contains(number)) {
                numbers.add(number);
            }
        }
        return numbers;
    }

    /**
     * Room number as it is stored: no spaces around it, and capital letters ("12a" and "12A" are the same room).
     */
    public String normalise(String roomNumber) {
        String number = roomNumber == null ? "" : roomNumber.trim().toUpperCase();
        if (!number.matches(VALID_NUMBER)) {
            throw new IllegalArgumentException("Room number '" + number + "' must be 1 to 10 letters, digits or hyphens");
        }
        return number;
    }

}
