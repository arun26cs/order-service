# Order Service

A standalone **Order Management Microservice** built with Spring Boot 3, PostgreSQL, and Docker. Provides order creation, lifecycle management, and status tracking with **OAuth2/JWT security** via Keycloak.

## Tech Stack

| Technology | Version | Purpose |
|---|---|---|
| Java | 17 | Runtime |
| Spring Boot | 3.2.1 | Application framework |
| Spring Security (OAuth2 Resource Server) | 3.2.1 | JWT-based authentication & authorization |
| PostgreSQL | 15 | Primary database |
| Flyway | - | Database migrations |
| Keycloak | 23.0 | Identity provider (external) |
| Lombok | - | Boilerplate reduction |
| Testcontainers | 1.19.3 | Integration testing |
| Docker | - | Containerization |

## Features

- **Order CRUD** — Create, retrieve, update status, and cancel orders
- **Order Lifecycle** — Full status tracking (PENDING → CONFIRMED → PREPARING → READY → OUT_FOR_DELIVERY → DELIVERED)
- **OAuth2 JWT Security** — Role-based access control via Keycloak
- **User Context** — userId derived from JWT `sub` claim (never from request body)
- **Ownership Enforcement** — Users can only access/modify their own orders; staff/admin can access any
- **Input Validation** — Bean validation on all create/update requests
- **Structured Error Handling** — Consistent error responses (400, 401, 403, 404, 500)
- **Health Monitoring** — Spring Actuator endpoints (health, info, metrics)
- **Docker & Kubernetes Ready** — Full containerization and K8s manifests

## Project Structure

```
order_service/
├── src/main/java/com/orderservice/orderservice/
│   ├── OrderServiceApplication.java      # Entry point
│   ├── config/                           # Configuration classes
│   │   ├── WebConfig.java               # CORS configuration
│   │   ├── SecurityConfig.java          # Security filter chain & authorization rules
│   │   ├── JwtAuthConverter.java        # Keycloak role extraction from JWT
│   │   └── JwtConfig.java              # Custom JWT decoder for Docker networking
│   ├── controller/                       # REST controllers
│   │   └── OrderController.java         # /api/orders endpoints
│   ├── domain/                           # JPA entities
│   │   ├── Order.java
│   │   ├── OrderItem.java
│   │   └── OrderStatus.java
│   ├── dto/                              # Request/Response DTOs
│   │   ├── CreateOrderItemRequest.java
│   │   ├── CreateOrderRequest.java
│   │   ├── OrderItemResponse.java
│   │   ├── OrderResponse.java
│   │   └── UpdateOrderStatusRequest.java
│   ├── exception/                        # Exception handling
│   │   ├── ErrorResponse.java
│   │   ├── GlobalExceptionHandler.java
│   │   ├── OrderAccessDeniedException.java
│   │   └── OrderNotFoundException.java
│   ├── repository/                       # Spring Data JPA repos
│   │   ├── OrderItemRepository.java
│   │   └── OrderRepository.java
│   └── service/                          # Business logic
│       └── OrderService.java
├── src/main/resources/
│   ├── application.yml                   # Main configuration
│   ├── application-local.yml.example     # Local dev config template
│   └── db/migration/
│       └── V1__initial_schema.sql        # Flyway migration
├── src/test/
│   ├── java/.../orderservice/
│   │   └── OrderServiceApplicationTests.java
│   └── resources/
│       └── application-test.yml
├── k8s/                                  # Kubernetes manifests
├── scripts/                              # Build & utility scripts
├── .gitattributes                        # Line ending normalization (LF for .sh)
├── .gitignore
├── docker-compose.yml                    # Local dev environment
├── docker-compose.test.yml               # Test environment
├── Dockerfile
└── pom.xml
```

---

## Security

### Architecture

```
Frontend / Client
    │
    ├── POST /auth/token ──► User Service (8081) ──► Keycloak (8090)
    │                                                     │
    │   ◄── access_token (JWT, RS256) ◄──────────────────┘
    │
    ├── GET/POST/PATCH /api/orders/** ──► Order Service (8083)
    │   Authorization: Bearer <access_token>
    │                                        │
    │                                        ├── Fetches JWKS public keys from Keycloak
    │                                        ├── Validates JWT signature, expiry, issuer
    │                                        ├── Extracts roles from realm_access.roles
    │                                        ├── Extracts userId from "sub" claim
    │                                        └── Grants or denies access
```

The order_service is a **pure OAuth2 Resource Server**. It does not issue tokens — it only validates them. Tokens are obtained from Keycloak via the user management service or directly from Keycloak's token endpoint.

