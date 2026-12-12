Read `SKILL.md`
Completed with input: {
  "path": "d:\\program\\SmartStock\\skills\\bmad-agent-architect\\SKILL.md"
}

Search for `EPIC-02|Phase 1|Product foundation`

Search for `EPIC-02|Phase 1|Product foundation`

Read , lines 154 to 260
Completed with input: {
  "path": "d:\\program\\SmartStock\\docs\\BA_Agile_Backlog.md",
  "view_range": [
    154,
    260
  ]
}

Read , lines 628 to 646
Completed with input: {
  "path": "d:\\program\\SmartStock\\docs\\BA_Agile_Backlog.md",
  "view_range": [
    628,
    646
  ]
}

Read , lines 1 to 90
Completed with input: {
  "path": "d:\\program\\SmartStock\\docs\\BA_Agile_Backlog.md",
  "view_range": [
    1,
    90
  ]
}

🧭 Winston here. I’ve reconciled the proposal with EPIC-02’s acceptance rules and build sequence. I’m checking the repository’s current backend conventions now so the architecture is exact rather than generic.

Find files matching `**/*`

Search for `spring-boot|pom.xml|build.gradle|src/main/java|@RestController|Product|Category`

Read 
Completed with input: {
  "path": "d:\\program\\SmartStock\\backend\\pom.xml"
}

Read 
Completed with input: {
  "path": "d:\\program\\SmartStock\\backend\\src\\main\\resources\\schema.sql"
}

Read 
Completed with input: {
  "path": "d:\\program\\SmartStock\\backend\\src\\main\\resources\\application.properties"
}

Read 
Completed with input: {
  "path": "d:\\program\\SmartStock\\backend\\src\\main\\java\\com\\smartstock\\backend\\security\\SecurityConfig.java"
}

Read 
Completed with input: {
  "path": "d:\\program\\SmartStock\\backend\\src\\main\\java\\com\\smartstock\\backend\\auth\\entity\\User.java"
}

Read 
Completed with input: {
  "path": "d:\\program\\SmartStock\\backend\\src\\main\\java\\com\\smartstock\\backend\\auth\\entity\\Role.java"
}

🧭 **Winston — System Architect**

This architecture is based on the `SmartStock System Proposal`, `BA Agile Backlog`, and current backend conventions in `SecurityConfig.java`.

# Phase 1 Architecture — EPIC-02

## 1. Scope

Phase 1 delivers:

1. Product and Category entities
2. Repositories
3. Product and Category CRUD
4. Validation and duplicate handling
5. Product search, filtering, barcode lookup, pagination
6. Product authorization
7. Backend unit and integration tests

The implementation must preserve:

- Historical transaction integrity
- Soft deactivation instead of deletion
- Backend ownership of business rules
- Future compatibility with inventory, purchasing, sales, and reporting modules

---

# 2. Architectural Style

Use a **feature-oriented layered architecture**.

Each feature owns its:

- Controller
- DTOs
- Entity
- Mapper
- Repository
- Service interface
- Service implementation

Shared concerns belong in `common`.

```text
HTTP Request
    ↓
Controller
    ↓
Request DTO validation
    ↓
Service interface
    ↓
Service implementation
    ↓
Repository
    ↓
MySQL
```

Controllers must never:

- Contain business rules
- Access repositories directly
- Return JPA entities
- Calculate financial values
- Trust frontend authorization or identifiers

---

# 3. Required Folder Structure

```text
backend/
├── pom.xml
└── src/
    ├── main/
    │   ├── java/
    │   │   └── com/
    │   │       └── smartstock/
    │   │           └── backend/
    │   │               ├── SmartStockBackendApplication.java
    │   │               │
    │   │               ├── common/
    │   │               │   ├── exception/
    │   │               │   │   ├── GlobalExceptionHandler.java
    │   │               │   │   ├── ErrorCode.java
    │   │               │   │   ├── ResourceNotFoundException.java
    │   │               │   │   ├── DuplicateResourceException.java
    │   │               │   │   ├── BusinessRuleException.java
    │   │               │   │   └── ErrorResponse.java
    │   │               │   │
    │   │               │   ├── web/
    │   │               │   │   ├── ApiResponse.java
    │   │               │   │   └── PageResponse.java
    │   │               │   │
    │   │               │   ├── persistence/
    │   │               │   │   └── AuditableEntity.java
    │   │               │   │
    │   │               │   └── validation/
    │   │               │       └── ValidationConstants.java
    │   │               │
    │   │               ├── auth/
    │   │               │   └── existing authentication packages
    │   │               │
    │   │               ├── security/
    │   │               │   └── existing JWT and security packages
    │   │               │
    │   │               ├── category/
    │   │               │   ├── controller/
    │   │               │   │   └── CategoryController.java
    │   │               │   ├── dto/
    │   │               │   │   ├── CategoryCreateRequest.java
    │   │               │   │   ├── CategoryUpdateRequest.java
    │   │               │   │   └── CategoryResponse.java
    │   │               │   ├── entity/
    │   │               │   │   └── Category.java
    │   │               │   ├── mapper/
    │   │               │   │   └── CategoryMapper.java
    │   │               │   ├── repository/
    │   │               │   │   └── CategoryRepository.java
    │   │               │   └── service/
    │   │               │       ├── CategoryService.java
    │   │               │       └── CategoryServiceImpl.java
    │   │               │
    │   │               └── product/
    │   │                   ├── controller/
    │   │                   │   └── ProductController.java
    │   │                   ├── dto/
    │   │                   │   ├── ProductCreateRequest.java
    │   │                   │   ├── ProductUpdateRequest.java
    │   │                   │   ├── ProductResponse.java
    │   │                   │   └── ProductSearchCriteria.java
    │   │                   ├── entity/
    │   │                   │   └── Product.java
    │   │                   ├── mapper/
    │   │                   │   └── ProductMapper.java
    │   │                   ├── repository/
    │   │                   │   └── ProductRepository.java
    │   │                   └── service/
    │   │                       ├── ProductService.java
    │   │                       └── ProductServiceImpl.java
    │   │
    │   ├── resources/
    │   │   ├── application.properties
    │   │   └── db/
    │   │       └── migration/
    │   │           ├── V1__initial_schema.sql
    │   │           └── V2__product_category_schema.sql
    │   │
    │   └── test/
    │       └── java/
    │           └── com/
    │               └── smartstock/
    │                   └── backend/
    │                       ├── product/
    │                       │   ├── ProductServiceTest.java
    │                       │   ├── ProductControllerTest.java
    │                       │   └── ProductRepositoryTest.java
    │                       └── category/
    │                           ├── CategoryServiceTest.java
    │                           └── CategoryControllerTest.java
```

The existing `auth` and `security` packages should remain compatible with this structure.

---

# 4. Domain Model

## Product

Required fields:

```text
id
sku
barcode
name
description
costPrice
sellingPrice
reorderLevel
active
version
createdAt
updatedAt
category
```

Rules:

- `sku`: required, trimmed, normalized, unique
- `barcode`: optional, unique when supplied
- Prices and reorder level: non-negative
- Product starts active
- Deactivation is soft delete
- Historical products must not be physically deleted
- `BigDecimal` must be used for all monetary values
- `@Version` should protect against lost updates

Recommended database types:

```text
cost_price       DECIMAL(19,4)
selling_price    DECIMAL(19,4)
reorder_level    DECIMAL(19,4)
```

## Category

```text
id
name
description
parent
active
version
createdAt
updatedAt
```

Rules:

- Category name is unique within its parent
- Root category names are unique
- Categories with active products cannot be deleted
- Deactivation preserves product history
- Circular parent relationships are rejected
- A category cannot be its own parent

Use a self-referencing relationship:

```java
@ManyToOne(fetch = FetchType.LAZY)
@JoinColumn(name = "parent_id")
private Category parent;
```

Avoid bidirectional child collections unless required. They often create serialization and performance problems.

---

# 5. DTO Policy

Never expose entities from REST endpoints.

Use Java records for immutable request and response DTOs.

Example:

```java
public record ProductCreateRequest(
    @NotBlank @Size(max = 50) String sku,
    @Size(max = 100) String barcode,
    @NotBlank @Size(max = 150) String name,
    @Size(max = 1000) String description,
    @NotNull @DecimalMin("0.00") BigDecimal costPrice,
    @NotNull @DecimalMin("0.00") BigDecimal sellingPrice,
    @NotNull @DecimalMin("0.00") BigDecimal reorderLevel,
    Long categoryId
) {}
```

The response DTO should contain:

```text
id
sku
barcode
name
description
costPrice
sellingPrice
reorderLevel
active
category
availableQuantity
createdAt
updatedAt
```

`availableQuantity` requires a stock-reading boundary. Do not invent inventory values in the product service. Define a future-facing interface:

```java
public interface ProductStockReader {
    BigDecimal getAvailableQuantity(Long productId);
}
```

The inventory module will provide the implementation. Until then, this requirement must either be explicitly marked unavailable or a minimal zero-balance foundation must be created. It must not be silently hardcoded in multiple places.

---

# 6. Mapper Pattern

Use dedicated mapper classes:

```java
@Component
public class ProductMapper {

    public ProductResponse toResponse(Product product) {
        // Entity-to-response mapping only
    }

    public Product toEntity(ProductCreateRequest request, Category category) {
        // Request-to-entity mapping only
    }

    public void updateEntity(
        Product product,
        ProductUpdateRequest request,
        Category category
    ) {
        // Controlled update mapping
    }
}
```

Mappers must not:

- Perform database lookups
- Apply authorization
- Contain business decisions
- Calculate inventory or totals

The service resolves `categoryId` and passes the resolved category to the mapper.

---

# 7. Service Layer

Define interfaces first.

```java
public interface ProductService {

    ProductResponse create(ProductCreateRequest request);

    ProductResponse getById(Long id);

    PageResponse<ProductResponse> search(ProductSearchCriteria criteria);

    ProductResponse getByBarcode(String barcode);

    ProductResponse update(Long id, ProductUpdateRequest request);

    void deactivate(Long id);
}
```

Implementation rules:

- `@Transactional` on write methods
- `@Transactional(readOnly = true)` on read methods
- Validate business rules in the service
- Perform duplicate checks before persistence
- Still rely on database constraints for race-condition protection
- Throw domain-specific exceptions
- Never return `Optional` from controller methods

Example responsibilities:

```text
ProductServiceImpl
├── normalize SKU and barcode
├── resolve category
├── check duplicate identifiers
├── create/update/deactivate product
├── enforce historical deletion rules
├── call ProductStockReader for availability
└── map entity to response
```

Category service must additionally enforce:

```text
- duplicate name under same parent
- no self-parenting
- no circular hierarchy
- no deletion while active products exist
```

---

# 8. Repository Design

```java
public interface ProductRepository
        extends JpaRepository<Product, Long>,
                JpaSpecificationExecutor<Product> {

    boolean existsBySkuIgnoreCase(String sku);

    boolean existsByBarcode(String barcode);

    boolean existsBySkuIgnoreCaseAndIdNot(String sku, Long id);

    boolean existsByBarcodeAndIdNot(String barcode, Long id);

    Optional<Product> findByBarcode(String barcode);
}
```

Search must use database-side filtering, not Java stream filtering.

Supported criteria:

```text
search
categoryId
active
page
size
sort
```

The search implementation may use:

- Spring Data `Specification`
- QueryDSL, if already available
- Explicit JPQL queries for this small scope

Do not introduce QueryDSL solely for Phase 1 unless query complexity demands it.

Category repository:

```java
public interface CategoryRepository extends JpaRepository<Category, Long> {

    boolean existsByNameIgnoreCaseAndParentId(String name, Long parentId);

    boolean existsByNameIgnoreCaseAndParentIdAndIdNot(
        String name,
        Long parentId,
        Long id
    );

    boolean existsByParentId(Long parentId);

    boolean existsByIdAndActiveTrue(Long id);
}
```

---

# 9. REST API Contract

## Products

```text
POST   /api/products
GET    /api/products/{id}
GET    /api/products
GET    /api/products/barcode/{barcode}
PUT    /api/products/{id}
PATCH  /api/products/{id}/deactivate
```

Example search:

```text
GET /api/products?search=milk&categoryId=2&active=true&page=0&size=20
```

## Categories

```text
POST   /api/categories
GET    /api/categories/{id}
GET    /api/categories
PUT    /api/categories/{id}
PATCH  /api/categories/{id}/deactivate
```

Use consistent HTTP semantics:

| Operation | Response |
|---|---:|
| Create | `201 Created` |
| Read | `200 OK` |
| Update | `200 OK` |
| Deactivate | `204 No Content` |
| Invalid request | `400 Bad Request` |
| Unauthenticated | `401 Unauthorized` |
| Unauthorized | `403 Forbidden` |
| Not found | `404 Not Found` |
| Duplicate | `409 Conflict` |

---

# 10. Global Exception Handling

Implement one `@RestControllerAdvice`.

Use RFC 7807-style responses:

```json
{
  "type": "https://smartstock.local/errors/duplicate-resource",
  "title": "Duplicate resource",
  "status": 409,
  "code": "PRODUCT_SKU_ALREADY_EXISTS",
  "detail": "A product with SKU 'ABC-001' already exists.",
  "path": "/api/products",
  "timestamp": "2026-11-08T10:00:00Z",
  "fieldErrors": []
}
```

Handle at minimum:

```text
MethodArgumentNotValidException
ConstraintViolationException
ResourceNotFoundException
DuplicateResourceException
BusinessRuleException
DataIntegrityViolationException
AccessDeniedException
AuthenticationException
HttpMessageNotReadableException
Exception
```

The generic handler must log the exception and return a non-sensitive error. It must not hide validation or database failures behind a successful response.

---

# 11. Authorization Matrix

The existing security setup already enables method security in `SecurityConfig.java`.

Recommended method-level rules:

| Operation | Roles |
|---|---|
| Product/category lookup | `ADMIN`, `MANAGER`, `SALES_STAFF`, `INVENTORY_STAFF` |
| Product/category creation | `ADMIN`, `MANAGER`, `INVENTORY_STAFF` |
| Product/category update | `ADMIN`, `MANAGER`, `INVENTORY_STAFF` |
| Product/category deactivation | `ADMIN`, `MANAGER` |
| Category deletion | Not exposed; use deactivation |

Use `@PreAuthorize` on controller or service methods. Keep authorization server-side even when frontend routes are protected.

---

# 12. Database Rules

The current project uses `ddl-auto=validate` in `application.properties`. Therefore schema changes must be versioned.

Use Flyway or an equivalent migration mechanism before adding EPIC-02 tables.

Required constraints:

```text
products.sku       NOT NULL UNIQUE
products.barcode   UNIQUE, nullable
products.name      NOT NULL
products.active    NOT NULL
categories.name    NOT NULL
products.category_id FOREIGN KEY categories.id
categories.parent_id FOREIGN KEY categories.id
```

Important MySQL detail: a normal unique constraint involving nullable `parent_id` may not reliably enforce unique root category names. Root-category uniqueness must be enforced deliberately through:

- A normalized parent scope column, or
- A generated database column, or
- A transactional service check combined with a database-safe unique strategy

Do not rely only on `existsBy...` checks because concurrent requests can bypass them.

---

# 13. Testing Requirements

## Unit tests

`ProductServiceTest` must cover:

- Successful creation
- Duplicate SKU
- Duplicate barcode
- Missing category
- Negative price
- Update to duplicate SKU
- Deactivation
- Missing product
- Historical product cannot be deleted

`CategoryServiceTest` must cover:

- Root category creation
- Child category creation
- Duplicate sibling name
- Self-parenting
- Circular hierarchy
- Deactivation
- Category with active products cannot be deleted

## Web tests

`@WebMvcTest` should verify:

- Request validation
- Response status codes
- JSON response shape
- Authorization rules
- Error response format

## Repository/integration tests

Use MySQL-compatible integration tests where possible. Verify:

- Unique constraints
- Pagination
- Case-insensitive search
- Barcode lookup
- Category hierarchy
- Soft deactivation

Do not consider the epic complete until both service and endpoint tests pass.

---

# 14. Required Engineering Practices

The developer must follow these rules:

1. Use constructor injection only.
2. Keep entities free from REST concerns.
3. Do not use Lombok-generated unrestricted setters on entities.
4. Normalize SKU and barcode consistently.
5. Use `BigDecimal`, never `double`, for money.
6. Use pagination defaults and maximum page-size limits.
7. Use `LAZY` relationships by default.
8. Avoid exposing entity relationships through JSON.
9. Use database constraints in addition to service validation.
10. Use soft deactivation for products and categories.
11. Keep transaction boundaries in services.
12. Do not silently catch exceptions.
13. Do not trust frontend totals, category IDs, or authorization.
14. Document every endpoint with OpenAPI annotations.
15. Keep API response formats consistent.
16. Add indexes for SKU, barcode, name, active status, and category.
17. Do not introduce inventory mutation logic into the product service.
18. Ensure schema migrations work from a clean database.

---

# 15. Definition of Ready Before Coding

The developer should not begin implementation until these decisions are confirmed:

- [ ] Product and category table names are approved.
- [ ] Product monetary precision is approved.
- [ ] SKU and barcode normalization rules are approved.
- [ ] Category root-name uniqueness strategy is selected.
- [ ] Product `availableQuantity` integration is resolved.
- [ ] Authorization matrix is accepted.
- [ ] API response/error format is accepted.
- [ ] Migration strategy is selected.
- [ ] Pagination defaults and limits are defined.
- [ ] Deactivation versus deletion behavior is confirmed.
- [ ] Required tests are listed in the pull request checklist.

**Architectural recommendation:** implement EPIC-02 as an independently testable product/category module, but establish the shared exception, DTO, mapper, pagination, migration, and authorization conventions now. Every later epic—purchasing, inventory, sales, reporting, and audit—should reuse these conventions rather than create parallel implementations.

---

# 16. Phase 1 Architecture — EPIC-03 Supplier Management

## 16.1 Scope

EPIC-03 delivers:

1. A `Supplier` entity and versioned database schema.
2. Supplier create, update, read, search/list, and soft-deactivation operations.
3. Duplicate supplier detection where practical.
4. Supplier purchase-history retrieval when EPIC-04 purchase records exist.
5. Server-side authorization and consistent RFC 7807 error responses.

EPIC-03 must not implement purchase orders, goods receipts, inventory mutations, or reporting calculations. Supplier purchase history is a read-only projection owned by the purchasing domain and exposed through the supplier API.

## 16.2 Required Folder Structure

```text
backend/src/main/java/com/smartstock/backend/supplier/
├── controller/
│   └── SupplierController.java
├── dto/
│   ├── SupplierCreateRequest.java
│   ├── SupplierUpdateRequest.java
│   ├── SupplierResponse.java
│   ├── SupplierSearchCriteria.java
│   ├── SupplierPurchaseHistoryResponse.java
│   └── SupplierPurchaseSummaryResponse.java
├── entity/
│   └── Supplier.java
├── mapper/
│   └── SupplierMapper.java
├── repository/
│   └── SupplierRepository.java
└── service/
    ├── SupplierService.java
    └── SupplierServiceImpl.java
```

The purchase-history read boundary belongs to a purchasing-domain port when implemented:

```text
supplier/port/SupplierPurchaseHistoryReader.java
```

EPIC-03 must not make supplier services depend on purchase entity implementation classes.

## 16.3 Entity Structure

### Supplier

```java
@Entity
@Table(
    name = "suppliers",
    indexes = {
        @Index(name = "idx_suppliers_name", columnList = "name"),
        @Index(name = "idx_suppliers_email", columnList = "email"),
        @Index(name = "idx_suppliers_phone", columnList = "phone"),
        @Index(name = "idx_suppliers_active", columnList = "is_active")
    }
)
public class Supplier {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 180)
    private String name;

    @Column(name = "contact_person", length = 180)
    private String contactPerson;

    @Column(length = 255)
    private String email;

    @Column(length = 30)
    private String phone;

    @Column(columnDefinition = "TEXT")
    private String address;

    @Column(name = "is_active", nullable = false)
    private boolean active = true;

    @Version
    @Column(nullable = false)
    private Long version;

    @Column(name = "created_at", nullable = false, insertable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false, insertable = false, updatable = false)
    private Instant updatedAt;
}
```

Required fields and rules:

| Field | Database | Validation and behavior |
|---|---|---|
| `id` | `BIGINT`, identity | Read-only. |
| `name` | `VARCHAR(180)`, not null | Required, trim before validation/storage. Duplicate detection is practical by normalized name. |
| `contactPerson` | `VARCHAR(180)`, nullable | Optional. Trim where supplied. |
| `email` | `VARCHAR(255)`, nullable | Optional; valid RFC-style email syntax. Store trim/lowercase for matching. |
| `phone` | `VARCHAR(30)`, nullable | Optional; preserve display formatting. |
| `address` | `TEXT`, nullable | Optional. |
| `active` | `BOOLEAN`, not null | Starts `true`. Deactivation is soft; never hard delete. |
| `version` | `BIGINT`, not null | Optimistic-lock update protection. |
| `createdAt` | `TIMESTAMP`, not null | Server/database-managed. |
| `updatedAt` | `TIMESTAMP`, not null | Server/database-managed. |

Supplier entities must expose controlled methods such as `updateDetails(...)`, `deactivate()`, and `activate()` rather than unrestricted setters. Activation is not required by the backlog but is useful as the inverse deactivation operation if the repository UI needs the supplier to be restored. If not exposed, do not implement it initially.

### Database migration

Add a versioned migration (for example `V3__supplier_management.sql`) and do not use entity auto-DDL to create supplier tables:

```sql
CREATE TABLE suppliers (
    id BIGINT NOT NULL AUTO_INCREMENT,
    name VARCHAR(180) NOT NULL,
    contact_person VARCHAR(180),
    email VARCHAR(255),
    phone VARCHAR(30),
    address TEXT,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    version BIGINT NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id)
);

CREATE INDEX idx_suppliers_name ON suppliers (name);
CREATE INDEX idx_suppliers_email ON suppliers (email);
CREATE INDEX idx_suppliers_phone ON suppliers (phone);
CREATE INDEX idx_suppliers_active ON suppliers (is_active);
```

Required constraints and operational rules:

- `name` is mandatory.
- Database uniqueness is not guaranteed for names when differing only in whitespace/case. Store a separate normalized key for race-safe duplicate prevention.
- Recommended: add `normalized_name VARCHAR(180) NOT NULL` and a unique constraint on `normalized_name`.
- Email uniqueness is not required by the backlog. Do not impose a database unique constraint on email; duplicates by name and email may still be surfaced as a warning/business conflict.
- Add foreign-key supplier references to purchase orders in EPIC-04 using `supplier_id BIGINT NOT NULL REFERENCES suppliers(id)`. Supplier deletion must remain prohibited.
- Use `@Version` and the migration-defined optimistic lock strategy consistently with EPIC-02.

Example normalized-name approach:

```text
Supplier name: "  Acme  Supplies "
normalizedName: "acme supplies"
```

Normalize by trimming, collapsing internal whitespace, and applying lowercase matching. Keep the original display name and the normalized key in separate fields.

## 16.4 Repositories

### SupplierRepository

```java
public interface SupplierRepository
        extends JpaRepository<Supplier, Long>, JpaSpecificationExecutor<Supplier> {

    Optional<Supplier> findByNormalizedName(String normalizedName);

    boolean existsByNormalizedName(String normalizedName);

    boolean existsByNormalizedNameAndIdNot(String normalizedName, Long id);

    boolean existsByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCaseAndIdNot(String email, Long id);

    Optional<Supplier> findByIdAndActiveTrue(Long id);
}
```

Search must use Spring Data specifications or explicit JPQL. Do not fetch suppliers and filter in Java.

Recommended derived/explicit queries:

```text
findByNormalizedName
existsByNormalizedName
existsByNormalizedNameAndIdNot
existsByEmailIgnoreCase
existsByEmailIgnoreCaseAndIdNot
findByIdAndActiveTrue
```

Search criteria:

```text
search       String: name, contactPerson, email, or phone
active       Boolean: default true
page         int: default 0
size         int: default 20, maximum 100
sort         String: default name
```

Duplicate strategy:

1. Normalize `name` and reject an exact duplicate normalized name as `409 SUPPLIER_NAME_ALREADY_EXISTS`.
2. Optionally normalize email and reject a duplicate email only as a business warning or conflict; the backlog says duplicate prevention is practical, but email can be shared by separate supplier accounts.
3. Enforce `normalizedName` unique at the database layer for concurrency safety.
4. Map `DataIntegrityViolationException` to a consistent duplicate conflict response.

No supplier repository may bypass soft deactivation to return inactive suppliers by default; include inactive suppliers only when `active=false` or `active` is omitted if the API contract defines all-status search explicitly.

## 16.5 DTO Contracts

Use immutable Java records. No request or response DTO may expose JPA entities or lazy relationship state.

### SupplierCreateRequest

```java
public record SupplierCreateRequest(
    @NotBlank @Size(max = 180) String name,
    @Size(max = 180) String contactPerson,
    @Email @Size(max = 255) String email,
    @Size(max = 30) String phone,
    @Size(max = 10000) String address
) {
}
```

### SupplierUpdateRequest

