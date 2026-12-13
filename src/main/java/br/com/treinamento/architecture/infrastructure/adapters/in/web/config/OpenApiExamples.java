package br.com.treinamento.architecture.infrastructure.adapters.in.web.config;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.examples.Example;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

final class OpenApiExamples {

    static final String CREATE_ORDER_REQUEST = "CreateOrderRequest";
    static final String CREATED_ORDER = "CreatedOrder";
    static final String RETRIEVED_ORDER = "RetrievedOrder";
    static final String CREATED_ORDER_LOCATION = "CreatedOrderLocation";
    static final String ACCEPT_SUPPORTED_REQUEST_MEDIA_TYPE = "AcceptSupportedRequestMediaType";
    static final String ALLOW_SUPPORTED_METHODS = "AllowSupportedMethods";
    static final String POST_VALIDATION_ERROR = "PostValidationError";
    static final String POST_REQUIRED_FIELDS = "PostRequiredFields";
    static final String POST_INVALID_UUID = "PostInvalidUuid";
    static final String POST_INVALID_PAYLOAD = "PostInvalidPayload";
    static final String POST_NOT_ACCEPTABLE = "PostNotAcceptable";
    static final String UNSUPPORTED_MEDIA_TYPE = "UnsupportedMediaType";
    static final String POST_INTERNAL_SERVER_ERROR = "PostInternalServerError";
    static final String GET_INVALID_UUID = "GetInvalidUuid";
    static final String ORDER_NOT_FOUND = "OrderNotFound";
    static final String GET_NOT_ACCEPTABLE = "GetNotAcceptable";
    static final String GET_INTERNAL_SERVER_ERROR = "GetInternalServerError";
    static final String RESOURCE_NOT_FOUND = "ResourceNotFound";
    static final String METHOD_NOT_ALLOWED = "MethodNotAllowed";

    private static final ObjectMapper JSON_MAPPER = JsonMapper.builder().build();
    private static final String CREATED_ORDER_ID = "11111111-1111-4111-8111-111111111111";
    private static final String RETRIEVED_ORDER_ID = "33333333-3333-4333-8333-333333333333";
    private static final String CREATED_ORDER_ITEM_ID = "22222222-2222-4222-8222-222222222222";
    private static final String RETRIEVED_ORDER_ITEM_ID = "44444444-4444-4444-8444-444444444444";
    private static final String CUSTOMER_ID = "696b3724-e2aa-4494-9f3f-b5bf36c4c205";
    private static final String ORDER_NOT_FOUND_ID = "00000000-0000-0000-0000-000000000000";
    private static final String ERROR_ORDER_ID = "00000000-0000-0000-0000-000000000001";

