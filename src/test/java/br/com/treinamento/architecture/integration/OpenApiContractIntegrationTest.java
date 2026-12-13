package br.com.treinamento.architecture.integration;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.net.URI;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import br.com.treinamento.architecture.support.SpringPostgresIntegrationTest;

@SpringBootTest(properties = "spring.flyway.enabled=true")
@AutoConfigureMockMvc
@WithMockUser
class OpenApiContractIntegrationTest extends SpringPostgresIntegrationTest {

    private static final String ORDERS_PATH = "/v1/orders";
    private static final String ORDER_PATH = "/v1/orders/{id}";
    private static final String PROBLEM_DETAIL_REF = "#/components/schemas/ProblemDetail";
    private static final Set<String> OPENAPI_HTTP_METHODS = Set.of(
            "get", "put", "post", "delete", "options", "head", "patch", "trace");
    private static final Set<String> REQUIRED_PROBLEM_DETAIL_PROPERTIES = Set.of(
            "type", "title", "status", "detail", "instance", "errorCode", "fields");

    @Autowired
    private MockMvc mockMvc;

    private final ObjectMapper objectMapper = JsonMapper.builder().build();

    @Test
    void shouldDocumentCreatedOrderResponse() throws Exception {
        JsonNode openApi = getOpenApiDocument();
        JsonNode responses = operation(openApi, ORDERS_PATH, "post").path("responses");

        assertTrue(responses.has("201"));
        assertFalse(responses.has("200"));

        JsonNode createdResponse = response(openApi, ORDERS_PATH, "post", "201");
        JsonNode content = createdResponse.path("content");
        assertTrue(content.has("application/json"));
        assertTrue(createdResponse.path("headers").has("Location"));
        assertEquals(
                "#/components/schemas/Orders",
                content.path("application/json").path("schema").path("$ref").asString());
    }

    @Test
    void shouldDocumentRetrievedOrderResponse() throws Exception {
        JsonNode openApi = getOpenApiDocument();
        JsonNode responses = operation(openApi, ORDER_PATH, "get").path("responses");

        assertTrue(responses.has("200"));

        JsonNode retrievedResponse = response(openApi, ORDER_PATH, "get", "200");
        JsonNode content = retrievedResponse.path("content");
        assertTrue(content.has("application/json"));
        assertEquals(
                "#/components/schemas/Orders",
                content.path("application/json").path("schema").path("$ref").asString());
    }

    @Test
    void shouldDocumentCreateOrderErrorResponses() throws Exception {
        JsonNode openApi = getOpenApiDocument();

        assertResponseDescription(openApi, ORDERS_PATH, "post", "400", "Bad Request");
        assertResponseDescription(openApi, ORDERS_PATH, "post", "406", "Not Acceptable");
        assertResponseDescription(openApi, ORDERS_PATH, "post", "415", "Unsupported Media Type");
        assertResponseDescription(openApi, ORDERS_PATH, "post", "500", "Internal Server Error");
    }

    @Test
    void shouldDocumentGetOrderErrorResponses() throws Exception {
        JsonNode openApi = getOpenApiDocument();

        assertResponseDescription(openApi, ORDER_PATH, "get", "400", "Bad Request");
        assertResponseDescription(openApi, ORDER_PATH, "get", "404", "Not Found");
        assertResponseDescription(openApi, ORDER_PATH, "get", "406", "Not Acceptable");
        assertResponseDescription(openApi, ORDER_PATH, "get", "500", "Internal Server Error");
    }

    @Test
    void shouldDocumentRequiredProblemDetailProperties() throws Exception {
        JsonNode openApi = getOpenApiDocument();
        JsonNode schema = problemDetailSchema(openApi);
        JsonNode properties = schema.path("properties");
        JsonNode requiredNode = schema.path("required");

        assertEquals("object", schema.path("type").asString());
        assertTrue(requiredNode.isArray());
        assertEquals(REQUIRED_PROBLEM_DETAIL_PROPERTIES.size(), requiredNode.size());

        Set<String> requiredProperties = new HashSet<>();
        requiredNode.forEach(property -> requiredProperties.add(property.asString()));
        assertEquals(REQUIRED_PROBLEM_DETAIL_PROPERTIES, requiredProperties);

        for (String property : REQUIRED_PROBLEM_DETAIL_PROPERTIES) {
            assertTrue(properties.has(property), "Missing ProblemDetail property: " + property);
        }

        assertEquals("string", properties.path("type").path("type").asString());
        assertEquals("string", properties.path("title").path("type").asString());
        assertEquals("integer", properties.path("status").path("type").asString());
        assertEquals("string", properties.path("detail").path("type").asString());
        assertEquals("string", properties.path("instance").path("type").asString());
        assertFalse(properties.has("httpStatusCode"));
        assertFalse(properties.has("message"));
    }

    @Test
    void shouldDocumentLowerSnakeCaseErrorCode() throws Exception {
        JsonNode openApi = getOpenApiDocument();
        JsonNode errorCode = problemDetailSchema(openApi)
                .path("properties")
                .path("errorCode");

        assertEquals("string", errorCode.path("type").asString());
        assertEquals(
                "^[a-z][a-z0-9]*(_[a-z0-9]+)*$",
                errorCode.path("pattern").asString());
    }

