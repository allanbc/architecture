package br.com.treinamento.architecture.core.application.order.exception;

import java.util.Map;

public class OrderNotFoundException extends ApplicationException {
    public OrderNotFoundException() {
        super("order_not_found", "Order not found", Map.of());
    }

}
