package edu.sabanciuniv.hotelbookingapp.repository;

import edu.sabanciuniv.hotelbookingapp.model.LoyaltyTransaction;
import edu.sabanciuniv.hotelbookingapp.model.enums.LoyaltyTransactionType;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import java.util.Optional;

public interface LoyaltyTransactionRepository extends JpaRepository<LoyaltyTransaction, Long> {
    Optional<LoyaltyTransaction> findByBookingIdAndType(Long bookingId, LoyaltyTransactionType type);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select entry from LoyaltyTransaction entry where entry.bookingId = :bookingId and entry.type = :type")
    Optional<LoyaltyTransaction> findForUpdate(Long bookingId, LoyaltyTransactionType type);
}
