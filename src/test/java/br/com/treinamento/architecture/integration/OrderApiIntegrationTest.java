package br.com.treinamento.architecture.integration;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import java.util.stream.Stream;
import java.util.UUID;

import org.junit.jupiter.api.MethodOrderer.OrderAnnotation;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import br.com.treinamento.architecture.support.SpringPostgresIntegrationTest;

@SpringBootTest(properties = "spring.flyway.enabled=true")
@AutoConfigureMockMvc
@TestMethodOrder(OrderAnnotation.class)
@WithMockUser
class OrderApiIntegrationTest extends SpringPostgresIntegrationTest {

        @Autowired
        private MockMvc mockMvc;

        private static String createdOrderLocation;

        /**
         * Testa a criação de um pedido e a persistência no banco de dados PostgreSQL.
         *
         * <p>
         * Este teste realiza uma requisição POST para criar um pedido válido e
         * verifica se o pedido foi criado com sucesso, retornando o status HTTP 201
         * (Created) e o cabeçalho "Location" contendo a URL do recurso criado.
         * </p>
         *
         * <p>
         * Em seguida, realiza uma requisição GET para recuperar o pedido criado e
         * verifica se os dados retornados correspondem aos esperados.
         * </p>
         *
         * <p>
         * O teste é executado em duas etapas, garantindo que a criação e a
         * recuperação do pedido funcionem corretamente.
         * </p>
         */
        @Test
        @Order(1)
        void shouldCreateAndPersistOrder() throws Exception {
                createdOrderLocation = mockMvc.perform(post("/v1/orders")
                                .with(csrf())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(validOrderJson()))
                                .andExpect(status().isCreated())
                                .andExpect(header().exists("Location"))
                                .andExpect(jsonPath("$.id").isNotEmpty())
                                .andExpect(jsonPath("$.customerId").value("696b3724-e2aa-4494-9f3f-b5bf36c4c205"))
                                .andExpect(jsonPath("$.status").value("CREATED"))
                                .andExpect(jsonPath("$.total").value(21.0))
                                .andExpect(jsonPath("$.items", hasSize(1)))
                                .andReturn()
                                .getResponse()
                                .getHeader("Location");
        }

        /**
         * Testa a recuperação de um pedido previamente criado no banco de dados
         * PostgreSQL.
         *
         * <p>
         * Este teste realiza uma requisição GET para recuperar o pedido criado na
         * etapa anterior e verifica se os dados retornados correspondem aos
         * esperados.
         * </p>
         *
         * <p>
         * O teste é executado após a criação do pedido, garantindo que a
         * recuperação funcione corretamente.
         * </p>
         */
        @Test
        @Order(2)
        void shouldRetrieveOrderFromPostgres() throws Exception {
                mockMvc.perform(get(createdOrderLocation))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.customerId").value("696b3724-e2aa-4494-9f3f-b5bf36c4c205"))
                                .andExpect(jsonPath("$.items[0].sku").value("SKU-1"))
                                .andExpect(jsonPath("$.items[0].quantity").value(2));
        }

        /**
         * Testa a validação de pedidos inválidos.
         *
         * <p>
         * Este teste utiliza o recurso de testes parametrizados do JUnit 5 para
         * verificar diferentes cenários de pedidos inválidos. Para cada cenário,
         * realiza uma requisição POST com um payload inválido e verifica se o
         * status HTTP retornado é 400 (Bad Request) e se o campo específico que
         * causou a falha de validação está presente na resposta.
         * </p>
         *
         * <p>
         * Os cenários testados incluem:
         * </p>
         * <ul>
         * <li>Cliente ausente</li>
         * <li>Lista de itens vazia</li>
         * <li>Quantidade inválida (menor ou igual a zero)</li>
         * </ul>
         *
         * @param scenario Descrição do cenário de teste
         * @param payload  Payload JSON do pedido inválido
         * @param field    Campo específico que causou a falha de validação
         */