```java
public record SupplierUpdateRequest(
    @NotBlank @Size(max = 180) String name,
    @Size(max = 180) String contactPerson,
    @Email @Size(max = 255) String email,
    @Size(max = 30) String phone,
    @Size(max = 10000) String address
) {
}
```

Do not include `id`, `active`, `version`, `createdAt`, or `updatedAt` in update requests. Optimistic concurrency can use an `If-Match` header later, but EPIC-03 does not require it. Keep `@Version` for persistence protection.

### SupplierResponse

```java
public record SupplierResponse(
    Long id,
    String name,
    String contactPerson,
    String email,
    String phone,
    String address,
    boolean active,
    Long version,
    Instant createdAt,
    Instant updatedAt
) {
}
```

### SupplierSearchCriteria

```java
public record SupplierSearchCriteria(
    String search,
    Boolean active,
    int page,
    int size,
    String sort
) {
}
```

### SupplierPurchaseSummaryResponse

The purchase feature will supply one summary row through a projection port:

```java
public record SupplierPurchaseSummaryResponse(
    Long purchaseId,
    String purchaseNumber,
    Instant orderDate,
    String status,
    BigDecimal totalAmount,
    BigDecimal outstandingAmount,
    Instant dueDate
) {
}
```

`outstandingAmount` is 0 when EPIC-04 defines no unpaid balance, or must be calculated by EPIC-04 rather than by the supplier service. EPIC-03 must not calculate financial totals in Java from line items.

### SupplierPurchaseHistoryResponse

```java
public record SupplierPurchaseHistoryResponse(
    Long supplierId,
    String supplierName,
    boolean supplierActive,
    long totalOrders,
    BigDecimal totalPurchased,
    BigDecimal totalOutstanding,
    List<SupplierPurchaseSummaryResponse> orders
) {
}
```

An exact paginated representation is required for history rather than an unbounded list. Prefer:

```text
PageResponse<SupplierPurchaseSummaryResponse>
```

The supplier detail response should not embed purchase history. The history belongs to the dedicated endpoint below.

## 16.6 Mapper

Create `SupplierMapper` as a `@Component`. It may perform entity-to-response mapping and request-to-entity mapping, but it must not read repositories or calculate purchase totals.

## 16.7 Service Contract

```java
public interface SupplierService {

    SupplierResponse create(SupplierCreateRequest request);

    SupplierResponse getById(Long id);

    PageResponse<SupplierResponse> search(SupplierSearchCriteria criteria);

    SupplierResponse update(Long id, SupplierUpdateRequest request);

    void deactivate(Long id);

    PageResponse<SupplierPurchaseSummaryResponse> getPurchaseHistory(
        Long supplierId,
        LocalDate from,
        LocalDate to,
        String status,
        int page,
        int size,
        String sort
    );
}
```

Implementation rules:

- `@Transactional` on create, update, and deactivate.
- `@Transactional(readOnly = true)` on reads and search.
- Normalize name and email in the service before duplicate checks.
- Reject duplicate normalized name with `DuplicateResourceException`.
- Reject missing suppliers with `ResourceNotFoundException`.
- Deactivation preserves all supplier purchase records and must not delete the supplier.
- Reject deactivation if a future transaction policy requires it, but do not implement an arbitrary hard-delete restriction.
- Historical purchase records must remain visible for inactive suppliers.
- Purchase-history methods verify that the supplier exists first, including inactive suppliers, then delegate to `SupplierPurchaseHistoryReader`.
- `SupplierPurchaseHistoryReader` returns purchasing-domain projections; supplier code must not join supplier and purchase tables directly.

## 16.8 REST API Contract

### Supplier operations

```text
POST   /api/suppliers
GET    /api/suppliers/{id}
GET    /api/suppliers
PUT    /api/suppliers/{id}
PATCH  /api/suppliers/{id}/deactivate
```

Optional status restoration endpoint:

```text
PATCH /api/suppliers/{id}/activate
```

The activate endpoint is not required by the backlog and should only be added if the UI requires restoration. The mandatory implementation is deactivation.

### Purchase history

```text
GET /api/suppliers/{id}/purchase-history
```

Supported query parameters:

```text
from=2026-01-01
  Optional ISO-8601 LocalDate lower inclusive bound.

  to=2026-12-31
  Optional ISO-860-1 LocalDate upper inclusive bound.

  status=DRAFT|SUBMITTED|PARTIAL|RECEIVED|CANCELLED
  Optional purchase status. Accepted values must match EPIC-04 exactly.

  page=0
  size=20
  sort=orderDate,desc
```

The backlog defines `outstanding orders`, but EPIC-04 status names are the authoritative values. EPIC-03 must not invent enum values independently. Implement the status filter as a value-validated enum shared with the purchasing module or a purchasing projection contract.

### Search

```text
GET /api/suppliers?search=acme&active=true&page=0&size=20&sort=name
```

- `active=true` is the default.
- `active=false` returns inactive suppliers.
- To list both active and inactive suppliers, expose `active` as optional/omittable rather than silently using `false` as “all”; define a clear contract.
- Recommended default behavior: omitted `active=true`; explicit `active=false` means inactive only; support `active` with no value? No. Add `GET /api/suppliers?all=true` only if product requirements need mixed-status output. Otherwise keep omitted and explicit statuses unambiguous.

### HTTP semantics

| Operation | Success response |
|---|---:|
| Create | `201 Created` + `SupplierResponse` + `Location: /api/suppliers/{id}` |
| Read | `200 OK` + `SupplierResponse` |
| Search/list | `200 OK` + `PageResponse<SupplierResponse>` |
| Update | `200 OK` + `SupplierResponse` |
| Deactivate | `204 No Content` |
| Purchase history | `200 OK` + `PageResponse<SupplierPurchaseSummaryResponse>` |

Standard failures:

| Failure | Status/code |
|---|---|
| Invalid request or malformed date/status | `400 VALIDATION_FAILED` |
| Missing supplier | `404 RESOURCE_NOT_FOUND` |
| Duplicate normalized name/email conflict | `409 SUPPLIER_NAME_ALREADY_EXISTS` or `409 SUPPLIER_EMAIL_ALREADY_EXISTS` |
| Authentication missing | `401 AUTHENTICATION_REQUIRED` |
| Insufficient role | `403 ACCESS_DENIED` |
| Database constraint conflict | `409 DATABASE_CONSTRAINT_VIOLATION` |

Supplier create/update should use `SupplierCreateRequest`/`SupplierUpdateRequest` Bean Validation. Email should be nullable: `@Email` must allow null/blank when the field is optional, and the service should convert blank values to `null`.

## 16.9 Authorization Matrix

Use `@PreAuthorize` on controller or service methods:

| Operation | Roles |
|---|---|
| Supplier lookup/list/history | `ADMIN`, `MANAGER`, `INVENTORY_STAFF` |
| Supplier create/update | `ADMIN`, `MANAGER`, `INVENTORY_STAFF` |
| Supplier deactivate/activate | `ADMIN`, `MANAGER` |

Sales staff do not maintain or purchase from suppliers under the EPIC-03 and role matrix. Keep authorization server-side and do not return suppliers to sales staff unless a separate read requirement is approved.

## 16.10 Purchase History Dependency and Ordering

EPIC-03 can be implemented in two slices:

1. **Supplier master data slice**: entity, migration, repository, DTOs, mapper, service, controller, validation, authorization, and tests.
2. **Purchase history slice**: requires EPIC-04 purchase order entity and repository/projection to exist.

Do not create a `PurchaseOrder` placeholder solely for EPIC-03. Until EPIC-04 exists, implement the history endpoint behind a clearly named port with a zero-order adapter or return `501 Not Implemented`. `501` is preferable to fabricated purchase data and must not be treated as success. Do not permanently leave the endpoint enabled with empty data.

EPIC-04 must establish:

- Purchase order/supplier relationship: `ManyToOne Supplier` or a non-ORM supplier ID at the persistence boundary.
- Unique purchase order number.
- Stable purchase status enum.
- Persisted order date and total amount.
- A purchase projection/query that calculates or exposes `totalAmount`, status, and outstanding balance.
- Referential integrity to suppliers.
- Historical visibility for inactive suppliers.

The preferred read flow is:

```text
SupplierController
  -> SupplierService
  -> SupplierPurchaseHistoryReader (supplier port)
  -> purchasing implementation/repository projection
  -> PageResponse<SupplierPurchaseSummaryResponse>
```

## 16.11 Testing Requirements

### SupplierServiceTest

Cover:

- Successful supplier creation.
- Supplier name required and whitespace rejected.
- Valid optional email accepted.
- Blank email normalized to `null`.
- Invalid email rejected.
- Duplicate normalized name rejected.
- Duplicate email behavior according to the approved policy.
- Update successful.
- Update to duplicate name rejected.
- Missing supplier on read/update/deactivate rejected.
- Deactivation is preserved and not deleted.
- Active supplier search only.
- Inactive supplier remains visible by explicit status filter.
- Purchase history for inactive supplier remains accessible.

### SupplierControllerTest

Use `@WebMvcTest` to verify:

- `201`, `200`, `204`, `400`, `404`, `409`, `401`, and `403` behavior.
- Location header for creation.
- Request validation and nullable email handling.
- JSON fields; no JPA entities or passwords.
- Pagination and date/status query validation.
- Method-level authorization.

### SupplierRepositoryTest

Use MySQL-compatible integration tests to verify:

- Unique normalized name constraint.
- Case-insensitive/normalized duplicate detection.
- Pagination and database-side search.
- Active/inactive filtering.
- Optimistic lock protection.
- Soft deactivation.
- Supplier remains referenced by historical purchase records when implemented.

## 16.12 Definition of Ready for EPIC-03

Before coding EPIC-03:

- [ ] Supplier normalized-name and display-name strategy is approved.
- [ ] Duplicate email behavior is approved (warn or reject).
- [ ] Default active-status search behavior is approved.
- [ ] Activation endpoint is included or explicitly excluded.
- [ ] EPIC-04 purchase status names and outstanding balance definition are agreed.
- [ ] Purchase history endpoint pagination and sort fields are approved.
- [ ] Migration mechanism and supplier table constraints is approved.
- [ ] Authorization matrix is approved.
- [ ] Soft deactivation, not hard deletion, is confirmed.
- [ ] Contract tests are listed for supplier history and inactive suppliers.

---

# 17. Phase 2 Architecture — EPIC-04 Purchasing and Goods Receiving

## 17.1 Scope

EPIC-04 delivers:

1. Purchase order and purchase order item entities.
2. Goods receipt and goods receipt item entities.
3. Draft creation and editing, submission, cancellation, and goods receipt workflows.
4. Backend-calculated purchase totals.
5. Partial receipt quantity tracking and automatic order status calculation.
6. Atomic inventory updates and stock movement creation in the receiving transaction.
7. Paginated purchasing history filtered by supplier, status, and order date.
8. Cross-module supplier purchase-history integration.
9. Authorization and backend unit, web, repository, and transaction tests.

EPIC-04 must remain bounded by existing conventions:

- Feature-oriented layered architecture.
- Controllers never access repositories or contain business rules.
- DTOs are the only request/response models crossing the HTTP boundary.
- JPA entities are not returned directly.
- Write operations use `@Transactional` or an explicitly scoped transaction boundary.
- Read operations use `@Transactional(readOnly = true)`.
- The purchasing module owns purchase and receipt documents.
- The inventory module owns balances and stock movements.
- MySQL constraints and optimistic locking protect concurrent writes.

## 17.2 Required Package Structure

```text
backend/src/main/java/com/smartstock/backend/
├── purchasing/
│   ├── controller/
│   │   └── PurchaseController.java
│   ├── dto/
│   │   ├── PurchaseCreateRequest.java
│   │   ├── PurchaseUpdateRequest.java
│   │   ├── PurchaseSubmitRequest.java
│   │   ├── PurchaseCancelRequest.java
│   │   ├── PurchaseResponse.java
│   │   ├── PurchaseItemRequest.java
│   │   ├── PurchaseItemResponse.java
│   │   ├── GoodsReceiptCreateRequest.java
│   │   ├── GoodsReceiptItemRequest.java
│   │   ├── GoodsReceiptResponse.java
│   │   ├── GoodsReceiptItemResponse.java
│   │   ├── PurchaseSearchCriteria.java
│   │   └── PurchaseStatus.java
│   ├── entity/
│   │   ├── PurchaseOrder.java
│   │   ├── PurchaseOrderItem.java
│   │   ├── GoodsReceipt.java
│   │   └── GoodsReceiptItem.java
│   ├── mapper/
│   │   └── PurchaseMapper.java
│   ├── repository/
│   │   ├── PurchaseOrderRepository.java
│   │   ├── PurchaseOrderItemRepository.java
│   │   ├── GoodsReceiptRepository.java
│   │   └── GoodsReceiptItemRepository.java
│   ├── port/
│   │   ├── InventoryReceivingPort.java
│   │   └── InventoryReceivingResult.java
│   └── service/
│       ├── PurchaseService.java
│       └── PurchaseServiceImpl.java
└── inventory/
    └── port/adapter implementation for InventoryReceivingPort
```

The inventory implementation should not become a dependency on purchasing entities. It receives product IDs and quantities and returns only persisted inventory results or throws a transactional business exception.

## 17.3 Domain Model

### PurchaseOrder

Required fields:

```text
id
purchaseNumber
supplier            // ManyToOne Supplier, FK protected; inactive suppliers remain readable
orderDate
status              // DRAFT, SUBMITTED, PARTIALLY_RECEIVED, RECEIVED, CANCELLED
expectedDeliveryDate // optional
notes               // optional
items               // one-to-many PurchaseOrderItem
receipts            // one-to-many GoodsReceipt
subTotal            // BigDecimal, computed and persisted
totalAmount         // BigDecimal, computed and persisted
version
createdAt
updatedAt
```

Rules:

- `purchaseNumber` is required, normalized by the service, and unique.
- The order number can be generated by the backend or supplied if a future UI requires it; uniqueness is enforced by a database constraint.
- `orderDate` is the persisted business date. Use `Instant` or `LocalDate` consistently; the supplier projection currently exposes `Instant` and should not be changed without a contract decision.
- `subTotal` is the sum of `quantity × unitCost` for every ordered item.
- `totalAmount` initially equals `subTotal`. EPIC-04 does not invent taxes, discounts, freight, or payment terms. If those fields are later approved, persist and calculate them explicitly rather than deriving undocumented values.
- Totals are calculated by purchasing services and set in the entity; mapper classes calculate no totals.
- DRAFT orders may be updated or cancelled.
- SUBMITTED orders may be received or cancelled.
- CANCELLED and RECEIVED orders are terminal.
- PARTIALLY_RECEIVED may receive additional goods but cannot return to a non-receiving state or be cancelled.

### PurchaseOrderItem

Required fields:

```text
id
purchaseOrder
product
quantity
unitCost
lineTotal
receivedQuantity
version
createdAt
updatedAt
```

Rules:

- `quantity` is greater than zero.
- `unitCost` is zero or positive.
- `lineTotal = quantity × unitCost` using a project-wide decimal scale and `HALF_UP` rounding; recommended scale is `2`, unambiguous in the database and request/response contracts.
- `receivedQuantity` starts at zero and is never greater than `quantity`.
- Product references must resolve to an active product. Inactive products should not be added to a new order or updated into an existing draft.
- Unique `(purchaseOrderId, productId)` prevents duplicate lines for the same order.
- Quantity and unit cost must be immutable after SUBMITTED. Editing after submission is rejected.

### GoodsReceipt

Required fields:

```text
id
receiptNumber
purchaseOrder
receivedAt
receivedBy // User or stable user ID, entity decision follows existing auth conventions
notes
items
createdAt
updatedAt
```

Rules:

- `receiptNumber` is required and unique.
- A receipt belongs to exactly one submitted or partially received purchase order.
- A receipt is an append-only document. Do not expose update or delete endpoints.
- Receipt creation requires at least one receipt item.
- `receivedAt` is supplied or defaults to the server UTC time; it must not be blindly trusted for audit boundaries.
- `receivedBy` is derived from the authenticated principal where possible, not a caller-supplied identity.

### GoodsReceiptItem

Required fields:

```text
id
goodsReceipt
purchaseOrderItem
product
receivedQuantity
createdAt
```

Rules:

- `receivedQuantity` is greater than zero.
- The item must belong to an item in the receiving purchase order.
- It must not exceed `ordered quantity - already received quantity`.
- Unique receipt-processing keys prevent duplicate processing.

## 17.4 Idempotency and Duplicate Receipt Processing

A goods receipt request must accept an optional server-validated idempotency key through `Idempotency-Key`.

For cross-service-safe duplicate prevention:

```text
idempotencyKey // stored, unique
```

Rules:

- The key is unique per receipt request and must be a UUID or bounded opaque token (recommended 36–128 characters).
- Reusing the same key for an identical receipt returns the original `GoodsReceiptResponse`.
- Reusing a key for a different payload is rejected with `409 DUPLICATE_RESOURCE` or a purchasing-specific business conflict.
- If no key is supplied, a receipt is still protectable inside one database transaction, but clients should provide it for retries.
- Repeat processing must not increment stock or insert a second receipt.
- The database unique constraint on `idempotencyKey` is authoritative; optimistic/concurrency checks complement it.

If retry safety is configured without HTTP headers, `GoodsReceiptCreateRequest` may include `idempotencyKey`, but the preferred contract is the `Idempotency-Key` header. Do not accept conflicting key locations.

## 17.5 State Machine

The authoritative enum is:

```text
DRAFT
SUBMITTED
PARTIALLY_RECEIVED
RECEIVED
CANCELLED
```

Authoritative transitions:

```text
DRAFT → SUBMITTED
SUBMITTED → PARTIALLY_RECEIVED
SUBMITTED → RECEIVED
PARTIALLY_RECEIVED → RECEIVED
DRAFT → CANCELLED
SUBMITTED → CANCELLED
```

Transition rules:

- DRAFT to SUBMITTED requires at least one item and a valid active supplier.
- Submit does not reserve stock and does not change inventory balances.
- SUBMITTED with no receipts remains `SUBMITTED`.
- The first receipt that is less than the total outstanding ordered quantity changes `SUBMITTED → PARTIALLY_RECEIVED`.
- Further partial receipts remain `PARTIALLY_RECEIVED` until every line reaches `receivedQuantity == quantity`.
- The final receipt changes `PARTIALLY_RECEIVED` or `SUBMITTED` to `RECEIVED`.
- DRAFT/SUBMITTED to CANCELLED is allowed; PARTIALLY_RECEIVED and RECEIVED are terminal for cancellation.
- Direct `CANCELLED → ...` and all omitted transitions are rejected with `409 PURCHASE_STATUS_TRANSITION_NOT_ALLOWED`.
- Invalid transitions must not partially update receipts, received quantities, balances, or movements.

For supplier purchase-history projection, status values must be the exact EPIC-04 names. The existing supplier design text containing `PARTIAL` is corrected to `PARTIALLY_RECEIVED`.

## 17.6 Transactional Receiving Boundary with EPIC-05

Receiving is one database transaction. The authoritative implementation pattern is:

```text
PurchaseServiceImpl.receiveGoods(orderId, receiptRequest)
  @Transactional
  1. load purchase order and items with pessimistic or optimistic locking
  2. validate state and supplier/product/quantity rules
  3. insert GoodsReceipt + GoodsReceiptItem records
  4. call InventoryReceivingPort.applyPurchaseReceipt(...)
  5. update received quantities
  6. calculate and apply the new purchase status
  7. save the purchase aggregate
```

`InventoryReceivingPort` contract:

```java
public interface InventoryReceivingPort {

    InventoryReceivingResult applyPurchaseReceipt(
        Long purchaseOrderId,
        Long goodsReceiptId,
        List<PurchaseReceiptLine> lines
    );
}

public record PurchaseReceiptLine(
    Long productId,
    BigDecimal quantity,
    String reference
) {}

public record InventoryReceivingResult(
    Map<Long, BigDecimal> resultingOnHand
) {}
```

Inventory port requirements:

- Inventory owns product balance entities or balance rows and stock movements for EPIC-05.
- Purchasing creates no `StockMovement` entity directly.
- The receiving adapter creates one stock movement for each received product, outside a separate committed transaction.
- Movement reason/reference must identify purchase receipt and purchase order.
- The movement quantity is positive for goods received.
- The adapter uses the same Spring transaction because the purchase service owns `@Transactional` and calls the adapter synchronously.
- The adapter must lock inventory balances to prevent lost updates.
- Any inventory exception, receipt validation failure, or constraint violation rolls back the receipt, received quantities, status, balance, and movements together.
- On successful receipt, commit is atomic at the database transaction boundary.
- Draft and submitted orders never call the inventory port.
- Cancelling an order never calls the inventory port.

EPIC-05 may implement this via a service/component adapter. EPIC-05 must expose a read or adjustment API but must not bypass the purchasing-owned receiving transaction for stock mutation.

## 17.7 Repositories

```java
public interface PurchaseOrderRepository
        extends JpaRepository<PurchaseOrder, Long>,
                JpaSpecificationExecutor<PurchaseOrder> {

    Optional<PurchaseOrder> findByPurchaseNumberIgnoreCase(String purchaseNumber);

    boolean existsByPurchaseNumberIgnoreCase(String purchaseNumber);

    @EntityGraph(attributePaths = {"supplier", "items", "items.product"})
    Optional<PurchaseOrder> findWithDetailsById(Long id);
}

public interface PurchaseOrderItemRepository
        extends JpaRepository<PurchaseOrderItem, Long> {
}

public interface GoodsReceiptRepository
        extends JpaRepository<GoodsReceipt, Long> {

    Optional<GoodsReceipt> findByReceiptNumberIgnoreCase(String receiptNumber);

    Optional<GoodsReceipt> findByIdempotencyKey(String idempotencyKey);
}

public interface GoodsReceiptItemRepository
        extends JpaRepository<GoodsReceiptItem, Long> {
}
```

Repository rules:

- Purchase history filtering belongs in `PurchaseOrderRepository` specifications or one explicit JPQL query.
- Supplier projection data must not expose JPA entities or reading supplier purchase history as a supplier-to-purchase join embedded in the supplier implementation.
- EPIC-04 implements `SupplierPurchaseHistoryReader` and replaces `UnimplementedSupplierPurchaseHistoryReader`.
- The implementation returns `PageResponse<SupplierPurchaseSummaryResponse>` and must verify supplier existence in `SupplierService` first.
- `outstandingAmount` is the purchasing balance remaining to be paid only if finance/payment fields exist. With EPIC-04 alone, do not fabricate an accounts-payable balance. The preferred initial definition is `totalAmount - receivedValueAmount`; however, the supplier summary DTO currently exposes `outstandingAmount`, so product must approve whether it means financial payable or outstanding received goods. EPIC-04 should not mislabel one as the other.

## 17.8 DTO Contracts

### PurchaseCreateRequest

```json
{
  "supplierId": 12,
  "orderDate": "2026-11-21",
  "expectedDeliveryDate": "2026-12-05",
  "notes": "Monthly restock",
  "items": [
    { "productId": 101, "quantity": 20, "unitCost": 12.50 }
  ]
}
```

Validation:

- `supplierId` required and active.
- `orderDate` required and not in the future? No explicit backlog rule prohibits future order dates. Do not invent this restriction.
- `items` required, non-empty.
- Product IDs required and active.
- Quantity greater than zero.
- Unit cost greater than or equal to zero.
- Decimal values must be finite and scale-safe under Bean Validation/custom validation.
- Notes maximum 2000 characters.

### PurchaseUpdateRequest

Same editable fields as create. Update is allowed only for DRAFT. No state is client-supplied. Supplier and line changes are treated atomically.

### PurchaseResponse

```json
{
  "id": 44,
  "purchaseNumber": "PO-2026-000044",
  "supplierId": 12,
  "supplierName": "Acme Trading",
  "orderDate": "2026-11-21",
  "expectedDeliveryDate": "2026-12-05",
  "status": "PARTIALLY_RECEIVED",
  "notes": "Monthly restock",
  "subTotal": 250.00,
  "totalAmount": 250.00,
  "items": [
    {
      "id": 501,
      "productId": 101,
      "productName": "Hammer",
      "quantity": 20,
      "receivedQuantity": 8,
      "unitCost": 12.50,
      "lineTotal": 250.00
    }
  ],
  "createdAt": "2026-11-21T18:00:00Z",
  "updatedAt": "2026-11-21T18:00:00Z"
}
```

### GoodsReceiptCreateRequest

```json
{
  "receivedAt": "2026-11-21T18:30:00Z",
  "notes": "Dock 2",
  "items": [
    { "purchaseOrderItemId": 501, "receivedQuantity": 8 }
  ]
}
```

Header `Idempotency-Key` is preferred. For the DTO fallback, if present it must match the header and is otherwise rejected.

### GoodsReceiptResponse

```json
{
  "id": 900,
  "receiptNumber": "GR-2026-000900",
  "purchaseOrderId": 44,
  "purchaseOrderNumber": "PO-2026-000044",
  "receivedAt": "2026-11-21T18:30:00Z",
  "receivedBy": "inventory-user",
  "statusAfterReceipt": "PARTIALLY_RECEIVED",
  "notes": "Dock 2",
  "items": [
    {
      "id": 1501,
      "purchaseOrderItemId": 501,
      "productId": 101,
      "productName": "Hammer",
      "receivedQuantity": 8
    }
  ]
}
```

