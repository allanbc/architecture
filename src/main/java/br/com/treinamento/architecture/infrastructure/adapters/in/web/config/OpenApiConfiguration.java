package br.com.treinamento.architecture.infrastructure.adapters.in.web.config;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import org.springdoc.core.customizers.OpenApiCustomizer;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.examples.Example;
import io.swagger.v3.oas.models.headers.Header;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.IntegerSchema;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.ObjectSchema;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.media.StringSchema;
import io.swagger.v3.oas.models.parameters.RequestBody;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.responses.ApiResponses;

@Configuration(proxyBeanMethods = false)
public class OpenApiConfiguration {

    private static final String ORDERS_PATH = "/v1/orders";
    private static final String ORDER_PATH = "/v1/orders/{id}";
    private static final String PROBLEM_DETAIL_REF = "#/components/schemas/ProblemDetail";
    private static final String PROBLEM_JSON = "application/problem+json";
    private static final String TRANSVERSAL_DESCRIPTION_MARKER =
            "### Cross-cutting error responses";
    private static final String RESOURCE_NOT_FOUND_RESPONSE =
            "ArchitectureResourceNotFound";
    private static final String METHOD_NOT_ALLOWED_RESPONSE =
            "ArchitectureMethodNotAllowed";

    @Bean
    OpenApiCustomizer orderApiOpenApiCustomizer() {
        return openApi -> {
            Components components = components(openApi);
            components.addSchemas("ProblemDetail", problemDetailSchema());
            OpenApiExamples.register(components);
            documentRequestOrderItemSchema(components);

            addTransversalResponses(components);
            documentCreateOrder(openApi);
            documentCreateOrderRequest(openApi);
            documentGetOrder(openApi);
            documentTransversalErrors(openApi);
        };
    }

    private void documentRequestOrderItemSchema(Components components) {
        Map<String, Schema> schemas = components.getSchemas();
        Schema<?> requestOrderItem = schemas == null
                ? null
                : schemas.get("RequestOrderItem");
        Map<String, Schema> properties = requestOrderItem == null
                ? null
                : requestOrderItem.getProperties();
        if (properties == null
                || !properties.containsKey("sku")
                || !properties.containsKey("quantity")) {
            throw new IllegalStateException(
                    "RequestOrderItem must expose sku and quantity properties in OpenAPI.");
        }

        Schema<?> sku = properties.get("sku");
        sku.setMinLength(1);

        Schema<?> quantity = properties.get("quantity");
        quantity.setType("integer");
        quantity.setTypes(Set.of("integer"));
        quantity.setFormat("int32");
        quantity.setMinimum(BigDecimal.ONE);
    }

    private void documentCreateOrder(OpenAPI openApi) {
        Operation operation = operation(openApi, ORDERS_PATH, "post");
        if (operation == null) {
            return;
        }

        ApiResponses responses = responses(operation);
        responses.remove("200");

        ApiResponse created = responses.get("201");
        if (created == null) {
            created = new ApiResponse();
        }
        created.setDescription("Created");
        created.setContent(jsonContent("#/components/schemas/Orders"));
        addExampleReference(
                created.getContent().get("application/json"),
                OpenApiExamples.CREATED_ORDER);

        Header location = created.getHeaders() == null
                ? null
                : created.getHeaders().get("Location");
        if (location == null) {
            location = new Header();
        }
        location.setDescription("URI of the newly created order.");
        location.setSchema(stringSchema(null, "uri"));
        location.setRequired(true);
        addExampleReference(location, OpenApiExamples.CREATED_ORDER_LOCATION);
        created.addHeaderObject("Location", location);
        responses.put("201", created);

        addProblemResponse(
                responses,
                "400",
                "Bad Request",
                List.of(
                        OpenApiExamples.POST_VALIDATION_ERROR,
                        OpenApiExamples.POST_REQUIRED_FIELDS,
                        OpenApiExamples.POST_INVALID_UUID,
                        OpenApiExamples.POST_INVALID_PAYLOAD));
        addProblemResponse(
                responses,
                "406",
                "Not Acceptable",
                List.of(OpenApiExamples.POST_NOT_ACCEPTABLE));
        addProblemResponse(
                responses,
                "415",
                "Unsupported Media Type",
                List.of(OpenApiExamples.UNSUPPORTED_MEDIA_TYPE));
        responses.get("415").addHeaderObject("Accept", acceptHeader());
        addExampleReference(
                responses.get("415").getHeaders().get("Accept"),
                OpenApiExamples.ACCEPT_SUPPORTED_REQUEST_MEDIA_TYPE);
        addProblemResponse(
                responses,
                "500",
                "Internal Server Error",
                List.of(OpenApiExamples.POST_INTERNAL_SERVER_ERROR));
    }

