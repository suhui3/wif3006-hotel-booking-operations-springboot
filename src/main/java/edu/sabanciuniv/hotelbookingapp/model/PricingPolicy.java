package edu.sabanciuniv.hotelbookingapp.model;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * The weekend surcharge and long-stay discount of a hotel. A hotel without a policy always charges the base price.
 */
@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PricingPolicy {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // The database deletes the policy together with its hotel
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "hotel_id", nullable = false, unique = true)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private Hotel hotel;

    @Column(nullable = false, precision = 5, scale = 2)
    private BigDecimal weekendSurchargePercent;

    @Column(nullable = false)
    @Builder.Default
    private int longStayMinNights = 7;

    @Column(nullable = false, precision = 5, scale = 2)
    private BigDecimal longStayDiscountPercent;

    @Override
    public String toString() {
        return "PricingPolicy{" +
                "id=" + id +
                ", weekendSurchargePercent=" + weekendSurchargePercent +
                ", longStayMinNights=" + longStayMinNights +
                ", longStayDiscountPercent=" + longStayDiscountPercent +
                '}';
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        PricingPolicy that = (PricingPolicy) o;
        return Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }
}