DTO design rules:

- Java `record` types or existing project conventions may be used; do not expose entities.
- Use `BigDecimal` for prices and quantities where supported.
- Quantity precision and scale must be defined in migration and DTO validation.
- Purchase status in a response is an exact enum string.
- Use `PageResponse<T>` for all purchase history/search operations.

## 17.9 REST API Contract

```text
POST   /api/purchases
GET    /api/purchases
GET    /api/purchases/{id}
PUT    /api/purchases/{id}
PATCH  /api/purchases/{id}/submit
PATCH  /api/purchases/{id}/cancel
POST   /api/purchases/{id}/receipts
GET    /api/purchases/{id}/receipts
GET    /api/purchases/{id}/receipts/{receiptId}
```

No PUT/DELETE endpoint for goods receipts.

Query parameters:

```text
GET /api/purchases?supplierId=12&status=PARTIALLY_RECEIVED&from=2026-11-01&to=2026-11-30&page=0&size=20&sort=orderDate,desc
```

Rules:

- `supplierId` optional.
- `status` optional and must be one of the exact five values.
- `from` and `to` are inclusive ISO-8601 dates.
- Reject `from > to` with `400 VALIDATION_FAILED`.
- `page` and `size` use existing pagination defaults and upper bounds.
- Sort fields are allowlisted: `orderDate`, `purchaseNumber`, `status`, `totalAmount`, `updatedAt`.
- Unknown sort fields are rejected rather than interpreted by JPA.

HTTP semantics:

| Operation | Success |
|---|---|
| Create purchase | `201 Created` + `PurchaseResponse` + `Location: /api/purchases/{id}` |
| Read purchase | `200 OK` + `PurchaseResponse` |
| Search/list | `200 OK` + `PageResponse<PurchaseResponse>` |
| Update draft | `200 OK` + `PurchaseResponse` |
| Submit/cancel | `200 OK` + `PurchaseResponse` |
| Create receipt | `201 Created` + `GoodsReceiptResponse` + `Location: /api/purchases/{id}/receipts/{receiptId}` |
| Repeated identical receipt request | `200 OK` + original `GoodsReceiptResponse` |
| Read receipt/list | `200 OK` + `GoodsReceiptResponse` or page/list response |

Standard failures:

| Failure | Status/code |
|---|---|
| Missing supplier/product/order/item/receipt | `404 RESOURCE_NOT_FOUND` |
| Invalid quantity/cost/status/filter/date | `400 VALIDATION_FAILED` |
| Duplicate purchase number/receipt number/idempotency key | `409 DUPLICATE_RESOURCE` |
| Invalid state transition or cancellation/receipt rules | `409 BUSINESS_RULE_VIOLATION` with purchasing-specific message/code |
| Receipt exceeds remaining quantity | `409 PURCHASE_RECEIPT_QUANTITY_EXCEEDED` |
| Receiving inactive supplier/product or submitted-item mutation | `409 BUSINESS_RULE_VIOLATION` |
| Inventory mutation conflict or negative inventory | `409 INVENTORY_CONFLICT` |
| Authentication missing | `401 AUTHENTICATION_REQUIRED` |
| Insufficient role | `403 ACCESS_DENIED` |
| Database constraint conflict | `409 DATABASE_CONSTRAINT_VIOLATION` |

Add purchasing-specific error codes only through `ErrorCode`/`GlobalExceptionHandler` if they carry stable API semantics. Do not create controller-specific ad hoc JSON bodies.

## 17.10 Authorization Matrix

Use server-side `@PreAuthorize` on controller or service methods.

| Operation | Roles |
|---|---|
| Create/update/submit/cancel purchase | `ADMIN`, `MANAGER` |
| Read/list/search purchase and receipt history | `ADMIN`, `MANAGER`, `INVENTORY_STAFF` |
| Create goods receipt | `ADMIN`, `INVENTORY_STAFF` |
| Receive goods as inventory staff | `INVENTORY_STAFF` |
| Read supplier purchase history | `ADMIN`, `MANAGER`, `INVENTORY_STAFF` |

Notes:

- SALES_STAFF cannot create, submit, cancel, or receive purchases.
- The authenticated principal, not request input, determines `receivedBy`.
- Authorization failure is never returned as `404` to conceal resources; missing versus forbidden remains consistent with existing endpoint behavior.

## 17.11 Service Contract

```java
public interface PurchaseService {

    PurchaseResponse create(PurchaseCreateRequest request);

    PurchaseResponse getById(Long id);

    PageResponse<PurchaseResponse> search(PurchaseSearchCriteria criteria);

    PurchaseResponse update(Long id, PurchaseUpdateRequest request);

    PurchaseResponse submit(Long id);

    PurchaseResponse cancel(Long id);

    GoodsReceiptResponse receiveGoods(
        Long purchaseOrderId,
        GoodsReceiptCreateRequest request,
        String idempotencyKey
    );

    PageResponse<GoodsReceiptResponse> getReceipts(Long purchaseOrderId, int page, int size);

    GoodsReceiptResponse getReceiptById(Long purchaseOrderId, Long receiptId);
}

public interface SupplierPurchaseHistoryReader {
    PageResponse<SupplierPurchaseSummaryResponse> getHistory(
        Long supplierId,
        LocalDate from,
        LocalDate to,
        String status,
        int page,
        int size,
        String sort
    );
}
```

Implementation rules:

- `@Transactional` on create, update, submit, cancel, and receive.
- `@Transactional(readOnly = true)` on reads/search/history.
- Resolve suppliers and products in the service, never in controllers.
- Reject inactive suppliers/products unless a future approved rule explicitly allows historical documents to reference them.
- Recalculate line totals and order totals from persisted item quantities and costs; never trust DTO totals.
- Remove and re-create DRAFT lines during full update only; version/unique constraints protect concurrency.
- Generate purchase and receipt numbers in the service through a collision-safe mechanism.
- Lock purchase order and inventory balance records while receiving.
- Call inventory port once per receipt transaction, with one aggregate list of product quantities.
- Add the receiving inventory call in EPIC-04 only behind the EPIC-05 implementation; purchasing must compile against the port even if EPIC-05 is introduced afterward.

## 17.12 Purchase History and Outstanding Balance

EPIC-04 must replace `UnimplementedSupplierPurchaseHistoryReader` with a purchasing implementation.

The supplier history summary should expose:

- purchase ID
- purchase number
- order date
- status
- total amount
- outstanding amount
- due date

Define amounts before implementation:

- `totalAmount`: purchase order total.
- `outstandingAmount`: approved product meaning. EPIC-04 has no payment or accounts payable requirement, so the safest approved definition is not a financial balance unless explicit invoice/payment data exists.
- Recommended implementation if goods receipt is the only outstanding concept: calculate value outstanding by `Σ(ordered line lineTotal × remaining quantity / ordered quantity)` only when a unit-cost-based weighted quantity rule is adopted. This is line-level and may require rounding.
- Do not expose false payment status. If no purchase payment model exists, set `outstandingAmount = totalAmount` for statuses `SUBMITTED`, `PARTIALLY_RECEIVED`, and `RECEIVED`? This would falsely imply unpaid. Therefore, store or expose no financial payable meaning. The approved backlog wording is the source of truth: product must decide if `outstandingAmount` means payable, goods not received, or another domain value.

Implementation requirement: do not invent this field without an approved policy. Return a database-backed nullable/explicit contract only after EPIC-04/EPIC-05 and supplier requirements align.

## 17.13 Database Migration

Add a dedicated migration, for example `V4__purchasing_receiving_schema.sql` depending on the repository’s migration numbering.

Minimum constraints:

```text
purchase_orders.purchase_number UNIQUE
purchase_order_items UNIQUE(purchase_order_id, product_id)
goods_receipts.receipt_number UNIQUE
goods_receipts.idempotency_key UNIQUE
purchase_order_items.quantity > 0
purchase_order_items.unit_cost >= 0
purchase_order_items.received_quantity >= 0
purchase_order_items.received_quantity <= quantity
goods_receipt_items.received_quantity > 0
```

Indexes:

```text
purchase_orders(supplier_id, order_date)
purchase_orders(status, order_date)
purchase_orders(purchase_number)
purchase_order_items(purchase_order_id)
goods_receipts(purchase_order_id, received_at)
goods_receipts(idempotency_key)
goods_receipt_items(purchase_order_item_id)
```

Foreign-key behavior:

- Purchase order supplier FK is required for referential integrity.
- Product/order-item FKs are required.
- Deleting suppliers or products is not allowed; existing soft-deactivation patterns protect historical documents.
- Goods receipts and items are append-only; physical deletion is not exposed and migrations should not have application-level cascade delete.

## 17.14 Testing Requirements

### PurchaseServiceTest

Cover:

- Successful DRAFT creation with valid supplier/items.
- Unique purchase number generation and collision handling.
- Missing/duplicate/inactive supplier handling.
- Missing/duplicate/inactive product handling.
- Negative unit cost and zero/non-positive quantity rejection.
- Backend-calculated totals and line totals.
- No inventory mutation for DRAFT creation.
- Successful DRAFT update and `SUBMITTED` update rejection.
- Submit from DRAFT to SUBMITTED.
- Submit without items rejection.
- Invalid state transition rejection.
- DRAFT/SUBMITTED cancellation to CANCELLED.
- Cancel rejection after PARTIALLY_RECEIVED or RECEIVED.
- Partial receipt changes SUBMITTED to PARTIALLY_RECEIVED.
- Final receipt changes PARTIALLY_RECEIVED or SUBMITTED to RECEIVED.
- Receipt quantity cannot exceed remaining quantity.
- Mixed product receipt list updates only matching order items.
- Goods receipt and inventory mutation execute in one transaction.
- Receiving exception rolls back receipt, status, received quantities, balances, and movements.
- Duplicate idempotency key returns the original receipt without mutation.
- Conflicting reuse of an idempotency key is rejected.
- Supplier purchase history maps exact statuses and pagination.

### PurchaseControllerTest

Use `@WebMvcTest` with method-level authorization:

- `201`, `200`, `204`, `400`, `404`, `409`, `401`, and `403` behavior.
- Create/update/submit/cancel/receive Location headers and status codes.
- Request Bean Validation for quantities, costs, IDs, and date ranges.
- JSON fields contain no JPA entities or password/user internals.
- Status and sort query validation.
- `Idempotency-Key` validation and duplicate-key conflict behavior.
- Manager cannot receive goods if policy requires inventory staff only.
- Inventory staff can receive goods but cannot create/submitt/cancel purchase orders.
- ADMIN can perform purchasing operations.

### PurchaseRepositoryTest

Use MySQL-compatible integration tests:

- Unique purchase number and receipt/idempotency constraints.
- Unique purchase-order line constraints.
- Filtering by supplier, status, and date range.
- Pagination and allowlisted sorting.
- Loading purchase details without JPA entity leakage.
- Optimistic lock failure under concurrent update/receipt attempts.
- Pessimistic/concurrency locking for concurrent receipts.
- Receipt over-order quantity protection at database/application boundaries.
- Inactive supplier remains visible in purchase history.

### GoodsReceivingTransactionTest

Add a targeted integration test that covers the EPIC-04/EPIC-05 boundary:

- Successful receipt commits purchase, receipt, item, stock balance, and stock movement together.
- Inventory port failure rolls back all purchasing and inventory changes.
- Duplicate idempotency key does not create movement or change balances twice.
- Concurrent receipt requests cannot over-receive or produce two stock mutations.
- The receipt is immutable after persistence.

### Supplier History Contract Test

Verify:

- `SupplierService.getPurchaseHistory` delegates to the purchasing implementation after supplier existence is validated.
- Inactive suppliers remain available in history.
- Status filter accepts only EPIC-04 statuses.
- Pagination and sort behavior match `PageResponse` conventions.
- No direct supplier-layer JPA join or entity return occurs.

## 17.15 Definition of Ready for EPIC-04

Before coding EPIC-04:

- [ ] The purchase number format and collision strategy are approved.
- [ ] The goods receipt number format and collision strategy are approved.
- [ ] Decimal quantity/price scale and rounding policy are approved.
- [ ] `PARTIALLY_RECEIVED` is the only partial status used across all modules.
- [ ] `outstandingAmount` semantics are approved or the supplier projection field is explicitly revised/deferred.
- [ ] Partial receipt is append-only and goods receipts are never deleted/edited.
- [ ] Retry-key placement (`Idempotency-Key` header) is approved.
- [ ] The EPIC-05 inventory port contract and transaction propagation are approved.
- [ ] Authorization distinguishes purchase maintenance from goods receiving roles.
- [ ] A MySQL migration mechanism and migration numbering are approved.
- [ ] Concurrent receipt behavior uses optimistic/pessimistic locking without over-receipt.
- [ ] Contract tests include supplier purchase history and inactive suppliers.

---

# 18. Phase 3 Architecture — EPIC-05 Inventory Management

## 18.1 Scope and Boundaries

EPIC-05 delivers:

1. Authoritative per-product inventory balances.
2. Immutable, append-only stock movements with the five backlog movement types.
3. Paginated balance and movement reads, including low-stock and out-of-stock filters.
4. Authorized manual stock-in and stock-out adjustments with a required reason.
5. Transactional stock updates with row locking and no negative available stock.
6. Completion of the existing `ProductStockReader` and `InventoryReceivingPort` integrations.
7. Service, controller, repository, authorization, and transaction tests.

The inventory module owns `inventory_balances` and `stock_movements`. Purchasing owns goods receipts and calls the existing `InventoryReceivingPort`; it must not write inventory entities itself. EPIC-05 does not implement sales or sale-return workflows. `SALE` and `SALE_RETURN` are supported ledger types for EPIC-07/08 to use through a transactional inventory application boundary.

Preserve the existing feature-oriented layered design, DTO-only HTTP boundary, `@Transactional` write operations, `@Transactional(readOnly = true)` reads, common `ErrorResponse` handling, and `PageResponse<T>` pagination.

## 18.2 Package Structure

Add the following under `backend/src/main/java/com/smartstock/backend/inventory/`; retain the existing `entity`, `adapter`, and `repository` classes:

```text
inventory/
├── adapter/
│   ├── InventoryProductStockReader.java
│   └── PurchaseReceiptInventoryAdapter.java
├── controller/
│   └── InventoryController.java
├── dto/
│   ├── InventoryBalanceResponse.java
│   ├── InventorySearchCriteria.java
│   ├── StockAdjustmentRequest.java
│   ├── StockAdjustmentDirection.java
│   ├── StockMovementResponse.java
│   └── StockMovementSearchCriteria.java
├── entity/
│   ├── InventoryBalance.java
│   ├── StockMovement.java
│   └── StockMovementType.java
├── mapper/
│   └── InventoryMapper.java
├── repository/
│   ├── InventoryBalanceRepository.java
│   ├── StockMovementProjection.java
│   └── StockMovementRepository.java
└── service/
    ├── InventoryService.java
    └── InventoryServiceImpl.java
```

`InventoryProductStockReader` and `PurchaseReceiptInventoryAdapter` already exist and are the integration points, not duplicate implementations to replace.

## 18.3 Entities and Database Tables

Use the existing tables and entity names. Quantities remain `BigDecimal` / `DECIMAL(19,4)`, matching the current schema. Reject values with more than four fractional digits rather than silently rounding stock.

### `InventoryBalance` / `inventory_balances`

One row per product, created lazily on the first stock mutation. A missing row represents zero stock in all read paths.

| Column | Type | Constraints / meaning |
|---|---|---|
| `id` | `BIGINT` | Primary key, auto-increment |
| `product_id` | `BIGINT` | Required FK to `products.id`, unique; no cascade delete |
| `quantity_on_hand` | `DECIMAL(19,4)` | Required, default `0.0000`, must be `>= 0` |
| `quantity_reserved` | `DECIMAL(19,4)` | Required, default `0.0000`, must be `>= 0` and `<= quantity_on_hand` |
| `version` | `BIGINT` | Required, default `0`; JPA `@Version` |
| `updated_at` | `TIMESTAMP` | Required, database-updated timestamp |

`quantity_reserved` is already part of the schema and is not changed by EPIC-05. It remains zero until a separately approved reservation workflow exists. `available_quantity = quantity_on_hand - quantity_reserved`. Stock-out operations must preserve both `quantity_on_hand >= 0` and `quantity_on_hand >= quantity_reserved`, so available stock cannot become negative.

Do not physically delete products or balance rows. A deactivated product remains readable in its balance and movement history; new manual adjustments and purchase receipts continue to reject inactive products as required by the existing receiving behavior.

### `StockMovement` / `stock_movements`

One append-only row records each product-level stock change. For a multi-product purchase receipt, write one movement per product after aggregating receipt lines by product ID.

| Column | Type | Constraints / meaning |
|---|---|---|
| `id` | `BIGINT` | Primary key, auto-increment |
| `product_id` | `BIGINT` | Required FK to `products.id`; no cascade delete |
| `performed_by` | `BIGINT` | Required FK to `users.id`; set from the authenticated principal, never request JSON |
| `movement_type` | enum/string, max 32 | Required; exact values below |
| `quantity` | `DECIMAL(19,4)` | Required positive magnitude; never store a signed amount |
| `quantity_before` | `DECIMAL(19,4)` | Required and non-negative |
| `quantity_after` | `DECIMAL(19,4)` | Required and non-negative |
| `reference_type` | `VARCHAR(50)` | Optional source type, e.g. `GOODS_RECEIPT`, `SALE`, `SALE_RETURN`, `INVENTORY_ADJUSTMENT` |
| `reference_id` | `BIGINT` | Optional source record ID; polymorphic reference, not a cross-module FK |
| `reason` | `VARCHAR(255)` | Required and non-blank for `ADJUSTMENT_IN` / `ADJUSTMENT_OUT`; source-generated for purchase receipts |
| `created_at` | `TIMESTAMP` | Required, database-generated; immutable |
| `idempotency_key` | `VARCHAR(128)` | Recommended nullable unique key for manual adjustments; null for non-adjustment movements |
| `request_hash` | `CHAR(64)` | Required when `idempotency_key` is set; hash of normalized adjustment fields |

Movement types and balance equation:

| Type | Meaning | Required relation |
|---|---|---|
| `PURCHASE_RECEIPT` | Goods received against a persisted goods receipt | `after = before + quantity` |
| `SALE` | Stock issued for a completed sale (future EPIC-07 caller) | `after = before - quantity` |
| `SALE_RETURN` | Stock restored for an accepted sale return (future EPIC-08 caller) | `after = before + quantity` |
| `ADJUSTMENT_IN` | Positive manual correction | `after = before + quantity` |
| `ADJUSTMENT_OUT` | Negative manual correction | `after = before - quantity` |

Add database checks for positive movement quantity, non-negative before/after quantities, and the type-specific before/after equation. Add a check requiring `TRIM(reason)` to be non-empty for both adjustment types. Keep the existing product/date and reference indexes; add indexes for `(movement_type, created_at)` and `idempotency_key` if the chosen database does not create one for its unique constraint. No application endpoint or repository operation may update or delete a movement.

For manual adjustments, use `reference_type = 'INVENTORY_ADJUSTMENT'` and no `reference_id` (the movement is the adjustment record); do not introduce a separate adjustment header table for a single-product adjustment. For purchase receipts, preserve `reference_type = 'GOODS_RECEIPT'` and `reference_id = goods_receipt_id`; include the purchase-order number/ID in the generated reason as the current adapter does.

The movement row is the inventory-specific audit record: it contains actor, timestamp, reason, reference, and before/after values. If EPIC-10 later requires a second general-purpose `audit_logs` event, write it in the same transaction; it must not replace or be the only stock ledger.

## 18.4 Stock Invariants and Transaction/Locking Rules

All mutation paths, including purchase receipt, manual adjustment, and future sale/return callers, must use the same inventory service/application boundary and the following rules:

1. Require one active product per adjustment and a positive quantity with at most four fractional digits. Reject zero, negative request quantity, overflow, and excessive scale with `400 VALIDATION_FAILED`.
2. Normalize/validate the source and actor in the service. Derive `performed_by` from the authenticated user; do not accept it from a DTO.
3. Start one database transaction. Lock the product row first using `ProductRepository.findByIdForUpdate`, sorted by increasing product ID for batch changes. Validate it exists and is active.
4. Then acquire the product's `InventoryBalance` with `InventoryBalanceRepository.findByProductIdForUpdate`. If no row exists, create it at zero while still holding the product lock. Every inventory writer must use this product-before-balance lock order; this serializes first-row creation and avoids deadlocks between multi-product operations.
5. Compute `before` from the locked balance and calculate `after` using exact `BigDecimal` arithmetic. For stock-out, reject if `after < 0` or `after < quantity_reserved`; do not clamp, floor, or partially apply the requested quantity. Return `409 INVENTORY_STOCK_INSUFFICIENT`.
6. Persist the new balance and its movement in the same transaction. Flush/constraint failures and any later exception roll back both. The movement must satisfy the equation for its type.
7. Retain `@Version` as a second line of defense and translate locking/version conflicts to the existing `409 INVENTORY_CONFLICT` / `409 CONCURRENT_MODIFICATION` response.
8. Never edit/delete a movement to correct a mistake; post a compensating movement with a new reason and reference.

Use pessimistic write locks for predictable serialized inventory changes. `@Version` alone is not sufficient for the absent-balance case. Locking the product first is essential because `SELECT ... FOR UPDATE` cannot lock a balance row that does not yet exist.

For an adjustment retried with the same `Idempotency-Key`, return the original movement with `200 OK` only if the normalized product, direction, quantity, and reason hash match; otherwise return `409 DUPLICATE_RESOURCE`. Keys are scoped globally as a unique database value. This follows the retry-safety pattern already used for goods receipts; if the product chooses not to require this header, explicitly accept duplicate POST risk before implementation.

## 18.5 Integration Contracts

### Product availability: `ProductStockReader`

Keep the existing product-owned port unchanged:

```java
public interface ProductStockReader {
    BigDecimal getAvailableQuantity(Long productId);
}
```

`InventoryProductStockReader` is its implementation. It reads `quantity_on_hand - quantity_reserved`, returns `BigDecimal.ZERO` when the product has no balance row, and performs no insert or mutation. Keep it `@Transactional(readOnly = true)`. `ProductService` continues to use this port to populate `ProductResponse.availableQuantity`; product code must not query inventory repositories directly.

The current one-product method can produce one inventory query per product in a product search page. If that path becomes material at the expected page size, add a batch method to the port and batch implementation as a separately verified optimization; do not change the meaning of the existing method.

### Purchasing: `PurchaseReceiptInventoryAdapter`

Keep `purchasing.port.InventoryReceivingPort` and its `PurchaseReceiptLine` / `InventoryReceivingResult` contract as the cross-feature boundary. `PurchaseServiceImpl.receiveGoods` already calls the adapter inside the goods-receipt transaction. The adapter must:

- retain `@Transactional(propagation = Propagation.MANDATORY)`; never use `REQUIRES_NEW`;
- aggregate repeated product lines and process product IDs in stable ascending order;
- lock/validate product rows, then lock or create balances, then update each balance and append one `PURCHASE_RECEIPT` movement;
- use the authenticated receiving user ID supplied by Purchasing, set the receipt reference and generated reason, and return resulting on-hand quantities;
- propagate all exceptions so the parent transaction rolls back receipt, receipt items, received quantities, purchase status, balances, and movements together.

The EPIC-04 test `GoodsReceivingTransactionTest` remains the cross-module regression test. EPIC-05 must not make purchase receipt mutation separately callable as an inventory REST operation.

For EPIC-07/08, add similarly narrow purchase-owned/sales-owned ports to call the inventory application service within their existing business transactions. Do not have controllers write `SALE`/`SALE_RETURN` movements or allow generic movement-type input on the adjustment API.

## 18.6 Repositories and Service

`InventoryBalanceRepository` retains:

```java
Optional<InventoryBalance> findByProductId(Long productId);
Optional<InventoryBalance> findByProductIdForUpdate(Long productId);
```

Add a database-side pageable balance query/projection joining products and left-joining balances, so products without a balance appear as zero. Apply low-stock filtering using the backlog rule `quantity_on_hand <= product.reorder_level`; out of stock is `quantity_on_hand = 0`. Keep filtering and sorting in SQL, not Java stream processing. Allowlist sort fields such as `sku`, `name`, `quantityOnHand`, `availableQuantity`, `reorderLevel`, and `updatedAt`.

`StockMovementRepository` adds pageable filters for product, movement type, reference type/ID, and inclusive `from`/`to` timestamps. Use an allowlist for sorting, default `createdAt,desc`, and retain deterministic `id,desc` as a tie-breaker.

Restrict the movement repository surface to reads and insertion rather than inheriting destructive CRUD methods:

```java
public interface StockMovementRepository extends Repository<StockMovement, Long> {
    <S extends StockMovement> S save(S movement);
    Optional<StockMovement> findById(Long id);
    Optional<StockMovement> findByIdempotencyKey(String idempotencyKey);
    Page<StockMovementProjection> search(StockMovementSearchCriteria criteria, Pageable pageable);
}
```

The service saves only newly constructed movement entities; it never re-saves a loaded movement.

Service interface:

```java
public interface InventoryService {
    PageResponse<InventoryBalanceResponse> searchBalances(InventorySearchCriteria criteria);
    InventoryBalanceResponse getBalance(Long productId);
    PageResponse<StockMovementResponse> searchMovements(StockMovementSearchCriteria criteria);
    StockMovementResponse getMovement(Long movementId);
    StockMovementResponse adjust(StockAdjustmentRequest request, String idempotencyKey);
}
```

The service owns product resolution, adjustment validation, lock order, before/after calculation, idempotency replay/conflict behavior, persistence, and entity-to-response mapping. Controllers do not access repositories or contain inventory rules. Read service methods are `@Transactional(readOnly = true)`; `adjust` is `@Transactional`.

## 18.7 DTO Contracts

Use immutable Java records and `BigDecimal`; never serialize entities.

```java
public record StockAdjustmentRequest(
    @NotNull Long productId,
    @NotNull StockAdjustmentDirection direction, // IN or OUT; not a movement type
    @NotNull @DecimalMin(value = "0.0001") BigDecimal quantity,
    @NotBlank @Size(max = 255) String reason
) {}
```

Normalize `reason` by trimming and reject if blank after trim. Reject quantity scale greater than four; do not round. `direction` maps internally to `ADJUSTMENT_IN` / `ADJUSTMENT_OUT`. Idempotency key is an HTTP header, not a JSON field.

`InventoryBalanceResponse` fields:

```text
productId, sku, barcode, productName,
quantityOnHand, quantityReserved, availableQuantity, reorderLevel,
lowStock, outOfStock, updatedAt
```

`lowStock` means `quantityOnHand <= reorderLevel`; `outOfStock` means `quantityOnHand == 0`. A missing balance returns zero quantities and a null `updatedAt`.

`StockMovementResponse` fields:

```text
id, productId, sku, productName, movementType, quantity,
quantityBefore, quantityAfter, referenceType, referenceId,
reason, performedByUserId, performedByUsername, createdAt
```

Resolve the username for display through a projection/join; keep `performed_by` as the required FK in the movement table. Do not expose password, role, or other user internals.

## 18.8 REST API Contract

Base path: `/api/inventory`.

| Method and path | Behavior | Success |
|---|---|---|
| `GET /balances` | Paginated balances; filters `search`, `categoryId`, `active`, `stockStatus=LOW_STOCK\|OUT_OF_STOCK`, `page`, `size`, `sort` | `200 PageResponse<InventoryBalanceResponse>` |
| `GET /balances/{productId}` | Current balance; missing balance for an existing product is zero | `200 InventoryBalanceResponse` |
| `POST /adjustments` | Manual IN/OUT adjustment; requires `Idempotency-Key` (36-128 chars) | `201 StockMovementResponse`, `Location: /api/inventory/movements/{id}` |
| `GET /movements` | Paginated ledger; filters `productId`, `movementType`, `referenceType`, `referenceId`, `from`, `to`, `page`, `size`, `sort` | `200 PageResponse<StockMovementResponse>` |
| `GET /movements/{movementId}` | Read one immutable movement | `200 StockMovementResponse` |

Use existing pagination bounds (`page >= 0`, `1 <= size <= 100`), inclusive ISO-8601 date/time filters, reject `from > to`, and reject unsupported movement types, stock status, or sort fields with `400 VALIDATION_FAILED`. Never add `PUT` or `DELETE` for stock movements. No balance-write endpoint is exposed; manual stock changes go only through `POST /adjustments`.

Example adjustment:

```http
POST /api/inventory/adjustments
Idempotency-Key: 2cc8db44-9213-4f69-9289-6548d67ed2e1
Content-Type: application/json

{
  "productId": 101,
  "direction": "OUT",
  "quantity": 2.0000,
  "reason": "Physical count correction"
}
```

The response contains the persisted movement with `movementType: "ADJUSTMENT_OUT"`, `quantityBefore`, and `quantityAfter`; it does not accept a client-supplied actor or before/after values.

Use the existing `ErrorResponse` envelope:

| Failure | Status / code |
|---|---|
| Invalid/missing fields, date range, scale, filter or pagination | `400 VALIDATION_FAILED` |
| Missing product or movement | `404 RESOURCE_NOT_FOUND` |
| Inactive product or insufficient stock | `409` with stable inventory-specific business code (`INVENTORY_PRODUCT_INACTIVE`, `INVENTORY_STOCK_INSUFFICIENT`) |
| Reused key with a different normalized request | `409 DUPLICATE_RESOURCE` |
| Lock/deadlock/version conflict | `409 INVENTORY_CONFLICT` or `409 CONCURRENT_MODIFICATION` |
| Missing authentication / insufficient role | `401 AUTHENTICATION_REQUIRED` / `403 ACCESS_DENIED` |
| Database constraint conflict | `409 DATABASE_CONSTRAINT_VIOLATION` |

Add stable inventory codes through the existing exception types and `GlobalExceptionHandler`; do not create controller-specific error JSON.

## 18.9 Authorization

Apply server-side method authorization using existing `@EnableMethodSecurity` and role naming:

| Operation | Roles |
|---|---|
| Read balances and movement ledger | `ADMIN`, `MANAGER`, `INVENTORY_STAFF` |
| Create manual adjustments | `ADMIN`, `INVENTORY_STAFF` |
| Purchase receipt inventory mutation | Called only by Purchasing under its existing receipt authorization and transaction |
| Sale / sale-return mutation | Not exposed in EPIC-05; future sales/returns services authorize their own operations |

`MANAGER` may inspect balances and ledger but cannot create goods receipts or adjustments by default; this aligns adjustment authority with the existing goods-receiving policy. `SALES_STAFF` does not receive direct inventory endpoints. They consume availability only through authorized product/sales workflows. The authenticated principal is the source of `performedBy`.

## 18.10 Schema Evolution

The current backend has an existing `schema.sql` with both inventory tables, and `pom.xml` does not currently declare Flyway. EPIC-05 should extend the current schema initialization convention with the missing movement constraints/idempotency columns and indexes, rather than assuming an uninstalled numbered-migration system. Do not introduce Flyway solely for this feature without an explicit repository-level migration decision.

If existing databases contain movement rows that violate a new check or use an unsupported enum spelling, audit/backfill those rows before enabling the constraint. Preserve the existing unique product balance key, version column, FKs, and indexes.

## 18.11 Testing Requirements

### `InventoryServiceTest`

- Balance mapping returns zero for a product without a row and computes available as on-hand minus reserved.
- Low-stock and out-of-stock boundaries exactly match the backlog (`<= reorderLevel`, `== 0`).
- Valid adjustment IN and OUT produce correct movement types and before/after equations.
- Missing/inactive product, zero/negative quantity, scale greater than four, blank/oversized reason, and out-of-range precision are rejected.
- Stock-out below zero or below reserved quantity is rejected without changing balance or ledger.
- Actor always comes from authentication and cannot be supplied by the request.
- Identical idempotency replay returns the original movement; conflicting replay is rejected.
- Repository or movement persistence failure rolls back the balance update.
- Movement history cannot be changed through service operations.

### `InventoryControllerTest`

Use `@WebMvcTest` with method security:

- Verify `200`, `201`, `400`, `404`, `409`, `401`, and `403` responses and the existing `ErrorResponse` shape.
- Verify adjustment `Location`, header validation, request validation, and no actor/before/after fields are accepted from JSON.
- Verify pagination, inclusive time filters, allowlisted sort fields, and exact enum values.
- Verify ADMIN/INVENTORY_STAFF can adjust, MANAGER can read but cannot adjust, and SALES_STAFF cannot use inventory endpoints.
- Verify no mutation route exists for editing/deleting movement rows.

### `InventoryRepositoryTest`

Use MySQL-compatible integration tests:

- Unique `inventory_balances.product_id`, non-negative balance/reserved checks, and FK constraints.
- Movement type enum and arithmetic/positive-quantity/reason checks.
- Movement immutability at service/API boundary and stable pagination/indexed filters.
- Low-stock/out-of-stock SQL filters, including products without a balance row.
- Idempotency-key uniqueness and duplicate-key races.
- Pessimistic locking serializes concurrent stock-out requests; at most one may consume the same available units.
- Concurrent first mutations for a product create exactly one balance row.
- Multi-product mutations lock products in deterministic order and do not deadlock under the test workload.

### Cross-module transaction tests

Extend `GoodsReceivingTransactionTest` to verify:

- Existing receipt path creates one `PURCHASE_RECEIPT` movement per product with correct reference, actor, reason, and before/after quantities.
- Repeated receipt idempotency does not increment balance or append a second movement.
- Adapter requires an existing transaction; adapter failures roll back receipt, purchase status, balance, and movement.
- `InventoryProductStockReader` returns available quantity after receipt and zero for products without a balance.
- Product create/search/read DTOs continue to use the `ProductStockReader` boundary without direct inventory repository coupling.

## 18.12 Definition of Ready for EPIC-05

- [ ] Four-decimal quantity precision and rejection (not rounding) policy are accepted.
- [ ] `quantity_reserved` remains read-only/zero until reservation rules are approved.
- [ ] Manual adjustment roles are accepted (`ADMIN`, `INVENTORY_STAFF`); managers are read-only.
- [ ] The adjustment `Idempotency-Key` requirement and replay semantics are accepted.
- [ ] Adjustment reason length and reference conventions are accepted.
- [ ] Existing `schema.sql` evolution is accepted, or a repository-wide migration mechanism is selected.
- [ ] Existing inventory rows are checked before adding arithmetic/reason constraints.
- [ ] Sale and return integration remain owned by EPIC-07/08 and use the inventory transaction boundary.

---

# 19. Phase 4 Architecture — EPIC-06 Customer Management

## 19.1 Scope and Boundaries

EPIC-06 delivers:

1. Customer create, read, search, update, and soft-deactivation operations.
2. Case-insensitive email and normalized-phone duplicate detection, enforced by the database as well as the service.
3. Paginated customer sales-history reads through a sales-owned boundary.
4. Server-side authorization, validation, and the existing `ErrorResponse` contract.
5. Service, controller, repository, and customer/sales boundary tests.

The existing `schema.sql` already creates `customers`, and `sales.customer_id` already references it. Evolve that table and preserve the existing FK; do not create a second customer table or introduce a new migration framework for this epic.

The customer module owns customer data and lifecycle only. EPIC-06 does not own sales, invoices, payments, return/refund calculations, or customer-specific sales writes. EPIC-07 owns those records and implements the customer sales-history read port. A sale may remain unassigned to a customer (`customer_id = NULL`) for walk-in sales, consistent with the existing schema. EPIC-07 must reject assigning an inactive customer to a new sale; existing sales remain linked and readable after customer deactivation.

Preserve the feature-oriented layered design, constructor injection, immutable DTO-only HTTP boundary, `@Transactional` writes, `@Transactional(readOnly = true)` reads, common `ErrorResponse`, `PageResponse<T>`, and schema initialization conventions.

## 19.2 Package Structure

Add the following under `backend/src/main/java/com/smartstock/backend/customer/`:

```text
customer/
├── controller/
│   └── CustomerController.java
├── dto/
│   ├── CustomerCreateRequest.java
│   ├── CustomerUpdateRequest.java
│   ├── CustomerResponse.java
│   ├── CustomerSearchCriteria.java
│   └── CustomerSaleSummaryResponse.java
├── entity/
│   └── Customer.java
├── mapper/
│   └── CustomerMapper.java
├── port/
│   └── CustomerSalesHistoryReader.java
├── repository/
│   └── CustomerRepository.java
└── service/
    ├── CustomerService.java
    └── CustomerServiceImpl.java
```

The port is owned by the customer API boundary; EPIC-07 supplies its implementation in the sales module. The customer service and controller must not import `Sale`, `SaleRepository`, or other sales persistence classes.

## 19.3 Entity and Database Structure

### `Customer` / `customers`

Map the existing table. Use a scalar customer ID in sales-facing contracts; do not add a bidirectional `Customer.sales` JPA collection.

```java
@Entity
@Table(
    name = "customers",
    indexes = {
        @Index(name = "idx_customers_name", columnList = "name"),
        @Index(name = "idx_customers_phone", columnList = "phone"),
        @Index(name = "idx_customers_active", columnList = "is_active")
    }
)
public class Customer {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 180)
    private String name;

    @Column(length = 255)
    private String email;

    @Column(name = "normalized_email", length = 255, unique = true)
    private String normalizedEmail;

    @Column(length = 50)
    private String phone;

    @Column(name = "normalized_phone", length = 15, unique = true)
    private String normalizedPhone;

    @Column(length = 500)
    private String address;

    @Column(name = "is_active", nullable = false)
    private boolean active = true;

    @Version
    @Column(nullable = false)
    private Long version;

    @Column(name = "created_at", nullable = false, insertable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false, insertable = false, updatable = false)
    private Instant updatedAt;
}
```

The table definition and field rules are:

| Column | Type | Constraints and behavior |
|---|---|---|
| `id` | `BIGINT` | Primary key, auto-increment; response-only identity. |
| `name` | `VARCHAR(180)` | Required, non-blank after trimming; display value is trimmed and internal whitespace is collapsed. Names are not unique because people can share names. |
| `email` | `VARCHAR(255)` | Nullable display value; trim before storage. Blank input becomes `NULL`; validate format when present. |
| `normalized_email` | `VARCHAR(255)` | Nullable, application-managed lowercase/trimmed key; unique across active and inactive customers. Never accepted from a request. |
| `phone` | `VARCHAR(50)` | Nullable display value; trim before storage. Blank input becomes `NULL`. |
| `normalized_phone` | `VARCHAR(15)` | Nullable, application-managed digits-only key; unique across active and inactive customers. Never accepted from a request. |
| `address` | `VARCHAR(500)` | Nullable; trim when supplied, blank becomes `NULL`. |
| `is_active` | `BOOLEAN` | Required, defaults to `TRUE`. Deactivation is soft; there is no hard-delete operation. |
| `version` | `BIGINT` | Required, defaults to `0`; JPA `@Version` protects concurrent updates. |
| `created_at` | `TIMESTAMP` | Required, database-generated and immutable through the entity. |
| `updated_at` | `TIMESTAMP` | Required, database-updated and immutable through the entity. |

Use controlled entity methods (`updateDetails(...)` and `deactivate()`), not unrestricted setters. `updateDetails` updates display and normalized contact fields together. There is no customer activation endpoint in this epic; a deactivated record cannot be reactivated through this API.

### Contact normalization and database constraints

1. **Email:** trim, lowercase with `Locale.ROOT`, and use the resulting string for both `normalized_email` and duplicate matching. Empty/whitespace-only values become `NULL`.
2. **Phone:** accept digits and common display separators (`+`, spaces, `(`, `)`, `-`, `.`); trim, require one optional leading `+`, and require 7–15 digits. Store the trimmed input as `phone`; derive `normalized_phone` by removing the permitted separators and optional `+`, leaving digits only. Do not infer a country code or rewrite the display value.
3. **Duplicate definition:** a customer conflicts when either supplied normalized contact equals the corresponding normalized contact of any other customer. If both are supplied, a collision on either one rejects the request. Name alone is not a duplicate key.
4. **Inactive records:** remain part of duplicate checks and continue to reserve their contact keys. Deactivation must not permit a second customer to inherit the same contact and accidentally merge purchase histories.
5. **Race safety:** add independent unique constraints on `normalized_email` and `normalized_phone`. MySQL permits multiple `NULL` values in a unique index, so customers may omit either or both contacts.
6. Add a check constraint that `TRIM(name)` is non-empty. Do not rely on service-side `exists` checks as the only duplicate protection.

The existing `customers` table currently has `name VARCHAR(180)`, `email VARCHAR(180)`, `phone VARCHAR(50)`, `address VARCHAR(500)`, `is_active`, timestamps, and name/phone indexes. For clean installs, update its `CREATE TABLE IF NOT EXISTS` definition to the target schema above. For existing databases, extend `schema.sql` idempotently: widen `email` to 255, add nullable normalized columns and `version` with default `0`, backfill normalized contacts (blank values become `NULL`), then add unique indexes and the name check. Before adding unique indexes, audit existing rows for invalid phone values and normalized email/phone collisions and resolve them explicitly; do not silently discard or overwrite contact data. Preserve `sales.customer_id` and its FK.

Add or retain indexes:

```text
idx_customers_name             (name)
idx_customers_phone             (phone)
idx_customers_active            (is_active)
uk_customers_normalized_email   (normalized_email)
uk_customers_normalized_phone   (normalized_phone)
```

The unique indexes serve both as lookup indexes and race-safe constraints. JPA schema auto-DDL remains disabled; entity mappings must match the evolved SQL schema.

## 19.4 Repository Queries

```java
public interface CustomerRepository
        extends JpaRepository<Customer, Long>, JpaSpecificationExecutor<Customer> {

    Optional<Customer> findByIdAndActiveTrue(Long id);

    boolean existsByNormalizedEmail(String normalizedEmail);
    boolean existsByNormalizedEmailAndIdNot(String normalizedEmail, Long id);
    boolean existsByNormalizedPhone(String normalizedPhone);
    boolean existsByNormalizedPhoneAndIdNot(String normalizedPhone, Long id);
}
```

Use `findById` for detail, update, deactivation, and history lookup so inactive customers remain addressable. `findByIdAndActiveTrue` is for EPIC-07’s sale-creation validation only.

Implement customer search with a Spring Data `Specification` (or equivalent database-side query), never by loading all customers and filtering in Java:

```text
search matches LOWER(name) containing the trimmed lowercase search term
        OR normalized_phone containing the digits-only search term;
active = true by default; explicit active=false searches inactive records only
page and size are applied by the database
```

If the search term contains no phone digits, omit the phone predicate. If the normalized phone term is empty, do not generate a match-all `LIKE '%%'` predicate. An omitted `active` value at the repository level means no status predicate, but the HTTP criteria default it to `true`.

Duplicate checks must be update-aware: use `existsByNormalizedEmailAndIdNot` and/or `existsByNormalizedPhoneAndIdNot` for updates, skipping contact checks for normalized `NULL`. Translate unique-index races to the same stable `409 CUSTOMER_CONTACT_ALREADY_EXISTS` conflict used by the pre-check. Search must use a fixed sort allowlist (`name`, `createdAt`, `updatedAt`, `phone`), with `name` ascending as default and `id` as a stable tie-breaker.

## 19.5 DTO Contracts

Use immutable Java records. Do not expose entities, normalized keys, or sales persistence state.

```java
public record CustomerCreateRequest(
    @NotBlank @Size(max = 180) String name,
    @Email @Size(max = 255) String email,
    @Size(max = 50) String phone,
    @Size(max = 500) String address
) {}

public record CustomerUpdateRequest(
    @NotBlank @Size(max = 180) String name,
    @Email @Size(max = 255) String email,
    @Size(max = 50) String phone,
    @Size(max = 500) String address
) {}

public record CustomerSearchCriteria(
    String search, Boolean active, int page, int size, String sort
) {}

public record CustomerResponse(
    Long id,
    String name,
    String email,
    String phone,
    String address,
    boolean active,
    Long version,
    Instant createdAt,
    Instant updatedAt
) {}

public record CustomerSaleSummaryResponse(
    Long saleId,
    String invoiceNumber,
    Instant saleDate,
    String status,
    BigDecimal totalAmount
) {}
```

For optional contact fields, blank values must be converted to `NULL` before email/phone format validation. Use a nullable/blank-aware validation constraint or a small dedicated normalizer/validator; do not make a valid customer fail merely because an optional field was submitted as whitespace. Phone syntax and normalized digit-count validation occur in the service after trimming. The server owns `id`, normalized contacts, `active`, `version`, and timestamps. Request DTOs do not declare these fields; configure JSON mapping to reject client-supplied server-managed properties, and verify they cannot alter persisted state.

`CustomerSaleSummaryResponse.totalAmount` is the persisted invoice total, not a customer-service calculation. History rows include non-cancelled sale states (`COMPLETED`, `PARTIALLY_RETURNED`, `RETURNED`) and exclude `CANCELLED`. Returned invoices remain visible with their original sale total; return/refund netting belongs to EPIC-08. Do not add a lifetime-spend aggregate in EPIC-06.

## 19.6 Mapper

Create `CustomerMapper` as a `@Component`. It maps customer request/display fields to the entity and entity fields to `CustomerResponse`. It must not access repositories, implement normalization/duplicate policy, or calculate sales history.

## 19.7 Service Contract and Transaction Rules

```java
public interface CustomerService {
    CustomerResponse create(CustomerCreateRequest request);
    CustomerResponse getById(Long id);
    PageResponse<CustomerResponse> search(CustomerSearchCriteria criteria);
    CustomerResponse update(Long id, CustomerUpdateRequest request);
    void deactivate(Long id);
    PageResponse<CustomerSaleSummaryResponse> getSalesHistory(
        Long customerId, int page, int size, String sort
    );
}
```

Implementation rules:

- Apply `@Transactional` to create, update, and deactivate; apply `@Transactional(readOnly = true)` to detail, search, and history reads.
- Normalize/validate all request fields in the service before duplicate checks and persistence. Ensure update uniqueness checks exclude the current customer.
- Reject duplicate normalized email or phone as `DuplicateResourceException` with stable code `CUSTOMER_CONTACT_ALREADY_EXISTS`. Do not include the existing customer's name, ID, or contact value in the error detail.
- Map a database unique-key race on either customer contact constraint to that same `409` response; unrelated integrity failures continue through the shared database exception handler.
- Missing IDs return `ResourceNotFoundException` / `404 RESOURCE_NOT_FOUND`.
- Deactivation only sets `is_active=false`; it does not delete or detach any sale. Repeated deactivation is idempotent and returns `204`.
- History first verifies that the customer exists, including when inactive, then delegates to `CustomerSalesHistoryReader`.
- Validate `page >= 0`, `1 <= size <= 100`, and an allowlisted sort. Do not trust a client-supplied sort property to build a JPA `Sort`.

## 19.8 Customer Sales-History Boundary with EPIC-07

The customer module owns the inbound port and response contract:

```java
public interface CustomerSalesHistoryReader {
    PageResponse<CustomerSaleSummaryResponse> getSalesHistory(
        Long customerId, int page, int size, String sort
    );
}
```

EPIC-07 implements this port in its sales module (for example `SalesCustomerHistoryAdapter`) using a database-side projection over `sales`. The read query filters by `sales.customer_id`, excludes `CANCELLED`, selects only `id`, `invoice_number`, `sale_date`, `status`, and `total_amount`, and returns a stable paginated order (default `sale_date DESC, id DESC`). The sales adapter owns the query and status semantics; the customer module must not query or join `sales`, `sale_items`, `payments`, or returns directly.

The history endpoint is a read-only projection, not a second sales API. It does not expose line items, payment data, cashier data, or mutation operations. It remains available for inactive customers so historical sales are not hidden by deactivation.

EPIC-06 may define the port and endpoint contract before EPIC-07 is available, but must not return a fabricated empty page. If the sales adapter is not yet wired, the endpoint responds `501 NOT_IMPLEMENTED`; EPIC-07 removes that temporary behavior by supplying the adapter. The cross-module integration test must prove the real adapter is used and the temporary unsupported response is no longer reachable after EPIC-07 integration.

## 19.9 REST API Contract

Base path: `/api/customers`.

| Method and path | Behavior | Success |
|---|---|---|
| `POST /api/customers` | Create customer | `201 CustomerResponse`, `Location: /api/customers/{id}` |
| `GET /api/customers/{id}` | Read active or inactive customer | `200 CustomerResponse` |
| `GET /api/customers` | Search/list customers | `200 PageResponse<CustomerResponse>` |
| `PUT /api/customers/{id}` | Replace editable customer details | `200 CustomerResponse` |
| `PATCH /api/customers/{id}/deactivate` | Soft-deactivate customer | `204 No Content` |
| `GET /api/customers/{id}/sales-history` | Read paginated sales history through EPIC-07 port | `200 PageResponse<CustomerSaleSummaryResponse>` |

Search parameters:

```text
search=<name or phone fragment>
active=true                 default; false returns inactive customers
page=0                      default, must be >= 0
size=20                     default, range 1..100
sort=name                   allowlist: name, createdAt, updatedAt, phone
```

History parameters:

```text
page=0
size=20
sort=saleDate,desc           allowlist: saleDate, invoiceNumber, totalAmount
```

History sort defaults to sale date descending and always adds `saleId DESC` as a tie-breaker. Reject invalid pagination or sort values with `400 VALIDATION_FAILED`.

Use the shared `ErrorResponse`; do not introduce customer-specific error JSON:

| Failure | Status/code |
|---|---|
| Invalid/missing name, malformed email/phone, invalid page/size/sort | `400 VALIDATION_FAILED` |
| Missing customer | `404 RESOURCE_NOT_FOUND` |
| Email or phone matches another customer; including a concurrent unique-key race | `409 CUSTOMER_CONTACT_ALREADY_EXISTS` |
| Unauthenticated request | `401 AUTHENTICATION_REQUIRED` |
| Authenticated but unauthorized role | `403 ACCESS_DENIED` |
| Sales-history port not yet implemented/wired | `501 NOT_IMPLEMENTED` |
| Optimistic-lock conflict | `409 CONCURRENT_MODIFICATION` |

## 19.10 Authorization

