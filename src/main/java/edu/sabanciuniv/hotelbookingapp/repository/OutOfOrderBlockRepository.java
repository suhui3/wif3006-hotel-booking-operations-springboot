package edu.sabanciuniv.hotelbookingapp.repository;

import edu.sabanciuniv.hotelbookingapp.model.OutOfOrderBlock;
import edu.sabanciuniv.hotelbookingapp.model.dto.OutOfOrderBlockDTO;
import edu.sabanciuniv.hotelbookingapp.model.enums.RoomType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * The "to" date of each query is not included, like a check-out date.
 */
@Repository
public interface OutOfOrderBlockRepository extends JpaRepository<OutOfOrderBlock, Long> {

    String SELECT_DTO = "SELECT new edu.sabanciuniv.hotelbookingapp.model.dto.OutOfOrderBlockDTO(" +
            "b.id, u.id, u.roomNumber, u.roomType, b.startDate, b.endDate, b.reason) " +
            "FROM OutOfOrderBlock b JOIN b.roomUnit u ";

    Optional<OutOfOrderBlock> findByIdAndRoomUnit_Hotel_Id(Long id, Long hotelId);

    @Query(SELECT_DTO + "WHERE u.hotel.id = :hotelId AND u.roomType = :roomType AND b.startDate < :to AND b.endDate > :from")
    List<OutOfOrderBlockDTO> findOverlappingBlocks(@Param("hotelId") Long hotelId, @Param("roomType") RoomType roomType,
                                                   @Param("from") LocalDate from, @Param("to") LocalDate to);

    @Query(SELECT_DTO + "WHERE u.id = :unitId")
    List<OutOfOrderBlockDTO> findBlocksOfUnit(@Param("unitId") Long unitId);

    @Query(SELECT_DTO + "WHERE u.hotel.id = :hotelId AND b.endDate > :today ORDER BY b.startDate, b.id")
    List<OutOfOrderBlockDTO> findCurrentAndLaterBlocks(@Param("hotelId") Long hotelId, @Param("today") LocalDate today);

    @Query("SELECT b.roomUnit.id FROM OutOfOrderBlock b " +
            "WHERE b.roomUnit.hotel.id = :hotelId AND b.startDate < :to AND b.endDate > :from")
    Set<Long> findBlockedUnitIds(@Param("hotelId") Long hotelId, @Param("from") LocalDate from, @Param("to") LocalDate to);

}
