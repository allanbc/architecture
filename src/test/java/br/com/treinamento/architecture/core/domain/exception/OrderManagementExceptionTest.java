package br.com.treinamento.architecture.core.domain.exception;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer.OrderAnnotation;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.ArgumentsProvider;
import org.junit.jupiter.params.provider.ArgumentsSource;
import org.junit.jupiter.params.support.ParameterDeclarations;

import br.com.treinamento.architecture.core.shared.exception.OrderManagementException;

@TestMethodOrder(OrderAnnotation.class)
@DisplayName("Exceções de domínio - testes unitários")
class OrderManagementExceptionTest {

    @ParameterizedTest(name = "{index} => {1}")
    @ArgumentsSource(DomainExceptionArgumentsProvider.class)
    @Order(1)
    @DisplayName("deve expor código, descrição e campo padronizados")
    void shouldExposeStandardMetadata(OrderManagementException exception, String code,
            String message, String field) {
        assertEquals(code, exception.getErrorCode());
        assertEquals(message, exception.getMessage());
        assertEquals(message, exception.getErrorDescription());
        assertEquals(Map.of(field, message), exception.getFields());
    }

    @Test
    @Order(2)
    @DisplayName("deve representar código e campos no toString")
    void shouldHaveDiagnosticString() {
        var exception = new QuantityInvalidException();
        assertTrue(exception.toString().contains("quantity_invalid"));
        assertTrue(exception.toString().contains("quantity"));
    }

    static class DomainExceptionArgumentsProvider implements ArgumentsProvider {
        @Override
        public Stream<? extends Arguments> provideArguments(
                ParameterDeclarations parameters, ExtensionContext context) {
            return Stream.of(
                    Arguments.of(new OrderIdNullException(), "order_id_null", "Order id cannot be null", "orderId"),
                    Arguments.of(new QuantityInvalidException(), "quantity_invalid", "Quantity must be greater than zero", "quantity"),
                    Arguments.of(new QuantityNullException(), "quantity_null", "Quantity cannot be null", "quantity"),
                    Arguments.of(new SkuEmptyException(), "sku_empty", "Sku cannot be empty", "sku"),
                    Arguments.of(new SkuNullException(), "sku_null", "Sku cannot be null", "sku"),
                    Arguments.of(new TotalPriceInvalidException(), "total_price_invalid", "Total price cannot be negative", "totalPrice"),
                    Arguments.of(new TotalPriceNullException(), "total_price_null", "Total price cannot be null", "totalPrice"),
                    Arguments.of(new UnitPriceInvalidException(), "unit_price_invalid", "Unit price must be greater than zero", "unitPrice"),
                    Arguments.of(new UnitPriceNullException(), "unit_price_null", "Unit price cannot be null", "unitPrice"));
        }
    }
}
