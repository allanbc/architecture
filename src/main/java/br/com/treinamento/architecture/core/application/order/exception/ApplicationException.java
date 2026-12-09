package br.com.treinamento.architecture.core.application.order.exception;

import java.util.Map;

import br.com.treinamento.architecture.core.shared.exception.OrderManagementException;

public abstract class ApplicationException extends OrderManagementException {

    protected ApplicationException(String errorCode, String message, Map<String, String> fields) {
        super(errorCode, message, fields);
    }

}