Require authentication and enforce method-level authorization with the existing Spring Security method-security configuration:

| Operation | Roles |
|---|---|
| Customer create, read, search, update, deactivate | `ADMIN`, `SALES_STAFF` |
| Customer sales history | `ADMIN`, `SALES_STAFF` |
| Sales-history adapter/query | Invoked only through the authorized customer service; no separately exposed endpoint |
| Customer hard delete | Not exposed |

`MANAGER` and `INVENTORY_STAFF` receive no customer access by default. Frontend hiding is not authorization. Do not accept a role, customer actor, or authorization scope from request JSON. EPIC-07 independently authorizes sale creation and validates that a supplied customer ID exists and is active.

## 19.11 Testing Requirements

### `CustomerServiceTest`

- Successful create trims/collapses name whitespace, normalizes email, and preserves trimmed phone display form.
- Missing/blank name, malformed email, malformed phone, phone digit count below 7 or above 15, and fields over their limits are rejected.
- Null, blank, and whitespace-only optional contacts persist as `NULL`.
- Duplicate email alone, duplicate phone alone, both contacts conflicting, and duplicates held by inactive customers are rejected.
- Update permits unchanged own contacts, rejects a contact owned by another customer, and excludes its own ID from duplicate checks.
- Duplicate unique-index race maps to the stable customer contact conflict without exposing another customer's details.
- Read/update/deactivate of a missing customer returns not found.
- Deactivation is soft, idempotent, and preserves the customer identity and sales-history lookup.
- Search defaults to active customers, supports explicit inactive search, matches names case-insensitively and phones by normalized digits, and applies validated pagination/sort.
- History validates customer existence including inactive customers, delegates to the port, and never invokes sales persistence directly.

### `CustomerControllerTest`

Use `@WebMvcTest` with method security:

- Verify `201`, `200`, `204`, `400`, `404`, `409`, `401`, `403`, and the temporary `501` history behavior where applicable.
- Verify creation `Location`, response DTO fields, pagination envelope, and existing `ErrorResponse` shape.
- Verify email/phone validation, optional blank-to-null behavior, and that normalized contact keys/version/timestamps/active state cannot be supplied to mutate server state.
- Verify all customer routes permit `ADMIN` and `SALES_STAFF` and deny `MANAGER`, `INVENTORY_STAFF`, and unauthenticated callers.
- Verify no hard-delete or activation endpoint is exposed.
- Verify sales-history sort allowlist, page bounds, inactive-customer history visibility, and no response fields beyond the summary DTO.

### `CustomerRepositoryTest`

Use MySQL-compatible integration tests:

- Unique normalized email and normalized phone constraints, including multiple `NULL` contacts.
- Case/whitespace-insensitive email matching and phone separator/leading-plus normalization.
- Active and inactive records both reserve contact keys.
- Name nonblank constraint and FK compatibility with existing `sales.customer_id`.
- Database-side case-insensitive name/phone search, active filters, stable pagination, and sort restrictions at the service boundary.
- `@Version` optimistic-lock behavior.
- Existing customer data backfill preserves display contacts; pre-existing normalized collisions are identified before unique indexes are installed.

### Customer/EPIC-07 contract tests

- Sales adapter filters by customer ID, excludes cancelled sales, and includes completed, partially returned, and returned invoices.
- History rows expose invoice number, sale date, persisted invoice total, and status; pagination/order are stable under equal timestamps.
- Inactive customers retain their historical results; the customer service returns 404 only when the customer ID does not exist.
- Customer module has no direct dependency on sales entities/repositories; sale creation rejects inactive customer IDs and continues to allow a null customer for walk-in sales.
- With the EPIC-07 adapter wired, customer history returns real sales projections rather than `501` or an empty success-shaped fallback.

## 19.12 Definition of Ready for EPIC-06

- [ ] Existing `customers` schema is evolved in place; `sales.customer_id` and existing rows are preserved.
- [ ] Duplicate policy is accepted: reject when either normalized email or normalized phone matches, including inactive customers.
- [ ] Phone accepted characters and 7–15 digit normalized range are agreed.
- [ ] Existing customer contact rows are audited before unique indexes are applied.
- [ ] Search defaults to active customers; explicit `active=false` means inactive-only.
- [ ] Customer API access is limited to `ADMIN` and `SALES_STAFF`.
- [ ] Sales-history projection semantics (exclude cancelled; retain returned invoice totals) are agreed with EPIC-07/08.
- [ ] EPIC-07 owns and implements `CustomerSalesHistoryReader`; no customer-side sales query or fabricated history is permitted.
- [ ] Deactivation, not deletion, is confirmed; no activation endpoint is required.
- [ ] MySQL-compatible schema, uniqueness-race, authorization, and customer/sales contract tests are listed for completion.

---

# 20. Phase 4 Architecture — EPIC-07 Sales and Invoicing

## 20.1 Scope and Boundaries

EPIC-07 delivers:

1. Atomic completed-sale creation with immutable product and price snapshots.
2. Payment recording with append-only payment rows and protection against overpayment.
3. Inventory deduction through the inventory-owned application boundary, with one `SALE` stock movement per sold product.
4. Persisted invoice numbering and invoice data generated from committed sale snapshots.
5. Paginated sales reads and the `CustomerSalesHistoryReader` implementation required by EPIC-06.
6. Backend validation, role enforcement, idempotency, and service/web/repository/transaction tests.

Sales owns sale documents, line snapshots, payment records, invoice numbers, and sales read projections. Inventory owns balances and stock movements. Customer owns customer lifecycle and the `CustomerSalesHistoryReader` port. Sales must not write inventory rows or movement entities directly, and customer code must not query sales tables.

The repository already creates `sales`, `sale_items`, and `payments` in `schema.sql`, and `business_settings` already contains a global `tax_rate`, `invoice_prefix`, and `next_invoice_number`. EPIC-07 evolves these definitions in place and retains the existing MySQL `schema.sql` initialization convention; it does not add Flyway or a second set of sales tables.

## 20.2 Package Structure

Add the following under `backend/src/main/java/com/smartstock/backend/sales/`:

```text
sales/
├── controller/
│   └── SaleController.java
├── dto/
│   ├── SaleCreateRequest.java
│   ├── SaleItemRequest.java
│   ├── PaymentCreateRequest.java
│   ├── SaleResponse.java
│   ├── SaleItemResponse.java
│   ├── PaymentResponse.java
│   ├── SaleSearchCriteria.java
│   └── InvoiceResponse.java
├── entity/
│   ├── Sale.java
│   ├── SaleItem.java
│   ├── Payment.java
│   ├── SaleStatus.java
│   ├── PaymentStatus.java
│   └── PaymentMethod.java
├── mapper/
│   └── SaleMapper.java
├── port/
│   ├── SalesInventoryPort.java
│   └── SaleStockLine.java
├── repository/
│   ├── SaleRepository.java
│   ├── SaleItemRepository.java
│   ├── PaymentRepository.java
│   └── SalesHistoryProjection.java
├── service/
│   ├── SaleService.java
│   ├── SaleServiceImpl.java
│   ├── InvoiceNumberGenerator.java
│   └── InvoiceRenderer.java
└── adapter/
    └── SalesCustomerHistoryAdapter.java
```

The inventory feature implements `SalesInventoryPort`, analogous to `InventoryReceivingPort`. `SalesCustomerHistoryAdapter` implements the existing `customer.port.CustomerSalesHistoryReader`. Neither adapter returns JPA entities across the feature boundary.

## 20.3 Domain Decisions and Calculation Rules

### Sale lifecycle and payment

- Creating a sale immediately creates a `COMPLETED` sale and deducts its stock atomically. There is no draft sale or later sale edit in EPIC-07.
- `COMPLETED` describes the sale/inventory transaction, not whether the customer has fully paid. `paymentStatus` is tracked separately as `UNPAID`, `PARTIALLY_PAID`, or `PAID`.
- A sale may be created with zero or more initial tenders. Later tenders use the payment endpoint. Payment rows are append-only; corrections/refunds belong to EPIC-08 and must not edit or delete a payment.
- Payment amount must be positive and no greater than the current amount due. Overpayment is not supported. `amountPaid` is maintained on the locked sale row in the same transaction as each payment row; `amountDue = totalAmount - amountPaid`.
- `CANCELLED` remains in the shared sale status enum for EPIC-08/operational compatibility, but EPIC-07 exposes no sale cancellation endpoint. A completed sale is not physically deleted or cancelled to correct an error.

### Price, discount, tax, and rounding

- The client sends product IDs, quantities, optional per-line discount rates, and payment tenders. It never sends unit prices, costs, tax rates, line totals, subtotal, discount amounts, tax amounts, or total.
- Unit selling price and cost price are read from active products while their product rows are locked, then persisted as sale-item snapshots. Later catalog price changes do not change an invoice or historical sale.
- `business_settings.tax_rate` is the authoritative tax rate, interpreted as a percentage in the inclusive range `0..100`. The rate is read from the locked settings row and snapshotted on every sale item. Tax is exclusive and is calculated after discount. A zero settings rate means no tax is applied; the client cannot override it.
- The request may supply `discountRate` per line as a percentage in the range `0..100`, defaulting to zero. `SALES_STAFF` may only submit zero; `ADMIN` and `MANAGER` may apply a discount. The service rechecks the authenticated role and the rate even if the request passes Bean Validation. Store the rate and computed amount as snapshots.
- Quantity precision is at most four decimal places. Monetary fields use `DECIMAL(19,4)`. Rates use `DECIMAL(7,4)` as percentages. Reject excess scale or overflow; do not silently round quantities or rates.
- Use `RoundingMode.HALF_UP` to scale each monetary calculation to four decimals before aggregation:

```text
lineSubtotal = quantity * unitPrice
lineDiscount = lineSubtotal * discountRate / 100
taxableAmount = lineSubtotal - lineDiscount
lineTax = taxableAmount * taxRate / 100
lineTotal = taxableAmount + lineTax

saleSubtotal = sum(lineSubtotal)
saleDiscountAmount = sum(lineDiscount)
saleTaxAmount = sum(lineTax)
saleTotal = saleSubtotal - saleDiscountAmount + saleTaxAmount
```

- Aggregate the already rounded line amounts; never recalculate a historical sale from current products or current settings. No additional order-level discount, shipping, surcharge, or tax override is introduced in this epic.
- For an initial sale containing tenders, each amount must be positive and the sum may be less than or equal to `saleTotal`. The service derives `paymentStatus` from the persisted amount paid. No unapproved overpayment or implicit cash change is accepted.

## 20.4 Entity and Table Definitions

All three entities use controlled domain methods, constructor injection in their services, and no unrestricted entity setters. Relationships are `LAZY`; DTOs, not entities, cross HTTP boundaries. `@Version` protects sale-row updates, while row locks serialize inventory and payment changes.

### `Sale` / `sales`

| Field | SQL definition | Rule |
|---|---|---|
| `id` | `BIGINT` primary key, auto-increment | Server identity. |
| `customer_id` | Nullable `BIGINT`, FK to `customers.id` | Optional for walk-in sales; a supplied customer must be active at creation. |
| `cashier_id` | Required `BIGINT`, FK to `users.id` | Derived from the authenticated principal. |
| `invoice_number` | `VARCHAR(50)` not null, unique | Allocated under the business-settings row lock. |
| `idempotency_key` | Nullable `VARCHAR(128)`, unique | Required on create; unique constraint is the concurrency authority. |
| `request_hash` | Nullable `CHAR(64)` | SHA-256 of canonical request fields; required iff the idempotency key is set. |
| `status` | Existing enum `COMPLETED`, `PARTIALLY_RETURNED`, `RETURNED`, `CANCELLED` | New sale starts `COMPLETED`; return transitions are owned by EPIC-08. |
| `payment_status` | Enum `UNPAID`, `PARTIALLY_PAID`, `PAID` | Derived from total and amount paid. |
| `sale_date` | `TIMESTAMP` not null, default current timestamp | Server time in UTC; not client supplied. |
| `subtotal`, `discount_amount`, `tax_amount`, `total_amount` | `DECIMAL(19,4)` not null | Backend-computed immutable totals. |
| `amount_paid` | `DECIMAL(19,4)` not null default zero | Updated only alongside a `Payment` insert under the sale row lock. |
| `currency_code` | `CHAR(3)` not null | Snapshot from business settings. |
| `business_name_snapshot` | `VARCHAR(180)` not null | Invoice business identity snapshot. |
| `business_address_snapshot` | `VARCHAR(500)` nullable | Invoice snapshot. |
| `business_phone_snapshot` | `VARCHAR(50)` nullable | Invoice snapshot. |
| `business_email_snapshot` | `VARCHAR(180)` nullable | Invoice snapshot. |
| `customer_name_snapshot` | `VARCHAR(180)` nullable | Snapshot when a customer is assigned. |
| `customer_email_snapshot` | `VARCHAR(255)` nullable | Snapshot when available. |
| `customer_address_snapshot` | `VARCHAR(500)` nullable | Snapshot when available. |
| `notes` | `TEXT` nullable | Optional, bounded by request validation. |
| `version` | `BIGINT` not null default zero | JPA `@Version`. |
| `created_at`, `updated_at` | Database-managed `TIMESTAMP` | Audit timestamps; not client writable. |

Constraints and indexes:

```text
UNIQUE(invoice_number)
UNIQUE(idempotency_key)
FK(customer_id) -> customers(id)
FK(cashier_id) -> users(id)
CHECK(subtotal >= 0 AND discount_amount >= 0 AND tax_amount >= 0
      AND total_amount >= 0 AND amount_paid >= 0 AND amount_paid <= total_amount)
CHECK((idempotency_key IS NULL AND request_hash IS NULL)
      OR (idempotency_key IS NOT NULL AND request_hash IS NOT NULL))
INDEX(customer_id, sale_date)
INDEX(cashier_id, sale_date)
INDEX(status, sale_date)
INDEX(sale_date)
```

Maintain `payment_status` consistently in the service: `UNPAID` when `amount_paid = 0`, `PAID` when it equals `total_amount`, otherwise `PARTIALLY_PAID`. The database check constrains monetary ranges; service tests verify the derived enum matches those values.

### `SaleItem` / `sale_items`

| Field | SQL definition | Rule |
|---|---|---|
| `id` | `BIGINT` primary key, auto-increment | Server identity. |
| `sale_id` | Required `BIGINT`, FK to `sales.id` | Parent sale. |
| `product_id` | Required `BIGINT`, FK to `products.id` | Retained for stock/report joins; products are deactivated, not deleted. |
| `product_sku_snapshot` | `VARCHAR(80)` not null | Stable invoice/report display. |
| `product_name_snapshot` | `VARCHAR(180)` not null | Stable invoice/report display. |
| `quantity` | `DECIMAL(19,4)` not null | Greater than zero, maximum four fractional digits. |
| `unit_price`, `cost_price` | `DECIMAL(19,4)` not null | Snapshot from the locked product; non-negative. Cost is for reporting, never supplied by the client. |
| `discount_rate`, `tax_rate` | `DECIMAL(7,4)` not null default zero | Percentage snapshots in `0..100`. |
| `line_subtotal`, `discount_amount`, `tax_amount`, `line_total` | `DECIMAL(19,4)` not null | Backend-calculated rounded amounts with `line_total = line_subtotal - discount_amount + tax_amount`. |
| `created_at` | Database-managed `TIMESTAMP` | Immutable creation time. |

Constraints and indexes:

```text
FK(sale_id) -> sales(id)
FK(product_id) -> products(id)
UNIQUE(sale_id, product_id)
CHECK(quantity > 0 AND unit_price >= 0 AND cost_price >= 0)
CHECK(discount_rate BETWEEN 0 AND 100 AND tax_rate BETWEEN 0 AND 100)
CHECK(discount_amount >= 0 AND discount_amount <= line_subtotal
      AND tax_amount >= 0 AND line_total >= 0)
INDEX(product_id, sale_id)
```

The service rejects repeated product IDs in one create request to satisfy the unique line constraint; the caller must combine quantities before submitting. `SaleItem` rows are immutable after sale creation.

### `Payment` / `payments`

| Field | SQL definition | Rule |
|---|---|---|
| `id` | `BIGINT` primary key, auto-increment | Server identity. |
| `sale_id` | Required `BIGINT`, FK to `sales.id` | Parent sale. |
| `recorded_by` | Required `BIGINT`, FK to `users.id` | Authenticated actor, never request JSON. |
| `payment_method` | Enum `CASH`, `CARD`, `BANK_TRANSFER`, `OTHER` | Exact public values. |
| `amount` | `DECIMAL(19,4)` not null | Positive and no greater than due at insertion. |
| `paid_at` | `TIMESTAMP` not null, default current timestamp | Server time, not client supplied in EPIC-07. |
| `reference_number` | Nullable `VARCHAR(100)` | Optional provider/terminal reference; sensitive payment credentials are never stored. |
| `idempotency_key` | Nullable `VARCHAR(128)`, unique | Required for payment endpoint retries. |
| `request_hash` | Nullable `CHAR(64)` | Required iff payment key is set; hashes sale ID, method, amount, and reference. |
| `created_at` | Database-managed `TIMESTAMP` | Immutable creation time. |

Constraints and indexes:

```text
FK(sale_id) -> sales(id)
FK(recorded_by) -> users(id)
CHECK(amount > 0)
CHECK((idempotency_key IS NULL AND request_hash IS NULL)
      OR (idempotency_key IS NOT NULL AND request_hash IS NOT NULL))
UNIQUE(idempotency_key)
INDEX(sale_id, paid_at, id)
```

Payment rows are append-only. `PaymentRepository` must not expose update/delete operations.

### Schema evolution

Update the existing `CREATE TABLE` definitions for clean databases and add idempotent `ALTER TABLE ... ADD COLUMN IF NOT EXISTS` statements for existing installs. Preserve the existing foreign keys and status values. Add any new `CHECK` constraints using the same `information_schema`-guarded prepared-DDL pattern already used for customer and stock-movement constraints. Audit/backfill existing sales before making newly required snapshot or payment columns non-null; do not silently fabricate invoice history. Existing rows may retain a null idempotency key and request hash.

## 20.5 Inventory Transaction and Concurrency Contract

The sales write path is one transaction from sale insertion through inventory movements and initial payments. The inventory adapter uses `@Transactional(propagation = Propagation.MANDATORY)` and propagates all failures; it must never commit independently or use `REQUIRES_NEW`.

Authoritative create sequence:

1. Validate DTO shape, idempotency key, four-decimal quantity/rate precision, non-empty lines, no duplicate product IDs, and tender values. Canonicalize request fields and calculate the SHA-256 request hash.
2. Perform a read-only idempotency lookup. Matching hash returns the existing sale; a different hash returns `409 IDEMPOTENCY_KEY_REUSED`.
3. Begin the transactional command. Resolve the authenticated user and, if supplied, an active customer. Lock all product rows in ascending product ID order using `ProductRepository.findByIdForUpdate`; reject missing or inactive products. These locks stabilize product active state, selling price, cost price, SKU, and name snapshots.
4. Read and lock the singleton `business_settings` row. Use its tax rate, currency, business identity, invoice prefix, and next invoice number for the sale snapshots and number allocation. Settings updates must use this same row lock.
5. Compute every line and sale total in the service from locked product/settings values. Validate discount authority and that no arithmetic exceeds supported SQL precision. Validate any initial payments against the computed total.
6. Persist the sale and sale items with the idempotency key/hash and generated invoice number. Flush where needed to obtain `sale_id` before invoking inventory.
7. Call `SalesInventoryPort.deductForSale(saleId, cashierId, lines)` once with product IDs and aggregate quantities. Inventory re-locks product IDs in ascending order (the same transaction already owns those locks), then locks the matching `InventoryBalance` rows. For missing balance rows, fail with insufficient stock; a product without a balance has zero available quantity and is not implicitly provisioned by a sale.
8. For each product, reject if requested quantity exceeds `quantity_on_hand - quantity_reserved`. Decrease on-hand by the exact quantity and append one `SALE` movement with positive magnitude, `reference_type='SALE'`, `reference_id=sale_id`, actor cashier, and `quantity_after = quantity_before - quantity`. Do not partially fulfill a sale.
9. Insert initial payment rows, update `amount_paid` and `payment_status`, and increment `business_settings.next_invoice_number` in the same transaction. Commit only after every sale, item, movement, and payment write succeeds.

All inventory writers retain the global lock order `product rows ascending by ID` then `inventory balance rows ascending by product ID`. The inventory service checks available quantity, not merely on-hand quantity, so reserved stock cannot be sold. The database stock-movement equation/check constraints and balance constraints remain authoritative backstops; `@Version` remains a second defense. On any failure, the transaction rolls back sale, invoice allocation, payments, balance changes, and movements together.

`SalesInventoryPort` contract:

```java
public interface SalesInventoryPort {
    void deductForSale(Long saleId, Long performedByUserId, List<SaleStockLine> lines);
}

public record SaleStockLine(Long productId, BigDecimal quantity) {}
```

The inventory implementation is an adapter into the existing inventory service/application boundary. Sales must not write `InventoryBalance` or `StockMovement` directly, and there is no generic movement-type endpoint.

## 20.6 Idempotency and Duplicate-Sale Prevention

- `POST /api/sales` requires an `Idempotency-Key` header of 36–128 characters (UUID recommended). The value is stored on `sales` with a unique constraint. No key is accepted in the JSON body.
- The canonical request hash includes customer ID, normalized note, sorted product IDs and quantities, discount rates, and initial payment methods/amounts/references. It excludes server-derived prices, tax, invoice number, actor, and timestamps.
- A retry with the same key and hash returns the original persisted sale with `200 OK`; the same key with a different hash returns `409 IDEMPOTENCY_KEY_REUSED`. It never deducts stock or records payments a second time.
- A pre-check improves the common retry path but is not the concurrency guarantee. If two same-key requests race, the unique index selects one winner. The losing write transaction must roll back completely. Catch the duplicate-key failure outside the transactional command boundary, then read the committed sale in a fresh read-only transaction and compare hashes before replaying or returning conflict. Do not query for the winner inside a transaction already marked rollback-only.
- Distinct keys for concurrent sales of the same stock serialize on the product row and then balance row. The second transaction sees the committed balance and fails with `409 INVENTORY_STOCK_INSUFFICIENT` rather than overselling.
- Payment retries use a separate required key on `POST /api/sales/{id}/payments`, stored uniquely on the payment row. Apply the same hash-match replay/conflict behavior. Lock the sale row before calculating due or inserting a payment.
- Database unique constraints are authoritative; application `exists` checks alone are not sufficient. Map recognized duplicate-key conflicts to stable domain error codes without leaking SQL details.

## 20.7 Invoice Numbering and Invoice Contract

`InvoiceNumberGenerator` reads the single `business_settings` row using a pessimistic write lock. It formats the current prefix and counter as `{prefix}-{counter padded to at least 6 digits}` (for example `INV-000042`), increments `next_invoice_number`, and returns the formatted value. Allocation occurs inside the sale transaction; failed sales roll the increment back. `invoice_number` has a unique index as a final guard. Fail startup/operation clearly if zero or multiple settings rows exist; do not silently pick an arbitrary business configuration.

The canonical invoice is a read-only projection of persisted snapshots, not a recalculation from current product, customer, tax, or business settings:

```java
public record InvoiceResponse(
    String invoiceNumber,
    Instant issuedAt,
    String currencyCode,
    InvoiceBusinessResponse business,
    InvoiceCustomerResponse customer,
    List<InvoiceLineResponse> lines,
    BigDecimal subtotal,
    BigDecimal discountAmount,
    BigDecimal taxAmount,
    BigDecimal totalAmount,
    BigDecimal amountPaid,
    BigDecimal amountDue,
    List<PaymentResponse> payments
) {}
```

`InvoiceBusinessResponse` carries the business name, address, phone, and email snapshots. `InvoiceCustomerResponse` is nullable for walk-in sales and otherwise carries the customer name/email/address snapshots. Each `InvoiceLineResponse` carries the product SKU/name snapshots, quantity, unit price, discount rate/amount, tax rate/amount, and line total. Amounts and payments are read from persisted sale/payment rows. Returned goods and refunds are represented by EPIC-08 return/credit documents; EPIC-07 must not rewrite the original invoice lines or totals.

Expose JSON at `GET /api/sales/{id}/invoice`. For print/download, expose `GET /api/sales/{id}/invoice.pdf`, rendered server-side from the same `InvoiceResponse` snapshot using Apache PDFBox (or the approved existing PDF renderer if one is introduced before implementation). Return `application/pdf` and `Content-Disposition: attachment; filename="{invoiceNumber}.pdf"`. PDF output must not run a fresh price/tax calculation. Invoice data and PDF are available only to authorized sales readers.

## 20.8 Repositories and Application Services

