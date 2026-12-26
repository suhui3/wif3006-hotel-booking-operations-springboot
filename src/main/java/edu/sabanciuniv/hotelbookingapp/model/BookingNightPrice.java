package edu.sabanciuniv.hotelbookingapp.model;

import edu.sabanciuniv.hotelbookingapp.model.enums.RoomType;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Objects;

/**
 * What a booking paid for one night of one room type: amount = (baseRate + adjustment) x quantity.
 * It keeps the price at the time of booking, even if the hotel changes its prices later.
 */
@Entity
@Table(uniqueConstraints = @UniqueConstraint(columnNames = {"booking_id", "room_type", "night"}))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BookingNightPrice {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // The database deletes the night prices together with their booking
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "booking_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private Booking booking;

    @Column(nullable = false)
    private LocalDate night;

    @Enumerated(EnumType.STRING)
    @Column(name = "room_type", nullable = false)
    private RoomType roomType;

    @Column(nullable = false)
    private int quantity;

    // For one room
    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal baseRate;

    // For one room, negative for a discount
    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal adjustment;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;

    @Override
    public String toString() {
        return "BookingNightPrice{" +
                "id=" + id +
                ", night=" + night +
                ", roomType=" + roomType +
                ", quantity=" + quantity +
                ", baseRate=" + baseRate +
                ", adjustment=" + adjustment +
                ", amount=" + amount +
                '}';
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        BookingNightPrice that = (BookingNightPrice) o;
        return Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }
}
