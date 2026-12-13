package br.com.treinamento.architecture.core.domain.exception;

import java.util.Map;

public class UnitPriceInvalidException extends DomainException {

    public UnitPriceInvalidException() {
        super("unit_price_invalid", "Unit price must be greater than zero", Map.of("unitPrice", "Unit price must be greater than zero"));
    }
}
