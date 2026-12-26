package edu.sabanciuniv.hotelbookingapp.model;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

import java.time.LocalDate;
import java.util.Objects;

/**
 * A period in which a numbered room cannot be used. The blocks of one room never overlap.
 */
@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OutOfOrderBlock {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // The database deletes the blocks together with their room
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "room_unit_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private RoomUnit roomUnit;

    @Column(nullable = false)
    private LocalDate startDate;

    // The day the room is back in service, so its first free night
    @Column(nullable = false)
    private LocalDate endDate;

    @Column(nullable = false, length = 200)
    private String reason;

    @Override
    public String toString() {
        return "OutOfOrderBlock{" +
                "id=" + id +
                ", startDate=" + startDate +
                ", endDate=" + endDate +
                ", reason='" + reason + '\'' +
                '}';
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        OutOfOrderBlock that = (OutOfOrderBlock) o;
        return Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }
}
