# Architecture — gerenciamento de pedidos

Os principais comandos de construção, execução e limpeza estão reunidos em [DOCKER-COMMANDS.md](DOCKER-COMMANDS.md).

API REST de exemplo para gerenciamento de pedidos, construída com Java 21 e Spring Boot. O projeto segue uma organização inspirada em arquitetura hexagonal, separando domínio, casos de uso e adaptadores de entrada e saída.

## Tecnologias

- Java 21
- Spring Boot 4.1.1
- Gradle Wrapper 9.7.1
- Spring Web MVC e Bean Validation
- Spring Data JPA
- PostgreSQL 15
- Flyway, atualmente desativado
- MapStruct e Lombok
- Kafka e Resilience4j, disponíveis como dependências para evolução da aplicação
- JUnit, Mockito e Jqwik para testes
- Docker e Docker Compose

## Estrutura do projeto

```text
src/main/java/br/com/treinamento/architecture
├── application
│   ├── order/ports/in       # Casos de uso expostos pela aplicação
│   ├── order/ports/out      # Portas de persistência e mensageria
│   └── service              # Implementação dos casos de uso
├── domain
│   ├── order                # Entidades e regras do domínio
│   ├── validation           # Validações do domínio
│   └── exception            # Exceções e tratamento de erros
└── infrastructure/adapters
    ├── in/web               # Controller, DTOs e mapper HTTP
    └── out                  # Persistência e mensageria
```

O fluxo principal é:

```text
HTTP → OrderController → OrderUseCase/OrderService → OrderRepository → PostgreSQL
```

## Pré-requisitos

Para executar pela IDE ou pelo Gradle:

- JDK 21 configurado;
- Docker com Docker Compose para o PostgreSQL;
- portas `5433` e `8080` disponíveis.

Não é necessário instalar o Gradle, pois o repositório contém o Gradle Wrapper.

Para executar tudo com contêineres, basta ter Docker e Docker Compose. A imagem da aplicação é compilada em um estágio com JDK 21 e executada em outro estágio menor, somente com o JRE 21.

## Configuração da aplicação

A configuração padrão está em `src/main/resources/application.properties`:

| Variável | Valor padrão | Uso |
| --- | --- | --- |
| `DB_HOST` | `127.0.0.1` | Host do PostgreSQL |
| `DB_PORT` | `5433` | Porta do PostgreSQL |
| `DB_NAME` | `db_archi` | Nome do banco |
| `DB_USERNAME` | `postgres` | Usuário do banco |
| `DB_PASSWORD` | `postgres` | Senha do banco |
| `JPA_DDL_AUTO` | `none` | Estratégia de criação do schema pelo Hibernate |

Quando a aplicação é executada pela IDE, os valores padrão apontam para `127.0.0.1:5433`. No Compose, o serviço `app` sobrescreve `DB_HOST` e `DB_PORT` com `postgres:5432`, que é o endereço interno do serviço de banco na rede Docker.

O arquivo `.env.example` contém todas as variáveis aceitas pelo Compose. Copie-o para `.env` se quiser personalizar os valores. O arquivo `.env` não deve ser versionado.

> O projeto ainda não possui migrations Flyway. O Compose usa `JPA_DDL_AUTO=update` por padrão para criar as tabelas em desenvolvimento. Em produção, prefira migrations versionadas.

## Subindo somente o banco com Docker Compose

Na raiz do projeto, execute:

```bash
docker compose up -d postgres
```

O Compose criará:

- contêiner `postgres-archi`;
- banco `db_archi`;
- usuário e senha `postgres`;
- porta `5433` no host, encaminhada para `5432` no contêiner;
- volume persistente `postgres_archi_data`.

O healthcheck usa `pg_isready`, portanto o banco só é considerado saudável depois de aceitar conexões.

Confira o estado e os logs:

```bash
docker compose ps
docker compose logs -f postgres
```