    private void documentGetOrder(OpenAPI openApi) {
        Operation operation = operation(openApi, ORDER_PATH, "get");
        if (operation == null) {
            return;
        }

        ApiResponses responses = responses(operation);
        ApiResponse ok = responses.get("200");
        if (ok == null) {
            ok = new ApiResponse();
        }
        ok.setDescription("OK");
        ok.setContent(jsonContent("#/components/schemas/Orders"));
        addExampleReference(
                ok.getContent().get("application/json"),
                OpenApiExamples.RETRIEVED_ORDER);
        responses.put("200", ok);

        addProblemResponse(
                responses,
                "400",
                "Bad Request",
                List.of(OpenApiExamples.GET_INVALID_UUID));
        addProblemResponse(
                responses,
                "404",
                "Not Found",
                List.of(OpenApiExamples.ORDER_NOT_FOUND));
        addProblemResponse(
                responses,
                "406",
                "Not Acceptable",
                List.of(OpenApiExamples.GET_NOT_ACCEPTABLE));
        addProblemResponse(
                responses,
                "500",
                "Internal Server Error",
                List.of(OpenApiExamples.GET_INTERNAL_SERVER_ERROR));
    }

    private void documentCreateOrderRequest(OpenAPI openApi) {
        Operation operation = operation(openApi, ORDERS_PATH, "post");
        if (operation == null) {
            return;
        }

        RequestBody requestBody = operation.getRequestBody();
        if (requestBody != null
                && requestBody.get$ref() != null
                && requestBody.get$ref().startsWith("#/components/requestBodies/")) {
            String componentName = requestBody.get$ref()
                    .substring("#/components/requestBodies/".length());
            if (openApi.getComponents() != null
                    && openApi.getComponents().getRequestBodies() != null) {
                requestBody = openApi.getComponents().getRequestBodies().get(componentName);
            }
        }
        if (requestBody == null || requestBody.getContent() == null) {
            throw new IllegalStateException(
                    "POST /v1/orders must define a request body to document its example.");
        }

        MediaType jsonMediaType = requestBody.getContent().get("application/json");
        if (jsonMediaType == null) {
            throw new IllegalStateException(
                    "POST /v1/orders must support application/json to document its example.");
        }
        addExampleReference(jsonMediaType, OpenApiExamples.CREATE_ORDER_REQUEST);
    }

    private void addProblemResponse(
            ApiResponses responses,
            String statusCode,
            String description,
            List<String> exampleNames) {
        ApiResponse response = responses.get(statusCode);
        if (response == null || response.get$ref() != null) {
            response = new ApiResponse();
        }
        response.setDescription(description);
        Content content = problemJsonContent();
        MediaType mediaType = content.get(PROBLEM_JSON);
        exampleNames.forEach(exampleName -> addExampleReference(mediaType, exampleName));
        response.setContent(content);
        responses.put(statusCode, response);
    }

    private void addTransversalResponses(Components components) {
        ApiResponse resourceNotFound = problemResponse(
                "Not Found: the requested resource does not exist (resource_not_found).");
        addExampleReference(
                resourceNotFound.getContent().get(PROBLEM_JSON),
                OpenApiExamples.RESOURCE_NOT_FOUND);
        components.addResponses(RESOURCE_NOT_FOUND_RESPONSE, resourceNotFound);

        ApiResponse methodNotAllowed = problemResponse(
                "Method Not Allowed: the resource does not support the requested method (method_not_allowed).");
        methodNotAllowed.addHeaderObject("Allow", new Header()
                .description("HTTP methods supported by the resource.")
                .schema(stringSchema(null, null))
                .required(true));
        addExampleReference(
                methodNotAllowed.getContent().get(PROBLEM_JSON),
                OpenApiExamples.METHOD_NOT_ALLOWED);
        addExampleReference(
                methodNotAllowed.getHeaders().get("Allow"),
                OpenApiExamples.ALLOW_SUPPORTED_METHODS);
        components.addResponses(METHOD_NOT_ALLOWED_RESPONSE, methodNotAllowed);
    }

    private void documentTransversalErrors(OpenAPI openApi) {
        Info info = openApi.getInfo();
        if (info == null) {
            return;
        }

        String description = info.getDescription();
        if (description != null && description.contains(TRANSVERSAL_DESCRIPTION_MARKER)) {
            return;
        }

        String transversalDescription = TRANSVERSAL_DESCRIPTION_MARKER
                + "\n\n"
                + "- `resource_not_found` (404): a requested resource does not exist. "
                + "The response uses `application/problem+json`. "
                + "Reusable response: `#/components/responses/"
                + RESOURCE_NOT_FOUND_RESPONSE
                + "`.\n\n"
                + "Example:\n\n```json\n"
                + OpenApiExamples.json(OpenApiExamples.RESOURCE_NOT_FOUND)
                + "\n```\n\n"
                + "- `method_not_allowed` (405): the resource exists but does not support "
                + "the requested method. The `Allow` header is required and lists supported "
                + "methods. The response uses `application/problem+json`. "
                + "Reusable response: `#/components/responses/"
                + METHOD_NOT_ALLOWED_RESPONSE
                + "`.\n\n"
                + "Example:\n\n```json\n"
                + OpenApiExamples.json(OpenApiExamples.METHOD_NOT_ALLOWED)
                + "\n```";

        info.setDescription(description == null || description.isBlank()
                ? transversalDescription
                : description + "\n\n" + transversalDescription);
    }

