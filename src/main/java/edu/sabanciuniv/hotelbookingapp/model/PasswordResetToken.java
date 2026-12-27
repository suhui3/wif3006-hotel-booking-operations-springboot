package edu.sabanciuniv.hotelbookingapp.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import java.time.Instant;

@Entity
@Getter
@NoArgsConstructor(access = lombok.AccessLevel.PROTECTED)
public class PasswordResetToken {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 64)
    private String tokenDigest;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private User user;

    @Column(nullable = false)
    private Instant expiresAt;

    private Instant usedAt;

    public PasswordResetToken(String tokenDigest, User user, Instant expiresAt) {
        this.tokenDigest = tokenDigest;
        this.user = user;
        this.expiresAt = expiresAt;
    }

    public boolean canBeUsedAt(Instant now) {
        return usedAt == null && now.isBefore(expiresAt);
    }
}