```java
public interface SaleRepository extends JpaRepository<Sale, Long>, JpaSpecificationExecutor<Sale> {
    Optional<Sale> findByIdempotencyKey(String idempotencyKey);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from Sale s where s.id = :id")
    Optional<Sale> findLockedById(@Param("id") Long id);

    @EntityGraph(attributePaths = {"customer", "cashier", "items", "items.product", "payments"})
    @Query("select s from Sale s where s.id = :id")
    Optional<Sale> findWithDetailsById(@Param("id") Long id);
}

public interface SaleItemRepository extends JpaRepository<SaleItem, Long> {
    List<SaleItem> findBySaleIdOrderById(Long saleId);
}

public interface PaymentRepository extends Repository<Payment, Long> {
    <S extends Payment> S save(S payment);
    Optional<Payment> findByIdempotencyKey(String idempotencyKey);
    List<Payment> findBySaleIdOrderByPaidAtAscIdAsc(Long saleId);

    @Query("select coalesce(sum(p.amount), 0) from Payment p where p.sale.id = :saleId")
    BigDecimal sumAmountBySaleId(@Param("saleId") Long saleId);
}
```

Use pageable database-side sale search with allowlisted filters/sorts; never load all sales and filter in Java. History is projected in SQL. Avoid destructive `delete` methods on payment repositories. Sale and line writes are exclusively service-owned.

`SaleService` operations:

```java
SaleCommandResult create(SaleCreateRequest request, String idempotencyKey);
SaleResponse getById(Long id);
PageResponse<SaleResponse> search(SaleSearchCriteria criteria);
PaymentCommandResult recordPayment(Long saleId, PaymentCreateRequest request, String idempotencyKey);
InvoiceResponse getInvoice(Long saleId);
byte[] renderInvoicePdf(Long saleId);
```

Use a transactional command bean or an outer replay facade plus transactional worker so duplicate-key handling and replay lookup occur after rollback in a fresh transaction. Write operations use `@Transactional`; detail/search/invoice/history reads use `@Transactional(readOnly = true)`. Mappers only map snapshots and entities; all pricing, authorization-sensitive discount checks, stock rules, invoice numbering, and payment due checks belong to application services.

## 20.9 DTO Contracts

Use immutable Java records, `BigDecimal`, and Bean Validation. Reject unknown/server-managed JSON fields rather than accepting caller-supplied actors, prices, totals, tax, status, invoice number, payment status, snapshots, or timestamps.

```java
public record SaleCreateRequest(
    Long customerId,
    @NotEmpty @Size(max = 100) List<@Valid SaleItemRequest> items,
    @Size(max = 2000) String notes,
    @Size(max = 20) List<@Valid PaymentCreateRequest> payments
) {}

public record SaleItemRequest(
    @NotNull @Positive Long productId,
    @NotNull @DecimalMin(value = "0.0001") BigDecimal quantity,
    @DecimalMin("0.0000") @DecimalMax("100.0000") BigDecimal discountRate
) {}

public record PaymentCreateRequest(
    @NotNull PaymentMethod paymentMethod,
    @NotNull @DecimalMin(value = "0.0001") BigDecimal amount,
    @Size(max = 100) String referenceNumber
) {}
```

The service applies defaults (`discountRate=0`, null optional collections to empty only if the binding contract explicitly allows it), trims references/notes, rejects duplicate product IDs, enforces quantity/rate/amount precision and supported DECIMAL range, and validates initial payment sum against the computed total. Initial payments and the sale are persisted in the sale transaction.

`SaleResponse` contains sale ID, invoice number, sale status, payment status, sale date, optional customer ID and snapshot display name, cashier ID/display name, currency, immutable totals, amount paid/due, item responses, payment responses, and created/updated timestamps. It contains no entity relation or password/role internals.

`SaleSearchCriteria` supports optional `customerId`, `cashierId`, `status`, `paymentStatus`, inclusive `from`/`to` instants, page, size, and sort. Pagination is `page >= 0`, `1 <= size <= 100`; sort is allowlisted to `saleDate`, `invoiceNumber`, `totalAmount`, and `createdAt`, with `saleDate,desc` default and `id,desc` tie-breaker.

## 20.10 REST API Contract

Base path: `/api/sales`.

| Method and path | Behavior | Success |
|---|---|---|
| `POST /api/sales` | Create sale, deduct inventory, optionally record initial tenders; requires `Idempotency-Key` | `201 SaleResponse`, `Location: /api/sales/{id}` |
| Replayed identical `POST /api/sales` | Return the original committed sale | `200 SaleResponse` |
| `GET /api/sales` | Paginated filtered search | `200 PageResponse<SaleResponse>` |
| `GET /api/sales/{id}` | Read sale and payment summary | `200 SaleResponse` |
| `POST /api/sales/{id}/payments` | Record an additional tender; requires `Idempotency-Key` | `201 PaymentResponse`; identical replay `200` |
| `GET /api/sales/{id}/invoice` | Canonical invoice snapshot | `200 InvoiceResponse` |
| `GET /api/sales/{id}/invoice.pdf` | Render snapshot as downloadable PDF | `200 application/pdf` |

There is no sale update/delete, line edit, payment update/delete, generic stock mutation, or cancellation endpoint. Invalid states/amounts use the shared `ErrorResponse` contract:

| Failure | Status/code |
|---|---|
| Malformed request, invalid precision, date range, status, or sort | `400 VALIDATION_FAILED` |
| Missing sale, customer, or product | `404 RESOURCE_NOT_FOUND` |
| Inactive customer/product, insufficient available stock, or overpayment | `409` with stable codes such as `SALE_CUSTOMER_INACTIVE`, `SALE_PRODUCT_INACTIVE`, `INVENTORY_STOCK_INSUFFICIENT`, `PAYMENT_EXCEEDS_AMOUNT_DUE` |
| Same idempotency key with different payload | `409 IDEMPOTENCY_KEY_REUSED` |
| Invoice number/database unique conflict or optimistic conflict | `409 DUPLICATE_RESOURCE` / `409 CONCURRENT_MODIFICATION` |
| Unauthenticated/unauthorized | `401 AUTHENTICATION_REQUIRED` / `403 ACCESS_DENIED` |

Add stable error codes through the existing exception types and `GlobalExceptionHandler`; do not return controller-specific JSON or raw database messages.

## 20.11 Authorization

Enforce with method-level `@PreAuthorize` under the existing `@EnableMethodSecurity` configuration:

| Operation | Roles |
|---|---|
| Create sale | `ADMIN`, `MANAGER`, `SALES_STAFF` |
| Apply non-zero line discount | `ADMIN`, `MANAGER` only; checked against authenticated authorities in the service |
| Read/list sale, payments, invoice/PDF | `ADMIN`, `MANAGER`, `SALES_STAFF` |
| Record payment | `ADMIN`, `MANAGER`, `SALES_STAFF` |
| Inventory deduction | Invoked only by the authorized sale transaction through `SalesInventoryPort`; no inventory REST endpoint for `SALE` |
| Customer history adapter | Invoked through the customer API's existing `ADMIN`, `SALES_STAFF` authorization; no separate public adapter endpoint |

`INVENTORY_STAFF` has no sales/customer access by default. Cashier/recorder IDs come from the JWT-authenticated `User`, never JSON or query parameters. Authorization failures remain `403`; do not disguise them as missing records.

## 20.12 Customer Sales-History Integration

Implement `SalesCustomerHistoryAdapter implements CustomerSalesHistoryReader` in the sales feature. Its repository query filters by `customer_id`, excludes `CANCELLED`, and returns the EPIC-06 contract fields `saleId`, `invoiceNumber`, `saleDate`, `status`, and persisted `totalAmount`. Include `COMPLETED`, `PARTIALLY_RETURNED`, and `RETURNED` sales, retaining the original invoice total after returns. Do not calculate net spend, refund values, or lifetime customer totals here.

The adapter applies database pagination, allowlisted sort (`saleDate`, `invoiceNumber`, `totalAmount`), and deterministic `id DESC` tie-breaking, returning `PageResponse<CustomerSaleSummaryResponse>`. `CustomerService.getSalesHistory` remains responsible for confirming the customer exists, including inactive customers, before delegating. Once this adapter is wired, the existing optional-port `501 NOT_IMPLEMENTED` path must be unreachable in application integration tests. Do not return an empty success page as a placeholder.

## 20.13 Testing Requirements

### `SaleServiceTest`

- Sale creation snapshots locked product names/SKUs, unit selling/cost prices, business settings, customer identity, tax rates, and calculated amounts.
- Backend calculation covers no discount, authorized discount, forbidden `SALES_STAFF` discount, zero/non-zero tax, multiple lines, and every rounding boundary.
- Client-supplied server-owned fields are rejected/ignored without changing persisted state.
- Missing/inactive customer and missing/inactive products fail before commit; walk-in sale with null customer succeeds.
- Duplicate product IDs, non-positive quantities/payments, excess precision/overflow, discounts/taxes outside `0..100`, and overpayment are rejected.
- Payment status and `amountPaid` are correct for unpaid, partial, and fully paid sales; payment cannot exceed the remaining due.
- Missing sale on detail/payment/invoice returns not found. Payment retries replay only for an identical request; conflicting key reuse fails.
- Invoice content uses persisted snapshots and does not change after product, customer, tax, or business-setting edits.
- Sale/item/payment writes and inventory port failure semantics are correct; service never writes inventory repositories directly.

### `SaleControllerTest`

Use `@WebMvcTest` with method security to verify:

- `201`, `200` replay, `200` reads, `400`, `404`, `409`, `401`, and `403` responses and shared error shape.
- Required/invalid idempotency headers, request Bean Validation, `Location`, pagination, date filters, status values, and sort allowlist.
- ADMIN/MANAGER/SALES_STAFF access and INVENTORY_STAFF denial; only ADMIN/MANAGER can apply non-zero discount.
- Unknown or server-owned JSON properties cannot set actor, product price, tax, totals, invoice number, status, or snapshots.
- Invoice JSON and PDF content types, attachment filename, and response fields; no JPA entities or credentials leak.
- No update/delete routes for completed sales or payments are exposed.

### `SaleRepositoryTest`

Use MySQL-compatible integration tests to verify:

- Unique invoice number and sale/payment idempotency keys, including multiple null legacy keys.
- Sale-item unique `(sale_id, product_id)`, FKs, amount/rate/quantity checks, and precision.
- Pageable SQL filtering by customer, cashier, sale/payment status, date range, and stable ordering.
- Locked sale updates serialize payment due calculation; concurrent payments cannot overpay.
- Existing sales rows remain readable after schema evolution and customer/product deactivation.

### `SaleInventoryTransactionTest`

Use real MySQL transactions/locking to verify:

- A successful sale commits sale, items, payments, inventory balance reduction, and one `SALE` movement per product together with the correct actor/reference/before/after values.
- A failure on any product, movement insert, payment insert, or invoice constraint rolls back every write and does not consume an invoice number.
- Two distinct concurrent sales cannot sell the same available units; one succeeds and the other fails without negative or reserved-stock consumption.
- Identical concurrent sale idempotency keys produce one sale, one set of payments, and one set of stock movements; conflicting payload reuse returns `409`.
- Product locks and balance locks are acquired in ascending product ID order; a sale with a missing balance is treated as zero stock.
- Concurrent payment requests against one sale serialize, and the sum can never exceed `total_amount`.

### Invoice and customer-history contract tests

- Invoice JSON/PDF use the same stored immutable sale snapshots and exact four-decimal amounts.
- Invoice number allocation is unique and ordered by the settings counter under concurrent creates.
- `SalesCustomerHistoryAdapter` returns actual database projections, excludes cancelled sales, retains returned/partially returned invoice totals, supports pagination/sort, and is reached through the existing customer port.
- Inactive customers remain eligible for historical reads but cannot be attached to a new sale.

## 20.14 Definition of Ready for EPIC-07

- [ ] Four-decimal quantity/money scale and `HALF_UP` monetary rounding are accepted.
- [ ] Global `business_settings.tax_rate` is the MVP tax authority; tax is exclusive and applied after line discount.
- [ ] Non-zero discounts are manager/admin-only; sales staff can create undiscounted sales.
- [ ] Completed sales may be unpaid or partially paid; overpayment is rejected and payment status is separate from sale/return status.
- [ ] Required create-sale and payment idempotency headers and replay semantics are accepted.
- [ ] `business_settings` remains a single settings row and its row lock is the invoice-counter authority.
- [ ] Existing `sales`, `sale_items`, and `payments` are evolved in place; schema backfill and existing-data compatibility are planned.
- [ ] Inventory implements `SalesInventoryPort` in the same transaction with product-then-balance lock ordering.
- [ ] Invoice snapshots and PDF rendering strategy are accepted; returns/refunds create separate EPIC-08 records rather than rewriting the invoice.
- [ ] `CustomerSalesHistoryReader` is implemented by sales and verified through the customer API.
- [ ] MySQL concurrency, idempotency, payment, invoice, authorization, and cross-feature transaction tests are included before EPIC-07 is considered complete.

# 21. Phase 5 Architecture — EPIC-08 Returns and Refunds

## 21.1 Scope and Boundaries

EPIC-08 adds return and refund commands to the sales domain. It extends the existing `sales_returns` and `sales_return_items` tables in `schema.sql`; it does not create a second sales or inventory ledger. Add a dedicated append-only refund table because one return may be refunded in multiple payouts.

The design preserves these boundaries:

- Sales owns return documents, returned quantities, return-value snapshots, refund records, and sale status transitions.
- Inventory owns balances and stock movements. Sales restores stock only through a new `SalesReturnInventoryPort` implemented by the inventory module.
- The original sale, sale items, invoice number, invoice snapshots, and original payment rows are never edited or deleted to represent a return.
- A return and any required `SALE_RETURN` movements commit or roll back together. A refund record is a separate command and transaction because the return may first reduce an unpaid balance before any money is payable back.
- `returned` describes how much of the sale's goods/value has been credited. `refunded` describes money actually paid back. These values are not interchangeable.

Use the existing four-decimal `DECIMAL(19,4)` quantity and money scale and `HALF_UP` rounding from EPIC-07. Reject quantities and amounts with more than four fractional digits; do not silently round request values.

## 21.2 Package Structure

Keep the feature under `sales`; returns and refunds are sales documents, not a new top-level business domain. Add:

```text
sales/
├── return/
│   ├── controller/
│   │   └── SalesReturnController.java
│   ├── dto/
│   │   ├── SalesReturnCreateRequest.java
│   │   ├── SalesReturnItemRequest.java
│   │   ├── SalesReturnResponse.java
│   │   ├── SalesReturnItemResponse.java
│   │   ├── RefundCreateRequest.java
│   │   └── RefundResponse.java
│   ├── entity/
│   │   ├── SalesReturn.java
│   │   ├── SalesReturnItem.java
│   │   ├── Refund.java
│   │   └── ReturnDisposition.java
│   ├── mapper/
│   │   └── SalesReturnMapper.java
│   ├── repository/
│   │   ├── SalesReturnRepository.java
│   │   ├── SalesReturnItemRepository.java
│   │   └── RefundRepository.java
│   └── service/
│       ├── SalesReturnService.java
│       ├── SalesReturnServiceImpl.java
│       ├── SalesReturnCommandWorker.java
│       └── SalesReturnRequestHasher.java
├── port/
│   ├── SalesReturnInventoryPort.java
│   └── SaleReturnStockLine.java
└── existing Sale, Payment, and sale service classes

inventory/
└── adapter/
    └── SalesReturnInventoryAdapter.java
```

Reuse the existing `PaymentMethod`, `Sale`, `SaleItem`, `SaleRepository`, `PageResponse<T>`, exception types, and shared `ErrorResponse`. Controllers accept and return DTOs only. Services own transaction boundaries and business rules; mappers do not query or calculate.

## 21.3 Entities and Schema Evolution

The current MySQL schema already defines `sales_returns` and `sales_return_items`, and `SaleStatus` already contains `PARTIALLY_RETURNED` and `RETURNED`. Evolve these definitions in place using the existing idempotent `schema.sql` initialization convention. Do not introduce Flyway for this epic.

### Sale aggregate additions

Add these server-maintained columns to `sales` and map them on `Sale`:

| Column | Type | Rule |
|---|---|---|
| `amount_returned` | `DECIMAL(19,4) NOT NULL DEFAULT 0.0000` | Sum of completed return-value credits; cannot exceed `total_amount`. |
| `amount_refunded` | `DECIMAL(19,4) NOT NULL DEFAULT 0.0000` | Sum of completed refund payouts; cannot exceed `amount_paid` or `amount_returned`. |

Update `Sale` through controlled methods such as `recordReturn(...)` and `recordRefund(...)`. Keep the original `total_amount`, `amount_paid`, invoice snapshots, and `Payment` rows unchanged. Update the existing payment command so new payments cannot collect value already credited by returns; the amount due is defined in section 21.4.

### `SalesReturn` / `sales_returns`

Retain the existing table and fields, with the following target contract:

| Column | Type | Rule |
|---|---|---|
| `id` | `BIGINT` identity | Primary key. |
| `sale_id` | `BIGINT NOT NULL` | FK to `sales.id`; returns belong to one sale. |
| `processed_by` | `BIGINT NOT NULL` | FK to `users.id`; authenticated actor, never request input. |
| `return_number` | `VARCHAR(50) NOT NULL UNIQUE` | Generated by the server as `RET-` plus a UUID; no shared counter lock. |
| `status` | Existing enum `COMPLETED`, `CANCELLED` | New records are `COMPLETED`; no cancel/edit endpoint is exposed. Ignore legacy `CANCELLED` rows in all aggregates. |
| `reason` | `VARCHAR(255) NOT NULL` | Required, trimmed, non-blank. |
| `return_value_amount` | `DECIMAL(19,4) NOT NULL DEFAULT 0.0000` | Sum of item credits calculated from the original sale snapshots; not necessarily money refunded. |
| `idempotency_key` | `VARCHAR(128) NULL UNIQUE` | Required by the API for new returns; nullable only for legacy rows. |
| `request_hash` | `CHAR(64) NULL` | SHA-256 of the canonical return request; present iff the key is present. |
| `returned_at` | `TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP` | Server time. |
| `version` | `BIGINT NOT NULL DEFAULT 0` | `@Version` protection in addition to row locking. |
| `created_at` | `TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP` | Database-managed. |

Rename the current header `refund_amount` column to `return_value_amount` with an `information_schema`-guarded `ALTER TABLE ... RENAME COLUMN` for existing installations. The current schema has no return service writing this column; if deployed data exists, audit and reconcile it before the rename rather than assuming it represents either a return credit or a cash payout.

### `SalesReturnItem` / `sales_return_items`

Retain the existing table and `quantity` field. Target fields and constraints:

| Column | Type | Rule |
|---|---|---|
| `id` | `BIGINT` identity | Primary key. |
| `sales_return_id` | `BIGINT NOT NULL` | FK to `sales_returns.id`. |
| `sale_item_id` | `BIGINT NOT NULL` | FK to the original immutable `sale_items.id`. |
| `product_id` | `BIGINT NOT NULL` | FK to `products.id`; must match the referenced sale item's product. |
| `quantity` | `DECIMAL(19,4) NOT NULL` | Positive returned quantity, capped against cumulative prior returns by the service under the sale lock. |
| `disposition` | `ENUM('RESTOCK','DO_NOT_RESTOCK') NOT NULL` | Explicit per-line decision. Only `RESTOCK` creates inventory movement. |
| `return_value_amount` | `DECIMAL(19,4) NOT NULL` | Immutable allocated value from the original sale item's `line_total`. |
| `created_at` | `TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP` | Database-managed. |

Rename the current item `refund_amount` column to `return_value_amount` with the same guarded migration. Add `UNIQUE(sales_return_id, sale_item_id)`, FKs, and checks for `quantity > 0` and `return_value_amount >= 0`. The service must verify `product_id` matches `sale_item_id`; use a composite FK only if the schema first adds a matching unique key to `sale_items` without disrupting its current `(sale_id, product_id)` constraint.

### `Refund` / `sales_return_refunds`

Create a separate append-only table so partial payouts and their methods remain auditable:

| Column | Type | Rule |
|---|---|---|
| `id` | `BIGINT` identity | Primary key. |
| `sales_return_id` | `BIGINT NOT NULL` | FK to the return being paid back. |
| `processed_by` | `BIGINT NOT NULL` | FK to `users.id`; authenticated actor. |
| `refund_number` | `VARCHAR(50) NOT NULL UNIQUE` | Server-generated `RF-` plus UUID. |
| `payment_method` | Existing payment enum | `CASH`, `CARD`, `BANK_TRANSFER`, or `OTHER`; no card credentials are stored. |
| `amount` | `DECIMAL(19,4) NOT NULL` | Positive, no greater than the currently refundable amount. |
| `reference_number` | `VARCHAR(100) NULL` | Optional external cash-desk or provider reference. |
| `idempotency_key` | `VARCHAR(128) NOT NULL UNIQUE` | Required for every refund command. |
| `request_hash` | `CHAR(64) NOT NULL` | Hash of return ID, method, amount, and normalized reference. |
| `refunded_at` | `TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP` | Server time; request cannot backdate a payout. |
| `created_at` | `TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP` | Database-managed. |

Add `CHECK(amount > 0)`, the idempotency key/hash consistency check, `INDEX(sales_return_id, refunded_at, id)`, and FKs to `sales_returns` and `users`. There are no update/delete operations for return items or refunds.

Use `ALTER TABLE ... ADD COLUMN IF NOT EXISTS` and unique/index creation supported by the current MySQL 8 schema conventions. Add checks with the existing `information_schema`-guarded prepared-DDL pattern. Backfill `sales.amount_returned` from completed return headers after reconciling any pre-existing values; initialize `amount_refunded` from refund records only if that table already exists, otherwise zero. Do not fabricate historical refund rows. Preserve nullable idempotency keys on legacy returns.

## 21.4 Return Quantity, Value, and Refund Rules

### Returned quantities and sale status

- A return may reference only a non-cancelled sale in `COMPLETED` or `PARTIALLY_RETURNED` state. A `RETURNED` sale is terminal; a `CANCELLED` sale cannot be returned.
- Each request line identifies a `saleItemId`, not a product or current catalog price. Reject duplicate sale-item IDs in one request.
- For each sale item, `remainingQuantity = soldQuantity - SUM(quantity)` across its completed returns. Require `0 < requestedQuantity <= remainingQuantity`.
- `COMPLETED → PARTIALLY_RETURNED` when some, but not all, sold quantities have been returned. `COMPLETED → RETURNED` when every original sale item is fully returned. `PARTIALLY_RETURNED` remains so after a partial return and becomes `RETURNED` only when all sale-item quantities are exhausted. Return status is based on quantities, including `DO_NOT_RESTOCK` lines, and never on refund completion.
- Reject a return that would exceed the original sale total or any line's remaining quantity. Return records and items are immutable after commit; corrections use a separately authorized compensating business process, not edits or deletion.

### Return-value calculation

Use the persisted `SaleItem.lineTotal`, which already contains the original unit price, discount, tax, and EPIC-07 rounding. Never read current product prices or recalculate current tax. For a non-final partial return line:

```text
lineReturnValue = HALF_UP_4(lineTotal × requestedQuantity ÷ soldQuantity)
```

When a request returns the full remaining quantity for that sale item, assign the remainder instead:

```text
lineReturnValue = original lineTotal - sum(previous completed return-value amounts for sale item)
```

This final-line rule prevents rounding drift from making cumulative return value exceed the persisted sale-line total. Sum line return values to `sales_returns.return_value_amount` and atomically add that amount to `sales.amount_returned`.

`RESTOCK` means the returned goods are sellable and should increase on-hand stock. `DO_NOT_RESTOCK` means damaged, expired, or otherwise unsellable goods; retain the return and credit but do not change inventory. Require the disposition explicitly for every line; it does not change quantity limits or return value.

### Refund and outstanding payment calculations

Return credit first offsets any unpaid sale balance. A refund payout is allowed only after the customer's net collected amount exceeds the sale's net value:

```text
netSaleValue = totalAmount - amountReturned
netCollected = amountPaid - amountRefunded
amountDue = max(0, netSaleValue - netCollected)
```

For a refund attached to one return, also calculate:

```text
returnCreditRemaining = return.returnValueAmount - sum(refunds already attached to this return)
refundLimit = min(refundableNow, max(0, returnCreditRemaining))
```

Require `0 < refund.amount <= refundLimit`. This prevents refunding money never collected and prevents refunding more than either the sale-wide overpayment or this return's unrefunded credit. A return may therefore have a positive return value and zero immediate refund when the sale was unpaid or partially paid. Later payments must use the same `amountDue` formula; they cannot collect against returned goods. Keep original `Payment` rows and invoice totals unchanged. Expose return credit and paid-back totals separately; do not label return value as a refund.

## 21.5 Transaction, Locking, and Inventory Boundary

Return creation is one database transaction:

```text
SalesReturnServiceImpl.createReturn
  -> validate idempotency key and request shape
  -> SalesReturnCommandWorker.createReturn @Transactional
       1. lock Sale using existing SaleRepository.findLockedById
       2. load immutable sale items and completed return aggregates
       3. validate remaining quantities and compute snapshot return values
       4. insert SalesReturn and SalesReturnItem rows
       5. update Sale.amountReturned and Sale.status
       6. call SalesReturnInventoryPort once with RESTOCK lines only
       7. append audit event in the same transaction
       8. commit all writes together
```

The sale row is the serialization point shared with EPIC-07 payment commands and other returns. Every operation that changes return totals, refund totals, payment totals, or sale status must acquire this lock before calculating its limits. Sale items are immutable after sale creation, so the locked sale plus database-side return aggregates protect quantity checks. Inventory calls then lock product rows in ascending product ID order and balance rows in ascending product ID order, preserving EPIC-05's global lock order. No inventory lock is held while acquiring the sale lock in another code path.