    private ApiResponse problemResponse(String description) {
        ApiResponse response = new ApiResponse();
        response.setDescription(description);
        response.setContent(problemJsonContent());
        return response;
    }

    private Content problemJsonContent() {
        Content content = new Content();
        MediaType mediaType = new MediaType();
        mediaType.setSchema(schemaReference(PROBLEM_DETAIL_REF));
        content.addMediaType(PROBLEM_JSON, mediaType);
        return content;
    }

    private Content jsonContent(String schemaReference) {
        Content content = new Content();
        MediaType mediaType = new MediaType();
        mediaType.setSchema(schemaReference(schemaReference));
        content.addMediaType("application/json", mediaType);
        return content;
    }

    private Schema<?> schemaReference(String reference) {
        Schema<Object> schema = new Schema<>();
        schema.set$ref(reference);
        return schema;
    }

    private ObjectSchema problemDetailSchema() {
        ObjectSchema schema = new ObjectSchema();
        schema.setDescription("Standard problem details for API error responses.");
        schema.setProperties(java.util.Map.of(
                "type", stringSchema("URI identifying the problem type.", "uri"),
                "title", stringSchema("Short, human-readable summary of the problem type.", null),
                "status", integerSchema(
                        "HTTP status code generated by the origin server.", "int32"),
                "detail", stringSchema(
                        "Human-readable explanation specific to this problem occurrence.", null),
                "instance", stringSchema(
                        "URI reference identifying this specific problem occurrence.",
                        "uri-reference"),
                "errorCode", errorCodeSchema(),
                "fields", fieldsSchema()));
        schema.getProperties().get("type")
                .setExample("urn:architecture:problem:invalid_request");
        schema.getProperties().get("title").setExample("Invalid request");
        schema.getProperties().get("status").setExample(400);
        schema.getProperties().get("detail").setExample("Invalid fields: id");
        schema.getProperties().get("instance").setExample("/v1/orders/invalid-uuid");
        schema.getProperties().get("errorCode").setExample("invalid_request");
        schema.getProperties().get("fields")
                .setExample(java.util.Map.of("id", "Invalid value. Expected a UUID."));
        schema.setRequired(List.of(
                "type", "title", "status", "detail", "instance", "errorCode", "fields"));
        return schema;
    }

    private StringSchema errorCodeSchema() {
        StringSchema schema = stringSchema(
                "Stable application-defined error code in lower_snake_case.",
                null);
        schema.setPattern("^[a-z][a-z0-9]*(_[a-z0-9]+)*$");
        return schema;
    }

    private ObjectSchema fieldsSchema() {
        ObjectSchema schema = new ObjectSchema();
        schema.setDescription("Invalid fields and their validation messages.");
        schema.setAdditionalProperties(stringSchema(
                "Validation message associated with a field.",
                null));
        return schema;
    }

    private StringSchema stringSchema(String description, String format) {
        StringSchema schema = new StringSchema();
        schema.setDescription(description);
        if (format != null) {
            schema.setFormat(format);
        }
        return schema;
    }

    private IntegerSchema integerSchema(String description, String format) {
        IntegerSchema schema = new IntegerSchema();
        schema.setDescription(description);
        schema.setFormat(format);
        return schema;
    }

    private Header acceptHeader() {
        return new Header()
                .description("Media types supported for request content.")
                .schema(stringSchema(null, null))
                .required(false);
    }

    private void addExampleReference(MediaType mediaType, String exampleName) {
        mediaType.addExamples(
                exampleName,
                exampleReference(exampleName));
    }

    private void addExampleReference(Header header, String exampleName) {
        Map<String, Example> examples = header.getExamples() == null
                ? new LinkedHashMap<>()
                : new LinkedHashMap<>(header.getExamples());
        examples.put(exampleName, exampleReference(exampleName));
        header.setExamples(examples);
    }

    private Example exampleReference(String exampleName) {
        return OpenApiExamples.reference(exampleName);
    }

    private Components components(OpenAPI openApi) {
        Components components = openApi.getComponents();
        if (components == null) {
            components = new Components();
            openApi.setComponents(components);
        }
        return components;
    }

    private Operation operation(OpenAPI openApi, String path, String method) {
        if (openApi.getPaths() == null || openApi.getPaths().get(path) == null) {
            return null;
        }

        return switch (method) {
            case "get" -> openApi.getPaths().get(path).getGet();
            case "post" -> openApi.getPaths().get(path).getPost();
            default -> null;
        };
    }

    private ApiResponses responses(Operation operation) {
        ApiResponses responses = operation.getResponses();
        if (responses == null) {
            responses = new ApiResponses();
            operation.setResponses(responses);
        }
        return responses;
    }
}
