package edu.sabanciuniv.hotelbookingapp.service.impl;

import edu.sabanciuniv.hotelbookingapp.domain.LoyaltyRules;
import edu.sabanciuniv.hotelbookingapp.exception.InvalidRedemptionException;
import edu.sabanciuniv.hotelbookingapp.model.Customer;
import edu.sabanciuniv.hotelbookingapp.model.LoyaltyTransaction;
import edu.sabanciuniv.hotelbookingapp.model.dto.LoyaltySummary;
import edu.sabanciuniv.hotelbookingapp.model.enums.BookingStatus;
import edu.sabanciuniv.hotelbookingapp.model.enums.LoyaltyTier;
import edu.sabanciuniv.hotelbookingapp.model.enums.LoyaltyTransactionType;
import edu.sabanciuniv.hotelbookingapp.repository.CustomerRepository;
import edu.sabanciuniv.hotelbookingapp.repository.LoyaltyTransactionRepository;
import edu.sabanciuniv.hotelbookingapp.service.BookingQueryService;
import edu.sabanciuniv.hotelbookingapp.service.LoyaltyService;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityNotFoundException;
import jakarta.persistence.LockModeType;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;

import static edu.sabanciuniv.hotelbookingapp.model.enums.LoyaltyTransactionType.*;

@Service
@RequiredArgsConstructor
public class LoyaltyServiceImpl implements LoyaltyService {
    private final CustomerRepository customers;
    private final LoyaltyTransactionRepository transactions;
    private final BookingQueryService bookingQueryService;
    private final EntityManager entityManager;

    @Override
    @Transactional(readOnly = true)
    public LoyaltySummary getSummary(Long customerId) {
        Customer customer = findCustomer(customerId);
        return new LoyaltySummary(customer.getLoyaltyPoints(), customer.getLifetimePoints(), customer.getLoyaltyTier());
    }

    @Override
    public BigDecimal previewDiscount(Long customerId, long points, BigDecimal bookingTotal) {
        return LoyaltyRules.discountFor(getSummary(customerId).balance(), points, bookingTotal);
    }

    @Override
    @Transactional
    public long awardForStay(Long customerId, Long bookingId, long nightsStayed) {
        long points = LoyaltyRules.pointsForStay(nightsStayed);
        if (!bookingQueryService.isBookingInStatus(bookingId, customerId, BookingStatus.CHECKED_OUT)) {
            throw new IllegalArgumentException("A completed stay for this customer is required.");
        }
        Customer customer = lockCustomer(customerId);
        var existing = transactions.findForUpdate(bookingId, EARN);
        if (existing.isPresent()) {
            return existing.get().getPoints();
        }
        customer.setLoyaltyPoints(Math.addExact(customer.getLoyaltyPoints(), points));
        customer.setLifetimePoints(Math.addExact(customer.getLifetimePoints(), points));
        LoyaltyTier qualifyingTier = LoyaltyRules.tierFor(customer.getLifetimePoints());
        if (qualifyingTier.compareTo(customer.getLoyaltyTier()) > 0) {
            customer.setLoyaltyTier(qualifyingTier);
        }
        record(customerId, bookingId, points, EARN, null);
        return points;
    }

    @Override
    @Transactional
    public BigDecimal redeem(Long customerId, Long bookingId, long points, BigDecimal bookingTotal) {
        if (points == 0) {
            return BigDecimal.ZERO;
        }
        if (!bookingQueryService.isBookingInStatus(bookingId, customerId, BookingStatus.CONFIRMED)) {
            throw new InvalidRedemptionException("A confirmed booking for this customer is required.");
        }
        Customer customer = lockCustomer(customerId);
        var existing = transactions.findForUpdate(bookingId, REDEEM);
        if (existing.isPresent()) {
            LoyaltyTransaction redemption = existing.get();
            if (redemption.getPoints() != points || transactions.findForUpdate(bookingId, RETURN).isPresent()) {
                throw new InvalidRedemptionException("This booking already has a loyalty redemption.");
            }
            return redemption.getDiscount();
        }
        BigDecimal discount = LoyaltyRules.discountFor(customer.getLoyaltyPoints(), points, bookingTotal);
        customer.setLoyaltyPoints(customer.getLoyaltyPoints() - points);
        record(customerId, bookingId, points, REDEEM, discount);
        return discount;
    }

    @Override
    @Transactional
    public void returnPoints(Long bookingId) {
        var redemption = transactions.findByBookingIdAndType(bookingId, REDEEM);
        if (redemption.isEmpty()) {
            return;
        }
        LoyaltyTransaction entry = redemption.get();
        Customer customer = lockCustomer(entry.getCustomerId());
        if (transactions.findForUpdate(bookingId, RETURN).isEmpty()) {
            customer.setLoyaltyPoints(Math.addExact(customer.getLoyaltyPoints(), entry.getPoints()));
            record(customer.getId(), bookingId, entry.getPoints(), RETURN, null);
        }
    }

    private Customer findCustomer(Long customerId) {
        return customers.findById(customerId)
                .orElseThrow(() -> new EntityNotFoundException("Customer account was not found."));
    }

    private Customer lockCustomer(Long customerId) {
        entityManager.flush();
        Customer customer = findCustomer(customerId);
        // The caller may have loaded the customer earlier in the payment transaction.
        entityManager.refresh(customer, LockModeType.PESSIMISTIC_WRITE);
        return customer;
    }

    private void record(Long customerId, Long bookingId, long points, LoyaltyTransactionType type, BigDecimal discount) {
        transactions.save(LoyaltyTransaction.builder().customerId(customerId).bookingId(bookingId)
                .points(points).type(type).discount(discount).build());
    }
}