    @Test
    void shouldDocumentProblemDetailFields() throws Exception {
        JsonNode openApi = getOpenApiDocument();
        JsonNode fields = problemDetailSchema(openApi)
                .path("properties")
                .path("fields");
        JsonNode minProperties = fields.path("minProperties");
        JsonNode requiredProperties = fields.path("required");

        assertEquals("object", fields.path("type").asString());
        assertEquals("string", fields.path("additionalProperties").path("type").asString());
        assertTrue(
                minProperties.isMissingNode()
                        || (minProperties.isIntegralNumber() && minProperties.intValue() == 0));
        assertTrue(
                requiredProperties.isMissingNode()
                        || (requiredProperties.isArray() && requiredProperties.size() == 0));
    }

    @Test
    void shouldDocumentProblemJsonErrorResponses() throws Exception {
        JsonNode openApi = getOpenApiDocument();

        assertProblemJsonResponse(openApi, ORDERS_PATH, "post", "400");
        assertProblemJsonResponse(openApi, ORDERS_PATH, "post", "406");
        assertProblemJsonResponse(openApi, ORDERS_PATH, "post", "415");
        assertProblemJsonResponse(openApi, ORDERS_PATH, "post", "500");
        assertProblemJsonResponse(openApi, ORDER_PATH, "get", "400");
        assertProblemJsonResponse(openApi, ORDER_PATH, "get", "404");
        assertProblemJsonResponse(openApi, ORDER_PATH, "get", "406");
        assertProblemJsonResponse(openApi, ORDER_PATH, "get", "500");
    }

    @Test
    void shouldDocumentSkuWhitespacePattern() throws Exception {
        JsonNode openApi = getOpenApiDocument();
        JsonNode skuSchema = componentSchema(openApi, "RequestOrderItem")
                .path("properties")
                .path("sku");

        assertAll(
                "SKU schema constraints",
                () -> assertEquals("string", skuSchema.path("type").asString()),
                () -> assertEquals(1, skuSchema.path("minLength").intValue()),
                () -> assertEquals(255, skuSchema.path("maxLength").intValue()));

        JsonNode patternNode = skuSchema.path("pattern");
        assertTrue(patternNode.isString() && !patternNode.asString().isBlank(),
                "The SKU schema must document a non-blank constraint.");
        Pattern skuPattern = assertDoesNotThrow(
                () -> Pattern.compile(patternNode.asString()),
                "The SKU pattern must be a valid regular expression.");

        for (String invalidSku : List.of("", " ", "\t", "\n", "\r\n", " \t\n")) {
            assertFalse(
                    skuPattern.matcher(invalidSku).find(),
                    "The SKU pattern must reject whitespace-only value: " + invalidSku);
        }
        for (String validSku : List.of("SKU-001", "SKU 001")) {
            assertTrue(
                    skuPattern.matcher(validSku).find(),
                    "The SKU pattern must accept a non-blank value: " + validSku);
        }
    }

    @Test
    void shouldDocumentPositiveRequiredQuantity() throws Exception {
        JsonNode openApi = getOpenApiDocument();
        JsonNode itemSchema = componentSchema(openApi, "RequestOrderItem");
        JsonNode quantitySchema = itemSchema.path("properties").path("quantity");
        JsonNode minimum = quantitySchema.path("minimum");

        assertAll(
                "RequestOrderItem quantity schema",
                () -> assertEquals("integer", quantitySchema.path("type").asString()),
                () -> assertEquals("int32", quantitySchema.path("format").asString()),
                () -> {
                    assertTrue(minimum.isNumber());
                    assertEquals(0, BigDecimal.ONE.compareTo(minimum.decimalValue()));
                },
                () -> assertTrue(
                        itemSchema.path("required").isArray()
                                && containsText(itemSchema.path("required"), "quantity"),
                        "quantity must be required in RequestOrderItem."));
    }

    @Test
    void shouldRequireUriLocationHeader() throws Exception {
        JsonNode openApi = getOpenApiDocument();
        JsonNode location = response(openApi, ORDERS_PATH, "post", "201")
                .path("headers")
                .path("Location");

        assertFalse(location.isMissingNode(), "The created response must document Location.");
        assertAll(
                "Location header contract",
                () -> assertTrue(
                        location.path("required").isBoolean()
                                && location.path("required").booleanValue(),
                        "The Location header must be required for a created order."),
                () -> assertEquals("string", location.path("schema").path("type").asString()),
                () -> assertEquals("uri", location.path("schema").path("format").asString()));
    }

    @Test
    void shouldProvideSchemaConsistentSuccessExamples() throws Exception {
        JsonNode openApi = getOpenApiDocument();
        JsonNode createdMediaType = response(openApi, ORDERS_PATH, "post", "201")
                .path("content")
                .path("application/json");
        JsonNode retrievedMediaType = response(openApi, ORDER_PATH, "get", "200")
                .path("content")
                .path("application/json");

        assertAll(
                "Success response examples",
                () -> {
                    List<JsonNode> examples = referencedExampleValues(
                            openApi, createdMediaType, "POST /v1/orders 201");
                    Set<String> orderIds = new HashSet<>();
                    for (JsonNode example : examples) {
                        assertOrdersExample(openApi, example, "POST /v1/orders 201");
                        orderIds.add(assertCanonicalUuid(
                                example.path("id"), "POST /v1/orders 201 id"));
                    }
                    JsonNode location = response(openApi, ORDERS_PATH, "post", "201")
                            .path("headers")
                            .path("Location");
                    for (JsonNode locationExample : headerExampleValues(
                            openApi, location, "Location")) {
                        String locationOrderId = orderIdFromLocation(locationExample);
                        assertTrue(
                                orderIds.contains(locationOrderId),
                                "Location example must identify the order in a POST 201 response example.");
                    }
                },
                () -> {
                    for (JsonNode example : referencedExampleValues(
                            openApi, retrievedMediaType, "GET /v1/orders/{id} 200")) {
                        assertOrdersExample(openApi, example, "GET /v1/orders/{id} 200");
                    }
                });
    }

