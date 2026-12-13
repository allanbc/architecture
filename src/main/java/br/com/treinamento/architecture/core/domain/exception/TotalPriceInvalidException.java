package br.com.treinamento.architecture.core.domain.exception;

import java.util.Map;

public class TotalPriceInvalidException extends DomainException {

    public TotalPriceInvalidException() {
        super("total_price_invalid", "Total price cannot be negative", Map.of("totalPrice", "Total price cannot be negative"));
    }
}