Add the sales-owned port:

```java
public interface SalesReturnInventoryPort {
    void restoreForReturn(
        Long saleId,
        Long salesReturnId,
        Long performedByUserId,
        List<SaleReturnStockLine> lines
    );
}

public record SaleReturnStockLine(Long productId, BigDecimal quantity) {}
```

The inventory adapter delegates to the inventory application service and uses `@Transactional(propagation = Propagation.MANDATORY)`. It validates positive four-decimal quantities, aggregates by product, sorts IDs ascending, locks products then balances, increases on-hand quantity, and writes one `SALE_RETURN` movement per product with positive quantity, `reference_type='SALES_RETURN'`, `reference_id=sales_return_id`, and the authenticated actor. A missing product is an error. An inactive product is allowed for restoration: this is a historical stock correction, not a new sale or purchase. `DO_NOT_RESTOCK` lines are omitted. Propagate every exception so return rows, sale status/totals, inventory balance, movement, and audit event roll back together.

For `Refund` creation, lock the parent sale first, then load/validate the return belongs to that sale, compute `refundableNow`, insert the immutable refund, update `Sale.amountRefunded`, and append an audit event in the same transaction. Refund processing does not call inventory. EPIC-08 records a completed cash-desk/provider refund; external payment-provider calls are out of scope. A future provider integration must use an outbox or equivalent post-commit workflow rather than hold database locks across a network call.

The existing EPIC-07 `SaleCommandWorker.recordPayment` must use `amountDue` above under its existing locked sale row. Return and refund commands must not call `SalesInventoryPort.deductForSale` or write `InventoryBalance`/`StockMovement` directly.

## 21.6 Idempotency and Number Generation

Both commands require an `Idempotency-Key` header of 36–128 characters; UUID is recommended. Keys are unique within their respective tables, so the same text may be used independently for a return and a refund. Store a SHA-256 request hash:

- Return hash: sale ID, normalized reason, and sale-item IDs sorted ascending with canonical quantities and dispositions.
- Refund hash: return ID, payment method, canonical amount, and normalized reference number.

An identical retry returns the original persisted response with `200 OK` and creates no second return, refund, inventory movement, aggregate update, or audit event. Reuse with a different hash returns `409 IDEMPOTENCY_KEY_REUSED`. The unique index is authoritative. Follow EPIC-07's outer replay facade plus transactional command worker: after a unique-key race, allow the losing transaction to roll back, then load and compare the committed record in a fresh read-only transaction. Do not query for a replay inside a transaction marked rollback-only.

Generate `return_number` and `refund_number` as `RET-{UUID}` and `RF-{UUID}`. Their unique constraints are the final collision guard. Do not use the invoice counter; returns and refunds must not consume invoice numbers.

## 21.7 Repositories and Service Contracts

### Repositories

```java
public interface SalesReturnRepository extends JpaRepository<SalesReturn, Long> {
    Optional<SalesReturn> findByIdempotencyKey(String key);
    Optional<SalesReturn> findDetailedByIdempotencyKey(String key);
    Optional<SalesReturn> findByIdAndSaleId(Long id, Long saleId);
    Page<SalesReturnProjection> findCompletedBySaleId(Long saleId, Pageable pageable);
}

public interface SalesReturnItemRepository extends Repository<SalesReturnItem, Long> {
    <S extends SalesReturnItem> S save(S item);
    List<ReturnedQuantityProjection> sumCompletedQuantitiesBySaleItemIds(List<Long> saleItemIds);
    @Query("select coalesce(sum(i.returnValueAmount), 0) from SalesReturnItem i "
        + "where i.saleItem.id = :saleItemId and i.salesReturn.status = 'COMPLETED'")
    BigDecimal sumReturnValueBySaleItemId(@Param("saleItemId") Long saleItemId);
}

public interface RefundRepository extends Repository<Refund, Long> {
    <S extends Refund> S save(S refund);
    Optional<Refund> findDetailedByIdempotencyKey(String key);
    Page<RefundProjection> findBySalesReturnId(Long returnId, Pageable pageable);
    @Query("select coalesce(sum(f.amount), 0) from Refund f where f.salesReturn.sale.id = :saleId")
    BigDecimal sumAmountBySaleId(@Param("saleId") Long saleId);
    @Query("select coalesce(sum(f.amount), 0) from Refund f where f.salesReturn.id = :returnId")
    BigDecimal sumAmountBySalesReturnId(@Param("returnId") Long returnId);
}
```

Import Spring Data's `@Query` and `@Param` for the aggregate methods above. Implement `findCompletedBySaleId` as an explicit query filtering `status='COMPLETED'`; return projections must not include legacy cancelled rows. Avoid loading all returns and summing in Java. Repository write surfaces must not expose destructive methods for return items or refunds. The existing `SaleRepository.findLockedById` is the lock source; add a detailed read query for sale items only if the existing entity graph does not safely load them.

### Service

```java
public interface SalesReturnService {
    SalesReturnCommandResult createReturn(Long saleId, SalesReturnCreateRequest request, String idempotencyKey);
    SalesReturnResponse getReturn(Long saleId, Long returnId);
    PageResponse<SalesReturnResponse> getReturns(Long saleId, int page, int size, String sort);
    RefundCommandResult createRefund(Long saleId, Long returnId, RefundCreateRequest request, String idempotencyKey);
    PageResponse<RefundResponse> getRefunds(Long saleId, Long returnId, int page, int size);
}
```

Write methods use the replay-facade/transactional-worker pattern. Reads use `@Transactional(readOnly = true)`. Validate page `>= 0`, size `1..100`, and allowlisted sort fields; default returns to `returnedAt,desc` and refunds to `refundedAt,desc`, with ID descending as a stable tie-breaker.

## 21.8 DTO Contracts

Use immutable records and reject unknown/server-managed JSON fields.

```java
public record SalesReturnCreateRequest(
    @NotBlank @Size(max = 255) String reason,
    @NotEmpty @Size(max = 100) List<@Valid SalesReturnItemRequest> items
) {}

public record SalesReturnItemRequest(
    @NotNull @Positive Long saleItemId,
    @NotNull @DecimalMin(value = "0.0001") BigDecimal quantity,
    @NotNull ReturnDisposition disposition
) {}

public record RefundCreateRequest(
    @NotNull PaymentMethod paymentMethod,
    @NotNull @DecimalMin(value = "0.0001") BigDecimal amount,
    @Size(max = 100) String referenceNumber
) {}
```

Validate four-decimal scale and `DECIMAL(19,4)` range in the service as well as Bean Validation. Do not accept product IDs, prices, return values, refund values, sale status, actor IDs, timestamps, numbers, or idempotency keys in JSON.

`SalesReturnResponse` contains return ID/number, sale ID/invoice number, status, reason, processed-by user ID/display name, `returnValueAmount`, returned timestamp, immutable item responses, and associated refund totals if requested by the detail projection. Each item response contains sale-item ID, product ID and original product name/SKU snapshots, sold quantity, previously returned quantity, this return quantity, disposition, and this item's return value. `RefundResponse` contains refund ID/number, return ID/number, payment method, amount, reference number, processed-by display identity, and refunded timestamp. Never return JPA entities or credentials.

## 21.9 REST API Contract

Base path: `/api/sales/{saleId}/returns`.

| Method and path | Behavior | Success |
|---|---|---|
| `POST /api/sales/{saleId}/returns` | Create return; requires `Idempotency-Key` | `201 SalesReturnResponse`, `Location: /api/sales/{saleId}/returns/{returnId}` |
| Replayed identical return POST | Return original committed return | `200 SalesReturnResponse` |
| `GET /api/sales/{saleId}/returns` | Paginated return history | `200 PageResponse<SalesReturnResponse>` |
| `GET /api/sales/{saleId}/returns/{returnId}` | Read return and item snapshots | `200 SalesReturnResponse` |
| `POST /api/sales/{saleId}/returns/{returnId}/refunds` | Record a payout; requires `Idempotency-Key` | `201 RefundResponse`, `Location: .../refunds/{refundId}` |
| Replayed identical refund POST | Return original committed refund | `200 RefundResponse` |
| `GET /api/sales/{saleId}/returns/{returnId}/refunds` | Paginated payout history | `200 PageResponse<RefundResponse>` |

No `PUT`, `PATCH`, or `DELETE` is exposed for returns, return items, or refunds. Validate that the return belongs to the sale in the path. For a return request, the server derives response status from cumulative returned quantities. Reject malformed keys, invalid status/sale, bad pagination/sort, and invalid quantity/value with the shared `ErrorResponse`.

Stable failure semantics:

| Failure | Status/code |
|---|---|
| Invalid DTO, precision, key, page, or sort | `400 VALIDATION_FAILED` |
| Missing sale, sale item, return, or product | `404 RESOURCE_NOT_FOUND` |
| Return against cancelled or fully returned sale; quantity exceeds remaining; invalid disposition rule | `409` with stable `SALE_RETURN_NOT_ALLOWED` or `SALE_RETURN_QUANTITY_EXCEEDED` |
| Refund exceeds currently refundable amount | `409 REFUND_EXCEEDS_REFUNDABLE_AMOUNT` |
| Idempotency key reused with another payload | `409 IDEMPOTENCY_KEY_REUSED` |
| Lock/version conflict | `409 CONCURRENT_MODIFICATION` |
| Unauthenticated/unauthorized | `401 AUTHENTICATION_REQUIRED` / `403 ACCESS_DENIED` |
| Inventory or audit persistence failure | Shared non-success error; the whole transaction rolls back |

## 21.10 Authorization and Audit

Apply method-level `@PreAuthorize` consistently on all return and refund endpoints:

| Operation | Roles |
|---|---|
| Create/read/list returns | `ADMIN`, `MANAGER`, `SALES_STAFF` |
| Record/read/list refunds | `ADMIN`, `MANAGER`, `SALES_STAFF` |
| Inventory restoration | Internal call from the authorized sales transaction only; no public inventory endpoint |
| Return/refund edit or deletion | Not exposed |

The authenticated principal supplies `processed_by` and inventory `performed_by`; never accept an actor from the request. Inventory staff do not independently issue customer returns or refunds. The frontend is not an authorization boundary.

The backlog requires return actions to be audited. Write `SALE_RETURN_CREATED` and `SALE_REFUND_RECORDED` events through the shared append-only audit writer in the same database transaction. The schema already has `audit_logs`; if the common Java writer is not yet available, add one small shared writer/repository against that table rather than a returns-specific audit table. Include actor, entity type/ID, return or refund number, sale ID, quantities/disposition or payout amount/method, and timestamp; do not log payment credentials or unnecessary customer contact data. An idempotent replay does not add another audit row.

## 21.11 Testing Requirements

### `SalesReturnServiceTest`

- Create a valid partial return and calculate return value from persisted sale-item snapshots.
- Full and final partial returns use the remainder rule and cumulative returned value never exceeds the sale line or sale total.
- Return quantity is capped by original sold quantity minus completed prior returns, including concurrent/previous partial returns.
- Duplicate sale-item lines, zero/negative/excess-scale quantity, invalid reason/disposition, missing item/sale, cancelled sale, and already-returned sale are rejected.
- Status transitions cover `COMPLETED → PARTIALLY_RETURNED`, `COMPLETED → RETURNED`, `PARTIALLY_RETURNED → PARTIALLY_RETURNED`, and `PARTIALLY_RETURNED → RETURNED`; status is independent of refund and restock disposition.
- `RESTOCK` calls the inventory port once with correct product quantities; `DO_NOT_RESTOCK` does not. The service never writes inventory repositories directly.
- Refund limit is zero for unpaid/underpaid sales until return credit exceeds the unpaid balance; each payout is additionally capped by that return's remaining credit. Partial and full payouts update `amount_refunded` and reject excess or repeated refunds.
- Payment due after returns uses `max(0, totalAmount - amountReturned - amountPaid + amountRefunded)`.
- Actor is resolved from authentication; immutable return/refund rows cannot be edited or deleted through service operations.
- Identical idempotency replay returns the original; changed-payload reuse conflicts; unique-index races are resolved after transaction rollback.
- Audit events are persisted exactly once with the command and roll back on command failure.

### `SalesReturnControllerTest`

Use `@WebMvcTest` with method security. Verify `201`, replay `200`, `400`, `404`, `409`, `401`, and `403`; `Location` headers; DTO/error shape; required idempotency headers; validation and unknown-property rejection; paging/sort allowlists; and that no update/delete routes exist. Verify ADMIN, MANAGER, and SALES_STAFF access, and deny INVENTORY_STAFF and unauthenticated callers.

### `SalesReturnRepositoryTest`

Use MySQL-compatible integration tests to verify FKs, unique return/refund numbers and idempotency keys, unique return item per sale item, check constraints, nullable legacy keys, projections, pagination, status-filtered aggregates, and `@Version` behavior. Verify schema evolution preserves existing sales and return rows and does not fabricate refund history.

### `SalesReturnInventoryTransactionTest`

Use real MySQL transactions/locking to verify:

- A successful return commits header/items, sale aggregates/status, inventory balance, `SALE_RETURN` movement, and audit event together.
- `DO_NOT_RESTOCK` creates no movement; `RESTOCK` creates one movement per product with positive quantity, correct actor/reference/reason, and exact before/after equation.
- Inactive products can receive historical returned stock; missing products fail.
- An inventory constraint/adapter failure rolls back every return-side write and audit record.
- Concurrent returns for the same sale cannot exceed sold quantity or double-credit value; sale locking serializes the commands.
- Concurrent refund commands cannot exceed the refundable amount; concurrent payment and refund/return commands serialize through the same sale lock.
- Idempotent retries and unique-key races never create duplicate stock movements, refund rows, or audit events.

## 21.12 Definition of Ready for EPIC-08

- [ ] Existing return tables are evolved in place; `refund_amount` is reconciled and renamed to the unambiguous `return_value_amount` meaning.
- [ ] `RESTOCK` and `DO_NOT_RESTOCK` are the accepted per-line disposition values.
- [ ] Partial return-value allocation uses persisted `line_total`, four-decimal `HALF_UP`, and the final-remainder rule.
- [ ] Return credit offsets unpaid balance before any cash refund is allowed; refund limit and payment due use the formulas in section 21.4.
- [ ] EPIC-07 payment recording uses the net amount-due formula and preserves the immutable original invoice/payment history.
- [ ] Sale statuses derive only from returned quantities; `RETURNED` is terminal and does not depend on payout completion.
- [ ] Returns and refunds require separate idempotency keys, hashes, unique indexes, and replay-after-rollback handling.
- [ ] `SalesReturnInventoryPort` uses mandatory transaction propagation and EPIC-05 product-then-balance lock order; inactive historical products may be restocked.
- [ ] Sales return/refund authorization and same-transaction audit writing are accepted.
- [ ] MySQL schema-evolution, concurrency, idempotency, refund-limit, audit, and inventory rollback tests are included before EPIC-08 is considered complete.

# 22. Phase 5 Architecture — EPIC-09 Dashboard, Reporting, and Analytics

## 22.1 Scope, Boundaries, and Key Trade-Offs

EPIC-09 delivers a **strictly read-only** analytics and reporting module covering:

1. **US-09.1** — Executive dashboard KPIs and recent activity (`GET /api/dashboard`).
2. **US-09.2** — Time-bucketed sales trends (`DAY`, `WEEK`, `MONTH`) with zero-filled empty periods and consistent time-zone handling.
3. **US-09.3** — All nine MVP operational and financial reports (sales summary, product-wise sales, inventory stock, low-stock products, purchase history, supplier transactions, sales returns, gross profit summary, stock movements).
4. **US-09.4** — Filter-aware CSV streaming export for all reports and PDF export for the highest-priority reports.

### Architectural boundaries

- **Read-only CQRS-lite module:** `reporting` never mutates domain tables, never invokes command services, and never acquires write or pessimistic locks.
- **No entity hydration:** Reporting queries project directly from MySQL into immutable Java `record` DTOs. They never return JPA entities.
- **Single source of truth:** All numbers derive from persisted transactional tables (`sales`, `sale_items`, `sales_returns`, `sales_return_items`, `sales_return_refunds`, `purchase_orders`, `purchase_order_items`, `goods_receipts`, `inventory_balances`, `stock_movements`, `products`, `categories`, `suppliers`, `business_settings`). No parallel summary tables or caches are introduced in MVP.
- **Boring technology choices & trade-offs:**
  - **`NamedParameterJdbcTemplate` over JPQL/Criteria for analytics:** JPQL struggles with multi-table pre-aggregated subqueries, `UNION ALL`, and deterministic `DECIMAL` math without risking Hibernate N+1 or join fan-out. Plain parameterized SQL via `NamedParameterJdbcTemplate` gives exact query plans, zero entity-manager overhead, and clean chunked reads for CSV streaming. Trade-off: SQL strings are verified by MySQL integration tests rather than Hibernate metamodel compilation.
  - **UTC-hour SQL bucketing + Java `ZoneId` roll-up over MySQL `CONVERT_TZ`:** MySQL's `CONVERT_TZ(ts, 'UTC', 'Asia/Colombo')` silently returns `NULL` on installations where `mysql_tzinfo_to_sql` has not been loaded. Grouping timestamps by UTC hour in SQL (bounded by the 366-day max range -> at most 8,784 rows) and rolling up into `DAY`/`WEEK`/`MONTH` buckets in Java using `java.time.ZoneId` is 100% DST-accurate, portable across every MySQL 8 setup, and trivially unit-testable.
  - **Apache PDFBox 3.0.5 (already in `pom.xml`) over JasperReports/iText:** Zero new dependencies, consistent with EPIC-07 invoice PDFs, and predictable memory behavior.
  - **No Redis / materialized views yet (Rule of Three):** At single-business MVP scale, properly indexed read-only MySQL 8 queries complete in milliseconds. Materialized summaries can be introduced later only if real query telemetry justifies the write-path complexity.

## 22.2 Package Structure

Add a dedicated top-level `reporting` feature package under `com.smartstock.backend`:

```text
backend/src/main/java/com/smartstock/backend/reporting/
├── controller/
│   ├── DashboardController.java
│   └── ReportController.java
├── dto/
│   ├── common/
│   │   ├── DateRangeCriteria.java
│   │   ├── ReportFormat.java                 # CSV, PDF
│   │   ├── TrendGranularity.java             # DAY, WEEK, MONTH
│   │   └── ReportMetadataResponse.java       # generatedAt, from, to, timezone, currencyCode
│   ├── dashboard/
│   │   ├── DashboardResponse.java
│   │   ├── DashboardKpiResponse.java
│   │   ├── RecentTransactionResponse.java
│   │   ├── SalesTrendResponse.java
│   │   └── SalesTrendPointResponse.java
│   └── report/
│       ├── SalesSummaryReportResponse.java
│       ├── SalesSummaryRowResponse.java
│       ├── ProductSalesRowResponse.java
│       ├── InventoryStockRowResponse.java
│       ├── InventoryStockSummaryResponse.java
│       ├── LowStockProductRowResponse.java
│       ├── PurchaseHistoryRowResponse.java
│       ├── SupplierTransactionRowResponse.java
│       ├── SalesReturnReportRowResponse.java
│       ├── GrossProfitReportResponse.java
│       ├── GrossProfitPeriodRowResponse.java
│       └── StockMovementReportRowResponse.java
├── export/
│   ├── CsvReportWriter.java
│   ├── PdfReportRenderer.java
│   └── ReportExportService.java
├── repository/
│   ├── DashboardQueryRepository.java
│   ├── SalesReportQueryRepository.java
│   ├── InventoryReportQueryRepository.java
│   ├── PurchasingReportQueryRepository.java
│   └── StockMovementReportQueryRepository.java
└── service/
    ├── DashboardService.java
    ├── DashboardServiceImpl.java
    ├── ReportService.java
    ├── ReportServiceImpl.java
    ├── ReportingDateRangeResolver.java
    └── ReportingPeriodGenerator.java
```

Reuse existing `PageResponse<T>`, `ErrorCode`, `InvalidRequestException`, `BusinessRuleException`, `GlobalExceptionHandler`, and `BusinessSettingsRepository` (for `currency_code` and `business_name` in report headers).

## 22.3 Financial Definitions, Queries, and Aggregations

All monetary and quantity results use `BigDecimal` scaled to **4 decimal places** (`DECIMAL(19,4)`, `RoundingMode.HALF_UP`), matching EPIC-07 and EPIC-08. Percentages (e.g., `grossMarginPercent`) use 4-decimal `HALF_UP` scale.

### Global Status & Anti-Fan-Out Rules

1. **Sales inclusion:** Include `sales.status IN ('COMPLETED', 'PARTIALLY_RETURNED', 'RETURNED')`; always exclude `CANCELLED`.
2. **Returns inclusion:** Include `sales_returns.status = 'COMPLETED'`; always exclude legacy `CANCELLED` rows.
3. **Purchase orders inclusion:**
   - **Outstanding POs:** `purchase_orders.status IN ('SUBMITTED', 'PARTIALLY_RECEIVED')`.
   - **Supplier spend / purchase history:** Exclude `CANCELLED` from spend totals unless the user explicitly filters by `status=CANCELLED` in purchase history.
4. **Preventing join multiplication (fan-out):** Never flat-join `sales` -> `sale_items` -> `sales_return_items` -> `sales_return_refunds` in a single `GROUP BY`. Pre-aggregate child tables in MySQL 8 CTEs or derived subqueries keyed by `sale_id`, `sale_item_id`, or `sales_return_id` before joining.
5. **Missing inventory balances:** Always use `products LEFT JOIN inventory_balances` with `COALESCE(ib.quantity_on_hand, 0.0000)` and `COALESCE(ib.quantity_reserved, 0.0000)` so products with no balance row yet are accurately counted as zero stock and out of stock.

### A. Dashboard KPIs (`US-09.1`)

| KPI | Scope | Exact Formula / Source |
|---|---|---|
| `totalGrossSales` | Period (`sale_date`) | `COALESCE(SUM(s.total_amount), 0)` where `s.status <> 'CANCELLED'` |
| `totalReturnsCredited` | Period (`returned_at`) | `COALESCE(SUM(r.return_value_amount), 0)` where `r.status = 'COMPLETED'` and `r.returned_at` in period |
| `totalNetSales` | Period | `totalGrossSales - totalReturnsCredited` |
| `completedSalesCount` | Period (`sale_date`) | `COUNT(s.id)` where `s.status <> 'CANCELLED'` |
| `grossProfitEstimate` | Period | `netRevenueExTax - netCogs` (defined in Gross Profit formula below) |
| `inventoryValuation` | Point-in-time (live) | `COALESCE(SUM(COALESCE(ib.quantity_on_hand, 0) * p.cost_price), 0)` where `p.is_active = TRUE` |
| `lowStockCount` | Point-in-time (live) | `COUNT(p.id)` where `p.is_active = TRUE` and `COALESCE(ib.quantity_on_hand, 0) <= p.reorder_level` |
| `outOfStockCount` | Point-in-time (live) | `COUNT(p.id)` where `p.is_active = TRUE` and `COALESCE(ib.quantity_on_hand, 0) = 0` *(subset of `lowStockCount` per US-05.4)* |
| `outstandingPurchaseOrdersCount` | Point-in-time (live) | `COUNT(po.id)` where `po.status IN ('SUBMITTED', 'PARTIALLY_RECEIVED')` |
| `outstandingPurchaseOrdersValue` | Point-in-time (live) | `COALESCE(SUM(po.total_amount), 0)` where `po.status IN ('SUBMITTED', 'PARTIALLY_RECEIVED')` |
| `recentTransactions` | Latest N (default 10, max 25) | `UNION ALL` of top N from `sales` (`SALE`), `sales_returns` (`SALES_RETURN`), and `goods_receipts` (`GOODS_RECEIPT`) ordered by `occurred_at DESC, reference_id DESC` |

> **Period-attribution trade-off (Returns):** Attributing returns by `sales_returns.returned_at` (accounting-period basis) rather than `sales.sale_date` ensures closed prior periods do not silently change when a customer returns an item next month. All period-based sales, trend, and gross profit queries use `sale_date` for sales and `returned_at` for returns.

### B. Gross Profit Estimate Formula (`US-09.1` & `US-09.3`)

Because FIFO/batch valuation is explicitly deferred out of MVP (`BA_Agile_Backlog.md`), gross profit uses the immutable `sale_items.cost_price` snapshot captured at the time of sale:

```text
grossRevenueExTax     = SUM(si.line_subtotal - si.discount_amount)        [sales in period, status <> 'CANCELLED']
grossCogs             = SUM(si.quantity * si.cost_price)                  [sales in period, status <> 'CANCELLED']

returnedRevenueExTax  = SUM(
    HALF_UP_4((si.line_subtotal - si.discount_amount) * sri.quantity / si.quantity)
)                                                                         [completed returns with returned_at in period]

restockedCogs         = SUM(
    CASE WHEN sri.disposition = 'RESTOCK'
         THEN sri.quantity * si.cost_price
         ELSE 0.0000
    END
)                                                                         [completed returns with returned_at in period]

netRevenueExTax       = grossRevenueExTax - returnedRevenueExTax
netCogs               = grossCogs - restockedCogs
grossProfitEstimate   = netRevenueExTax - netCogs
grossMarginPercent    = (netRevenueExTax == 0)
                        ? 0.0000
                        : HALF_UP_4((grossProfitEstimate / netRevenueExTax) * 100)
```