        @ParameterizedTest(name = "{0}")
        @MethodSource("invalidOrders")
        @Order(3)
        void shouldRejectInvalidOrders(
                        String scenario,
                        String payload,
                        String field) throws Exception {

                mockMvc.perform(post("/v1/orders")
                                .with(csrf())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(payload))
                                .andExpect(status().isBadRequest())
                                .andExpect(content().contentTypeCompatibleWith(
                                                MediaType.APPLICATION_PROBLEM_JSON))
                                .andExpect(jsonPath("$.type").value(
                                                "urn:architecture:problem:invalid_request"))
                                .andExpect(jsonPath("$.title").value("Invalid request"))
                                .andExpect(jsonPath("$.status").value(400))
                                .andExpect(jsonPath("$.detail").value(
                                                startsWith("Invalid fields: ")))
                                .andExpect(jsonPath("$.instance").value("/v1/orders"))
                                .andExpect(jsonPath("$.errorCode").value("invalid_request"))
                                .andExpect(jsonPath("$.fields").isMap())
                                .andExpect(jsonPath("$['fields']['" + field + "']").exists())
                                .andExpect(jsonPath("$.httpStatusCode").doesNotExist())
                                .andExpect(jsonPath("$.message").doesNotExist())
                                .andExpect(header().doesNotExist("Location"));
        }

        static Stream<Arguments> invalidOrders() {
                return Stream.of(
                                Arguments.of("cliente ausente",
                                                """
                                                                {"items":[{"sku":"SKU-1","quantity":2,"unitPrice":10.50}]}
                                                                """,
                                                "customerId"),

                                Arguments.of("lista de itens vazia",
                                                """
                                                                {"customerId":"696b3724-e2aa-4494-9f3f-b5bf36c4c205","items":[]}
                                                                """,
                                                "items"),

                                Arguments.of("quantidade inválida",
                                                """
                                                                {"customerId":"696b3724-e2aa-4494-9f3f-b5bf36c4c205","items":[{"sku":"SKU-1","quantity":0,"unitPrice":10.50}]}
                                                                """,
                                                "items[0].quantity"),

                                Arguments.of("lista de itens nula",
                                                """
                                                                {"customerId":"696b3724-e2aa-4494-9f3f-b5bf36c4c205","items":null}
                                                                """,
                                                "items"),

                                Arguments.of("lista de itens ausente",
                                                """
                                                                {"customerId":"696b3724-e2aa-4494-9f3f-b5bf36c4c205"}
                                                                """,
                                                "items"),

                                Arguments.of("elemento nulo na lista",
                                                """
                                                                {"customerId":"696b3724-e2aa-4494-9f3f-b5bf36c4c205","items":[null]}
                                                                """,
                                                "items[0]"),

                                Arguments.of("elementos válidos e nulos na lista",
                                                """
                                                                {
                                                                    "customerId":"696b3724-e2aa-4494-9f3f-b5bf36c4c205",
                                                                    "items":[
                                                                        {"sku":"SKU-1","quantity":2,"unitPrice":10.50},
                                                                        null
                                                                    ]
                                                                }
                                                                """,
                                                "items[1]"));
        }

