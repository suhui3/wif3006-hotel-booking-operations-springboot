package edu.sabanciuniv.hotelbookingapp.service;

import edu.sabanciuniv.hotelbookingapp.model.dto.OccupancyReportDTO;

import java.time.YearMonth;

/**
 * UC-10: occupancy rate, ADR and RevPAR of a hotel for one month.
 */
public interface OccupancyReportService {

    /**
     * The figures of the hotel and of each room type. A booking counts only for its nights within the month, and only
     * if its status holds rooms. Nothing is stored, so the report always uses the current bookings and blocks.
     * <p>
     * Known limit: the system does not store when a room was added, so a room also counts as available in the
     * months before that.
     *
     * @throws jakarta.persistence.EntityNotFoundException if the manager does not own the hotel
     */
    OccupancyReportDTO monthlyReport(Long managerId, Long hotelId, YearMonth month);

}