*Why `RESTOCK` vs `DO_NOT_RESTOCK` matters:* When damaged goods are returned as `DO_NOT_RESTOCK`, revenue is reversed, but the cost of goods is not recovered back into sellable inventory — so `netCogs` stays higher and gross profit accurately reflects the shrinkage/loss.

### C. Sales Trends (`US-09.2`) & All 9 MVP Reports (`US-09.3`)

| # | Report | Source Tables | Grouping / Granularity | Key Output Columns |
|---|---|---|---|---|
| 1 | **Sales Summary / Trends** | `sales`, `sales_returns`, `sales_return_refunds` | `DAY`, `WEEK` (ISO Mon–Sun), or `MONTH` in requested `timezone`; **empty buckets zero-filled** | `periodKey`, `periodStart`, `periodEnd`, `salesCount`, `grossSales`, `discountTotal`, `taxTotal`, `returnsCredited`, `netSales`, `amountCollected`, `refundsPaid`, `netCollected` |
| 2 | **Product-wise Sales** | `sale_items` JOIN `sales` JOIN `products` LEFT JOIN `categories` + pre-aggregated `sales_return_items` | Grouped by `product_id` (paginated) | `productId`, `sku`, `productName`, `categoryName`, `unitsSold`, `unitsReturned`, `netUnitsSold`, `grossRevenueExTax`, `taxAmount`, `grossSales`, `returnsCredited`, `netSales`, `estimatedCogs`, `grossProfitEstimate` |
| 3 | **Inventory Stock** | `products` LEFT JOIN `inventory_balances` LEFT JOIN `categories` | Per product (paginated) + summary header (`totalValuation`, `totalRetailValue`, `totalSkus`) | `productId`, `sku`, `barcode`, `productName`, `categoryName`, `unit`, `active`, `quantityOnHand`, `quantityReserved`, `availableQuantity`, `reorderLevel`, `costPrice`, `sellingPrice`, `stockValuation`, `stockStatus` (`IN_STOCK` / `LOW_STOCK` / `OUT_OF_STOCK`) |
| 4 | **Low-Stock Products** | `products` LEFT JOIN `inventory_balances` LEFT JOIN `categories` | Active products where `COALESCE(quantity_on_hand, 0) <= reorder_level` (paginated) | `productId`, `sku`, `productName`, `categoryName`, `quantityOnHand`, `availableQuantity`, `reorderLevel`, `shortfallQuantity` (`GREATEST(0, reorder_level - quantity_on_hand)`), `stockStatus` (`LOW_STOCK` / `OUT_OF_STOCK`), `costPrice`, `estimatedReorderCost` |
| 5 | **Purchase History** | `purchase_orders` JOIN `suppliers` JOIN `users` + pre-aggregated `purchase_order_items` | Per PO (paginated) | `purchaseOrderId`, `orderNumber`, `supplierId`, `supplierName`, `status`, `orderDate`, `expectedDate`, `itemCount`, `totalOrderedQuantity`, `totalReceivedQuantity`, `subtotal`, `taxAmount`, `totalAmount`, `createdByUsername` |
| 6 | **Supplier Transactions** | `suppliers` LEFT JOIN pre-aggregated `purchase_orders` + pre-aggregated `goods_receipts` | Grouped by `supplier_id` (paginated) | `supplierId`, `supplierName`, `active`, `totalOrderCount`, `outstandingOrderCount`, `receivedOrderCount`, `cancelledOrderCount`, `totalOrderedAmount`, `outstandingAmount`, `goodsReceiptCount`, `lastOrderDate` |
| 7 | **Sales Returns** | `sales_returns` JOIN `sales` JOIN `users` + pre-aggregated `sales_return_items` + pre-aggregated `sales_return_refunds` | Per completed return (paginated) | `returnId`, `returnNumber`, `saleId`, `invoiceNumber`, `returnedAt`, `reason`, `processedByUsername`, `totalReturnedQuantity`, `restockedQuantity`, `nonRestockedQuantity`, `returnValueAmount`, `refundedAmount`, `unrefundedCredit` |
| 8 | **Gross Profit Summary** | `sales`, `sale_items`, `sales_returns`, `sales_return_items` | Overall summary totals + time-bucketed breakdown (`DAY`/`WEEK`/`MONTH`, zero-filled) | Summary + per-period: `grossRevenueExTax`, `returnedRevenueExTax`, `netRevenueExTax`, `grossCogs`, `restockedCogs`, `netCogs`, `grossProfitEstimate`, `grossMarginPercent` |
| 9 | **Stock Movements** | `stock_movements` JOIN `products` JOIN `users` | Per movement row (paginated) | `movementId`, `createdAt`, `productId`, `sku`, `productName`, `movementType`, `quantity`, `quantityBefore`, `quantityAfter`, `referenceType`, `referenceId`, `reason`, `performedByUsername` |

## 22.4 Filtering, Date-Range, Time-Zone, and Pagination Rules

### Date-range and time-zone semantics

- **Inputs:** `from` (`LocalDate`, ISO `yyyy-MM-dd`), `to` (`LocalDate`, ISO `yyyy-MM-dd`), `timezone` (IANA zone ID, e.g., `UTC`, `Asia/Colombo`; defaults to `UTC`).
- **Default range:** If both `from` and `to` are omitted, default to the last **30 inclusive calendar days** ending today in `timezone` (`[today - 29 days, today]`). If only one of `from` or `to` is provided, reject with `400 VALIDATION_FAILED`.
- **Half-open timestamp conversion:** For `TIMESTAMP` columns (`sale_date`, `returned_at`, `created_at`, `received_at`), `ReportingDateRangeResolver` converts inclusive calendar dates into `[startInstant, endInstantExclusive)`:
  ```text
  startInstant        = from.atStartOfDay(zoneId).toInstant()
  endInstantExclusive = to.plusDays(1).atStartOfDay(zoneId).toInstant()
  ```
  SQL predicates use `ts >= :startInstant AND ts < :endInstantExclusive` — index-friendly and free of millisecond boundary bugs.
- **DATE columns:** For `purchase_orders.order_date` (`DATE`), use `order_date >= :fromDate AND order_date <= :toDate`.
- **Guardrails:**
  - Reject `from.isAfter(to)` -> `400 VALIDATION_FAILED`.
  - Reject invalid IANA `timezone` -> `400 VALIDATION_FAILED`.
  - Reject spans exceeding **366 days** (`smartstock.reporting.max-date-range-days=366`) on date-ranged reports -> `400 VALIDATION_FAILED`.

### Filter parameters by report

| Report | Supported Filters |
|---|---|
| Dashboard | `from`, `to`, `timezone`, `recentLimit` (`1..25`, default `10`) |
| Sales Summary / Trends | `from`, `to`, `timezone`, `groupBy` (`DAY`, `WEEK`, `MONTH`; default `DAY`) |
| Product-wise Sales | `from`, `to`, `timezone`, `categoryId`, `productId`, `search` (SKU/name) |
| Inventory Stock | `categoryId`, `search` (SKU/name/barcode), `stockStatus` (`ALL`, `IN_STOCK`, `LOW_STOCK`, `OUT_OF_STOCK`), `active` (default `true`) |
| Low-Stock Products | `categoryId`, `search`, `outOfStockOnly` (default `false`) |
| Purchase History | `from`, `to`, `supplierId`, `status` |
| Supplier Transactions | `from`, `to`, `supplierId`, `active` (optional) |
| Sales Returns | `from`, `to`, `timezone`, `cashierId` (processedBy), `disposition` (`RESTOCK`, `DO_NOT_RESTOCK`), `search` (return/invoice number) |
| Gross Profit Summary | `from`, `to`, `timezone`, `groupBy` (`DAY`, `WEEK`, `MONTH`; default `DAY`), `categoryId` |
| Stock Movements | `from`, `to`, `timezone`, `productId`, `movementType`, `performedBy` |

### Pagination and sort allowlists

- Reuse `PageResponse<T>` for all tabular reports: `page >= 0` (default `0`), `1 <= size <= 100` (default `20`).
- Reject invalid `page`, `size`, unknown sort field, or invalid direction with `400 VALIDATION_FAILED`.
- Every query appends a deterministic tie-breaker (`id DESC` or `product_id ASC`) so page boundaries never drift or duplicate rows.

| Report | Allowlisted Sort Fields | Default Sort |
|---|---|---|
| Product-wise Sales | `netSales`, `unitsSold`, `grossProfitEstimate`, `productName`, `sku` | `netSales,desc` |
| Inventory Stock | `productName`, `sku`, `quantityOnHand`, `stockValuation` | `productName,asc` |
| Low-Stock Products | `shortfallQuantity`, `quantityOnHand`, `productName`, `sku` | `shortfallQuantity,desc` |
| Purchase History | `orderDate`, `orderNumber`, `totalAmount`, `status` | `orderDate,desc` |
| Supplier Transactions | `totalOrderedAmount`, `outstandingAmount`, `totalOrderCount`, `supplierName` | `totalOrderedAmount,desc` |
| Sales Returns | `returnedAt`, `returnValueAmount`, `returnNumber` | `returnedAt,desc` |
| Stock Movements | `createdAt`, `quantity`, `movementType` | `createdAt,desc` |

*(Time-series endpoints — Sales Summary/Trends and Gross Profit period breakdown — are naturally bounded to <= 366 rows and always ordered chronologically `periodStart ASC` without pagination.)*

## 22.5 Export and Response DTO Strategy

### Response DTO conventions

- Immutable Java `record`s only.
- Include `ReportMetadataResponse(Instant generatedAt, LocalDate from, LocalDate to, String timezone, String currencyCode)` on aggregate/summary responses (`DashboardResponse`, `SalesTrendResponse`, `SalesSummaryReportResponse`, `GrossProfitReportResponse`).
- Never include password hashes, JWT tokens, internal version numbers, or raw JPA entities.

### CSV Export (`US-09.4` — Primary Export Format)

- **Supported on all 9 MVP reports.**
- **Streaming architecture:** Controllers return `ResponseEntity<StreamingResponseBody>` with:
  - `Content-Type: text/csv; charset=UTF-8`
  - `Content-Disposition: attachment; filename="<report-slug>-<from>-to-<to>.csv"` (or `<report-slug>-<date>.csv` for point-in-time inventory reports)
  - `Cache-Control: no-store`
- **Bounded memory:** `ReportExportService` fetches rows in fixed batches (default `500` rows per query page) and flushes each batch through `CsvReportWriter` directly to the HTTP output stream. Never buffer an entire multi-thousand-row report in a `List` or `byte[]`.
- **Hard safety cap:** Enforce `smartstock.reporting.export.max-csv-rows=100000`. Check total count before starting the stream so overshooting returns a clean `409` (`REPORT_EXPORT_LIMIT_EXCEEDED`) instead of a truncated 200 CSV.
- **RFC 4180 + CSV Formula Injection Mitigation:** Quote fields containing commas, quotes, or newlines (doubling internal `"`). Prefix any text cell starting with `=`, `+`, `-`, `@`, `\t`, or `\r` with a leading single quote (`'`) to prevent spreadsheet formula execution.

### PDF Export (`US-09.4` — Highest-Priority Reports)

- **Library:** Existing `org.apache.pdfbox:pdfbox:3.0.5` via `PdfReportRenderer`.
- **MVP PDF-enabled reports (5 highest-priority):**
  1. `sales-summary`
  2. `product-sales`
  3. `inventory-stock`
  4. `low-stock`
  5. `gross-profit`
  *(Requesting `format=PDF` on the remaining 4 reports returns `501 NOT_IMPLEMENTED` via `FeatureNotImplementedException`, signaling CSV-only support cleanly.)*
- **Layout:** Business name from `business_settings`, report title, applied date range/filters, timezone, currency code, generation timestamp, KPI summary block, paginated tabular rows with repeating table headers, and page numbers (`Page X of Y`).
- **Safety cap:** Enforce `smartstock.reporting.export.max-pdf-rows=2000` before rendering; if exceeded, reject with `409` (`REPORT_EXPORT_LIMIT_EXCEEDED`) advising narrower filters or CSV export.

## 22.6 Read-Only Transaction, Schema Indexing, and Performance Strategy

### Transaction discipline

- Annotate `DashboardServiceImpl`, `ReportServiceImpl`, and `ReportExportService` read methods with `@Transactional(readOnly = true)`.
- Never call `SELECT ... FOR UPDATE` or acquire pessimistic locks in `reporting`.
- For streaming CSV exports, open a read-only transaction per batch (via `TransactionTemplate` with `setReadOnly(true)`) rather than holding one long-lived database transaction open while a slow client drains the HTTP stream. This protects connection pool availability and avoids InnoDB MVCC undo-log retention.

### Schema index additions (`schema.sql`)

Following SmartStock's idempotent `schema.sql` convention (no Flyway), add only the missing composite indexes that reporting queries directly hit:

```sql
ALTER TABLE sales_returns ADD INDEX IF NOT EXISTS idx_sales_returns_status_returned_at (status, returned_at);
ALTER TABLE sales_return_refunds ADD INDEX IF NOT EXISTS idx_sales_return_refunds_refunded_at (refunded_at);
ALTER TABLE products ADD INDEX IF NOT EXISTS idx_products_active_category_name (is_active, category_id, name);
ALTER TABLE stock_movements ADD INDEX IF NOT EXISTS idx_stock_movements_created_id (created_at, id);
```

Existing indexes already support the remaining paths:
- `sales`: `idx_sales_status_date (status, sale_date)`, `idx_sales_sale_date (sale_date)`
- `sale_items`: `uk_sale_items_sale_product (sale_id, product_id)`, `idx_sale_items_product (product_id)`
- `purchase_orders`: `idx_purchase_orders_status_date (status, order_date)`, `idx_purchase_orders_supplier_date (supplier_id, order_date)`
- `stock_movements`: `idx_stock_movements_product_date (product_id, created_at)`, `idx_stock_movements_type_date (movement_type, created_at)`

## 22.7 Repositories and Service Contracts

### Query Repositories (`NamedParameterJdbcTemplate`)

- `DashboardQueryRepository`:
  - `fetchSalesAndReturnsSummary(Instant start, Instant endExclusive)`
  - `fetchGrossProfitTotals(Instant start, Instant endExclusive, Long categoryId)`
  - `fetchLiveInventorySnapshot()` (valuation, low-stock count, out-of-stock count)
  - `fetchOutstandingPurchaseOrderSnapshot()`
  - `fetchRecentTransactions(int limit)`
  - `fetchHourlySalesAndReturns(Instant start, Instant endExclusive)` (for timezone-safe trend roll-up)
- `SalesReportQueryRepository`:
  - `fetchHourlySalesSummary(Instant start, Instant endExclusive)`
  - `fetchHourlyGrossProfit(Instant start, Instant endExclusive, Long categoryId)`
  - `findProductSales(ProductSalesCriteria criteria, Pageable pageable)` + `countProductSales(...)`
  - `findSalesReturns(SalesReturnReportCriteria criteria, Pageable pageable)` + `countSalesReturns(...)`
- `InventoryReportQueryRepository`:
  - `findInventoryStock(InventoryStockCriteria criteria, Pageable pageable)` + `countInventoryStock(...)` + `fetchInventoryStockSummary(...)`
  - `findLowStockProducts(LowStockCriteria criteria, Pageable pageable)` + `countLowStockProducts(...)`
- `PurchasingReportQueryRepository`:
  - `findPurchaseHistory(PurchaseHistoryCriteria criteria, Pageable pageable)` + `countPurchaseHistory(...)`
  - `findSupplierTransactions(SupplierTransactionCriteria criteria, Pageable pageable)` + `countSupplierTransactions(...)`
- `StockMovementReportQueryRepository`:
  - `findStockMovements(StockMovementReportCriteria criteria, Pageable pageable)` + `countStockMovements(...)`

### Service Interfaces

```java
public interface DashboardService {
    DashboardResponse getDashboard(LocalDate from, LocalDate to, String timezone, Integer recentLimit);
    SalesTrendResponse getSalesTrends(LocalDate from, LocalDate to, TrendGranularity groupBy, String timezone);
}

public interface ReportService {
    SalesSummaryReportResponse getSalesSummary(LocalDate from, LocalDate to, TrendGranularity groupBy, String timezone);
    PageResponse<ProductSalesRowResponse> getProductSales(ProductSalesCriteria criteria);
    InventoryStockReportResponse getInventoryStock(InventoryStockCriteria criteria);
    PageResponse<LowStockProductRowResponse> getLowStockProducts(LowStockCriteria criteria);
    PageResponse<PurchaseHistoryRowResponse> getPurchaseHistory(PurchaseHistoryCriteria criteria);
    PageResponse<SupplierTransactionRowResponse> getSupplierTransactions(SupplierTransactionCriteria criteria);
    PageResponse<SalesReturnReportRowResponse> getSalesReturns(SalesReturnReportCriteria criteria);
    GrossProfitReportResponse getGrossProfitSummary(LocalDate from, LocalDate to, TrendGranularity groupBy, String timezone, Long categoryId);
    PageResponse<StockMovementReportRowResponse> getStockMovements(StockMovementReportCriteria criteria);
}
```

## 22.8 REST API Contract

### Dashboard endpoints (`/api/dashboard`)

| Method & Path | Description | Success Response |
|---|---|---|
| `GET /api/dashboard` | KPIs + live stock/PO snapshots + recent transactions (`from`, `to`, `timezone`, `recentLimit`) | `200 OK` `DashboardResponse` |
| `GET /api/dashboard/sales-trends` | Zero-filled sales trend series (`from`, `to`, `groupBy`, `timezone`) | `200 OK` `SalesTrendResponse` |

### Report & Export endpoints (`/api/reports`)

Every report exposes a JSON endpoint and a sibling `/export?format=CSV|PDF` endpoint accepting the **exact same filter query parameters** (excluding `page`/`size` on export):

| Report | JSON Endpoint (`200 OK`) | Export Endpoint (`200 OK`) | PDF Support |
|---|---|---|---|
| Daily/weekly/monthly sales | `GET /api/reports/sales-summary` | `GET /api/reports/sales-summary/export?format=CSV\|PDF` | Yes |
| Product-wise sales | `GET /api/reports/product-sales` | `GET /api/reports/product-sales/export?format=CSV\|PDF` | Yes |
| Inventory stock | `GET /api/reports/inventory-stock` | `GET /api/reports/inventory-stock/export?format=CSV\|PDF` | Yes |
| Low-stock products | `GET /api/reports/low-stock` | `GET /api/reports/low-stock/export?format=CSV\|PDF` | Yes |
| Purchase history | `GET /api/reports/purchase-history` | `GET /api/reports/purchase-history/export?format=CSV` | CSV only (`501` for PDF) |
| Supplier transactions | `GET /api/reports/supplier-transactions` | `GET /api/reports/supplier-transactions/export?format=CSV` | CSV only (`501` for PDF) |
| Sales returns | `GET /api/reports/sales-returns` | `GET /api/reports/sales-returns/export?format=CSV` | CSV only (`501` for PDF) |
| Gross profit summary | `GET /api/reports/gross-profit` | `GET /api/reports/gross-profit/export?format=CSV\|PDF` | Yes |
| Stock movements | `GET /api/reports/stock-movements` | `GET /api/reports/stock-movements/export?format=CSV` | CSV only (`501` for PDF) |

### Error semantics (shared `ErrorResponse` via `GlobalExceptionHandler`)

| Failure | Status & Code |
|---|---|
| Half-specified date range, `from > to`, range > 366 days, invalid timezone/granularity/format/sort/pagination | `400 VALIDATION_FAILED` |
| Unauthenticated request | `401 AUTHENTICATION_REQUIRED` |
| Role lacks permission for endpoint | `403 ACCESS_DENIED` |
| Export row count exceeds CSV/PDF safety limit | `409 REPORT_EXPORT_LIMIT_EXCEEDED` |
| PDF requested for a CSV-only report | `501 NOT_IMPLEMENTED` |

## 22.9 Authorization Matrix

Enforce server-side via `@PreAuthorize` under `@EnableMethodSecurity` (`SecurityConfig.java`), aligned with US-01.4:

| Endpoint Group | `ADMIN` | `MANAGER` | `INVENTORY_STAFF` | `SALES_STAFF` |
|---|:---:|:---:|:---:|:---:|
| Dashboard KPIs & Sales Trends | Allow | Allow | Deny (`403`) | Deny (`403`) |
| Sales Summary, Product Sales, Sales Returns, Gross Profit (JSON & Export) | Allow | Allow | Deny (`403`) | Deny (`403`) |
| Purchase History, Supplier Transactions (JSON & Export) | Allow | Allow | Deny (`403`) | Deny (`403`) |
| Inventory Stock, Low-Stock Products, Stock Movements (JSON & Export) | Allow | Allow | Allow | Deny (`403`) |

*Rationale:* Financial/margin/revenue and supplier spend reports are restricted to `ADMIN` and `MANAGER`. `INVENTORY_STAFF` retains operational visibility into stock levels, low-stock alerts, and stock movements. `SALES_STAFF` continues using operational POS/customer endpoints (EPIC-06/07/08) without access to store-wide financial analytics.

## 22.10 Testing Requirements

### 1. Unit Tests
- **`ReportingDateRangeResolverTest`:** Default 30-day window, half-specified range rejection, `from > to`, >366-day rejection, invalid timezone rejection, DST spring-forward/fall-back boundary conversions.
- **`ReportingPeriodGeneratorTest`:** Zero-filling empty `DAY`, `WEEK` (ISO Monday start, year-boundary weeks), and `MONTH` buckets; chronological ordering.
- **`DashboardServiceTest` & `ReportServiceTest`:** Sort allowlist enforcement, pagination bounds, gross profit & margin edge cases (zero net revenue -> `0.0000` margin, negative gross profit when returns exceed period sales, `RESTOCK` vs `DO_NOT_RESTOCK` COGS handling).
- **`CsvReportWriterTest`:** RFC 4180 escaping (commas, quotes, newlines), UTF-8 encoding, formula-injection prefixing (`=`, `+`, `-`, `@`), multi-batch streaming without buffering.
- **`PdfReportRendererTest`:** Valid PDF header (`%PDF-`), non-empty text extraction via PDFBox `PDFTextStripper`, multi-page header repetition, row-limit rejection (`409 REPORT_EXPORT_LIMIT_EXCEEDED`).

### 2. Web & Security Tests (`@WebMvcTest` with Method Security)
- **`DashboardControllerTest` & `ReportControllerTest`:**
  - Verify `200`, `400`, `401`, `403`, `409`, `501` responses and shared `ErrorResponse` shape.
  - Verify exact role matrix (`ADMIN`/`MANAGER` full access, `INVENTORY_STAFF` allowed only on inventory/low-stock/stock-movement endpoints and exports, `SALES_STAFF` denied `403` on all reporting/dashboard routes).
  - Verify `Content-Type`, `Content-Disposition` filename, and `Cache-Control: no-store` headers on CSV and PDF exports.

### 3. MySQL Repository & Calculation Integration Tests
- **`DashboardQueryRepositoryTest` & `ReportQueryRepositoryTest`:**
  - Verify exact 4-decimal arithmetic against seeded MySQL data: multiple sales, partial/full returns (`RESTOCK` and `DO_NOT_RESTOCK`), multiple partial refunds on one return (confirming **zero join fan-out**), and `CANCELLED` sales/returns excluded.
  - Verify products without an `inventory_balances` row are counted in `outOfStockCount` and `lowStockCount` with `0.0000` valuation.
  - Verify outstanding PO counts/values include only `SUBMITTED` and `PARTIALLY_RECEIVED`.
  - Verify timezone bucketing places late-night UTC timestamps into the correct local calendar day/week/month.
  - Verify pagination, sort allowlists, deterministic tie-breaking, and CSV batch-streaming completeness.

## 22.11 Definition of Ready for EPIC-09

- [ ] Read-only `NamedParameterJdbcTemplate` query repositories accepted for `reporting`.
- [ ] Period attribution rule confirmed: sales by `sale_date`, returns by `returned_at`, live point-in-time inventory/PO snapshots.
- [ ] Gross profit formula (`netRevenueExTax - (grossCogs - restockedCogs)`) using snapshot `sale_items.cost_price` confirmed.
- [ ] UTC-hour SQL + Java `ZoneId` bucket roll-up and zero-fill strategy accepted.
- [ ] 366-day max date-range guardrail and CSV (`100,000`) / PDF (`2,000`) export row limits accepted.
- [ ] CSV formula-injection neutralization and chunked streaming (`StreamingResponseBody`) accepted.
- [ ] Five MVP PDF reports (`sales-summary`, `product-sales`, `inventory-stock`, `low-stock`, `gross-profit`) via existing PDFBox 3.0.5 accepted.
- [ ] Four idempotent reporting indexes approved for `schema.sql`.
- [ ] Role authorization matrix (`ADMIN`/`MANAGER` full, `INVENTORY_STAFF` inventory-only, `SALES_STAFF` denied) confirmed.
- [ ] Unit, `@WebMvcTest` security, and MySQL calculation/anti-fan-out integration tests required before EPIC-09 is complete.
