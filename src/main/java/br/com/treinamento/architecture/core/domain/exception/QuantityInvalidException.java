package br.com.treinamento.architecture.core.domain.exception;

import java.util.Map;

public class QuantityInvalidException extends DomainException {

    public QuantityInvalidException() {
        super("quantity_invalid", "Quantity must be greater than zero", Map.of("quantity", "Quantity must be greater than zero"));
    }
}
