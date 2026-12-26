package edu.sabanciuniv.hotelbookingapp.service.impl;

import edu.sabanciuniv.hotelbookingapp.domain.OccupancyCalculator;
import edu.sabanciuniv.hotelbookingapp.domain.OutOfOrderRules;
import edu.sabanciuniv.hotelbookingapp.model.Hotel;
import edu.sabanciuniv.hotelbookingapp.model.dto.OccupancyFiguresDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.OccupancyReportDTO;
import edu.sabanciuniv.hotelbookingapp.model.dto.RoomTypeRevenueDTO;
import edu.sabanciuniv.hotelbookingapp.model.enums.BookingStatus;
import edu.sabanciuniv.hotelbookingapp.model.enums.RoomType;
import edu.sabanciuniv.hotelbookingapp.repository.BookingNightPriceRepository;
import edu.sabanciuniv.hotelbookingapp.repository.HotelRepository;
import edu.sabanciuniv.hotelbookingapp.repository.OutOfOrderBlockRepository;
import edu.sabanciuniv.hotelbookingapp.repository.RoomUnitRepository;
import edu.sabanciuniv.hotelbookingapp.service.BookingQueryService;
import edu.sabanciuniv.hotelbookingapp.service.OccupancyReportService;
import jakarta.persistence.EntityNotFoundException;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class OccupancyReportServiceImpl implements OccupancyReportService {

    private static final List<BookingStatus> STATUSES_HOLDING_ROOMS = Arrays.stream(BookingStatus.values())
            .filter(BookingStatus::holdsRooms)
            .toList();

    private final HotelRepository hotelRepository;
    private final RoomUnitRepository roomUnitRepository;
    private final OutOfOrderBlockRepository outOfOrderBlockRepository;
    private final BookingNightPriceRepository bookingNightPriceRepository;
    private final BookingQueryService bookingQueryService;

    private final OccupancyCalculator occupancyCalculator = new OccupancyCalculator();
    private final OutOfOrderRules outOfOrderRules = new OutOfOrderRules();

    // One transaction, so that a booking made at this moment is in both the rooms sold and the revenue, or in neither
    @Override
    @Transactional
    public OccupancyReportDTO monthlyReport(Long managerId, Long hotelId, YearMonth month) {
        Hotel hotel = hotelRepository.findByIdAndHotelManager_Id(hotelId, managerId)
                .orElseThrow(() -> new EntityNotFoundException("Hotel not found"));

        LocalDate from = month.atDay(1);
        LocalDate to = month.plusMonths(1).atDay(1);
        Map<RoomType, RoomTypeRevenueDTO> revenues = bookingNightPriceRepository
                .sumByRoomType(hotelId, STATUSES_HOLDING_ROOMS, from, to).stream()
                .collect(Collectors.toMap(RoomTypeRevenueDTO::getRoomType, Function.identity()));

        List<OccupancyReportDTO.Row> rows = new ArrayList<>();
        long roomNightsWithoutPrice = 0;
        for (RoomType roomType : RoomType.values()) {
            int numberedRooms = roomUnitRepository.countByHotel_IdAndRoomType(hotelId, roomType);
            long sold = sum(bookingQueryService.bookedRoomsPerNight(hotelId, roomType, from, to).values());
            if (numberedRooms == 0 && sold == 0) {
                continue;
            }
            long available = (long) numberedRooms * month.lengthOfMonth() - roomNightsOutOfOrder(hotelId, roomType, from, to);
            RoomTypeRevenueDTO revenue = revenues.getOrDefault(roomType, new RoomTypeRevenueDTO(roomType, 0, BigDecimal.ZERO));

            rows.add(new OccupancyReportDTO.Row(roomType, occupancyCalculator.calculate(available, sold, revenue.getRevenue())));
            roomNightsWithoutPrice += sold - revenue.getRoomNights();
        }

        List<OccupancyFiguresDTO> figures = rows.stream().map(OccupancyReportDTO.Row::getFigures).toList();
        return OccupancyReportDTO.builder()
                .hotelId(hotelId)
                .hotelName(hotel.getName())
                .month(month)
                .onTheBooks(month.isAfter(YearMonth.now()))
                .hotelFigures(occupancyCalculator.total(figures))
                .rows(rows)
                .roomNightsWithoutPrice(roomNightsWithoutPrice)
                .build();
    }

    private long roomNightsOutOfOrder(Long hotelId, RoomType roomType, LocalDate from, LocalDate to) {
        return sum(outOfOrderRules.outOfOrderPerNight(
                outOfOrderBlockRepository.findOverlappingBlocks(hotelId, roomType, from, to), from, to).values());
    }

    private long sum(Collection<Integer> roomsPerNight) {
        return roomsPerNight.stream().mapToLong(Integer::longValue).sum();
    }

}
