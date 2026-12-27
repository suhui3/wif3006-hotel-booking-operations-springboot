package edu.sabanciuniv.hotelbookingapp.service.impl;

import edu.sabanciuniv.hotelbookingapp.model.PasswordResetToken;
import edu.sabanciuniv.hotelbookingapp.model.User;
import edu.sabanciuniv.hotelbookingapp.model.enums.RoleType;
import edu.sabanciuniv.hotelbookingapp.repository.PasswordResetTokenRepository;
import edu.sabanciuniv.hotelbookingapp.repository.UserRepository;
import edu.sabanciuniv.hotelbookingapp.service.EmailService;
import edu.sabanciuniv.hotelbookingapp.service.PasswordResetService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;

@Service
@RequiredArgsConstructor
public class PasswordResetServiceImpl implements PasswordResetService {
    private static final Duration VALIDITY = Duration.ofMinutes(30);
    private static final SecureRandom RANDOM = new SecureRandom();

    private final UserRepository users;
    private final PasswordResetTokenRepository tokens;
    private final PasswordEncoder encoder;
    private final EmailService emailService;

    @Override
    @Transactional
    public void requestReset(String email) {
        var account = users.findIdByUsername(email.strip()).flatMap(users::findForUpdate)
                .filter(PasswordResetServiceImpl::eligible);
        if (account.isEmpty()) {
            return;
        }
        User user = account.get();
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        tokens.save(new PasswordResetToken(digest(token), user, Instant.now().plus(VALIDITY)));
        String recipient = user.getUsername();
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                emailService.sendPasswordReset(recipient, token);
            }
        });
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isValid(String token) {
        return tokens.findByTokenDigest(digest(token))
                .filter(t -> t.canBeUsedAt(Instant.now()) && eligible(t.getUser()))
                .isPresent();
    }

    @Override
    @Transactional
    public boolean resetPassword(String token, String newPassword) {
        if (newPassword == null || newPassword.isBlank() || newPassword.length() < 6 || newPassword.length() > 20) {
            throw new IllegalArgumentException("Password must be between 6 and 20 characters.");
        }
        String digest = digest(token);
        var user = tokens.findUserId(digest).flatMap(users::findForUpdate).filter(PasswordResetServiceImpl::eligible);
        if (user.isEmpty()) {
            return false;
        }
        var reset = tokens.findForUpdate(digest);
        Instant now = Instant.now();
        if (reset.isEmpty() || !reset.get().canBeUsedAt(now)) {
            return false;
        }
        user.get().setPassword(encoder.encode(newPassword));
        tokens.invalidateOutstanding(user.get().getId(), now);
        return true;
    }

    private static boolean eligible(User user) {
        return user.isActive() && user.getRole().getRoleType() == RoleType.CUSTOMER;
    }

    private static String digest(String token) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is unavailable.", e);
        }
    }
}
