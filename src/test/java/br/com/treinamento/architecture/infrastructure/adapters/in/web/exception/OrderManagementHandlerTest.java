package br.com.treinamento.architecture.infrastructure.adapters.in.web.exception;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer.OrderAnnotation;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;

import org.slf4j.LoggerFactory;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.classic.spi.ThrowableProxy;
import ch.qos.logback.core.read.ListAppender;

import br.com.treinamento.architecture.core.application.order.exception.OrderNotFoundException;
import br.com.treinamento.architecture.core.domain.exception.SkuEmptyException;

@TestMethodOrder(OrderAnnotation.class)
@DisplayName("OrderManagementHandler - testes unitários")
class OrderManagementHandlerTest {

    private OrderManagementHandler handler;

    @BeforeEach
    void setUp() {
        handler = new OrderManagementHandler(
                new HandleValidationRetrieveFields(), new HandleInvalidFormatRetrieveFields());
    }

    @Test
    @Order(1)
    @DisplayName("deve converter exceção de domínio em resposta 400")
    void shouldHandleDomainException() {
        var response = handler.handleDomainException(new SkuEmptyException());
        var body = response.getBody();

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertEquals(MediaType.APPLICATION_JSON, response.getHeaders().getContentType());
        assertEquals(400, body.httpStatusCode());
        assertEquals("SKU_EMPTY", body.errorCode());
        assertEquals("Sku cannot be empty", body.message());
        assertEquals("Sku cannot be empty", body.fields().get("sku"));
    }

    @Test
    @Order(2)
    @DisplayName("deve converter RuntimeException em resposta 500")
    void shouldHandleUnexpectedException() {
        var response = handler.handleRuntimeException(new RuntimeException("An unexpected error occurred"));
        var body = response.getBody();

        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, response.getStatusCode());
        assertEquals(500, body.httpStatusCode());
        assertEquals("internal_server_error", body.errorCode());
        assertEquals("An unexpected error occurred", body.message());
        assertNull(body.fields());
    }

    @Test
    @Order(3)
    @DisplayName("deve converter pedido inexistente em resposta 404")
    void shouldHandleOrderNotFoundException() {

        var response = handler.handleOrderNotFoundException(
                new OrderNotFoundException());

        var body = response.getBody();

        assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
        assertEquals(MediaType.APPLICATION_JSON,
                response.getHeaders().getContentType());
        assertEquals(404, body.httpStatusCode());
        assertEquals("order_not_found", body.errorCode());
        assertEquals("Order not found", body.message());
        assertTrue(body.fields().isEmpty());
    }

    @Test
    @Order(4)
    @DisplayName("não deve expor informações internas em respostas 500")
    void shouldNotExposeInternalExceptionDetails() {

        var internalMessage =
                "SQL error on table orders: column customer_id";

        var exception = new RuntimeException(internalMessage);

        var response = handler.handleRuntimeException(exception);

        var body = response.getBody();

        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR,
                response.getStatusCode());

        assertEquals(MediaType.APPLICATION_JSON,
                response.getHeaders().getContentType());

        assertNotNull(body);
        assertEquals(500, body.httpStatusCode());
        assertEquals("internal_server_error", body.errorCode());

        assertEquals("An unexpected error occurred", body.message());

        assertFalse(body.message().contains(internalMessage));
    }

    @Test
    @Order(5)
    @DisplayName("deve registrar exceção inesperada com nível ERROR e stack trace")
    void shouldLogUnexpectedExceptionWithStackTrace() {

        var logger = (Logger) LoggerFactory.getLogger(
                OrderManagementHandler.class);

        var appender = new ListAppender<ILoggingEvent>();

        appender.start();
        logger.addAppender(appender);

        try {
            var exception = new RuntimeException(
                    "Simulated internal database error");

            handler.handleRuntimeException(exception);

            assertEquals(1, appender.list.size());

            var event = appender.list.getFirst();

            assertEquals(Level.ERROR, event.getLevel());

            assertEquals(
                    "An unexpected error occurred",
                    event.getFormattedMessage());

            assertNotNull(event.getThrowableProxy());

            var throwableProxy =
                    (ThrowableProxy) event.getThrowableProxy();

            assertEquals(
                    exception,
                    throwableProxy.getThrowable());

            assertTrue(
                    throwableProxy.getStackTraceElementProxyArray()
                            .length > 0);

        } finally {
            logger.detachAppender(appender);
            appender.stop();
        }
    }

}