Para parar o banco preservando os dados:

```bash
docker compose down
```

Para parar e apagar também o volume do banco:

```bash
docker compose down -v
```

O último comando remove permanentemente os dados armazenados no volume.

## Executando pela IDE

1. Suba o PostgreSQL:

   ```bash
   docker compose up -d postgres
   ```

2. Importe o projeto Gradle na IDE e selecione o JDK 21.
3. Crie uma configuração de execução para a classe:

   ```text
   br.com.treinamento.architecture.ArchitectureApplication
   ```

4. Como ainda não existem migrations, adicione esta variável de ambiente à configuração da IDE:

   ```text
   JPA_DDL_AUTO=update
   ```

5. Execute a aplicação. A API ficará disponível em `http://localhost:8080`.

Caso o schema já seja administrado externamente, omita `JPA_DDL_AUTO`.

## Executando pelo Gradle

Com o banco já iniciado, no Windows PowerShell:

```powershell
$env:JPA_DDL_AUTO = "update"
.\gradlew.bat bootRun
```

Em Linux ou macOS:

```bash
JPA_DDL_AUTO=update ./gradlew bootRun
```

## Subindo banco e aplicação juntos

O `compose.yaml` também constrói a imagem pelo Dockerfile. Para subir o banco e a API juntos:

```bash
docker compose up -d --build
```

O fluxo é:

```text
postgres inicia → healthcheck fica saudável → aplicação inicia → conecta em postgres:5432
```

Verifique os serviços e acompanhe os logs:

```bash
docker compose ps
docker compose logs -f app
```

Para parar os serviços preservando o banco:

```bash
docker compose down
```

## Conexão pelo DBeaver

Crie uma conexão PostgreSQL no DBeaver com:

| Campo | Valor |
| --- | --- |
| Host | `localhost` |
| Porta | `5433` |
| Database | `db_archi` |
| Usuário | `postgres` |
| Senha | `postgres` |

Se os valores forem alterados no `.env`, use os mesmos no DBeaver. A porta do DBeaver é `DB_HOST_PORT`; a porta `5432` é usada apenas entre os contêineres.

## Endpoints disponíveis

### Swagger e OpenAPI

Com a aplicação em execução, a documentação interativa e a especificação OpenAPI ficam disponíveis em:

```text
Swagger UI: http://localhost:8080/swagger-ui.html
OpenAPI JSON: http://localhost:8080/v3/api-docs
```

### Criar pedido

```http
POST /v1/orders
Content-Type: application/json
```

Exemplo de corpo:

```json
{
  "customerId": "696b3724-e2aa-4494-9f3f-b5bf36c4c205",
  "items": [
    {
      "sku": "SKU-1",
      "quantity": 2,
      "unitPrice": 10.50
    }
  ]
}
```

Exemplo com cURL:

```bash
curl -i -X POST http://localhost:8080/v1/orders \
  -H "Content-Type: application/json" \
  -d '{"customerId":"696b3724-e2aa-4494-9f3f-b5bf36c4c205","items":[{"sku":"SKU-1","quantity":2,"unitPrice":10.50}]}'
```

Uma criação bem-sucedida retorna HTTP `201 Created` e o cabeçalho `Location` com a URL do pedido.

### Buscar pedido por ID

```http
GET /v1/orders/{id}
```

Exemplo:

```bash
curl http://localhost:8080/v1/orders/4ae6a669-6144-4c2a-8148-bf8b8ee77df7
```

### Contrato de erros — RFC 9457

A API usa o `ProblemDetail` nativo do Spring para representar erros HTTP em respostas com o media type `application/problem+json`. Este contrato é aplicado aos erros abrangidos pela camada Spring MVC e pelo `OrderManagementHandler`.

No perfil de erros adotado pela API, as seguintes propriedades são obrigatórias:

| Propriedade | Finalidade |
| --- | --- |
| `type` | Identificador do tipo de problema |
| `title` | Título resumido do problema |
| `status` | Código de status HTTP |
| `detail` | Descrição específica da ocorrência |
| `instance` | Caminho associado à ocorrência |
| `errorCode` | Código estável de erro da aplicação |
| `fields` | Mapeamento de campos e respectivas mensagens |

A obrigatoriedade das sete propriedades é uma decisão do perfil adotado neste projeto, não uma exigência universal da RFC 9457.

- `errorCode` usa a convenção `lower_snake_case`.
- `type` usa a convenção `urn:architecture:problem:{errorCode}`.
- `title`, `detail` e as mensagens de `fields` são mantidos em inglês.
- `errorCode` segue a convenção `lower_snake_case`.
- `instance` representa o caminho da requisição sem query string.
- `status` reproduz o mesmo código HTTP da resposta.
- `fields` é sempre um objeto, inclusive quando não existem erros associados a campos; nesse caso, seu valor é `{}`.

Exemplo aprovado para um campo obrigatório ausente:

```json
{
  "type": "urn:architecture:problem:invalid_request",
  "title": "Invalid request",
  "status": 400,
  "detail": "Invalid fields: customerId",
  "instance": "/v1/orders",
  "errorCode": "invalid_request",
  "fields": {
    "customerId": "Customer ID is required"
  }
}
```

Exemplo disponível em `OpenApiExamples` para um erro sem campos associados:

```json
{
  "type": "urn:architecture:problem:internal_server_error",
  "title": "Internal server error",
  "status": 500,
  "detail": "An unexpected error occurred",
  "instance": "/v1/orders",
  "errorCode": "internal_server_error",
  "fields": {}
}
```

#### Códigos de erro

Os 17 códigos abaixo correspondem às exceções e aos tratamentos implementados no código-fonte.

**Erros de negócio**

| Error code | HTTP status | Condição |
| --- | ---: | --- |
| `order_id_null` | 400 | O identificador do pedido é nulo |
| `quantity_invalid` | 400 | A quantidade não é maior que zero |
| `quantity_null` | 400 | A quantidade é nula |
| `sku_empty` | 400 | O SKU é uma string vazia ou contém apenas espaços em branco |
| `sku_null` | 400 | O SKU é nulo |
| `total_price_invalid` | 400 | O preço total é negativo |
| `total_price_null` | 400 | O preço total é nulo |
| `unit_price_invalid` | 400 | O preço unitário é zero ou negativo |
| `unit_price_null` | 400 | O preço unitário é nulo |
| `order_not_found` | 404 | O pedido solicitado não foi encontrado |

**Erros de validação e processamento HTTP**

| Error code | HTTP status | Condição |
| --- | ---: | --- |
| `invalid_request` | 400 | Falha de validação Bean Validation, UUID ou outro parâmetro inválido |
| `invalid_payload` | 400 | JSON inválido, malformado ou incompatível com o formato esperado |

**Erros internos e respostas transversais**

| Error code | HTTP status | Condição |
| --- | ---: | --- |
| `resource_not_found` | 404 | Um recurso solicitado não existe |
| `method_not_allowed` | 405 | O recurso existe, mas não aceita o método HTTP solicitado |
| `not_acceptable` | 406 | Nenhum dos media types aceitáveis pelo `Accept` é suportado pela resposta |
| `unsupported_media_type` | 415 | O `Content-Type` da requisição não é suportado |
| `internal_server_error` | 500 | Ocorreu uma falha inesperada |

As descrições acima seguem diretamente estas validações:

- Em `OrderValidation.validateUnitPrice` e `OrderItem.updateUnitPrice`, `unitPrice.signum() <= 0` produz `UnitPriceInvalidException`; portanto, o código `unit_price_invalid` cobre zero e valores negativos.
- Em `OrderValidation.validateSku` e `OrderItem.updateSku`, `sku.isBlank()` produz `SkuEmptyException`; portanto, `sku_empty` cobre `""` e strings compostas apenas por espaços em branco.
- Em `OrderItem.updateTotalPrice`, `totalPrice.signum() < 0` produz `TotalPriceInvalidException`; zero não é considerado inválido pelo predicado. O preço total negativo é descrito como `total_price_invalid`.

