# TAQ_Restaurant — Basic Restaurant Management Web Application

Full-stack University Capstone Web Application (**Spring Boot 3.2 REST API + MySQL 8.0 + Vanilla Accessible Multi-Portal Frontend**) digitizing the complete dine-in restaurant loop: **Public Menu Discovery → Online Table Reservation & Pre-Order → Staff Floor Plan Triage & Check-In → In-Meal Add-On Ordering & Kitchen Status Tracking → Atomic Counter Checkout & Printable Receipt → Admin Workforce & Revenue Analytics**.

---

## 1. Technology Stack & Architecture

| Layer | Technology | Key Design Rules |
| :--- | :--- | :--- |
| **Language & Packaging** | Java 17+, Apache Maven (`jar`) | Executable JAR on Embedded Tomcat (`server.port=8080`, `jakarta.*` namespace, zero JSP/JSTL). |
| **Backend Framework** | Spring Boot 3.2.5 (`web`, `data-jpa`, `security`, `validation`, `springdoc-openapi`) | Uniform `ApiResponse<T>` (`{ success, message, data }`) + `BusinessException` / `GlobalExceptionHandler` (`400 / 401 / 403 / 404 / 409`). |
| **Security & RBAC** | Spring Security (HttpSession) + BCrypt + CORS | Role isolation across `ROLE_CUSTOMER`, `ROLE_STAFF`, and `ROLE_ADMIN`; customer session isolation on bookings, active orders, and invoices. |
| **Database** | MySQL 8.0 (InnoDB, `@Transactional`, `@Version` optimistic lock on `DiningTable`) | `BigDecimal` / `DECIMAL(12,2)` for prices & totals; soft delete on `MenuItem` (`is_deleted = true`) preserving historical invoices. |
| **Frontend Portals** | Modular Vanilla HTML/CSS/JS (`src/main/resources/static/`) + Chart.js | Warm & Modern Dining token system (`#C84B31` Terracotta, `#FAF7F2` Warm Ivory), native `<dialog>` modals, DOM text-node XSS safety, and non-destructive 10s AJAX polling. |

---

## 2. Quick Start (Fresh Clone)

### Prerequisites
- **JDK 17+** (`java -version`)
- **Apache Maven 3.8+** (`mvn -version`)
- **Docker Desktop** (or a local **MySQL 8.0** server listening on `localhost:3306`)

### Step 1: Ensure MySQL 8.0 Is Running (`restaurant_management`)
- **If using your local Windows MySQL 8.0 (`localhost:3306`):** Do **not** run `docker compose up -d` (port `3306` is already served by Windows MySQL). Confirm `spring.datasource.url`, `spring.datasource.username`, and `spring.datasource.password` in `src/main/resources/application.properties` point to your `restaurant_management` database.
- **If you do NOT have local MySQL installed:** Open Docker Desktop and run:
  ```powershell
  docker compose up -d
  ```
  This provisions `restaurant_management` on port `3306` and phpMyAdmin on `http://localhost:8081`.

### Step 2: Run the Application with Demo Seed Data (`dev` profile)
```powershell
mvn spring-boot:run "-Dspring-boot.run.profiles=dev"
```
The `dev` profile runs `src/main/resources/data.sql` **idempotently** on startup, seeding:
- **4 Demo Accounts** (1 Admin, 2 Staff, 1 Customer)
- **6 Categories** (5 active + 1 hidden seasonal category) & **15 Dishes** (with bundled SVG illustrations, 2 marked Out of Stock)
- **10 Dining Tables** (`T-01` to `T-10` across `Tầng 1`, `Tầng 2`, and `Phòng VIP`)
- **8 Historical Reservations & 6 `PAID` Orders** across the last 7 days so Admin Analytics and Customer Order History display live data immediately.

---

## 3. Portal URLs & Demo Credentials

| Role | Demo Email / Phone | Password | Landing Portal URL |
| :--- | :--- | :--- | :--- |
| **Sign In / Register** | — | — | `http://localhost:8080/` |
| **Customer (`ROLE_CUSTOMER`)** | `customer@taq.vn` (`0900000004`) | `Customer@123` | `http://localhost:8080/menu` |
| **Staff (`ROLE_STAFF`)** | `staff1@taq.vn` (`0900000002`)<br>`staff2@taq.vn` (`0900000003`) | `Staff@123` | `http://localhost:8080/staff/dashboard` |
| **Admin (`ROLE_ADMIN`)** | `admin@taq.vn` (`0900000001`) | `Admin@123` | `http://localhost:8080/admin/dashboard` |
| **Swagger UI (OpenAPI 3)** | — | — | `http://localhost:8080/swagger-ui.html` |

- **Postman Collection:** Import `docs/TAQ_Restaurant.postman_collection.json` into Postman (`{{baseUrl}}` defaults to `http://localhost:8080`; running any `Login` request stores the `JSESSIONID` cookie automatically).

---

## 4. Running Automated Tests & Packaging

All 6 MockMvc integration test suites run against an in-memory H2 database (`test` profile — **no running MySQL required**):

```powershell
# Run full JUnit 5 + MockMvc integration test suite
mvn -q test

# Build executable Spring Boot JAR
mvn -q -DskipTests package
```

Test suites under `src/test/java/com/university/restaurant/`:
- `AuthRbacIntegrationTest` — Registration, BCrypt login, locked-account block, role redirects, static shell vs `/api/v1/**` RBAC (`401` / `403`), and order history isolation.
- `MenuSoftDeleteIntegrationTest` — Soft delete integrity, inactive-category filtering, stock toggle, and price validation.
- `ReservationIntegrationTest` — Vietnam business-hour & `>= 1h` lead-time rules, 2-hour overlap prevention, owner isolation, and pre-order validation.
- `CustomerOrderIntegrationTest` — Full dine-in lifecycle: check-in activation, add-on dishes, `PENDING`-only item cancel, `Request Bill` guards, checkout table release, and invoice ownership.
- `StaffOpsIntegrationTest` — Table capacity & overlap checks, rejection/no-show pre-order cancellation, sequential `PENDING -> COOKING -> SERVED` transitions, and atomic idempotent checkout.
- `AdminPortalIntegrationTest` — Dining table CRUD & busy-table maintenance/delete blocks, staff lock/unlock lifecycle, and date-range Revenue/AOV/Daily-Series/Top-5 analytics.

---

## 5. Team Ownership & Package Structure

```text
src/main/java/com/university/restaurant/
├── config/          # [M1] SecurityConfig, CorsConfig, OpenApiConfig, WebConfig
├── common/          # [Shared] ApiResponse<T>, BusinessException, GlobalExceptionHandler, Status Enums
├── entity/          # [Shared] User, Category, MenuItem, Reservation, Order, OrderItem, DiningTable
├── dto/             # [M1/M2/M3] Inbound request DTOs & outbound response DTOs
├── repository/      # [M1/M2/M3] Spring Data JPA repositories
├── service/
│   ├── AuthService, MenuService                          # [M1] Auth, Profile, Public & Admin Menu
│   ├── ReservationService, CustomerOrderService          # [M2] Bookings, Pre-Order, Active Table Order
│   └── StaffOpsService, TableAdminService, ReportService # [M3] Staff POS, Checkout, Tables/Staff, Analytics
└── controller/      # REST Controllers under /api/v1/**
```
