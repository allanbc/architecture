package br.com.treinamento.architecture.core.domain.exception;

import java.util.Map;

public class SkuEmptyException extends DomainException {

    public SkuEmptyException() {
        super("sku_empty", "Sku cannot be empty", Map.of("sku", "Sku cannot be empty"));
    }
}