Os erros transversais são destaque especial:

- `resource_not_found` — HTTP 404;
- `method_not_allowed` — HTTP 405;
- `not_acceptable` — HTTP 406;
- `unsupported_media_type` — HTTP 415.

A resposta HTTP 405 preserva o header `Allow`, que é obrigatório no componente reutilizável do contrato e informa os métodos suportados pelo recurso. A resposta HTTP 415 preserva o header `Accept` como informativo e opcional, indicando os media types suportados para o conteúdo da requisição.

Os erros transversais `resource_not_found` e `method_not_allowed` são documentados globalmente no OpenAPI por componentes reutilizáveis. Não são criadas operações HTTP ou paths fictícios para representá-los.

Mesmo quando o header `Accept` não permite `application/problem+json`, a API deve retornar esse media type para HTTP 406. Isso mantém o contrato de erro estruturado do projeto.

Erros de autenticação e autorização não foram padronizados pela ADP-010.

### Breaking changes e migração

#### A. Mudanças efetivas no contrato de erros

| AS-IS | TO-BE |
| --- | --- |
| Modelo proprietário `ErrorResponse` | `ProblemDetail` nativo do Spring |
| Campo `httpStatusCode` | Campo `status` |
| Campo `message` | Campo `detail` |
| Respostas de erro em `application/json` | Respostas de erro abrangidas em `application/problem+json` |
| Códigos anteriores em nomes proprietários ou inconsistentes | `errorCode` em `lower_snake_case` |
| Mensagens e títulos em português ou misturados | Mensagens em inglês |
| `fields` conforme o modelo anterior | `fields` garantido como objeto, inclusive vazio |
| Sem propriedades `type`, `title` e `instance` no modelo legado | Inclusão de `type`, `title` e `instance` |

Exemplo AS-IS comprovado no commit legado `da45e366dbbd866ec0d3b90fdb1623f3d0209826`, para uma requisição sem `customerId`:

```json
{
  "httpStatusCode": 400,
  "errorCode": "invalid_request",
  "message": "Campos inválidos: customerId",
  "fields": {
    "customerId": "Customer ID is required"
  }
}
```

O modelo legado `ErrorResponse` tinha `httpStatusCode`, `errorCode`, `message` e `fields`, e todas as respostas de validação eram construídas com HTTP 400 e media type `application/json`. O DTO legado declara `@NotNull(message = "Customer ID is required")` em `RequestOrder.customerId`; `HandleValidationRetrieveFields.returnFieldsHandleValidation` copia esse texto do `BindingResult` para `fields.customerId`. A implementação legada de `handleValidationException` define `httpStatusCode` como `400`, `errorCode` como `"invalid_request"`, `message` como `"Campos inválidos: " + fieldsMessage` e `fields` com o campo ausente.

O teste legado parametrizado confirma o cenário sem `customerId`, o status HTTP 400, `errorCode` igual a `"invalid_request"` e a presença de `fields.customerId`. Ele não afirma separadamente o texto completo de `message`, mas esse texto é integralmente determinado pelo handler acima. O media type `application/json` também é determinado diretamente pela implementação legada.

O cenário já usava `invalid_request` em `lower_snake_case`. Portanto, a migração padronizou os demais códigos de erro para essa convenção, mas não alterou necessariamente todos os valores já existentes.

Equivalente RFC 9457 aprovado:

```json
{
  "type": "urn:architecture:problem:invalid_request",
  "title": "Invalid request",
  "status": 400,
  "detail": "Invalid fields: customerId",
  "instance": "/v1/orders",
  "errorCode": "invalid_request",
  "fields": {
    "customerId": "Customer ID is required"
  }
}
```