    @Test
    void shouldProvideContextualProblemExamples() throws Exception {
        JsonNode openApi = getOpenApiDocument();

        assertAll(
                "ProblemDetail examples for the documented endpoint errors",
                () -> assertPostBadRequestExamples(openApi),
                () -> assertProblemExamples(
                        openApi, ORDERS_PATH, "post", "406", 406,
                        "not_acceptable", "Not acceptable",
                        "The requested response media type is not supported.",
                        ORDERS_PATH),
                () -> assertProblemExamples(
                        openApi, ORDERS_PATH, "post", "415", 415,
                        "unsupported_media_type", "Unsupported media type",
                        "The request content type is not supported.",
                        ORDERS_PATH),
                () -> assertProblemExamples(
                        openApi, ORDERS_PATH, "post", "500", 500,
                        "internal_server_error", "Internal server error",
                        "An unexpected error occurred",
                        ORDERS_PATH),
                () -> assertProblemExamples(
                        openApi, ORDER_PATH, "get", "400", 400,
                        "invalid_request", "Invalid request",
                        "Invalid fields: id",
                        ORDERS_PATH + "/invalid-uuid"),
                () -> assertProblemExamples(
                        openApi, ORDER_PATH, "get", "404", 404,
                        "order_not_found", "Order not found",
                        "Order not found",
                        ORDERS_PATH + "/{orderId}"),
                () -> assertProblemExamples(
                        openApi, ORDER_PATH, "get", "406", 406,
                        "not_acceptable", "Not acceptable",
                        "The requested response media type is not supported.",
                        ORDERS_PATH + "/{orderId}"),
                () -> assertProblemExamples(
                        openApi, ORDER_PATH, "get", "500", 500,
                        "internal_server_error", "Internal server error",
                        "An unexpected error occurred",
                        ORDERS_PATH + "/{orderId}"));
    }

    @Test
    void shouldDocumentCoherentHeaderExamples() throws Exception {
        JsonNode openApi = getOpenApiDocument();
        JsonNode location = response(openApi, ORDERS_PATH, "post", "201")
                .path("headers")
                .path("Location");
        JsonNode accept = response(openApi, ORDERS_PATH, "post", "415")
                .path("headers")
                .path("Accept");
        JsonNode allow = transversalResponse(openApi, "ArchitectureMethodNotAllowed")
                .path("headers")
                .path("Allow");

        assertAll(
                "Location, Accept, and Allow header examples",
                () -> assertLocationHeaderExamples(openApi, location),
                () -> assertAcceptHeaderExamples(openApi, accept),
                () -> assertAllowHeaderExamples(openApi, allow));
    }

    @Test
    void shouldAvoidDuplicatingHeaderDescriptionsInSchemas() throws Exception {
        JsonNode openApi = getOpenApiDocument();
        JsonNode location = response(openApi, ORDERS_PATH, "post", "201")
                .path("headers")
                .path("Location");
        JsonNode accept = response(openApi, ORDERS_PATH, "post", "415")
                .path("headers")
                .path("Accept");
        JsonNode allow = transversalResponse(openApi, "ArchitectureMethodNotAllowed")
                .path("headers")
                .path("Allow");

        assertAll(
                "Header descriptions",
                () -> assertHeaderDescriptionAtHeaderLevel(location, "Location"),
                () -> assertHeaderDescriptionAtHeaderLevel(accept, "Accept"),
                () -> assertHeaderDescriptionAtHeaderLevel(allow, "Allow"));
    }

    @Test
    void shouldProvideCoherentCreateOrderRequestExample() throws Exception {
        JsonNode openApi = getOpenApiDocument();
        JsonNode requestBody = resolveLocalReference(
                openApi, operation(openApi, ORDERS_PATH, "post").path("requestBody"));
        JsonNode jsonContent = requestBody.path("content").path("application/json");

        assertEquals(
                "#/components/schemas/RequestOrder",
                jsonContent.path("schema").path("$ref").asString());
        for (JsonNode example : referencedExampleValues(
                openApi, jsonContent, "POST /v1/orders request body")) {
            assertTrue(example.isObject(), "The request example must be a JSON object.");

            JsonNode customerId = example.path("customerId");
            assertCanonicalUuid(customerId, "Request customerId");

            JsonNode items = example.path("items");
            assertTrue(items.isArray() && !items.isEmpty(),
                    "The request example must contain at least one item.");
            for (JsonNode item : items) {
                String sku = textValue(item.path("sku"), "Request item sku");
                assertFalse(sku.isBlank(), "Request item sku must not be blank.");
                assertTrue(sku.length() <= 255, "Request item sku must not exceed 255 characters.");

                assertInt32Quantity(item.path("quantity"), "Request item quantity");

                JsonNode unitPrice = item.path("unitPrice");
                assertTrue(unitPrice.isNumber(), "Request item unitPrice must be numeric.");
                assertTrue(
                        unitPrice.decimalValue().compareTo(new BigDecimal("0.01")) >= 0,
                        "Request item unitPrice must be at least 0.01.");
            }
        }
    }

