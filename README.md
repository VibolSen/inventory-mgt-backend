# Inventory Management Backend (`inventory-mgt-backend`)

Enterprise, real-time **Inventory Management System** REST API built with **Spring Boot 4.2.0**, **Java 26**, **MySQL 9**, **Flyway**, and **JWT RBAC** (pure Inventory — no POS).

> **Companion Frontend Repository:** [VibolSen/inventory-mgt-frontend](https://github.com/VibolSen/inventory-mgt-frontend)

---

## Key Features (Phases 0–7 + Settings)
- **Authentication, Security & RBAC:** Stateless JWT access/refresh tokens with rotation (`/api/auth/login`, `/refresh`, `/logout`, `/me`), token revocation (`RevokedTokenService`), login brute-force rate limiting, BCrypt passwords, configurable CORS, `@Valid` Bean Validation, and strict `@PreAuthorize` roles (`ADMIN`, `MANAGER`, `WAREHOUSE_STAFF`).
- **Catalog, Kitting & Multi-Warehouse Bins:** Products (with `reorderPoint`, `maxStockLevel`, `leadTimeDays`, `bundle`), Categories, Suppliers, Warehouses → Storage Locations (zone/aisle/shelf/bin), multi-location `InventoryBalance` (on-hand, reserved, in-transit, ATP), Directed Putaway, and Bill of Materials (`ProductBomItem` assemble/disassemble).
- **Inbound Receiving, UOM, Traceability & Quarantine/RTV:** PO barcode scan-match with automatic UOM conversions, cumulative partial receiving, back-order tracking, Lot/Expiry & Serial Asset tracking (`/api/traceability/*`), and automatic damaged-goods Quarantine & Return-to-Vendor (RTV) workflow.
- **Warehouse Execution & Stock Control:** Inter-location stock transfers (`DRAFT` → `IN_TRANSIT` → `RECEIVED`), ATP order allocations, Single/Batch/Wave Fulfillment Pick Lists with **FEFO/FIFO** lot routing & pack barcode verification, Order Returns (RMA: `RESTOCK` / `QUARANTINE` / `WRITE_OFF`), Blind Cycle Counts with mandatory recounts, and audited `StockTransaction` governance (`> $500` approval queue, anti-self-approval, immutable `CurrentUserService` actor).
- **Replenishment & Supplier Portal:** Automated Reordering suggestions & consolidated draft PO generation by supplier, Advance Shipping Notices (ASNs), lead-time bulk updates, and automated **3-Way Invoice Matching** (PO vs. Receipt vs. Invoice).
- **Financial Valuation, Analytics & Forecasting:** FIFO & Weighted Average Cost (WAC) valuation, double-entry General Ledger (GL) JSON/CSV export, ABC Pareto classification, aging bands, shrinkage & turnover reports, demand velocity forecasting, and multi-currency landed cost allocation.
- **Automation, Platform & System Settings:** Async HMAC-SHA256 HTTP webhook dispatcher with delivery logs, `@Scheduled` hourly proactive alert scans, server-side `Pageable` pagination (`/api/products/paged`, `/api/stock/transactions/paged`), CSV/JSON batch export/import, offline mobile sync with conflict detection, Flyway migrations, and database-backed System Settings & User Profile API (`/api/settings`, `/api/settings/profile`).
- **API Docs & DevOps:** Swagger UI (`/swagger-ui.html`), updated [postman_collection.json](./postman_collection.json), multi-stage [Dockerfile](./Dockerfile), and GitHub Actions CI ([.github/workflows/ci.yml](./.github/workflows/ci.yml)).

---

## Getting Started

### Prerequisites
- Java 26+
- MySQL 8+ / 9+ running locally on port `3306`

### Local Setup
1. Create a `.env` file in the project root (gitignored):
   ```properties
   DB_USERNAME=root
   DB_PASSWORD=your_mysql_password
   APP_CORS_ALLOWED_ORIGINS=http://localhost:3000
   ```
2. Build & run all **24** isolated H2 integration tests:
   ```bash
   ./mvnw clean package
   ```
3. Start the server (listens on port **`8085`**):
   ```bash
   java -jar target/inventory-mgt-backend-0.0.1-SNAPSHOT.jar
   ```
4. Open Swagger UI at `http://localhost:8085/swagger-ui.html`.

### Seeded Demo Accounts
| Role | Username | Password |
|---|---|---|
| `ADMIN` | `admin` | `admin123` |
| `MANAGER` | `manager1` | `manager123` |
| `WAREHOUSE_STAFF` | `warehouse1` | `warehouse123` |
