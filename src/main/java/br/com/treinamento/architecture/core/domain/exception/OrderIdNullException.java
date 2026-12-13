package br.com.treinamento.architecture.core.domain.exception;

import java.util.Map;

public class OrderIdNullException extends DomainException {

    public OrderIdNullException() {
        super("order_id_null", "Order id cannot be null", Map.of("orderId", "Order id cannot be null"));
    }
}
