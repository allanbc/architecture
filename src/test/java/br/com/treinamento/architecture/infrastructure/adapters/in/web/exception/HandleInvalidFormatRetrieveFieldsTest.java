package br.com.treinamento.architecture.infrastructure.adapters.in.web.exception;

import static org.junit.jupiter.api.Assertions.*;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.exc.InvalidFormatException;

import br.com.treinamento.architecture.infrastructure.adapters.in.web.dto.RequestOrder;

class HandleInvalidFormatRetrieveFieldsTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    private final HandleInvalidFormatRetrieveFields handler =
            new HandleInvalidFormatRetrieveFields();

    private enum TestStatus {
        CREATED, CANCELLED
    }

    private record StatusPayload(TestStatus status) {}

    @Test
    void shouldHandleInvalidUuid() {

        String payload = """
                {
                    "customerId": "invalid-uuid",
                    "items": []
                }
                """;

        var exception = assertThrows(
                InvalidFormatException.class,
                () -> objectMapper.readValue(payload, RequestOrder.class)
        );

        var fields = new HashMap<String, String>();

        var result = handler.returnFieldsHandleInvalid(exception, fields);

        assertEquals("customerId", result);

        assertEquals(
                Map.of("customerId", "Valor inválido. Esperado um UUID."),
                fields
        );
    }

    @Test
    void shouldHandleInvalidInteger() {

        String payload = """
                {
                    "customerId": "659bcaa1-847e-43b1-9351-15712b91fb37",
                    "items": [
                        {
                            "sku": "SKU-001",
                            "quantity": "invalid",
                            "unitPrice": 10.50
                        }
                    ]
                }
                """;

        var exception = assertThrows(
                InvalidFormatException.class,
                () -> objectMapper.readValue(payload, RequestOrder.class)
        );

        var fields = new HashMap<String, String>();

        var result = handler.returnFieldsHandleInvalid(exception, fields);

        assertEquals("items[0].quantity", result);

        assertEquals(
                Map.of(
                        "items[0].quantity",
                        "Valor inválido. Esperado um número inteiro."
                ),
                fields
        );
    }

    @Test
    void shouldHandleInvalidBigDecimal() {

        String payload = """
                {
                    "customerId": "659bcaa1-847e-43b1-9351-15712b91fb37",
                    "items": [
                        {
                            "sku": "SKU-001",
                            "quantity": 2,
                            "unitPrice": "invalid"
                        }
                    ]
                }
                """;

        var exception = assertThrows(
                InvalidFormatException.class,
                () -> objectMapper.readValue(payload, RequestOrder.class)
        );

        var fields = new HashMap<String, String>();

        var result = handler.returnFieldsHandleInvalid(exception, fields);

        assertEquals("items[0].unitPrice", result);

        assertEquals(
                Map.of(
                        "items[0].unitPrice",
                        "Valor inválido. Esperado um número decimal."
                ),
                fields
        );
    }

    @Test
    void shouldPreserveValidEnumValues() {

        String payload = """
                {
                    "status": "INVALID"
                }
                """;

        var exception = assertThrows(
                InvalidFormatException.class,
                () -> objectMapper.readValue(payload, StatusPayload.class)
        );

        var fields = new HashMap<String, String>();

        var result = handler.returnFieldsHandleInvalid(exception, fields);

        assertEquals("status", result);

        assertEquals(
                Map.of(
                        "status",
                        "Valor inválido. Valores válidos: [CREATED, CANCELLED]"
                ),
                fields
        );
    }

    @Test
    void shouldHandleExceptionWithoutFieldPath() {

        var exception = assertThrows(
                InvalidFormatException.class,
                () -> objectMapper.readValue("\"invalid-uuid\"", UUID.class)
        );

        assertTrue(exception.getPath().isEmpty());

        var fields = new HashMap<String, String>();

        var result = handler.returnFieldsHandleInvalid(exception, fields);

        assertEquals("Valor inválido.", result);
        assertTrue(fields.isEmpty());
    }
}