package br.com.treinamento.architecture.infrastructure.adapters.in.web.exception;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer.OrderAnnotation;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletRequest;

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

    private MockHttpServletRequest createRequest(String requestUri) {
        var request = new MockHttpServletRequest();
        request.setRequestURI(requestUri);
        return request;
    }

    @Test
    @Order(1)
    @DisplayName("deve converter exceção de domínio em resposta 400")
    void shouldHandleDomainException() {
        var request = createRequest("/orders");
        request.setQueryString("page=2");
        var response = handler.handleDomainException(new SkuEmptyException(), request);
        var body = response.getBody();

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertEquals(MediaType.APPLICATION_PROBLEM_JSON, response.getHeaders().getContentType());
        assertEquals(400, body.getStatus());
        assertEquals("urn:architecture:problem:sku_empty", body.getType().toString());
        assertEquals("Domain validation failed", body.getTitle());
        assertEquals("Sku cannot be empty", body.getDetail());
        assertEquals("/orders", body.getInstance().toString());
        assertEquals("sku_empty", body.getProperties().get("errorCode"));
        assertEquals(Map.of("sku", "Sku cannot be empty"), body.getProperties().get("fields"));
    }

    @Test
    @Order(2)
    @DisplayName("deve converter RuntimeException em resposta 500")
    void shouldHandleUnexpectedException() {
        var response = handler.handleRuntimeException(
                new RuntimeException("An unexpected error occurred"),
                createRequest("/orders"));
        var body = response.getBody();

        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, response.getStatusCode());
        assertEquals(MediaType.APPLICATION_PROBLEM_JSON, response.getHeaders().getContentType());
        assertEquals(500, body.getStatus());
        assertEquals("urn:architecture:problem:internal_server_error", body.getType().toString());
        assertEquals("Internal server error", body.getTitle());
        assertEquals("An unexpected error occurred", body.getDetail());
        assertEquals("/orders", body.getInstance().toString());
        assertEquals("internal_server_error", body.getProperties().get("errorCode"));
        assertEquals(Map.of(), body.getProperties().get("fields"));
    }

    @Test
    @Order(3)
    @DisplayName("deve converter pedido inexistente em resposta 404")
    void shouldHandleOrderNotFoundException() {

        var response = handler.handleOrderNotFoundException(
                new OrderNotFoundException(), createRequest("/orders/42"));

        var body = response.getBody();

        assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
        assertEquals(MediaType.APPLICATION_PROBLEM_JSON,
                response.getHeaders().getContentType());
        assertEquals(404, body.getStatus());
        assertEquals("urn:architecture:problem:order_not_found", body.getType().toString());
        assertEquals("Order not found", body.getTitle());
        assertEquals("Order not found", body.getDetail());
        assertEquals("/orders/42", body.getInstance().toString());
        assertEquals("order_not_found", body.getProperties().get("errorCode"));
        assertEquals(Map.of(), body.getProperties().get("fields"));
    }

    @Test
    @Order(4)
    @DisplayName("não deve expor informações internas em respostas 500")
    void shouldNotExposeInternalExceptionDetails() {

        var internalMessage =
                "SQL error on table orders: column customer_id";

        var exception = new RuntimeException(internalMessage);

        var response = handler.handleRuntimeException(
                exception, createRequest("/orders"));

        var body = response.getBody();

        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR,
                response.getStatusCode());

        assertEquals(MediaType.APPLICATION_PROBLEM_JSON,
                response.getHeaders().getContentType());

        assertNotNull(body);
        assertEquals(500, body.getStatus());
        assertEquals("urn:architecture:problem:internal_server_error", body.getType().toString());
        assertEquals("Internal server error", body.getTitle());
        assertEquals("internal_server_error", body.getProperties().get("errorCode"));

        assertEquals("An unexpected error occurred", body.getDetail());

        assertFalse(body.getDetail().contains(internalMessage));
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

            handler.handleRuntimeException(exception, createRequest("/orders"));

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