### Keycloak Configuration

| Setting | Value |
|---|---|
| Realm | `restaurant-backend` |
| Public client | `restaurant-web` |
| Confidential client | `restaurant-backend-client` |
| Issuer URI | `http://localhost:8090/realms/restaurant-backend` |
| JWKS URI | `http://localhost:8090/realms/restaurant-backend/protocol/openid-connect/certs` |

### Roles

| Role | Purpose |
|---|---|
| `user` | Default role — can create orders, view own orders, cancel own orders |
| `staff` | Restaurant staff — can view all orders, update order status |
| `manager` | Restaurant manager — same as staff |
| `admin` | Full administrator — all permissions |

### Endpoint Authorization

| HTTP Method | Endpoints | Access | HTTP Status if Denied |
|---|---|---|---|
| `GET` | `/actuator/health/**`, `/actuator/info` | **Public** — no token needed | — |
| `POST` | `/api/orders` | **Authenticated** — any valid JWT | `401 Unauthorized` |
| `GET` | `/api/orders/{id}` | **Authenticated** — owner or staff/admin | `401` or `403 Forbidden` |
| `GET` | `/api/orders/user/{userId}` | **Authenticated** — own userId or staff/admin | `401` or `403 Forbidden` |
| `GET` | `/api/orders/status/{status}` | **Staff/Manager/Admin** only | `401` or `403 Forbidden` |
| `PATCH` | `/api/orders/{id}/status` | **Staff/Manager/Admin** only | `401` or `403 Forbidden` |
| `POST` | `/api/orders/{id}/cancel` | **Authenticated** — owner or staff/admin | `401` or `403 Forbidden` |
| `*` | All other paths | **Authenticated** | `401 Unauthorized` |

### User Context

The `userId` is **never accepted from the request body**. It is always extracted from the JWT token's `sub` claim (Keycloak user UUID):

```
JWT Token → "sub" claim → UUID userId → used in OrderService
```

**Ownership enforcement:** Regular users can only view/cancel their own orders. Staff/manager/admin roles bypass ownership checks.

### JWT Token Claims Used

| Claim | Purpose |
|---|---|
| `sub` | Keycloak user UUID — used as the order's `userId` |
| `preferred_username` | Display name for the principal |
| `realm_access.roles` | Array of realm roles → mapped to `ROLE_` authorities |
| `iss` | Issuer URI — validated against configured issuer |
| `exp` | Token expiry — validated automatically |

---

## API Endpoints

### Orders

| Method | Endpoint | Auth | Description |
|---|---|---|---|
| `POST` | `/api/orders` | Authenticated | Create a new order (userId from JWT) |
| `GET` | `/api/orders/{orderId}` | Authenticated (owner/staff) | Get order by ID |
| `GET` | `/api/orders/user/{userId}` | Authenticated (owner/staff) | Get all orders for a user |
| `GET` | `/api/orders/status/{status}` | Staff/Manager/Admin | Get orders by status |
| `PATCH` | `/api/orders/{orderId}/status` | Staff/Manager/Admin | Update order status |
| `POST` | `/api/orders/{orderId}/cancel` | Authenticated (owner/staff) | Cancel an order |

#### Request/Response Examples

**POST /api/orders** — Create order (userId comes from JWT, not the body)
```json
{
  "items": [
    {
      "menuItemId": "a1b2c3d4-...",
      "menuItemName": "Caesar Salad",
      "quantity": 2,
      "unitPrice": 12.99,
      "specialInstructions": "No croutons"
    },
    {
      "menuItemId": "e5f6g7h8-...",
      "menuItemName": "Margherita Pizza",
      "quantity": 1,
      "unitPrice": 18.50
    }
  ],
  "deliveryAddress": "123 Main St, Apt 4B",
  "specialInstructions": "Ring the doorbell"
}
```

**Response** — `201 Created`
```json
{
  "id": "82054e75-...",
  "userId": "b375dddc-...",
  "status": "PENDING",
  "totalAmount": 44.48,
  "deliveryAddress": "123 Main St, Apt 4B",
  "specialInstructions": "Ring the doorbell",
  "items": [
    {
      "id": "f9aa8465-...",
      "menuItemId": "a1b2c3d4-...",
      "menuItemName": "Caesar Salad",
      "quantity": 2,
      "unitPrice": 12.99,
      "subtotal": 25.98,
      "specialInstructions": "No croutons"
    },
    {
      "id": "ee75bc9a-...",
      "menuItemId": "e5f6g7h8-...",
      "menuItemName": "Margherita Pizza",
      "quantity": 1,
      "unitPrice": 18.50,
      "subtotal": 18.50,
      "specialInstructions": null
    }
  ],
  "createdAt": "2026-02-26T...",
  "updatedAt": "2026-02-26T..."
}
```

