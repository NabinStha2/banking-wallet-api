# Banking Wallet API

A production-ready, enterprise-grade REST API for core banking operations built with **Spring Boot 3.4 (Java 21)**.

## 🚀 Quick Start

### Prerequisites
- Java 21+
- Maven 3.9+
- Docker & Docker Compose
- MySQL 9.4 (or Docker)

### Quick Start

```bash
# 1. Clone & Build
git clone <repo>
cd banking-wallet-api
./mvnw clean package -DskipTests

# 2. Start infrastructure
docker compose up -d

# 3. Run application
./mvnw spring-boot:run
# OR
docker compose up -d

# 4. Verify
curl http://localhost:8080/actuator/health
# {"status":"UP"}

# 5. API Docs
open http://localhost:8080/swagger-ui.html
```

---

## 📋 API Quick Reference

### 🔐 Authentication
| Method | Endpoint | Description |
|--------|----------|-------------|
| `POST` | `/api/v1/auth/register` | Register new user |
| `POST` | `/api/v1/auth/login` | Login → JWT |
| `POST` | `/api/v1/auth/refresh` | Refresh token |
| `POST` | `/api/v1/auth/verify-email` | Verify email |
| `POST` | `/api/v1/auth/resend-verification` | Resend verification |

### Account Management
| Method | Endpoint | Description |
|--------|----------|-------------|
| `POST` | `/api/v1/accounts` | Create account |
| `GET` | `/api/v1/accounts` | List my accounts |
| `GET` | `/api/v1/accounts/{id}` | Get account |
| `GET` | `/api/v1/accounts/{id}/balance` | Get balance |
| `POST` | `/api/v1/accounts/{id}/deposit` | Deposit funds |
| `POST` | `/api/v1/accounts/{id}/withdraw` | Withdraw funds |

### Transfers
| Method | Endpoint | Description |
|--------|----------|-------------|
| `POST` | `/api/v1/transfers` | Transfer (idempotent) |
| `GET` | `/api/v1/accounts/{id}/transactions` | Transaction history |

### Admin Endpoints
| Method | Endpoint | Description |
|--------|----------|-------------|
| `POST` | `/api/v1/admin/accounts/{id}/freeze` | Freeze account |
| `PUT` | `/api/v1/admin/accounts/{id}/unfreeze` | Unfreeze account |
| `GET` | `/api/v1/admin/accounts` | List all accounts (paginated) |
| `GET` | `/api/v1/admin/accounts/{id}` | View any account |
| `GET` | `/api/v1/admin/transactions` | All transactions (filterable) |
| `GET` | `/api/v1/admin/audit-logs` | Audit logs (filterable) |

---

## 🔐 Security Features

| Feature | Implementation |
|--------|----------------|
| **Authentication** | JWT (HS256), 15min access / 30-day refresh |
| **Token Revocation** | JWT blacklist (JTI) + Refresh token rotation |
| **Rate Limiting** | Bucket4j Token Bucket (Auth: 5/min, Global: 100/min) |
| **Idempotency** | JTI + SHA-256 request hash, DB-backed |
| **Token Revocation** | JWT blacklist (JTI) + Refresh token rotation |
| **Password Policy** | 8+ chars, upper/lower/digit/special (@ValidPassword) |
| **Rate Limiting** | Bucket4j Token Bucket (Auth: 5/min, Global: 100/min) |
| **Idempotency** | JTI + SHA-256 request hash, DB-backed |
| **Token Revocation** | JWT blacklist (JTI) + Refresh token rotation |
| **Password Policy** | 8+ chars, upper/lower/digit/special (@ValidPassword) |
| **Rate Limiting** | Bucket4j Token Bucket (Auth: 5/min, Global: 100/min) |
| **Idempotency** | JTI + SHA-256 request hash, DB-backed |
| **Token Revocation** | JWT blacklist (JTI) + Refresh token rotation |
| **Password Policy** | 8+ chars, upper/lower/digit/special (@ValidPassword) |

---

## ⚙️ Configuration (application.yml)

```yaml
app:
  jwt:
    secret: ${JWT_SECRET}
    expiration-seconds: 900          # 15 min
    refresh-expiration-seconds: 2592000  # 30 days
  rate-limit:
    auth-requests: 5
    auth-window: 1m
    global-requests: 100
    global-window: 1m
  cors:
    allowed-origins: "http://localhost:3000,http://localhost:8080"
```

---

## 🚀 Quick Start

```bash
# 1. Clone & Build
git clone <repo>
cd banking-wallet-api
./mvnw clean package -DskipTests

# 2. Start infrastructure
docker compose up -d

# 4. Verify
curl http://localhost:8080/actuator/health
# {"status":"UP"}

# 5. API Docs
open http://localhost:8080/swagger-ui.html
```

