package edu.sabanciuniv.hotelbookingapp.domain;

import edu.sabanciuniv.hotelbookingapp.model.dto.BookingSummaryDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.OutOfOrderBlockDTO;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * The rules for out-of-order rooms. A block starts on its start date and does not include its end date, the day
 * the room is back in service. Plain Java, so the same class can be used in the OSGi version.
 */
public class OutOfOrderRules {

    public static final int MAX_REASON_LENGTH = 200;

    /**
     * Checks a new block against the date rules and the other blocks of the same room.
     *
     * @throws IllegalArgumentException if the block is not allowed
     */
    public void checkNewBlock(LocalDate startDate, LocalDate endDate, String reason, LocalDate today,
                              List<OutOfOrderBlockDTO> blocksOfSameRoom) {
        if (startDate == null || endDate == null) {
            throw new IllegalArgumentException("Enter both dates");
        }
        if (startDate.isBefore(today)) {
            throw new IllegalArgumentException("The out-of-order date cannot be in the past");
        }
        if (!endDate.isAfter(startDate)) {
            throw new IllegalArgumentException("The back-in-service date must be after the out-of-order date");
        }
        if (reason == null || reason.isBlank()) {
            throw new IllegalArgumentException("Enter a reason");
        }
        if (reason.strip().length() > MAX_REASON_LENGTH) {
            throw new IllegalArgumentException("Use at most " + MAX_REASON_LENGTH + " characters for the reason");
        }
        for (OutOfOrderBlockDTO block : blocksOfSameRoom) {
            if (startDate.isBefore(block.getEndDate()) && endDate.isAfter(block.getStartDate())) {
                throw new IllegalArgumentException("Room " + block.getRoomNumber() + " is already out of order from "
                        + block.getStartDate() + " until " + block.getEndDate());
            }
        }
    }

    /**
     * Rooms out of order on each night from "from" up to, but not including, "to". Nights without any are left out.
     */
    public Map<LocalDate, Integer> outOfOrderPerNight(List<OutOfOrderBlockDTO> blocks, LocalDate from, LocalDate to) {
        Map<LocalDate, Integer> rooms = new TreeMap<>();
        for (OutOfOrderBlockDTO block : blocks) {
            LocalDate first = block.getStartDate().isBefore(from) ? from : block.getStartDate();
            LocalDate end = block.getEndDate().isAfter(to) ? to : block.getEndDate();
            if (first.isBefore(end)) {
                first.datesUntil(end).forEach(night -> rooms.merge(night, 1, Integer::sum));
            }
        }
        return rooms;
    }

    /**
     * The bookings that stay on at least one of the nights.
     */
    public List<BookingSummaryDTO> bookingsOnNights(List<BookingSummaryDTO> bookings, List<LocalDate> nights) {
        return bookings.stream()
                .filter(booking -> nights.stream().anyMatch(night ->
                        !night.isBefore(booking.getCheckinDate()) && night.isBefore(booking.getCheckoutDate())))
                .toList();
    }

}
