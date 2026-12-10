# Inventory Management Backend (`inventory-mgt-backend`)

Centralized, real-time **Inventory Management System** REST API built with **Spring Boot 4.2.0**, **Java 26**, **MySQL**, and **JWT RBAC**.

> **Companion Frontend Repository:** [VibolSen/inventory-mgt-frontend](https://github.com/VibolSen/inventory-mgt-frontend)

---

## Key Features
- **Authentication & RBAC:** Stateless JWT access/refresh tokens (`/api/auth/login`, `/api/auth/refresh`, `/api/auth/me`), BCrypt password hashing, and role-based access (`ADMIN`, `MANAGER`, `WAREHOUSE_STAFF`).
- **Unified Product Catalog:** Products, Categories, Suppliers CRUD, SKU/barcode uniqueness, search/filtering, and low-stock alerts (`/api/products/low-stock`).
- **Warehouses & Multi-Location Stock:** Facility hierarchy (`Warehouse` → `StorageLocation` zone/aisle/shelf/bin), multi-location `InventoryBalance` (on-hand, reserved, in-transit, available-to-promise), and directed putaway suggestions (`/api/warehouses/locations/suggest-putaway`).
- **Inbound Shipments & Cumulative Receiving:** Purchase shipments with multi-delivery partial check-ins, back-order (`remainingQuantity`) tracking, damaged goods logging, and `ShipmentReceipt` history.
- **Stock Audit Ledger & Governance:** Immutable `StockTransaction` audit log with standardized reason codes, before/after balances, device metadata, and secondary supervisor approval for high-value adjustments (`> $500` threshold, self-approval prohibited).
- **API Documentation:** OpenAPI / Swagger UI at `/swagger-ui.html`.

---

## Getting Started

### Prerequisites
- Java 26+
- MySQL 8+ / 9+ running locally on port `3306`

### Local Setup
1. Create a `.env` file in the project root with your local MySQL credentials:
   ```properties
   DB_USERNAME=root
   DB_PASSWORD=your_mysql_password
   ```
2. Run the backend (listens on port **`8085`**):
   ```bash
   ./mvnw spring-boot:run
   ```
3. Open Swagger UI at `http://localhost:8085/swagger-ui.html`.

### Seeded Demo Accounts
| Role | Username | Password |
|---|---|---|
| `ADMIN` | `admin` | `admin123` |
| `MANAGER` | `manager1` | `manager123` |
| `WAREHOUSE_STAFF` | `warehouse1` | `warehouse123` |

### Running Tests
Tests use an isolated H2 in-memory database (`src/test/resources/application.properties`), so no running MySQL server is required:
```bash
./mvnw clean test
```
