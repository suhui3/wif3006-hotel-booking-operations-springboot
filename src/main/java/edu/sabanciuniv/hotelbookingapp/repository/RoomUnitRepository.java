package edu.sabanciuniv.hotelbookingapp.repository;

import edu.sabanciuniv.hotelbookingapp.model.RoomUnit;
import edu.sabanciuniv.hotelbookingapp.model.enums.RoomType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface RoomUnitRepository extends JpaRepository<RoomUnit, Long> {

    List<RoomUnit> findByHotel_Id(Long hotelId);

    int countByHotel_IdAndRoomType(Long hotelId, RoomType roomType);

}
