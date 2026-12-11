# Inventory Management Backend (`inventory-mgt-backend`)

Enterprise, real-time **Inventory Management System** REST API built with **Spring Boot 4.2.0**, **Java 26**, **MySQL 9**, **Flyway**, and **JWT RBAC** (pure Inventory — no POS).

> **Companion Frontend Repository:** [VibolSen/inventory-mgt-frontend](https://github.com/VibolSen/inventory-mgt-frontend)

---

## Key Features (Phases 0–8 + Full CRUD & Bilingual Support)
- **Authentication, Security & RBAC:** Stateless JWT access/refresh tokens with rotation (`/api/auth/login`, `/refresh`, `/logout`, `/me`), token revocation (`RevokedTokenService`), login brute-force rate limiting, BCrypt passwords, configurable CORS, `@Valid` Bean Validation, and strict `@PreAuthorize` roles (`ADMIN`, `MANAGER`, `WAREHOUSE_STAFF`, `SUPPLIER`) with optional `supplierId` & `assignedWarehouseId` scoping.
- **Bilingual Master Data, Kitting & Multi-Warehouse Bins:** Products (`nameKm`, `descriptionKm`, `reorderPoint`, `maxStockLevel`, `leadTimeDays`, `bundle`), Categories (`nameKm`, `descriptionKm`), Suppliers (`nameKm`), Warehouses (`nameKm`, `addressKm`) → Storage Locations (full CRUD `GET/POST/PUT/DELETE`), multi-location `InventoryBalance` (on-hand, reserved, in-transit, ATP), Directed Putaway, and Bill of Materials (`ProductBomItem` assemble/disassemble).
- **Inbound Receiving, UOM, Traceability & Quarantine/RTV:** PO barcode scan-match with automatic UOM conversions, cumulative partial receiving, pending PO cancellation (`POST /api/shipments/{id}/cancel`), back-order tracking, Lot/Expiry (`GET/POST/PUT`) & Serial Asset tracking (`/api/traceability/*`), and automatic damaged-goods Quarantine & Return-to-Vendor (RTV) workflow.
- **Warehouse Execution & Stock Control:** Inter-location stock transfers (`DRAFT` → `IN_TRANSIT` → `RECEIVED`), ATP order allocations, Single/Batch/Wave Fulfillment Pick Lists with **FEFO/FIFO** lot routing & pack barcode verification, Order Returns (RMA: `RESTOCK` / `QUARANTINE` / `WRITE_OFF`), Blind Cycle Counts with mandatory recounts, and audited `StockTransaction` governance (`> $500` approval queue, anti-self-approval, immutable `CurrentUserService` actor).
- **Replenishment & Supplier Portal:** Automated Reordering suggestions & consolidated draft PO generation by supplier, Advance Shipping Notices (ASNs), lead-time bulk updates, and automated **3-Way Invoice Matching** (PO vs. Receipt vs. Invoice) with dedicated `SUPPLIER` role self-service access.
- **Financial Valuation, Analytics & Forecasting:** FIFO & Weighted Average Cost (WAC) valuation, double-entry General Ledger (GL) JSON/CSV export, ABC Pareto classification, aging bands, shrinkage & turnover reports, demand velocity forecasting, and multi-currency landed cost allocation.
- **Real-Time SSE, External Alerts, ZPL Labels & Platform:** Live Server-Sent Events (`/api/realtime/stream`), external alert dispatch to Email / Slack / Telegram (`POST /api/settings/alerts/test`), Zebra ZPL II barcode/bin QR label generation (`/api/labels/product/{id}/zpl`, `/api/labels/location/{id}/zpl`), async HMAC-SHA256 webhooks with delivery logs, `@Scheduled` hourly proactive alert scans, `Pageable` pagination, CSV/JSON batch export/import, offline mobile sync, Flyway migrations, and database-backed System Settings & User Profile API.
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
2. Build & run all **25** isolated H2 integration tests:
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
| `SUPPLIER` | `supplier1` | `supplier123` |