---

## 📁 Project Structure

Every domain module follows the same layered layout (as established in `transaction/`):

```
<domain>/
├── controller/        # REST endpoints
├── dto/               # request/ + response/ records
├── entity/            # JPA entities
├── repository/        # Spring Data repositories
└── service/           # Business logic, rules, schedulers
```

```
banking-wallet-api/
├── src/main/java/com/nabin/bankingwallet/
│   ├── BankingWalletApiApplication.java
│   ├── account/               # Account management
│   │   ├── controller/  dto/  entity/  repository/  service/
│   ├── admin/                 # Admin endpoints (freeze/unfreeze, listings)
│   │   ├── controller/  dto/  service/
│   ├── audit/                 # Audit logging
│   │   ├── entity/  repository/  service/
│   ├── auth/                  # Authentication
│   │   ├── controller/  dto/  service/
│   │   └── verification/      # Email verification
│   │       ├── entity/  repository/  service/
│   ├── common/                # Shared exceptions, utils, validators
│   ├── config/                # Security, OpenAPI, seeding
│   ├── idempotency/           # Idempotency keys
│   │   ├── entity/  repository/  service/
│   ├── security/              # JWT, sessions, filters, rate limiting
│   ├── transaction/           # Deposit/Withdrawal, statements
│   │   ├── controller/  dto/  entity/  repository/  service/
│   ├── transfer/              # Account-to-account transfers
│   │   ├── controller/  dto/  service/
│   └── user/                  # User management
│       ├── dto/  entity/  repository/  service/
├── src/main/resources/
│   ├── application.yaml
│   ├── application-dev.yaml
│   ├── application-prod.yaml
│   └── db/migration/          # Flyway migrations
└── src/test/                  # Unit + Integration tests (Testcontainers)
```

---

## 🧪 Testing

```bash
# Unit tests
./mvnw test

# Integration tests (Testcontainers MySQL)
./mvnw verify

# Specific test
./mvnw test -Dtest=RateLimitFilterTest
```

---

## 📦 Deployment

```bash
# Build
./mvnw clean package -DskipTests

# Docker
docker compose up -d --build

# Kubernetes (example)
kubectl apply -f k8s/
```

---

## 📚 Documentation

| File | Description |
|------|-------------|
| `mdFile/PROJECT_OVERVIEW.md` | Full project documentation |
| `mdFile/SECURITY_REVIEW.md` | Security audit summary |
| `mdFile/RATE_LIMITING_EXPLAINED.md` | Rate limiting implementation |
| `mdFile/IDEMPOTENCY_EXPLAINED.md` | Idempotency implementation |
| `mdFile/JWT_REVOCATION_EXPLAINED.md` | JWT revocation & refresh tokens |
| `mdFile/REFRESH_TOKENS_EXPLAINED.md` | Refresh token rotation |
| `mdFile/PASSWORD_POLICY_EXPLAINED.md` | Password policy details |
| `mdFile/SECURITY_HEADERS_EXPLAINED.md` | Security headers |
| `mdFile/ACCOUNT_LOCKOUT_EXPLAINED.md` | Account lockout mechanism |

---

## 📋 API Quick Reference

```
POST   /api/v1/auth/register           # Register
POST   /api/v1/auth/login              # Login → JWT
POST   /api/v1/auth/refresh            # Refresh token
POST   /api/v1/auth/verify-email       # Verify email
POST   /api/v1/auth/resend-verification

POST   /api/v1/accounts                # Create account
GET    /api/v1/accounts                # List my accounts
GET    /api/v1/accounts/{id}           # Get account
GET    /api/v1/accounts/{id}/balance   # Get balance
POST   /api/v1/accounts/{id}/deposit   # Deposit
POST   /api/v1/accounts/{id}/withdraw  # Withdraw

POST   /api/v1/transfers               # Transfer (idempotent)
GET    /api/v1/accounts/{id}/transactions

--- Admin ---
POST   /api/v1/admin/accounts/{id}/freeze
PUT    /api/v1/admin/accounts/{id}/unfreeze
GET    /api/v1/admin/accounts
GET    /api/v1/admin/accounts/{id}
GET    /api/v1/admin/transactions
GET    /api/v1/admin/audit-logs
```

---

## 🧪 Testing

```bash
# Unit tests
./mvnw test

# Integration tests (Testcontainers MySQL)
./mvnw verify

# Specific test
./mvnw test -Dtest=RateLimitFilterTest
```

---

## 📦 Deployment

```bash
# Build
./mvnw clean package -DskipTests

# Docker
docker compose up -d --build

# Kubernetes (example)
kubectl apply -f k8s/
```

---

## 📄 License

MIT License - See LICENSE file for details.

---

*Generated for Banking Wallet API v0.0.1-SNAPSHOT*