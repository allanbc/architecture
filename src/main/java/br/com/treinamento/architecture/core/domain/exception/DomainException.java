package br.com.treinamento.architecture.core.domain.exception;

import java.util.Map;

import br.com.treinamento.architecture.core.shared.exception.OrderManagementException;

public abstract class DomainException extends OrderManagementException {
    protected DomainException(String errorCode, String message, Map<String, String> fields) {
        super(errorCode, message, fields);
    }

}