**PATCH /api/orders/{orderId}/status** — Update status (staff/admin only)
```json
{
  "status": "CONFIRMED"
}
```

**Response** — `200 OK`
```json
{
  "id": "82054e75-...",
  "userId": "b375dddc-...",
  "status": "CONFIRMED",
  "totalAmount": 44.48,
  "deliveryAddress": "123 Main St, Apt 4B",
  "specialInstructions": "Ring the doorbell",
  "items": [...],
  "createdAt": "2026-02-26T...",
  "updatedAt": "2026-02-26T..."
}
```

### Order Statuses

```
PENDING → CONFIRMED → PREPARING → READY → OUT_FOR_DELIVERY → DELIVERED
    │         │           │         │            │
    └─────────┴───────────┴─────────┴────────────┴──► CANCELLED
```

An order can be `CANCELLED` from any state before `DELIVERED`.

### Health & Monitoring

| Endpoint | Auth | Description |
|---|---|---|
| `/actuator/health` | Public | Health check |
| `/actuator/info` | Public | Application info |
| `/actuator/metrics` | Authenticated | Metrics |

### Error Responses

All errors return a structured `ErrorResponse`:
```json
{
  "status": 403,
  "message": "You do not have permission to access this order",
  "errors": null,
  "timestamp": "2026-02-26T..."
}
```

| HTTP Status | Error Code | Cause |
|---|---|---|
| `400` | `VALIDATION_ERROR` | Invalid request body |
| `400` | `BAD_REQUEST` | Illegal argument (e.g., cancelling a delivered order) |
| `401` | — | Missing or invalid JWT |
| `403` | — | Insufficient role or not the order owner |
| `404` | `NOT_FOUND` | Order not found |
| `500` | `INTERNAL_ERROR` | Unexpected server error |

---

## Getting Started

### Prerequisites

