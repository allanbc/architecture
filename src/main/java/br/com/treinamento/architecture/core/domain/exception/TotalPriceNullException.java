package br.com.treinamento.architecture.core.domain.exception;

import java.util.Map;

public class TotalPriceNullException extends DomainException {

    public TotalPriceNullException() {
        super("total_price_null", "Total price cannot be null", Map.of("totalPrice", "Total price cannot be null"));
    }
}