        /**
         * Verifica se um pedido com SKU de 255 caracteres
         * pode ser criado e recuperado com sucesso.
         */
        @Test
        @Order(4)
        void shouldCreateOrderWhenSkuHas255Characters() throws Exception {
                String sku = "X".repeat(255);

                String location = mockMvc.perform(post("/v1/orders")
                                .with(csrf())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(orderJsonWithSku(sku)))
                                .andExpect(status().isCreated())
                                .andExpect(header().exists("Location"))
                                .andExpect(jsonPath("$.id").isNotEmpty())
                                .andExpect(jsonPath("$.customerId")
                                                .value("696b3724-e2aa-4494-9f3f-b5bf36c4c205"))
                                .andExpect(jsonPath("$.status").value("CREATED"))
                                .andExpect(jsonPath("$.total").value(21.0))
                                .andExpect(jsonPath("$.items", hasSize(1)))
                                .andExpect(jsonPath("$.items[0].sku").value(sku))
                                .andReturn()
                                .getResponse()
                                .getHeader("Location");

                mockMvc.perform(get(location))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.customerId")
                                                .value("696b3724-e2aa-4494-9f3f-b5bf36c4c205"))
                                .andExpect(jsonPath("$.custumerId").doesNotExist())
                                .andExpect(jsonPath("$.items[0].sku").value(sku))
                                .andExpect(jsonPath("$.items[0].quantity").value(2))
                                .andExpect(jsonPath("$.total").value(21.0));
        }

        /**
         * Verifica se um pedido com SKU superior a 255 caracteres
         * é rejeitado pela validação da API.
         */
        @Test
        @Order(5)
        void shouldRejectOrderWhenSkuExceeds255Characters() throws Exception {
                String sku = "X".repeat(256);

                mockMvc.perform(post("/v1/orders")
                                .with(csrf())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(orderJsonWithSku(sku)))
                                .andExpect(status().isBadRequest())
                                .andExpect(content().contentTypeCompatibleWith(
                                                MediaType.APPLICATION_PROBLEM_JSON))
                                .andExpect(jsonPath("$.type").value(
                                                "urn:architecture:problem:invalid_request"))
                                .andExpect(jsonPath("$.title").value("Invalid request"))
                                .andExpect(jsonPath("$.status").value(400))
                                .andExpect(jsonPath("$.detail")
                                                .value("Invalid fields: items[0].sku"))
                                .andExpect(jsonPath("$.instance").value("/v1/orders"))
                                .andExpect(jsonPath("$.errorCode").value("invalid_request"))
                                .andExpect(jsonPath("$.fields").isMap())
                                .andExpect(jsonPath("$['fields']['items[0].sku']").exists())
                                .andExpect(jsonPath("$.httpStatusCode").doesNotExist())
                                .andExpect(jsonPath("$.message").doesNotExist())
                                .andExpect(header().doesNotExist("Location"));
        }

        /**
         * Verifica se a consulta de um pedido inexistente
         * retorna HTTP 404 em vez de HTTP 500.
         */
        @Test
        @Order(6)
        void shouldReturnNotFoundWhenOrderDoesNotExist() throws Exception {

                mockMvc.perform(get(
                                "/v1/orders/{orderId}",
                                "00000000-0000-0000-0000-000000000000"))
                                .andExpect(status().isNotFound())
                                .andExpect(content().contentTypeCompatibleWith(
                                                MediaType.APPLICATION_PROBLEM_JSON))
                                .andExpect(jsonPath("$.type").value(
                                                "urn:architecture:problem:order_not_found"))
                                .andExpect(jsonPath("$.title").value("Order not found"))
                                .andExpect(jsonPath("$.status").value(404))
                                .andExpect(jsonPath("$.detail").value("Order not found"))
                                .andExpect(jsonPath("$.instance").value(
                                                "/v1/orders/00000000-0000-0000-0000-000000000000"))
                                .andExpect(jsonPath("$.errorCode").value("order_not_found"))
                                .andExpect(header().doesNotExist("Location"))
                                .andExpect(jsonPath("$.fields").isMap())
                                .andExpect(jsonPath("$.fields").isEmpty())
                                .andExpect(jsonPath("$.httpStatusCode").doesNotExist())
                                .andExpect(jsonPath("$.message").doesNotExist());
        }

        private static String validOrderJson() {
                return """
                                {
                                  "customerId":"696b3724-e2aa-4494-9f3f-b5bf36c4c205",
                                  "items":[{"sku":"SKU-1","quantity":2,"unitPrice":10.50}]
                                }
                                """;
        }

        private static String orderJsonWithSku(String sku) {
                return """
                                {
                                "customerId":"696b3724-e2aa-4494-9f3f-b5bf36c4c205",
                                "items":[
                                        {
                                        "sku":"%s",
                                        "quantity":2,
                                        "unitPrice":10.50
                                        }
                                ]
                                }
                                """.formatted(sku);
        }

        @Test
        @Order(7)
        void shouldRejectInvalidCustomerIdFormat() throws Exception {

                String payload = """
                                {
                                    "customerId": "invalid-uuid",
                                    "items": [
                                        {
                                            "sku": "SKU-001",
                                            "quantity": 2,
                                            "unitPrice": 10.50
                                        }
                                    ]
                                }
                                """;

                mockMvc.perform(post("/v1/orders")
                                .with(csrf())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(payload))
                                .andExpect(status().isBadRequest())
                                .andExpect(content().contentTypeCompatibleWith(
                                                MediaType.APPLICATION_PROBLEM_JSON))
                                .andExpect(jsonPath("$.type").value(
                                                "urn:architecture:problem:invalid_payload"))
                                .andExpect(jsonPath("$.title").value("Invalid payload"))
                                .andExpect(jsonPath("$.status").value(400))
                                .andExpect(jsonPath("$.detail")
                                                .value("Invalid payload: customerId"))
                                .andExpect(jsonPath("$.instance").value("/v1/orders"))
                                .andExpect(jsonPath("$.errorCode").value("invalid_payload"))
                                .andExpect(jsonPath("$.fields").isMap())
                                .andExpect(jsonPath("$.fields.customerId")
                                                .value("Invalid value. Expected a UUID."))
                                .andExpect(jsonPath("$.httpStatusCode").doesNotExist())
                                .andExpect(jsonPath("$.message").doesNotExist())
                                .andExpect(header().doesNotExist("Location"));
        }

        @Test
        @Order(8)
        void shouldRejectInvalidQuantityFormat() throws Exception {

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

                mockMvc.perform(post("/v1/orders")
                                .with(csrf())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(payload))
                                .andExpect(status().isBadRequest())
                                .andExpect(content().contentTypeCompatibleWith(
                                                MediaType.APPLICATION_PROBLEM_JSON))
                                .andExpect(jsonPath("$.type").value(
                                                "urn:architecture:problem:invalid_payload"))
                                .andExpect(jsonPath("$.title").value("Invalid payload"))
                                .andExpect(jsonPath("$.status").value(400))
                                .andExpect(jsonPath("$.detail")
                                                .value("Invalid payload: items[0].quantity"))
                                .andExpect(jsonPath("$.instance").value("/v1/orders"))
                                .andExpect(jsonPath("$.errorCode").value("invalid_payload"))
                                .andExpect(jsonPath("$.fields").isMap())
                                .andExpect(jsonPath("$.fields['items[0].quantity']")
                                                .value("Invalid value. Expected an integer."))
                                .andExpect(jsonPath("$.fields.length()").value(1))
                                .andExpect(jsonPath("$.httpStatusCode").doesNotExist())
                                .andExpect(jsonPath("$.message").doesNotExist())
                                .andExpect(header().doesNotExist("Location"));
        }

        @Test
        @Order(9)
        void shouldRejectInvalidUnitPriceFormat() throws Exception {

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

                mockMvc.perform(post("/v1/orders")
                                .with(csrf())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(payload))
                                .andExpect(status().isBadRequest())
                                .andExpect(content().contentTypeCompatibleWith(
                                                MediaType.APPLICATION_PROBLEM_JSON))
                                .andExpect(jsonPath("$.type").value(
                                                "urn:architecture:problem:invalid_payload"))
                                .andExpect(jsonPath("$.title").value("Invalid payload"))
                                .andExpect(jsonPath("$.status").value(400))
                                .andExpect(jsonPath("$.detail")
                                                .value("Invalid payload: items[0].unitPrice"))
                                .andExpect(jsonPath("$.instance").value("/v1/orders"))
                                .andExpect(jsonPath("$.errorCode").value("invalid_payload"))
                                .andExpect(jsonPath("$.fields").isMap())
                                .andExpect(jsonPath("$.fields['items[0].unitPrice']")
                                                .value("Invalid value. Expected a decimal number."))
                                .andExpect(jsonPath("$.fields.length()").value(1))
                                .andExpect(jsonPath("$.httpStatusCode").doesNotExist())
                                .andExpect(jsonPath("$.message").doesNotExist())
                                .andExpect(header().doesNotExist("Location"));
        }

        @Test
        @Order(10)
        void shouldRejectMalformedJson() throws Exception {

                String payload = """
                                {
                                    "customerId":
                                """;

                mockMvc.perform(post("/v1/orders")
                                .with(csrf())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(payload))
                                .andExpect(status().isBadRequest())
                                .andExpect(content().contentTypeCompatibleWith(
                                                MediaType.APPLICATION_PROBLEM_JSON))
                                .andExpect(jsonPath("$.type").value(
                                                "urn:architecture:problem:invalid_payload"))
                                .andExpect(jsonPath("$.title").value("Invalid payload"))
                                .andExpect(jsonPath("$.status").value(400))
                                .andExpect(jsonPath("$.detail").value(
                                                "The request body is invalid or malformed."))
                                .andExpect(jsonPath("$.instance").value("/v1/orders"))
                                .andExpect(jsonPath("$.errorCode").value("invalid_payload"))
                                .andExpect(jsonPath("$.fields").isMap())
                                .andExpect(jsonPath("$.fields").isEmpty())
                                .andExpect(jsonPath("$.httpStatusCode").doesNotExist())
                                .andExpect(jsonPath("$.message").doesNotExist())
                                .andExpect(header().doesNotExist("Location"));
        }

        @Test
        @Order(11)
        void shouldRejectInvalidOrderIdFormat() throws Exception {

                mockMvc.perform(get("/v1/orders/{orderId}", "invalid-uuid")
                                .accept(MediaType.APPLICATION_JSON))
                                .andExpect(status().isBadRequest())
                                .andExpect(content().contentTypeCompatibleWith(
                                                MediaType.APPLICATION_PROBLEM_JSON))
                                .andExpect(jsonPath("$.type").value(
                                                "urn:architecture:problem:invalid_request"))
                                .andExpect(jsonPath("$.title").value("Invalid request"))
                                .andExpect(jsonPath("$.status").value(400))
                                .andExpect(jsonPath("$.detail").value("Invalid fields: id"))
                                .andExpect(jsonPath("$.instance").value(
                                                "/v1/orders/invalid-uuid"))
                                .andExpect(jsonPath("$.errorCode").value("invalid_request"))
                                .andExpect(jsonPath("$.fields").isMap())
                                .andExpect(jsonPath("$.fields.id")
                                                .value("Invalid value. Expected a UUID."))
                                .andExpect(jsonPath("$.fields.length()").value(1))
                                .andExpect(jsonPath("$.httpStatusCode").doesNotExist())
                                .andExpect(jsonPath("$.message").doesNotExist())
                                .andExpect(header().doesNotExist("Location"));
        }

        @Test
        @Order(12)
        void shouldReturnProblemDetailForInvalidOrderId() throws Exception {

                mockMvc.perform(
                                get("/v1/orders/{orderId}", "invalid-uuid")
                                                .accept(MediaType.APPLICATION_PROBLEM_JSON))
                                .andExpect(status().isBadRequest())
                                .andExpect(content().contentTypeCompatibleWith(
                                                MediaType.APPLICATION_PROBLEM_JSON))
                                .andExpect(jsonPath("$.type")
                                                .value("urn:architecture:problem:invalid_request"))
                                .andExpect(jsonPath("$.title")
                                                .value("Invalid request"))
                                .andExpect(jsonPath("$.status").value(400))
                                .andExpect(jsonPath("$.detail")
                                                .value("Invalid fields: id"))
                                .andExpect(jsonPath("$.instance")
                                                .value("/v1/orders/invalid-uuid"))
                                .andExpect(jsonPath("$.errorCode")
                                                .value("invalid_request"))
                                .andExpect(jsonPath("$.fields.id")
                                                .value("Invalid value. Expected a UUID."))
                                .andExpect(jsonPath("$.fields.length()").value(1))
                                .andExpect(jsonPath("$.httpStatusCode").doesNotExist())
                                .andExpect(jsonPath("$.message").doesNotExist())
                                .andExpect(header().doesNotExist("Location"));
        }

        @Test
        @Order(13)
        void shouldReturnProblemDetailWhenOrderDoesNotExist() throws Exception {

                UUID orderId = UUID.fromString(
                                "00000000-0000-0000-0000-000000000000");

                mockMvc.perform(
                                get("/v1/orders/{orderId}", orderId)
                                                .accept(MediaType.APPLICATION_PROBLEM_JSON))
                                .andExpect(status().isNotFound())
                                .andExpect(content().contentTypeCompatibleWith(
                                                MediaType.APPLICATION_PROBLEM_JSON))
                                .andExpect(jsonPath("$.type")
                                                .value("urn:architecture:problem:order_not_found"))
                                .andExpect(jsonPath("$.title")
                                                .value("Order not found"))
                                .andExpect(jsonPath("$.status").value(404))
                                .andExpect(jsonPath("$.detail")
                                                .value("Order not found"))
                                .andExpect(jsonPath("$.instance")
                                                .value("/v1/orders/" + orderId))
                                .andExpect(jsonPath("$.errorCode")
                                                .value("order_not_found"))
                                .andExpect(jsonPath("$.fields").isMap())
                                .andExpect(jsonPath("$.fields").isEmpty())
                                .andExpect(jsonPath("$.httpStatusCode").doesNotExist())
                                .andExpect(jsonPath("$.message").doesNotExist())
                                .andExpect(header().doesNotExist("Location"));
        }

        @Test
        @Order(14)
        void shouldDiscoverFrameworkAndSecurityErrorResponses() throws Exception {

                var requests = java.util.Map.of(
                                "FW-001", get("/v1/orders/invalid-uuid")
                                                .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors
                                                                .anonymous())
                                                .accept(MediaType.APPLICATION_JSON),

                                "FW-002", post("/v1/orders")
                                                .contentType(MediaType.APPLICATION_JSON)
                                                .content("{}"),

                                "FW-003", put("/v1/orders")
                                                .with(csrf())
                                                .accept(MediaType.APPLICATION_JSON),

                                "FW-004", post("/v1/orders")
                                                .with(csrf())
                                                .contentType(MediaType.TEXT_PLAIN)
                                                .content("invalid payload"),

                                "FW-005", get("/v1/orders/invalid-uuid")
                                                .accept(MediaType.APPLICATION_XML),

                                "FW-006", get("/v1/non-existent-resource")
                                                .accept(MediaType.APPLICATION_JSON));

                for (var scenario : new java.util.TreeMap<>(requests).entrySet()) {

                        var result = mockMvc.perform(scenario.getValue())
                                        .andReturn();

                        var response = result.getResponse();
                        var exception = result.getResolvedException();

                        System.out.printf(
                                        "%s | status=%d | contentType=%s | exception=%s | body=%s%n",
                                        scenario.getKey(),
                                        response.getStatus(),
                                        response.getContentType(),
                                        exception == null
                                                        ? "none"
                                                        : exception.getClass().getName(),
                                        response.getContentAsString());
                }
        }

        @Test
        @Order(15)
        void shouldDiscoverNotAcceptableResponse() throws Exception {

                String payload = """
                                {
                                    "customerId": "c5fcea46-0561-4bed-be66-cc6241047a0b",
                                    "items": [
                                        {
                                            "sku": "FW-005-SKU",
                                            "quantity": 2,
                                            "unitPrice": 25.50
                                        }
                                    ]
                                }
                                """;

                var creationResult = mockMvc.perform(
                                post("/v1/orders")
                                                .with(csrf())
                                                .contentType(MediaType.APPLICATION_JSON)
                                                .accept(MediaType.APPLICATION_JSON)
                                                .content(payload))
                                .andExpect(status().isCreated())
                                .andExpect(header().exists("Location"))
                                .andReturn();

                String location = creationResult
                                .getResponse()
                                .getHeader("Location");

                var result = mockMvc.perform(
                                get(java.net.URI.create(location))
                                                .accept(MediaType.parseMediaType(
                                                                "application/x-unsupported")))
                                .andReturn();

                var response = result.getResponse();
                var exception = result.getResolvedException();

                System.out.printf(
                                "FW-005-REVALIDATION | status=%d | contentType=%s | exception=%s | body=%s%n",
                                response.getStatus(),
                                response.getContentType(),
                                exception == null
                                                ? "none"
                                                : exception.getClass().getName(),
                                response.getContentAsString());

                org.junit.jupiter.api.Assertions.assertEquals(
                                406,
                                response.getStatus());
        }

        @Test
        @Order(16)
        void shouldReturnProblemDetailForUnknownResource() throws Exception {

                mockMvc.perform(
                                get("/v1/non-existent-resource")
                                                .accept(MediaType.APPLICATION_PROBLEM_JSON))
                                .andExpect(status().isNotFound())
                                .andExpect(content().contentTypeCompatibleWith(
                                                MediaType.APPLICATION_PROBLEM_JSON))
                                .andExpect(jsonPath("$.type").value(
                                                "urn:architecture:problem:resource_not_found"))
                                .andExpect(jsonPath("$.title").value("Resource not found"))
                                .andExpect(jsonPath("$.status").value(404))
                                .andExpect(jsonPath("$.detail").value(
                                                "The requested resource was not found."))
                                .andExpect(jsonPath("$.instance").value(
                                                "/v1/non-existent-resource"))
                                .andExpect(jsonPath("$.errorCode").value(
                                                "resource_not_found"))
                                .andExpect(jsonPath("$.fields").isMap())
                                .andExpect(jsonPath("$.fields").isEmpty())
                                .andExpect(jsonPath("$.httpStatusCode").doesNotExist())
                                .andExpect(jsonPath("$.message").doesNotExist())
                                .andExpect(header().doesNotExist("Location"));
        }

        @Test
        @Order(17)
        void shouldReturnProblemDetailForUnsupportedMethod() throws Exception {

                mockMvc.perform(
                                put("/v1/orders")
                                                .with(csrf())
                                                .accept(MediaType.APPLICATION_PROBLEM_JSON))
                                .andExpect(status().isMethodNotAllowed())
                                .andExpect(content().contentTypeCompatibleWith(
                                                MediaType.APPLICATION_PROBLEM_JSON))
                                .andExpect(jsonPath("$.type").value(
                                                "urn:architecture:problem:method_not_allowed"))
                                .andExpect(jsonPath("$.title").value("Method not allowed"))
                                .andExpect(jsonPath("$.status").value(405))
                                .andExpect(jsonPath("$.detail").value(
                                                "The HTTP method is not supported for this resource."))
                                .andExpect(jsonPath("$.instance").value("/v1/orders"))
                                .andExpect(jsonPath("$.errorCode").value(
                                                "method_not_allowed"))
                                .andExpect(jsonPath("$.fields").isMap())
                                .andExpect(jsonPath("$.fields").isEmpty())
                                .andExpect(jsonPath("$.httpStatusCode").doesNotExist())
                                .andExpect(jsonPath("$.message").doesNotExist())
                                .andExpect(header().exists("Allow"))
                                .andExpect(header().doesNotExist("Location"));
        }

        @Test
        @Order(18)
        void shouldReturnProblemDetailForNotAcceptableMediaType() throws Exception {

                String payload = """
                                {
                                    "customerId": "c5fcea46-0561-4bed-be66-cc6241047a0b",
                                    "items": [
                                        {
                                            "sku": "RED-FW-406",
                                            "quantity": 2,
                                            "unitPrice": 25.50
                                        }
                                    ]
                                }
                                """;

                var creationResult = mockMvc.perform(
                                post("/v1/orders")
                                                .with(csrf())
                                                .contentType(MediaType.APPLICATION_JSON)
                                                .accept(MediaType.APPLICATION_JSON)
                                                .content(payload))
                                .andExpect(status().isCreated())
                                .andExpect(header().exists("Location"))
                                .andReturn();

                String location = creationResult
                                .getResponse()
                                .getHeader("Location");

                String requestPath = java.net.URI.create(location).getPath();

                mockMvc.perform(
                                get(requestPath)
                                                .accept(MediaType.parseMediaType(
                                                                "application/x-unsupported")))
                                .andExpect(status().isNotAcceptable())
                                .andExpect(content().contentTypeCompatibleWith(
                                                MediaType.APPLICATION_PROBLEM_JSON))
                                .andExpect(jsonPath("$.type").value(
                                                "urn:architecture:problem:not_acceptable"))
                                .andExpect(jsonPath("$.title").value("Not acceptable"))
                                .andExpect(jsonPath("$.status").value(406))
                                .andExpect(jsonPath("$.detail").value(
                                                "The requested response media type is not supported."))
                                .andExpect(jsonPath("$.instance").value(requestPath))
                                .andExpect(jsonPath("$.errorCode").value("not_acceptable"))
                                .andExpect(jsonPath("$.fields").isMap())
                                .andExpect(jsonPath("$.fields").isEmpty())
                                .andExpect(jsonPath("$.httpStatusCode").doesNotExist())
                                .andExpect(jsonPath("$.message").doesNotExist())
                                .andExpect(header().doesNotExist("Location"));
        }

        @Test
        @Order(19)
        void shouldReturnProblemDetailForUnsupportedContentType() throws Exception {

                mockMvc.perform(
                                post("/v1/orders")
                                                .with(csrf())
                                                .contentType(MediaType.TEXT_PLAIN)
                                                .accept(MediaType.APPLICATION_PROBLEM_JSON)
                                                .content("invalid payload"))
                                .andExpect(status().isUnsupportedMediaType())
                                .andExpect(content().contentTypeCompatibleWith(
                                                MediaType.APPLICATION_PROBLEM_JSON))
                                .andExpect(jsonPath("$.type").value(
                                                "urn:architecture:problem:unsupported_media_type"))
                                .andExpect(jsonPath("$.title").value(
                                                "Unsupported media type"))
                                .andExpect(jsonPath("$.status").value(415))
                                .andExpect(jsonPath("$.detail").value(
                                                "The request content type is not supported."))
                                .andExpect(jsonPath("$.instance").value("/v1/orders"))
                                .andExpect(jsonPath("$.errorCode").value(
                                                "unsupported_media_type"))
                                .andExpect(jsonPath("$.fields").isMap())
                                .andExpect(jsonPath("$.fields").isEmpty())
                                .andExpect(jsonPath("$.httpStatusCode").doesNotExist())
                                .andExpect(jsonPath("$.message").doesNotExist())
                                .andExpect(header().doesNotExist("Location"));
        }
}