- Java 17+
- Maven 3.8+
- Docker & Docker Compose
- PostgreSQL 15 (or use Docker)
- **Keycloak 23+** with the `restaurant-backend` realm configured (see [Security](#security) section)

### Quick Start with Docker

```bash
# Copy environment file
cp .env.example .env

# Start all services
docker-compose up -d

# Verify health
curl http://localhost:8083/actuator/health
```

### Local Development

```bash
# Copy environment file
cp .env.example .env

# Start only PostgreSQL
docker-compose up -d postgres

# Run Flyway migrations
docker-compose up flyway-migration

# Run the application
mvn spring-boot:run -Dspring-boot.run.profiles=local

# Run tests
mvn test
```

### Build

```bash
# Build JAR
mvn clean package -DskipTests

# Build with Docker
./scripts/build.sh -c -t -d
```

---

## API Testing (curl)

> **Note:** On PowerShell, use `curl.exe` (not `curl`) to bypass the `Invoke-WebRequest` alias.

### 1. Get an Access Token

```powershell
# Admin token
$token = (curl.exe -s -X POST http://localhost:8090/realms/restaurant-backend/protocol/openid-connect/token -H "Content-Type: application/x-www-form-urlencoded" -d "grant_type=password&client_id=restaurant-web&username=testadmin&password=securePass123@" | ConvertFrom-Json).access_token

# Regular user token
$userToken = (curl.exe -s -X POST http://localhost:8090/realms/restaurant-backend/protocol/openid-connect/token -H "Content-Type: application/x-www-form-urlencoded" -d "grant_type=password&client_id=restaurant-web&username=testuser&password=test123" | ConvertFrom-Json).access_token
```

### 2. Create an Order

```powershell
# Create order — userId is extracted from the JWT automatically
$json = '{"items":[{"menuItemId":"550e8400-e29b-41d4-a716-446655440000","menuItemName":"Caesar Salad","quantity":2,"unitPrice":12.99,"specialInstructions":"No croutons"},{"menuItemId":"660e8400-e29b-41d4-a716-446655440001","menuItemName":"Margherita Pizza","quantity":1,"unitPrice":18.50}],"deliveryAddress":"123 Main St, Apt 4B","specialInstructions":"Ring the doorbell"}'
[System.IO.File]::WriteAllText("$PWD\body.json", $json, [System.Text.UTF8Encoding]::new($false))
curl.exe -X POST http://localhost:8083/api/orders -H "Content-Type: application/json" -H "Authorization: Bearer $token" -d "@body.json"
```

### 3. View Orders

```powershell
# Get order by ID (owner or staff)
curl.exe http://localhost:8083/api/orders/{orderId} -H "Authorization: Bearer $token"

# Get my orders (use your Keycloak user UUID)
curl.exe http://localhost:8083/api/orders/user/{myUserId} -H "Authorization: Bearer $token"

# Get orders by status (staff/admin only)
curl.exe http://localhost:8083/api/orders/status/PENDING -H "Authorization: Bearer $token"
```

### 4. Update Order Status (staff/admin only)

```powershell
$json = '{"status":"CONFIRMED"}'
[System.IO.File]::WriteAllText("$PWD\body.json", $json, [System.Text.UTF8Encoding]::new($false))
curl.exe -X PATCH http://localhost:8083/api/orders/{orderId}/status -H "Content-Type: application/json" -H "Authorization: Bearer $token" -d "@body.json"
```

### 5. Cancel an Order (owner or staff)

```powershell
curl.exe -X POST http://localhost:8083/api/orders/{orderId}/cancel -H "Authorization: Bearer $token"
```

### 6. Security Verification

```powershell
# POST without token → 401 Unauthorized
curl.exe -s -o /dev/null -w "%{http_code}" -X POST http://localhost:8083/api/orders -H "Content-Type: application/json" -d "{}"

# GET someone else's order as regular user → 403 Forbidden
curl.exe -s -o /dev/null -w "%{http_code}" http://localhost:8083/api/orders/{otherUserOrderId} -H "Authorization: Bearer $userToken"

# GET orders by status as regular user → 403 Forbidden
curl.exe -s -o /dev/null -w "%{http_code}" http://localhost:8083/api/orders/status/PENDING -H "Authorization: Bearer $userToken"

# PATCH status with admin token → 200 OK
$json = '{"status":"PREPARING"}'
[System.IO.File]::WriteAllText("$PWD\body.json", $json, [System.Text.UTF8Encoding]::new($false))
curl.exe -s -o /dev/null -w "%{http_code}" -X PATCH http://localhost:8083/api/orders/{orderId}/status -H "Content-Type: application/json" -H "Authorization: Bearer $token" -d "@body.json"
```

---

## Configuration

The service runs on port **8083** by default. Key environment variables:

| Variable | Default | Description |
|---|---|---|
| `DB_HOST` | `localhost` | PostgreSQL host |
| `DB_PORT` | `5437` | PostgreSQL port |
| `DB_NAME` | `order_db` | Database name |
| `DB_USER` | `postgres` | Database user |
| `DB_PASSWORD` | `postgres` | Database password |
| `KEYCLOAK_JWK_URI` | `http://localhost:8090/realms/restaurant-backend/protocol/openid-connect/certs` | JWKS endpoint for JWT signature verification |
| `KEYCLOAK_ISSUER_URI` | `http://localhost:8090/realms/restaurant-backend` | Expected JWT issuer (must match token `iss` claim) |
| `LOGGING_LEVEL_ROOT` | `INFO` | Root log level |
| `LOGGING_LEVEL_COM_ORDERSERVICE` | `DEBUG` | Application log level |

> **Docker note:** When running in Docker, set `KEYCLOAK_JWK_URI` to the internal Docker hostname (e.g., `http://host.docker.internal:8090/...`) since the container can't reach `localhost` of the host machine.

## Kubernetes Deployment

```bash
kubectl apply -f k8s/configmap.yml
kubectl apply -f k8s/secrets.yml       # Create from secrets.yml.example
kubectl apply -f k8s/deployment.yml
kubectl apply -f k8s/service.yml
```

## Testing

```bash
# Unit tests
mvn test

# Integration tests
mvn verify

# With Docker test environment
docker-compose -f docker-compose.test.yml up -d
```

---

## Development Notes

### Line Endings

This project includes a `.gitattributes` file that enforces **LF (Unix) line endings** for shell scripts (`*.sh`) and **CRLF (Windows) line endings** for batch files (`*.bat`, `*.cmd`). All other text files use `auto` detection.

This prevents the common Git warning on Windows:
```
warning: in the working copy of 'scripts/build.sh', LF will be replaced by CRLF the next time Git touches it
```

> **Note for contributors:** If you add new shell scripts, they will automatically use LF endings thanks to `.gitattributes`. No additional configuration is needed.
