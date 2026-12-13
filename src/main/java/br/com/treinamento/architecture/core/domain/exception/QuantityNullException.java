package br.com.treinamento.architecture.core.domain.exception;

import java.util.Map;

public class QuantityNullException extends DomainException {

    public QuantityNullException() {
        super("quantity_null", "Quantity cannot be null", Map.of("quantity", "Quantity cannot be null"));
    }
    
}