Não foi mantido um contrato legado paralelo para as respostas de erro migradas.

#### B. Correções na documentação OpenAPI

As seguintes correções não alteram as respostas funcionais que já existiam quando o comportamento correspondente já estava implementado; podem, entretanto, impactar clientes gerados automaticamente:

- POST `/v1/orders`: resposta de sucesso corrigida de HTTP 200 para 201.
- Media type das respostas de sucesso corrigido de `*/*` para `application/json`.
- Header `Location` documentado como obrigatório no POST 201, com formato URI.
- `minLength` de SKU corrigido de 0 para 1.
- Inclusão do pattern `\S` para SKU.
- `minimum` de `quantity` corrigido de 0 para 1.
- Erros HTTP aplicáveis documentados explicitamente.
- Schema compartilhado `ProblemDetail` incluído em `components.schemas`.
- Exemplos reutilizáveis incluídos para requests, responses e headers.

Essas melhorias são correções de documentação e podem exigir adaptação em geração de clientes ou contratos derivados. Não substituem nem devem ser classificadas como mudanças funcionais em todos os casos.

#### Migração para consumidores

Consumidores da API devem:

1. Atualizar a desserialização das respostas de erro.
2. Substituir referências a `httpStatusCode` por `status`.
3. Substituir referências a `message` por `detail`.
4. Reconhecer `application/problem+json`.
5. Atualizar comparações de `errorCode` para `lower_snake_case`.
6. Evitar decisões de negócio baseadas no texto de `title` ou `detail`.
7. Tratar `fields` como objeto, inclusive quando vazio.
8. Regenerar clientes baseados no OpenAPI, quando aplicável.
9. Revisar os testes de integração dos consumidores.

Esta orientação não pressupõe que consumidores externos tenham sido identificados ou validados.

#### Limites da modernização

- A padronização contempla os erros abrangidos pela camada Spring MVC e pelo tratamento de exceções implementado.
- A padronização de erros de autenticação e autorização não faz parte desta entrega.
- As regras de negócio, persistência e identidade dos pedidos não foram alteradas pela ADP-010.
- Os exemplos OpenAPI são ilustrativos e não representam garantia de resolução dos problemas de identidade e associação ADP-004 e DOM-013.

## Testes unitários

Execute toda a suíte:

No Windows:

```powershell
.\gradlew.bat test
```

Em Linux ou macOS:

```bash
./gradlew test
```

O relatório HTML fica disponível em:

```text
build/reports/tests/test/index.html
```

Os testes atuais são isolados e usam JUnit, Mockito, testes parametrizados e propriedades Jqwik. Testes integrados com PostgreSQL e Kafka poderão ser adicionados posteriormente com Testcontainers.

## Solução de problemas

### A porta 5433 já está em uso

Altere o lado esquerdo do mapeamento em `compose.yaml` e ajuste `spring.datasource.url`. Por exemplo, para usar a porta `5434`:

```yaml
ports:
  - "5434:5432"
```

```text
jdbc:postgresql://127.0.0.1:5434/db_archi
```

### A aplicação não encontra o banco quando executada no Docker

Dentro do contêiner, `127.0.0.1` aponta para o próprio contêiner da aplicação. No Compose, confirme que `DB_HOST=postgres` e `DB_PORT=5432`. O nome `postgres` é resolvido pelo DNS interno da rede Docker.

### Erro indicando que uma tabela não existe

O Flyway está desativado e ainda não existem migrations. Para desenvolvimento, execute com:

```text
JPA_DDL_AUTO=update
```

Para produção, crie migrations Flyway e habilite `spring.flyway.enabled=true` em vez de depender do Hibernate para alterar o schema.

### O Gradle não encontra o Java

Confirme que a IDE usa JDK 21 e que `JAVA_HOME` aponta para uma instalação compatível:

```bash
java -version
```