    private static final Map<String, Object> VALUES = Map.ofEntries(
            Map.entry(CREATE_ORDER_REQUEST, Map.of(
                    "customerId", CUSTOMER_ID,
                    "items", List.of(Map.of(
                            "sku", "SKU-001",
                            "quantity", 2,
                            "unitPrice", new BigDecimal("10.50"))))),
            Map.entry(CREATED_ORDER, orderExample(
                    CREATED_ORDER_ID, CREATED_ORDER_ITEM_ID, "2026-01-15T10:30:00Z")),
            Map.entry(RETRIEVED_ORDER, orderExample(
                    RETRIEVED_ORDER_ID, RETRIEVED_ORDER_ITEM_ID, "2026-01-16T11:45:00Z")),
            Map.entry(CREATED_ORDER_LOCATION,
                    "https://api.example.com/v1/orders/" + CREATED_ORDER_ID),
            Map.entry(ACCEPT_SUPPORTED_REQUEST_MEDIA_TYPE, "application/json"),
            Map.entry(ALLOW_SUPPORTED_METHODS, "POST"),
            Map.entry(POST_VALIDATION_ERROR, problem(
                    "invalid_request",
                    "Invalid request",
                    400,
                    "Invalid fields: items[0].quantity",
                    "/v1/orders",
                    Map.of("items[0].quantity", "Quantity must be greater than zero"))),
            Map.entry(POST_REQUIRED_FIELDS, problem(
                    "invalid_request",
                    "Invalid request",
                    400,
                    "Invalid fields: customerId",
                    "/v1/orders",
                    Map.of("customerId", "Customer ID is required"))),
            Map.entry(POST_INVALID_UUID, problem(
                    "invalid_payload",
                    "Invalid payload",
                    400,
                    "Invalid payload: customerId",
                    "/v1/orders",
                    Map.of("customerId", "Invalid value. Expected a UUID."))),
            Map.entry(POST_INVALID_PAYLOAD, problem(
                    "invalid_payload",
                    "Invalid payload",
                    400,
                    "The request body is invalid or malformed.",
                    "/v1/orders",
                    Map.of())),
            Map.entry(POST_NOT_ACCEPTABLE, problem(
                    "not_acceptable",
                    "Not acceptable",
                    406,
                    "The requested response media type is not supported.",
                    "/v1/orders",
                    Map.of())),
            Map.entry(UNSUPPORTED_MEDIA_TYPE, problem(
                    "unsupported_media_type",
                    "Unsupported media type",
                    415,
                    "The request content type is not supported.",
                    "/v1/orders",
                    Map.of())),
            Map.entry(POST_INTERNAL_SERVER_ERROR, problem(
                    "internal_server_error",
                    "Internal server error",
                    500,
                    "An unexpected error occurred",
                    "/v1/orders",
                    Map.of())),
            Map.entry(GET_INVALID_UUID, problem(
                    "invalid_request",
                    "Invalid request",
                    400,
                    "Invalid fields: id",
                    "/v1/orders/invalid-uuid",
                    Map.of("id", "Invalid value. Expected a UUID."))),
            Map.entry(ORDER_NOT_FOUND, problem(
                    "order_not_found",
                    "Order not found",
                    404,
                    "Order not found",
                    "/v1/orders/" + ORDER_NOT_FOUND_ID,
                    Map.of())),
            Map.entry(GET_NOT_ACCEPTABLE, problem(
                    "not_acceptable",
                    "Not acceptable",
                    406,
                    "The requested response media type is not supported.",
                    "/v1/orders/" + ERROR_ORDER_ID,
                    Map.of())),
            Map.entry(GET_INTERNAL_SERVER_ERROR, problem(
                    "internal_server_error",
                    "Internal server error",
                    500,
                    "An unexpected error occurred",
                    "/v1/orders/" + ERROR_ORDER_ID,
                    Map.of())),
            Map.entry(RESOURCE_NOT_FOUND, problem(
                    "resource_not_found",
                    "Resource not found",
                    404,
                    "The requested resource was not found.",
                    "/v1/non-existent-resource",
                    Map.of())),
            Map.entry(METHOD_NOT_ALLOWED, problem(
                    "method_not_allowed",
                    "Method not allowed",
                    405,
                    "The HTTP method is not supported for this resource.",
                    "/v1/orders",
                    Map.of())));

    private OpenApiExamples() {
    }

    static void register(Components components) {
        VALUES.forEach((name, value) ->
                components.addExamples(
                        name,
                        new Example()
                                .summary(name)
                                .value(value)));
    }

    static Example reference(String name) {
        return new Example().$ref("#/components/examples/" + name);
    }

    static String json(String name) {
        return JSON_MAPPER.writerWithDefaultPrettyPrinter()
                .writeValueAsString(VALUES.get(name));
    }

    private static Map<String, Object> orderExample(
            String orderId,
            String itemId,
            String createdAt) {
        return Map.of(
                "id", orderId,
                "customerId", CUSTOMER_ID,
                "status", "CREATED",
                "total", new BigDecimal("21.00"),
                "createdAt", createdAt,
                "items", List.of(Map.of(
                        "id", itemId,
                        "orderId", orderId,
                        "sku", "SKU-001",
                        "quantity", 2,
                        "unitPrice", new BigDecimal("10.50"),
                        "totalPrice", new BigDecimal("21.00"))));
    }

    private static Map<String, Object> problem(
            String errorCode,
            String title,
            int status,
            String detail,
            String instance,
            Map<String, String> fields) {
        return Map.of(
                "type", "urn:architecture:problem:" + errorCode,
                "title", title,
                "status", status,
                "detail", detail,
                "instance", instance,
                "errorCode", errorCode,
                "fields", fields);
    }
}
