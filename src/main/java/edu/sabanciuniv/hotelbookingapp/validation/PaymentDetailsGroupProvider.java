package edu.sabanciuniv.hotelbookingapp.validation;

import edu.sabanciuniv.hotelbookingapp.model.dto.PaymentDetailsDTO;
import org.hibernate.validator.spi.group.DefaultGroupSequenceProvider;

import java.util.ArrayList;
import java.util.List;

/**
 * Makes @Valid check only the fields of the chosen payment method.
 */
public class PaymentDetailsGroupProvider implements DefaultGroupSequenceProvider<PaymentDetailsDTO> {

    @Override
    public List<Class<?>> getValidationGroups(PaymentDetailsDTO details) {
        List<Class<?>> groups = new ArrayList<>();
        groups.add(PaymentDetailsDTO.class);
        // Null while Hibernate Validator reads the class
        if (details != null && details.getPaymentMethod() != null) {
            groups.add(switch (details.getPaymentMethod()) {
                case CREDIT_CARD -> PaymentDetailsDTO.Card.class;
                case FPX -> PaymentDetailsDTO.Fpx.class;
                case E_WALLET -> PaymentDetailsDTO.EWallet.class;
            });
        }
        return groups;
    }

}
