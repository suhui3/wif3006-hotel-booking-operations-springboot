package edu.sabanciuniv.hotelbookingapp.model;

import edu.sabanciuniv.hotelbookingapp.model.enums.LoyaltyTransactionType;
import jakarta.persistence.*;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(uniqueConstraints = @UniqueConstraint(name = "uk_loyalty_booking_type", columnNames = {"booking_id", "entry_type"}))
@Getter
@NoArgsConstructor(access = lombok.AccessLevel.PROTECTED)
public class LoyaltyTransaction {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "customer_id", nullable = false)
    private Long customerId;

    @Column(name = "booking_id", nullable = false)
    private Long bookingId;

    @Column(nullable = false)
    private long points;

    @Enumerated(EnumType.STRING)
    @Column(name = "entry_type", nullable = false)
    private LoyaltyTransactionType type;

    @Column(precision = 19, scale = 2)
    private BigDecimal discount;

    @CreationTimestamp
    @Column(nullable = false)
    private LocalDateTime createdAt;

    @Builder
    public LoyaltyTransaction(Long customerId, Long bookingId, long points, LoyaltyTransactionType type, BigDecimal discount) {
        this.customerId = customerId;
        this.bookingId = bookingId;
        this.points = points;
        this.type = type;
        this.discount = discount;
    }
}
