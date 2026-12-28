package edu.sabanciuniv.hotelbookingapp.model;

import edu.sabanciuniv.hotelbookingapp.model.enums.BookingStatus;
import edu.sabanciuniv.hotelbookingapp.model.enums.BookingStatusTrigger;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.ColumnDefault;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Booking {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(unique = true, nullable = false)
    private String confirmationNumber;

    @CreationTimestamp
    private LocalDateTime bookingDate;

    @ManyToOne
    @JoinColumn(nullable = false)
    private Customer customer;

    @ManyToOne
    @JoinColumn(nullable = true)
    private Hotel hotel;

    @Column(nullable = false)
    private LocalDate checkinDate;

    @Column(nullable = false)
    private LocalDate checkoutDate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = true)
    private BookingStatusTrigger lastStatusTrigger;

    @Column(nullable = true)
    private LocalDateTime statusChangedAt;

    @Column(nullable = true)
    private LocalDateTime checkedInAt;

    @Column(nullable = true)
    private LocalDateTime checkedOutAt;

    @Column(nullable = true)
    private LocalDateTime cancelledAt;

    // Hibernate rejects a save if someone else changed the booking after it was read.
    // The column default gives bookings made before this column existed a version.
    @Version
    @Column(nullable = false)
    @ColumnDefault("0")
    private long version;

    // The column default keeps bookings made before this column existed as CONFIRMED
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    @ColumnDefault("'CONFIRMED'")
    @Builder.Default
    private BookingStatus status = BookingStatus.CONFIRMED;

    @OneToMany(mappedBy = "booking", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<BookedRoom> bookedRooms = new ArrayList<>();

    @OneToOne(mappedBy = "booking")
    private Payment payment;

    @PrePersist
    protected void onCreate() {
        this.confirmationNumber = UUID.randomUUID().toString().substring(0, 8);
    }

    @Override
    public String toString() {
        return "Booking{" +
                "id=" + id +
                ", confirmationNumber='" + confirmationNumber + '\'' +
                ", bookingDate=" + bookingDate +
                ", customer=" + customer +
                ", hotel=" + hotel +
                ", checkinDate=" + checkinDate +
                ", checkoutDate=" + checkoutDate +
                ", status=" + status +
                ", bookedRooms=" + bookedRooms +
                ", payment=" + payment +
                '}';
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Booking booking = (Booking) o;
        return Objects.equals(id, booking.id) && Objects.equals(confirmationNumber, booking.confirmationNumber);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, confirmationNumber);
    }
}
