package br.com.treinamento.architecture.infrastructure.adapters.in.web.exception;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.HashMap;
import java.util.UUID;

import org.springframework.stereotype.Component;

import tools.jackson.databind.exc.InvalidFormatException;

@Component
public class HandleInvalidFormatRetrieveFields {

    private static final String DEFAULT_MESSAGE = "Valor inválido.";

    public String returnFieldsHandleInvalid(
            InvalidFormatException exception,
            HashMap<String, String> fields) {

        String fieldPath = buildFieldPath(exception);

        if (fieldPath.isEmpty()) {
            return DEFAULT_MESSAGE;
        }

        String message = buildValidationMessage(
                exception.getTargetType());

        fields.put(fieldPath, message);

        return fieldPath;
    }

    private String buildFieldPath(InvalidFormatException exception) {

        StringBuilder path = new StringBuilder();

        for (var reference : exception.getPath()) {

            if (reference.getPropertyName() != null) {

                if (!path.isEmpty()) {
                    path.append(".");
                }

                path.append(reference.getPropertyName());

            } else if (reference.getIndex() >= 0) {

                path.append("[")
                        .append(reference.getIndex())
                        .append("]");
            }
        }

        return path.toString();
    }

    public String buildValidationMessage(Class<?> targetType) {

        if (targetType == null) {
            return DEFAULT_MESSAGE;
        }

        if (targetType.isEnum()) {
            return DEFAULT_MESSAGE + " Valores válidos: "
                    + Arrays.toString(targetType.getEnumConstants());
        }

        if (targetType == UUID.class) {
            return DEFAULT_MESSAGE + " Esperado um UUID.";
        }

        if (targetType == Integer.class
                || targetType == int.class
                || targetType == Long.class
                || targetType == long.class
                || targetType == Short.class
                || targetType == short.class
                || targetType == Byte.class
                || targetType == byte.class) {

            return DEFAULT_MESSAGE + " Esperado um número inteiro.";
        }

        if (targetType == BigDecimal.class
                || targetType == Double.class
                || targetType == double.class
                || targetType == Float.class
                || targetType == float.class) {

            return DEFAULT_MESSAGE + " Esperado um número decimal.";
        }

        return DEFAULT_MESSAGE;
    }
}