    @Test
    void shouldDescribeTransversalProblemExamplesWithoutFakeOperations() throws Exception {
        JsonNode openApi = getOpenApiDocument();
        JsonNode resourceNotFound = transversalResponse(openApi, "ArchitectureResourceNotFound");
        JsonNode methodNotAllowed = transversalResponse(openApi, "ArchitectureMethodNotAllowed");

        assertAll(
                "Transversal error documentation",
                () -> assertTransversalProblemExample(
                        openApi, resourceNotFound, 404, "resource_not_found",
                        "Resource not found", "The requested resource was not found."),
                () -> assertTransversalProblemExample(
                        openApi, methodNotAllowed, 405, "method_not_allowed",
                        "Method not allowed", "The HTTP method is not supported for this resource."),
                () -> assertGlobalTransversalDescription(openApi),
                () -> assertNoFictitiousErrorOperations(openApi));
    }

    private JsonNode getOpenApiDocument() throws Exception {
        String responseBody = mockMvc.perform(
                        get("/v3/api-docs").accept(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();

        return objectMapper.readValue(responseBody, JsonNode.class);
    }

    private JsonNode operation(JsonNode openApi, String path, String method) {
        JsonNode operation = openApi.path("paths").path(path).path(method);
        assertFalse(operation.isMissingNode(), "Missing OpenAPI operation: " + method + " " + path);
        return operation;
    }

    private JsonNode response(JsonNode openApi, String path, String method, String statusCode) {
        JsonNode response = operation(openApi, path, method)
                .path("responses")
                .path(statusCode);
        assertFalse(
                response.isMissingNode(),
                "Missing response " + statusCode + " for " + method + " " + path);
        return resolveLocalReference(openApi, response);
    }

    private JsonNode resolveLocalReference(JsonNode openApi, JsonNode node) {
        JsonNode resolved = node;
        Set<String> visitedReferences = new HashSet<>();

        while (resolved.has("$ref")) {
            String reference = resolved.path("$ref").asString();
            assertTrue(reference.startsWith("#/"), "Expected a local OpenAPI reference: " + reference);
            assertTrue(visitedReferences.add(reference), "Circular OpenAPI reference: " + reference);

            resolved = openApi.at(reference.substring(1));
            assertFalse(resolved.isMissingNode(), "Unresolved OpenAPI reference: " + reference);
        }

        return resolved;
    }

    private void assertResponseDescription(
            JsonNode openApi,
            String path,
            String method,
            String statusCode,
            String expectedDescription) {
        assertEquals(
                expectedDescription,
                response(openApi, path, method, statusCode).path("description").asString());
    }

    private void assertProblemJsonResponse(
            JsonNode openApi,
            String path,
            String method,
            String statusCode) {
        JsonNode content = response(openApi, path, method, statusCode).path("content");

        assertTrue(content.has("application/problem+json"));
        assertFalse(content.has("application/json"));
        assertFalse(content.has("*/*"));
        assertEquals(
                PROBLEM_DETAIL_REF,
                content.path("application/problem+json").path("schema").path("$ref").asString());
    }

    private JsonNode problemDetailSchema(JsonNode openApi) {
        JsonNode schema = openApi.path("components").path("schemas").path("ProblemDetail");
        assertFalse(schema.isMissingNode(), "Missing components.schemas.ProblemDetail");
        return schema;
    }

    private JsonNode componentSchema(JsonNode openApi, String name) {
        JsonNode schema = openApi.path("components").path("schemas").path(name);
        assertFalse(schema.isMissingNode(), "Missing components.schemas." + name);
        return resolveLocalReference(openApi, schema);
    }

    private JsonNode transversalResponse(JsonNode openApi, String name) {
        JsonNode response = openApi.path("components").path("responses").path(name);
        assertFalse(response.isMissingNode(), "Missing components.responses." + name);
        return resolveLocalReference(openApi, response);
    }

    private List<JsonNode> referencedExampleValues(
            JsonNode openApi,
            JsonNode mediaType,
            String context) {
        JsonNode examples = mediaType.path("examples");
        assertTrue(
                examples.isObject() && !examples.isEmpty(),
                "Missing explicit examples for " + context + ".");

        List<JsonNode> values = new ArrayList<>();
        for (Map.Entry<String, JsonNode> exampleEntry : examples.properties()) {
            JsonNode exampleReference = exampleEntry.getValue();
            String reference = exampleReference.path("$ref").asString();
            assertTrue(
                    reference.startsWith("#/components/examples/"),
                    "Example " + exampleEntry.getKey() + " for " + context
                            + " must reference components/examples.");
            JsonNode example = resolveLocalReference(openApi, exampleReference);
            JsonNode value = example.path("value");
            assertTrue(
                    !value.isMissingNode() && !value.isNull(),
                    "Referenced example " + reference + " must define a value.");
            values.add(value);
        }
        return values;
    }

    private List<JsonNode> headerExampleValues(
            JsonNode openApi,
            JsonNode header,
            String headerName) {
        List<JsonNode> values = new ArrayList<>();
        JsonNode singleExample = header.path("example");
        if (!singleExample.isMissingNode() && !singleExample.isNull()) {
            values.add(singleExample);
        }

        JsonNode examples = header.path("examples");
        if (examples.isObject()) {
            for (Map.Entry<String, JsonNode> exampleEntry : examples.properties()) {
                JsonNode example = exampleEntry.getValue();
                if (example.has("$ref")) {
                    example = resolveLocalReference(openApi, example);
                }
                JsonNode value = example.has("value") ? example.path("value") : example;
                assertTrue(
                        !value.isMissingNode() && !value.isNull(),
                        "Header example " + exampleEntry.getKey()
                                + " must define a value for " + headerName + ".");
                values.add(value);
            }
        }

        assertFalse(values.isEmpty(), "Missing explicit examples for header " + headerName + ".");
        return values;
    }

    private void assertLocationHeaderExamples(JsonNode openApi, JsonNode header) {
        List<JsonNode> examples = headerExampleValues(openApi, header, "Location");
        for (JsonNode example : examples) {
            orderIdFromLocation(example);
        }
    }

    private void assertAcceptHeaderExamples(JsonNode openApi, JsonNode header) {
        JsonNode required = header.path("required");
        assertAll(
                "Accept header",
                () -> assertTrue(
                        required.isMissingNode()
                                || (required.isBoolean() && !required.booleanValue()),
                        "Accept must remain optional."),
                () -> {
                    for (JsonNode example : headerExampleValues(openApi, header, "Accept")) {
                        MediaType mediaType = assertDoesNotThrow(
                                () -> MediaType.parseMediaType(textValue(example, "Accept example")),
                                "Accept example must be a valid media type.");
                        assertEquals("application", mediaType.getType());
                        assertEquals(
                                "json",
                                mediaType.getSubtype(),
                                "Accept example must identify a supported request media type.");
                        JsonNode requestBody = resolveLocalReference(
                                openApi,
                                operation(openApi, ORDERS_PATH, "post").path("requestBody"));
                        assertTrue(
                                requestBody.path("content").has(
                                        mediaType.getType() + "/" + mediaType.getSubtype()),
                                "Accept example must match a supported request media type.");
                    }
                });
    }

    private void assertAllowHeaderExamples(JsonNode openApi, JsonNode header) {
        assertAll(
                "Allow header",
                () -> assertTrue(
                        header.path("required").isBoolean()
                                && header.path("required").booleanValue(),
                        "Allow must be required for the 405 response."),
                () -> {
                    JsonNode methodNotAllowed = problemExampleByErrorCode(
                            openApi,
                            transversalResponse(openApi, "ArchitectureMethodNotAllowed"),
                            "method_not_allowed");
                    String instance = textValue(
                            methodNotAllowed.path("instance"),
                            "method_not_allowed example instance");
                    assertEquals(
                            ORDERS_PATH,
                            URI.create(instance).getPath(),
                            "The Allow example must describe the documented /v1/orders resource.");
                    Set<String> supportedMethods = documentedHttpMethods(openApi, ORDERS_PATH);
                    assertTrue(
                            supportedMethods.contains("POST"),
                            "POST /v1/orders must be evidenced by the OpenAPI contract.");

                    for (JsonNode example : headerExampleValues(openApi, header, "Allow")) {
                        Set<String> advertisedMethods = new HashSet<>();
                        for (String method : textValue(example, "Allow example").split(",")) {
                            advertisedMethods.add(
                                    method.trim().toUpperCase(Locale.ROOT));
                        }
                        assertEquals(
                                supportedMethods,
                                advertisedMethods,
                                "Allow example must list exactly the methods documented for its resource.");
                    }
                });
    }

    private void assertHeaderDescriptionAtHeaderLevel(JsonNode header, String headerName) {
        assertTrue(
                header.path("description").isString()
                        && !header.path("description").asString().isBlank(),
                headerName + " must have a header-level description.");
        assertFalse(
                header.path("schema").has("description"),
                headerName + " must not duplicate its description in the schema.");
    }

    private void assertOrdersExample(JsonNode openApi, JsonNode example, String context) {
        assertTrue(example.isObject(), context + " example must be a JSON object.");
        JsonNode orderSchema = componentSchema(openApi, "Orders");
        JsonNode orderProperties = orderSchema.path("properties");

        for (String property : List.of(
                "id", "customerId", "status", "total", "createdAt", "items")) {
            assertTrue(orderProperties.has(property), "Orders schema is missing " + property + ".");
            assertTrue(example.has(property), context + " example is missing " + property + ".");
        }

        assertCanonicalUuid(example.path("id"), context + " id");
        assertCanonicalUuid(example.path("customerId"), context + " customerId");
        String status = textValue(example.path("status"), context + " status");
        JsonNode statusEnum = orderProperties.path("status").path("enum");
        assertTrue(statusEnum.isArray(), "Orders schema must define a status enum.");
        assertTrue(
                containsText(statusEnum, status),
                context + " status must be one of the values documented in the Orders schema.");
        assertTrue(example.path("total").isNumber(), context + " total must be numeric.");
        assertDoesNotThrow(
                () -> OffsetDateTime.parse(textValue(example.path("createdAt"), context + " createdAt")),
                context + " createdAt must be an ISO-8601 date-time.");

        JsonNode itemArraySchema = orderProperties.path("items");
        JsonNode itemSchema = resolveLocalReference(openApi, itemArraySchema.path("items"));
        JsonNode itemProperties = itemSchema.path("properties");
        JsonNode items = example.path("items");
        assertTrue(items.isArray() && !items.isEmpty(), context + " items must be a non-empty array.");

        BigDecimal calculatedTotal = BigDecimal.ZERO;
        for (JsonNode item : items) {
            for (String property : List.of(
                    "id", "orderId", "sku", "quantity", "unitPrice", "totalPrice")) {
                assertTrue(itemProperties.has(property), "Order item schema is missing " + property + ".");
            }
            for (Map.Entry<String, JsonNode> property : itemProperties.properties()) {
                assertTrue(
                        item.has(property.getKey()),
                        context + " item example is missing " + property.getKey() + ".");
            }
            assertCanonicalUuid(item.path("id"), context + " item id");
            assertCanonicalUuid(item.path("orderId"), context + " item orderId");
            String sku = textValue(item.path("sku"), context + " item sku");
            assertFalse(sku.isBlank(), context + " item sku must not be blank.");
            assertTrue(sku.length() <= 255, context + " item sku must not exceed 255 characters.");

            int quantityValue = assertInt32Quantity(
                    item.path("quantity"), context + " item quantity");
            JsonNode unitPrice = item.path("unitPrice");
            assertTrue(unitPrice.isNumber(), context + " item unitPrice must be numeric.");
            assertTrue(
                    unitPrice.decimalValue().compareTo(new BigDecimal("0.01")) >= 0,
                    context + " item unitPrice must be at least 0.01.");
            BigDecimal itemTotal = unitPrice.decimalValue()
                    .multiply(BigDecimal.valueOf(quantityValue));
            assertTrue(item.path("totalPrice").isNumber(),
                    context + " item totalPrice must be numeric.");
            assertEquals(
                    0,
                    itemTotal.compareTo(item.path("totalPrice").decimalValue()),
                    context + " item totalPrice must equal quantity times unitPrice.");
            calculatedTotal = calculatedTotal.add(itemTotal);
        }

        assertEquals(
                0,
                calculatedTotal.compareTo(example.path("total").decimalValue()),
                context + " total must equal the sum of item quantities times unit prices.");
    }

    private void assertPostBadRequestExamples(JsonNode openApi) {
        List<JsonNode> examples = problemResponseExamples(openApi, ORDERS_PATH, "post", "400");
        assertTrue(
                examples.size() >= 3,
                "POST 400 must provide examples for validation, invalid UUID, and malformed JSON.");

        for (JsonNode example : examples) {
            assertProblemDetailShape(example, 400, "POST /v1/orders 400");
            assertEquals(ORDERS_PATH, example.path("instance").asString());
            String errorCode = example.path("errorCode").asString();
            if ("invalid_request".equals(errorCode)) {
                assertEquals("Invalid request", example.path("title").asString());
                assertTrue(example.path("detail").asString().startsWith("Invalid fields: "));
                assertTrue(!example.path("fields").isEmpty());
            } else {
                assertEquals("invalid_payload", errorCode);
                assertEquals("Invalid payload", example.path("title").asString());
                String detail = example.path("detail").asString();
                assertTrue(
                        detail.equals("The request body is invalid or malformed.")
                                || detail.startsWith("Invalid payload: "));
                if (example.path("fields").has("customerId")) {
                    assertEquals("Invalid payload: customerId", detail);
                }
            }
        }

        assertTrue(
                examples.stream().anyMatch(example ->
                        "invalid_request".equals(example.path("errorCode").asString())
                                && example.path("detail").asString().startsWith("Invalid fields: ")),
                "POST 400 must include a validation-fields example.");
        assertTrue(
                examples.stream().anyMatch(example ->
                        "invalid_payload".equals(example.path("errorCode").asString())
                                && "Invalid value. Expected a UUID."
                                        .equals(example.path("fields").path("customerId").asString())),
                "POST 400 must include an invalid-customerId UUID example.");
        assertTrue(
                examples.stream().anyMatch(example ->
                        "invalid_payload".equals(example.path("errorCode").asString())
                                && "The request body is invalid or malformed."
                                        .equals(example.path("detail").asString())
                                && example.path("fields").isEmpty()),
                "POST 400 must include a malformed-JSON example with empty fields.");
    }

    private void assertProblemExamples(
            JsonNode openApi,
            String path,
            String method,
            String statusCode,
            int status,
            String errorCode,
            String title,
            String detail,
            String instance) {
        List<JsonNode> examples = problemResponseExamples(openApi, path, method, statusCode);
        assertFalse(examples.isEmpty(), "Missing examples for " + method + " " + path + " " + statusCode);

        for (JsonNode example : examples) {
            assertProblemDetailShape(example, status, method + " " + path + " " + statusCode);
            assertEquals(errorCode, example.path("errorCode").asString());
            assertEquals(title, example.path("title").asString());
            assertEquals(detail, example.path("detail").asString());
            String actualInstance = example.path("instance").asString();
            if (instance.endsWith("/{orderId}")) {
                assertTrue(actualInstance.startsWith(ORDERS_PATH + "/"));
                String orderId = actualInstance.substring((ORDERS_PATH + "/").length());
                assertCanonicalUuid(
                        orderId, "Order endpoint example instance UUID");
            } else {
                assertEquals(instance, actualInstance);
            }
            JsonNode fields = example.path("fields");
            if (status == 400 && "get".equals(method)) {
                assertTrue(fields.has("id"), "GET 400 example must include the invalid id field.");
                assertEquals(
                        "Invalid value. Expected a UUID.",
                        fields.path("id").asString(),
                        "GET 400 id message must match the handler.");
            }
            if (Set.of(
                    "order_not_found",
                    "not_acceptable",
                    "unsupported_media_type",
                    "internal_server_error")
                    .contains(errorCode)) {
                assertTrue(
                        fields.isObject() && fields.isEmpty(),
                        errorCode + " example must have an empty fields object.");
            }
        }
    }

    private List<JsonNode> problemResponseExamples(
            JsonNode openApi,
            String path,
            String method,
            String statusCode) {
        JsonNode mediaType = response(openApi, path, method, statusCode)
                .path("content")
                .path("application/problem+json");
        assertFalse(
                mediaType.isMissingNode(),
                "Missing application/problem+json for " + method + " " + path + " " + statusCode);
        assertEquals(
                PROBLEM_DETAIL_REF,
                mediaType.path("schema").path("$ref").asString());
        return referencedExampleValues(
                openApi, mediaType, method + " " + path + " " + statusCode);
    }

    private void assertProblemDetailShape(JsonNode example, int expectedStatus, String context) {
        assertTrue(example.isObject(), context + " example must be a JSON object.");
        assertEquals(7, example.size(), context + " example must contain only the seven contract attributes.");
        for (String property : REQUIRED_PROBLEM_DETAIL_PROPERTIES) {
            assertTrue(example.has(property), context + " example is missing " + property + ".");
        }

        String errorCode = textValue(example.path("errorCode"), context + " errorCode");
        assertTrue(
                errorCode.matches("^[a-z][a-z0-9]*(_[a-z0-9]+)*$"),
                context + " errorCode must use lower_snake_case.");
        assertEquals(
                "urn:architecture:problem:" + errorCode,
                textValue(example.path("type"), context + " type"));
        assertTrue(example.path("status").isIntegralNumber(), context + " status must be an integer.");
        assertEquals(expectedStatus, example.path("status").intValue());
        textValue(example.path("title"), context + " title");
        textValue(example.path("detail"), context + " detail");
        String instance = textValue(example.path("instance"), context + " instance");
        URI instanceUri = assertDoesNotThrow(
                () -> URI.create(instance),
                context + " instance must be a valid URI reference.");
        assertTrue(instanceUri.getRawQuery() == null,
                context + " instance must not include a query string.");

        JsonNode fields = example.path("fields");
        assertTrue(fields.isObject(), context + " fields must be an object.");
        fields.forEach(field ->
                assertTrue(field.isString(), context + " field values must be strings."));
    }

    private void assertTransversalProblemExample(
            JsonNode openApi,
            JsonNode response,
            int status,
            String errorCode,
            String title,
            String detail) {
        assertTrue(
                response.path("description").asString().contains(errorCode),
                "Reusable response description must identify " + errorCode + ".");
        JsonNode mediaType = response.path("content").path("application/problem+json");
        assertFalse(mediaType.isMissingNode(),
                "Transversal responses must use application/problem+json.");
        assertEquals(
                PROBLEM_DETAIL_REF,
                mediaType.path("schema").path("$ref").asString());
        List<JsonNode> examples = referencedExampleValues(
                openApi, mediaType, errorCode + " transversal response");
        assertFalse(examples.isEmpty());

        for (JsonNode example : examples) {
            assertProblemDetailShape(example, status, errorCode);
            assertEquals(errorCode, example.path("errorCode").asString());
            assertEquals(title, example.path("title").asString());
            assertEquals(detail, example.path("detail").asString());
            assertTrue(example.path("instance").asString().startsWith("/v1/"));
            assertTrue(example.path("fields").isEmpty());
        }
    }

    private JsonNode problemExampleByErrorCode(
            JsonNode openApi,
            JsonNode response,
            String errorCode) {
        JsonNode mediaType = response.path("content").path("application/problem+json");
        return referencedExampleValues(openApi, mediaType, errorCode + " response")
                .stream()
                .filter(example -> errorCode.equals(example.path("errorCode").asString()))
                .findFirst()
                .orElseThrow(() -> new AssertionError(
                        "No component example found for errorCode " + errorCode + "."));
    }

    private void assertGlobalTransversalDescription(JsonNode openApi) {
        String description = textValue(
                openApi.path("info").path("description"),
                "OpenAPI info.description");
        assertAll(
                "Global description content",
                () -> assertTrue(description.contains("### Cross-cutting error responses")),
                () -> assertTrue(description.contains("resource_not_found")),
                () -> assertTrue(description.contains("method_not_allowed")),
                () -> assertTrue(description.contains("404")),
                () -> assertTrue(description.contains("405")),
                () -> assertTrue(description.contains("application/problem+json")),
                () -> assertTrue(description.contains("Allow")),
                () -> assertTrue(
                        documentsAllowAsRequiredFor405(description),
                        "The global description must state that Allow is required for HTTP 405."),
                () -> assertTrue(description.contains(
                        "#/components/responses/ArchitectureResourceNotFound")),
                () -> assertTrue(description.contains(
                        "#/components/responses/ArchitectureMethodNotAllowed")),
                () -> assertGlobalTransversalExamples(openApi, description));
    }

    private boolean documentsAllowAsRequiredFor405(String description) {
        Pattern requirement = Pattern.compile(
                "\\b(required|mandatory|obligatory|necessary)\\b"
                        + "|\\bmust\\s+(?:be\\s+)?(?:included|present|provided|sent|returned|supplied)\\b"
                        + "|\\bmust\\s+(?:include|provide|send|return|supply)\\b");
        for (String paragraph : description.toLowerCase(Locale.ROOT).split("\\n\\s*\\n")) {
            boolean methodNotAllowedContext = paragraph.contains("405")
                    || paragraph.contains("method_not_allowed")
                    || paragraph.contains("method not allowed");
            boolean statesRequired = requirement.matcher(paragraph).find();
            boolean saysOptional = paragraph.contains("optional")
                    || paragraph.contains("not required")
                    || paragraph.contains("not mandatory");
            if (methodNotAllowedContext && paragraph.contains("allow")
                    && statesRequired && !saysOptional) {
                return true;
            }
        }
        return false;
    }

    private void assertGlobalTransversalExamples(JsonNode openApi, String description) {
        Map<String, JsonNode> descriptionExamples = jsonExamplesByErrorCode(description);
        assertAll(
                "Global transversal examples",
                () -> assertGlobalExampleExistsAndMatchesComponent(
                        openApi, descriptionExamples, "resource_not_found",
                        "ArchitectureResourceNotFound"),
                () -> assertGlobalExampleExistsAndMatchesComponent(
                        openApi, descriptionExamples, "method_not_allowed",
                        "ArchitectureMethodNotAllowed"));
    }

    private void assertGlobalExampleExistsAndMatchesComponent(
            JsonNode openApi,
            Map<String, JsonNode> descriptionExamples,
            String errorCode,
            String responseName) {
        JsonNode documentedExample = descriptionExamples.get(errorCode);
        assertTrue(
                documentedExample != null,
                "The global description must include a JSON example for " + errorCode + ".");
        if (documentedExample != null) {
            assertEquals(
                    problemExampleByErrorCode(
                            openApi, transversalResponse(openApi, responseName), errorCode),
                    documentedExample,
                    "The global example must match the reusable response component.");
        }
    }

    private void assertNoFictitiousErrorOperations(JsonNode openApi) {
        JsonNode paths = openApi.path("paths");
        Set<String> actualOperations = new HashSet<>();
        for (Map.Entry<String, JsonNode> path : paths.properties()) {
            for (Map.Entry<String, JsonNode> itemProperty : path.getValue().properties()) {
                String method = itemProperty.getKey().toLowerCase(Locale.ROOT);
                if (OPENAPI_HTTP_METHODS.contains(method)) {
                    actualOperations.add(method.toUpperCase(Locale.ROOT) + " " + path.getKey());
                }
            }
        }
        assertEquals(
                Set.of("POST " + ORDERS_PATH, "GET " + ORDER_PATH),
                actualOperations,
                "Only the approved order creation and retrieval operations may be documented.");
    }

    private Set<String> documentedHttpMethods(JsonNode openApi, String path) {
        JsonNode pathItem = openApi.path("paths").path(path);
        assertFalse(pathItem.isMissingNode(), "Missing OpenAPI path item: " + path);
        Set<String> methods = new HashSet<>();
        for (Map.Entry<String, JsonNode> itemProperty : pathItem.properties()) {
            String method = itemProperty.getKey().toLowerCase(Locale.ROOT);
            if (OPENAPI_HTTP_METHODS.contains(method)) {
                methods.add(method.toUpperCase(Locale.ROOT));
            }
        }
        return methods;
    }

    private Map<String, JsonNode> jsonExamplesByErrorCode(String description) {
        Matcher matcher = Pattern.compile("```json\\s*(.*?)\\s*```", Pattern.DOTALL)
                .matcher(description);
        Map<String, JsonNode> examples = new java.util.HashMap<>();
        while (matcher.find()) {
            JsonNode example = assertDoesNotThrow(
                    () -> objectMapper.readValue(matcher.group(1), JsonNode.class),
                    "The global description must contain valid JSON examples.");
            String errorCode = textValue(example.path("errorCode"), "Global example errorCode");
            assertTrue(
                    examples.putIfAbsent(errorCode, example) == null,
                    "The global description must not duplicate the " + errorCode + " example.");
        }
        return examples;
    }

    private boolean containsText(JsonNode array, String expected) {
        for (JsonNode item : array) {
            if (expected.equals(item.asString())) {
                return true;
            }
        }
        return false;
    }

    private String textValue(JsonNode value, String context) {
        assertTrue(value.isString(), context + " must be a string.");
        return value.asString();
    }

    private String assertCanonicalUuid(JsonNode value, String context) {
        return assertCanonicalUuid(textValue(value, context), context);
    }

    private String assertCanonicalUuid(String value, String context) {
        UUID uuid = assertDoesNotThrow(
                () -> UUID.fromString(value),
                context + " must be a valid UUID.");
        assertEquals(uuid.toString(), value, context + " must use canonical UUID notation.");
        return value;
    }

    private int assertInt32Quantity(JsonNode value, String context) {
        assertTrue(value.isIntegralNumber(), context + " must be an integer.");
        BigInteger quantity = assertDoesNotThrow(
                () -> value.decimalValue().toBigIntegerExact(),
                context + " must have an exact integer representation.");
        assertTrue(
                quantity.compareTo(BigInteger.valueOf(Integer.MIN_VALUE)) >= 0
                        && quantity.compareTo(BigInteger.valueOf(Integer.MAX_VALUE)) <= 0,
                context + " must fit the int32 range.");
        int int32Quantity = quantity.intValue();
        assertTrue(int32Quantity > 0, context + " must be positive.");
        return int32Quantity;
    }

    private String orderIdFromLocation(JsonNode example) {
        String value = textValue(example, "Location example");
        URI location = assertDoesNotThrow(
                () -> URI.create(value),
                "Location example must be a valid URI.");
        assertTrue(location.isAbsolute(), "Location example must be an absolute URI.");
        assertTrue(location.getRawQuery() == null, "Location example must not include a query.");

        String path = location.getPath();
        String orderPrefix = ORDERS_PATH + "/";
        assertTrue(
                path != null && path.startsWith(orderPrefix),
                "Location example must identify an order resource.");
        String orderId = path.substring(orderPrefix.length());
        assertFalse(orderId.contains("/"), "Location example must identify one order.");
        return assertCanonicalUuid(orderId, "Location order identifier");
    }
}
