# Lost & Found Backend

Spring Boot backend for the Campus Lost & Found application.

The backend provides authenticated listing creation, listing retrieval,
keyword search, listing type filtering, user authentication, and
administrative role management.

## Development

- Java 21 (the Gradle toolchain is configured for Java 21)
- Run the application with `.\gradlew.bat bootRun`
- Run tests with `.\gradlew.bat test`

## Supabase PostgreSQL

The backend uses Spring Data JPA and the PostgreSQL JDBC driver.
At startup, set these environment variables to connect to the
existing Supabase database:

| Variable | Value |
|---|---|
| `SUPABASE_JDBC_URL` | Full PostgreSQL JDBC URL, for example `jdbc:postgresql://<host>:5432/postgres?sslmode=require` |
| `SUPABASE_DB_USERNAME` | Database username from the Supabase connection details |
| `SUPABASE_DB_PASSWORD` | Database password from the Supabase connection details |

For local development, create a private `.env` file in the
repository root by copying `.env.example`, then replace the
placeholder values with the connection details from Supabase.

Spring Boot imports this file automatically when the app starts:

```powershell
Copy-Item .env.example .env
# Edit .env and replace the placeholder values; do not commit it.
.\gradlew.bat bootRun
```

Use the database connection details from Supabase; do not use
a Supabase API key as the database password.

Keep credentials in environment variables or a local secret
manager, and never commit them. `.env` is ignored by Git.

Existing Windows environment variables with the same names take
precedence over values in `.env`.

Remove any stale `SUPABASE_JDBC_URL`, `SUPABASE_DB_USERNAME`,
and `SUPABASE_DB_PASSWORD` variables from Windows and open a
fresh terminal if the app still appears to use old values.

### Local Compose Startup

For a local PostgreSQL database initialized with the configured
schema migrations, copy `.env.example` to `.env`, choose a local
database password, and set `SUPABASE_URL` and `SUPABASE_ANON_KEY`
to your Supabase project values.

Keep real credentials only in your ignored local `.env`;
do not commit it.

Start the database and API from the repository root:

```powershell
Copy-Item .env.example .env
# Edit .env and replace the placeholders.
docker compose up --build -d
docker compose ps
Invoke-RestMethod http://localhost:8080/actuator/health
```

The health endpoint should return:

```json
{
  "status": "UP"
}
```

PostgreSQL runs the numbered migrations in order when its data
directory is first initialized.

Changing migration mounts does not rerun them on an
already-initialized database.

Do not use `docker compose down -v` if you need to preserve
local database data.

Hibernate schema generation and SQL initialization are disabled
so application startup does not create, update, or otherwise
alter the existing tables.

The normal context test uses an in-memory H2 database and does
not require Supabase credentials.

### Supabase Database Connection Testing

To check that the backend's Supabase connection can see the
existing `public.users`, `public.listings`, and `public.claims`
tables, run this opt-in, read-only integration test from the
repository root with `.env` present:

```powershell
$env:SUPABASE_INTEGRATION_TESTS = "true"
.\gradlew.bat test --tests com.lostnfound.api.SupabaseDatabaseConnectionTests
Remove-Item Env:SUPABASE_INTEGRATION_TESTS
```

The test uses the Spring Boot datasource configured from `.env`
and is skipped unless `SUPABASE_INTEGRATION_TESTS` is set to `true`.

---

## General Listing Creation API

The General Listing Creation API allows authenticated users
to create both LOST and FOUND listings using a single endpoint.

The API uses Spring Boot, Spring Data JPA, and PostgreSQL to
manage listing information.

The existing lost-item endpoints remain available for
backward compatibility.

### API Endpoints

| Method | Endpoint | Description |
|---|---|---|
| POST | `/api/v1/items` | Create a LOST or FOUND listing |
| GET | `/api/v1/items` | Retrieve and search listings |
| POST | `/api/v1/items/lost` | Legacy lost-item creation |
| GET | `/api/v1/items/lost` | Retrieve all lost-item listings |
| GET | `/api/v1/items/lost/{id}` | Retrieve a lost-item listing by ID |

### Authentication

A valid Supabase access token is required to create a listing.

Include the following HTTP headers:

```http
Authorization: Bearer <SUPABASE_ACCESS_TOKEN>
Content-Type: application/json
```

Both regular users and administrators can create listings.

The backend extracts the Supabase user UUID from the validated
JWT and uses it to look up the corresponding numeric user ID
in the PostgreSQL `users` table.

The frontend must not provide a `userId` in the request body.

Listing ownership is determined by the authenticated user,
not by client-provided ownership information.

### 1. Create a LOST Listing

**Endpoint:**

`POST /api/v1/items`

Creates a new lost-item listing for the authenticated user.

**Example request body:**

```json
{
  "title": "Lost Backpack",
  "description": "Black backpack left near the library.",
  "category": "Bags",
  "location": "Library",
  "listingType": "LOST"
}
```

**Expected successful response:**

`201 Created`

```json
{
  "id": 10,
  "userId": 1,
  "title": "Lost Backpack",
  "description": "Black backpack left near the library.",
  "category": "Bags",
  "location": "Library",
  "listingType": "LOST",
  "status": "OPEN",
  "createdAt": "2026-12-10T01:53:17.782495Z"
}
```

### 2. Create a FOUND Listing

**Endpoint:**

`POST /api/v1/items`

Creates a new found-item listing for the authenticated user.

**Example request body:**

```json
{
  "title": "Found Water Bottle",
  "description": "Blue water bottle found near the student center.",
  "category": "Accessories",
  "location": "Student Center",
  "listingType": "FOUND"
}
```

**Expected successful response:**

`201 Created`

```json
{
  "id": 11,
  "userId": 1,
  "title": "Found Water Bottle",
  "description": "Blue water bottle found near the student center.",
  "category": "Accessories",
  "location": "Student Center",
  "listingType": "FOUND",
  "status": "OPEN",
  "createdAt": "2026-12-10T01:53:18.446926Z"
}
```

The response examples are illustrative.

Actual listing IDs, ownership, and timestamps are determined
by the backend and database.

### Request Validation

The API uses Jakarta Bean Validation to validate incoming
listing creation requests.

| Field | Validation |
|---|---|
| `title` | Required, not blank, maximum 150 characters |
| `description` | Required, not blank |
| `category` | Optional, maximum 50 characters |
| `location` | Optional, maximum 255 characters |
| `listingType` | Required, exactly `LOST` or `FOUND` |

Listing types are case-sensitive during creation.

Missing, blank, lowercase, or unsupported listing types
are rejected.

Validation is implemented using `@Valid`, `@NotBlank`,
`@Size`, and `@Pattern`.

Invalid request data returns:

`400 Bad Request`

### HTTP Responses

| HTTP Status | Description |
|---|---|
| `201 Created` | Listing successfully created |
| `400 Bad Request` | Invalid or missing required request fields |
| `401 Unauthorized` | Missing or invalid authentication, or unregistered authenticated user |

### Listing Ownership and Persistence

- Listing ownership is determined by the authenticated user's database ID.
- The client cannot override listing ownership.
- Both LOST and FOUND listings are persisted in PostgreSQL.
- Newly created listings receive the `OPEN` status.
- Listing IDs are generated by the database.
- Creation timestamps are generated by the database.
- Creation timestamps are returned immediately in successful POST responses.
- Newly created listings can be retrieved through the existing listing search endpoint.
- No additional database migrations are required for basic listing creation.

### Backward Compatibility

The existing lost-item creation endpoint remains supported:

`POST /api/v1/items/lost`

Existing clients can continue creating LOST listings without
providing a `listingType` field.

The legacy creation method delegates to the general listing
creation service using the `LOST` listing type.

Existing lost-item retrieval and search functionality
remains unchanged.

---

## Listing Search and Filtering API

The listing search endpoint allows authenticated users to
retrieve both LOST and FOUND listings.

### Retrieve All Listings

```http
GET /api/v1/items
Authorization: Bearer <SUPABASE_ACCESS_TOKEN>
```

Listings are ordered by creation date, newest first.

### Filter LOST Listings

```http
GET /api/v1/items?type=LOST
```

### Filter FOUND Listings

```http
GET /api/v1/items?type=FOUND
```

### Search by Keyword

```http
GET /api/v1/items?keyword=backpack
```

Keyword search matches listing titles and descriptions
without case sensitivity.

### Combine Keyword Search and Listing Type

```http
GET /api/v1/items?keyword=backpack&type=LOST
```

### Query Parameters

| Parameter | Description |
|---|---|
| `keyword` | Optional keyword matching title or description |
| `type` | Optional LOST or FOUND listing type |

The search service normalizes listing type filters and
rejects unsupported listing types.

### HTTP Responses

| HTTP Status | Description |
|---|---|
| `200 OK` | Listings retrieved successfully |
| `400 Bad Request` | Invalid listing type filter |
| `401 Unauthorized` | Missing or invalid authentication |

If no matching listings exist, the endpoint returns an
empty JSON array:

```json
[]
```

---

## Lost Item Listing API

The Lost Item Listing API allows students to create and
retrieve lost-item listings on campus.

These endpoints remain available for backward compatibility.

### API Endpoints

| Method | Endpoint | Description |
|---|---|---|
| POST | `/api/v1/items/lost` | Create a new lost-item listing |
| GET | `/api/v1/items/lost` | Retrieve all lost-item listings |
| GET | `/api/v1/items/lost/{id}` | Retrieve a lost-item listing by ID |

### 1. Create a Lost Item Listing

**Endpoint:**

`POST /api/v1/items/lost`

Creates a new lost-item listing for the authenticated student.

**Authentication:**

The endpoint requires a valid Supabase JWT.

The backend extracts the Supabase user UUID from the validated
JWT and uses it to look up the corresponding numeric user ID
in the PostgreSQL `users` table.

The frontend must not provide a `userId` in the request body.

**Example request body:**

```json
{
  "title": "Lost Backpack",
  "description": "Black backpack with laptop inside",
  "category": "Bags",
  "location": "Library"
}
```

**Expected successful response:**

`201 Created`

```json
{
  "id": 10,
  "userId": 1,
  "title": "Lost Backpack",
  "description": "Black backpack with laptop inside",
  "category": "Bags",
  "location": "Library",
  "listingType": "LOST",
  "status": "OPEN",
  "createdAt": "2026-11-11T21:00:00Z"
}
```

The response above is illustrative.

Actual IDs and timestamps are generated by the database.

**Implementation status:**

The POST controller method, listing creation service,
Supabase JWT verification, and authenticated-user lookup
are implemented.

The legacy endpoint delegates to the general listing creation
service using the LOST listing type.

### 2. Retrieve All Lost Item Listings

**Endpoint:**

`GET /api/v1/items/lost`

Retrieves all listings with the type `LOST`.

Listings are ordered by creation date, newest first.

**Expected successful response:**

`200 OK`

Example response:

```json
[
  {
    "id": 10,
    "userId": 1,
    "title": "Lost Backpack",
    "description": "Black backpack with laptop inside",
    "category": "Bags",
    "location": "Library",
    "listingType": "LOST",
    "status": "OPEN",
    "createdAt": "2026-11-11T21:00:00Z"
  }
]
```

If no lost-item listings exist, the endpoint returns an
empty JSON array.

### 3. Retrieve a Lost Item Listing by ID

**Endpoint:**

`GET /api/v1/items/lost/{id}`

Retrieves an individual lost-item listing using its database ID.

**Example request:**

`GET /api/v1/items/lost/10`

**Expected successful response:**

`200 OK`

Returns the requested listing as a JSON object.

If the listing does not exist or its type is not `LOST`,
the API returns:

`404 Not Found`

---

## Request Validation

The API uses Jakarta Bean Validation to validate incoming
listing requests.

### Legacy Lost Listing Request

| Field | Validation |
|---|---|
| `title` | Required, not blank, maximum 150 characters |
| `description` | Required, not blank |
| `category` | Optional, maximum 50 characters |
| `location` | Optional, maximum 255 characters |

### General Listing Creation Request

| Field | Validation |
|---|---|
| `title` | Required, not blank, maximum 150 characters |
| `description` | Required, not blank |
| `category` | Optional, maximum 50 characters |
| `location` | Optional, maximum 255 characters |
| `listingType` | Required, exactly LOST or FOUND |

Invalid request data returns:

`400 Bad Request`

Validation is implemented using `@Valid`, `@NotBlank`,
`@Size`, and `@Pattern`.

---

## Error Handling

The listing API uses standard HTTP status codes.

| HTTP Status | Description |
|---|---|
| `200 OK` | Listing retrieved successfully |
| `201 Created` | Listing created successfully |
| `400 Bad Request` | Invalid listing request |
| `401 Unauthorized` | Missing or invalid authentication |
| `403 Forbidden` | Authenticated user lacks required privileges |
| `404 Not Found` | Requested lost-item listing does not exist |

Authentication is enforced through Spring Security and
Supabase JWT validation.

---

## Authentication Integration

The backend validates Supabase access-token signatures using
the project's JWKS endpoint and checks the issuer, expiration,
and `authenticated` audience.

The Supabase project URL is configured with `SUPABASE_URL`.

GitHub OAuth itself is configured in the Supabase dashboard;
do not put the GitHub OAuth client secret in this backend.

Set `CORS_ALLOWED_ORIGINS` to a comma-separated list of the
frontend origins allowed to call the API.

It defaults to `http://localhost:8081` for the existing
local setup.

After a user completes GitHub sign-in through Supabase, the
frontend should send the Supabase access token to the
protected profile endpoint with a username:

```http
POST /api/auth/profile
Authorization: Bearer <SUPABASE_ACCESS_TOKEN>
Content-Type: application/json
```

```json
{
  "username": "octocat"
}
```

The backend takes the Supabase user UUID and email from the
validated JWT, creates a local `public.users` row with
`oauth_provider = 'github'`, and returns the existing row
for repeated requests.

Usernames must be unique and at most 50 characters.

A token without an email claim cannot create a profile;
configure Supabase/GitHub to return an email for these users.

The endpoint does not accept an email or user ID from the
request body.

The endpoint responds with:

| HTTP Status | Description |
|---|---|
| `201 Created` | New profile created |
| `200 OK` | Existing profile returned |
| `409 Conflict` | Username or email is already in use |
| `401 Unauthorized` | Missing or invalid authentication token |

Use the returned local user ID through the backend's existing
user lookup for listing ownership.

The browser must send the Supabase access token, not a GitHub
access token, to protected backend endpoints.

The users table must have the `auth_user_id` column and its
unique index from:

`database/migrations/002_add_username_auth.sql`

---

## Testing

The project uses JUnit 5, Mockito, Spring MVC testing, and
Spring Boot integration testing.

Normal automated tests use an isolated H2 in-memory database
and do not require live Supabase credentials.

### Run All Tests

```powershell
.\gradlew.bat clean test
```

### View the Generated HTML Test Report

```powershell
start build/reports/tests/test/index.html
```

### Listing Service Tests

`ListingServiceTest.java` verifies:

- Creating a lost-item listing for an authenticated user.
- Rejecting listing creation without an authenticated user.
- Retrieving lost-item listings.
- Returning 404 when a listing does not exist.
- Retrieving an individual lost-item listing.
- Rejecting FOUND listings through the lost-item retrieval service.

### Listing Controller Tests

`ListingControllerTest.java` verifies:

- Retrieving existing lost-item listings.
- Returning an empty list when no listings exist.
- Retrieving a listing by ID.
- Handling missing listings.
- Creating a listing with an authenticated user identity.
- Rejecting listing creation without authentication.
- Rejecting invalid Supabase user UUIDs.

### General Listing Creation Tests

The general listing creation implementation introduces
45 automated tests across four test classes.

| Test Class | Tests | Purpose |
|---|---:|---|
| `ItemCreationServiceTest.java` | 10 | Listing creation, ownership, validation, and backward compatibility |
| `ItemCreationControllerTest.java` | 7 | Authentication and controller behavior |
| `ItemCreationHttpTest.java` | 14 | HTTP request validation, authentication handling, and response codes |
| `ItemCreationPersistenceTest.java` | 14 | Database persistence, listing types, ownership, and timestamps |
| **Total** | **45** | |

The service and controller tests use mocked dependencies.

The HTTP tests use standalone MockMvc to verify controller
request handling, validation, and response codes.

The standalone HTTP tests do not independently verify real
JWT signatures or the complete Spring Security filter chain.

The persistence tests use an isolated H2 database configured
in PostgreSQL compatibility mode.

Live Supabase authentication and PostgreSQL behavior were
verified separately through manual integration testing.

### General Listing Creation Service Tests

`ItemCreationServiceTest.java` verifies:

- Creating LOST listings.
- Creating FOUND listings.
- Persisting the correct listing type and authenticated owner.
- Rejecting unauthenticated listing creation.
- Rejecting invalid listing types.
- Rejecting missing listing types.
- Rejecting blank listing types.
- Rejecting lowercase listing types.
- Allowing optional category and location fields.
- Preserving legacy LOST listing creation.

Run the service tests:

```powershell
.\gradlew.bat test --tests "com.lostnfound.api.listing.ItemCreationServiceTest"
```

### General Listing Creation Controller Tests

`ItemCreationControllerTest.java` verifies:

- Creating LOST listings for authenticated users.
- Creating FOUND listings for authenticated users.
- Rejecting missing authentication.
- Rejecting missing JWT subjects.
- Rejecting blank JWT subjects.
- Rejecting invalid Supabase user UUIDs.
- Rejecting unregistered authenticated users.

Run the controller tests:

```powershell
.\gradlew.bat test --tests "com.lostnfound.api.listing.ItemCreationControllerTest"
```

### General Listing Creation HTTP Tests

`ItemCreationHttpTest.java` contains 14 automated tests
covering HTTP request handling and validation.

The tests verify successful listing creation and rejection
of invalid or unauthenticated requests.

Run the HTTP tests:

```powershell
.\gradlew.bat test --tests "com.lostnfound.api.listing.ItemCreationHttpTest"
```

### General Listing Creation Persistence Tests

`ItemCreationPersistenceTest.java` verifies:

- Persisting LOST listings.
- Persisting FOUND listings.
- Persisting authenticated listing ownership.
- Persisting multiple listing types.
- Retrieving newly created LOST listings through search.
- Retrieving newly created FOUND listings through search.
- Filtering newly created listings by type.
- Persisting listings without optional fields.
- Preventing invalid listing requests from creating database records.
- Preventing unauthenticated creation from creating database records.
- Preserving legacy LOST listing persistence.
- Returning generated timestamps for LOST creation.
- Returning generated timestamps for FOUND creation.
- Returning generated timestamps for legacy LOST creation.

Run the persistence tests:

```powershell
.\gradlew.bat test --tests "com.lostnfound.api.listing.ItemCreationPersistenceTest"
```

### Run All General Listing Creation Tests

```powershell
.\gradlew.bat test --tests "com.lostnfound.api.listing.ItemCreation*"
```

### Run All Listing-Related Tests

```powershell
.\gradlew.bat test --tests "com.lostnfound.api.listing.*"
```

### General Listing Creation Test Results

All 45 new automated tests passed successfully.

| Metric | Result |
|---|---:|
| Total tests | 45 |
| Passed | 45 |
| Failures | 0 |
| Errors | 0 |
| Skipped | 0 |

### Full Backend Regression Test Results

The full backend regression suite was executed on
December 9, 2026, using:

```powershell
.\gradlew.bat test
```

Results:

| Metric | Result |
|---|---:|
| Total tests | 150 |
| Passed | 149 |
| Failures | 0 |
| Errors | 0 |
| Skipped | 1 |
| Build status | SUCCESSFUL |

The skipped test is `SupabaseDatabaseConnectionTests`,
which is an optional live database connection test.

All executed tests passed successfully.

### Retrieve Test Totals Using PowerShell

Run the following from the backend repository root:

```powershell
$results = Get-ChildItem build/test-results/test/TEST-*.xml |
    ForEach-Object {
        ([xml](Get-Content $_.FullName -Raw)).testsuite
    }

[PSCustomObject]@{
    Tests    = ($results | ForEach-Object { [int]$_.tests } | Measure-Object -Sum).Sum
    Failures = ($results | ForEach-Object { [int]$_.failures } | Measure-Object -Sum).Sum
    Errors   = ($results | ForEach-Object { [int]$_.errors } | Measure-Object -Sum).Sum
    Skipped  = ($results | ForEach-Object { [int]$_.skipped } | Measure-Object -Sum).Sum
}
```

Expected results for the December 9 regression run:

```text
Tests Failures Errors Skipped
----- -------- ------ -------
  150        0      0       1
```

---

## Live Supabase Listing Creation Verification

The general listing creation API was manually verified using
a locally running backend connected to the team's Supabase
PostgreSQL database.

The manual verification used a valid Supabase access token
belonging to a regular USER account.

### Manual Verification Results

| Verification | Result |
|---|---|
| Backend health endpoint | PASS - 200 |
| Unauthenticated listing creation | PASS - 401 |
| Authenticated listing retrieval | PASS - 200 |
| Invalid listing type | PASS - 400 |
| Create LOST listing | PASS - 201 |
| Create FOUND listing | PASS - 201 |
| Correct authenticated ownership | PASS |
| Regular USER account can create listings | PASS |
| Unique database-generated listing IDs | PASS |
| Correct LOST listing type | PASS |
| Correct FOUND listing type | PASS |
| Default OPEN status | PASS |
| PostgreSQL persistence | PASS |
| Retrieve newly created listings | PASS |
| Non-null creation timestamps | PASS |
| Response and persisted timestamps match | PASS |
| Temporary test record cleanup | PASS |

The manually created listings were verified through both
the REST API and the Supabase SQL Editor.

All temporary records created during manual verification
were removed from the database.

The cleanup was verified by querying the listing search
endpoint and confirming that no temporary records remained.

### Creation Timestamp Verification

During initial live testing, PostgreSQL successfully generated
and stored creation timestamps, but the immediate POST response
returned a null `createdAt` value.

The `Listing.java` entity mapping was updated so Hibernate
retrieves the database-generated timestamp after insertion.

The entity uses:

```java
@Generated(event = EventType.INSERT)
@Column(
    name = "created_at",
    nullable = false,
    insertable = false,
    updatable = false
)
private OffsetDateTime createdAt;
```

Three persistence regression tests verify timestamp generation
for:

- General LOST listing creation.
- General FOUND listing creation.
- Legacy LOST listing creation.

The corrected implementation was verified against both H2
and the live Supabase PostgreSQL database.

Both LOST and FOUND creation requests returned `201 Created`
with non-null creation timestamps.

The timestamps returned in the creation responses exactly
matched the timestamps returned when retrieving the
persisted listings.

No additional database migration was required.

### Remaining Integration Testing

Authenticated listing creation, HTTP request validation,
and PostgreSQL persistence have been verified.

Remaining implementation and integration tasks:

- Integrate the general listing creation API with the frontend.
- Implement image upload and storage.
- Associate uploaded images with listings.
- Implement secure image access and ownership validation.
- Implement frontend LOST and FOUND listing creation forms.
- Implement frontend image selection and preview.
- Display listing images on the homepage and item details screen.
- Verify listing creation through the deployed application.

---

## Implementation Structure

The listing API implementation is located in:

`src/main/java/com/lostnfound/api/listing/`

| File | Responsibility |
|---|---|
| `Listing.java` | JPA entity mapped to the listings table |
| `ListingRepository.java` | Database access using Spring Data JPA |
| `CreateListingRequest.java` | Legacy LOST request DTO and validation |
| `CreateItemRequest.java` | General LOST and FOUND request DTO and validation |
| `ListingResponse.java` | API response DTO |
| `ListingService.java` | Business logic for listing creation and retrieval |
| `ListingController.java` | Legacy lost-item REST endpoints |
| `ItemCreationController.java` | General LOST and FOUND creation endpoint |
| `ItemSearchController.java` | Listing search and filtering endpoint |
| `AuthenticatedUserLookup.java` | Contract for resolving authenticated users |

The associated tests are located in:

`src/test/java/com/lostnfound/api/listing/`

---

## Admin Role Management API

The Admin Role Management API allows authorized administrators
to revoke another user's administrative privileges and verify
access to administrative resources.

### User Roles

The backend supports two user roles:

| Role | Description |
|---|---|
| `USER` | Standard authenticated user |
| `ADMIN` | User authorized to access administrative resources |

User roles are stored in the `role` column of the PostgreSQL
`public.users` table.

New users receive the `USER` role by default.

The following database migrations establish role management
and database permissions:

- `003_add_user_roles.sql`
- `004_secure_users_permissions.sql`

### Admin Authorization

Administrative endpoints under `/api/v1/admin/**` require a
valid Supabase JWT and the `ADMIN` role.

The backend determines administrative privileges using the
user's current database role rather than relying on a role
stored in the JWT.

This allows administrative privileges to be revoked without
requiring the affected user to sign out or obtain a new
authentication token.

### API Endpoints

| Method | Endpoint | Description |
|---|---|---|
| PATCH | `/api/v1/admin/users/{id}/revoke` | Revoke a user's administrative privileges |
| GET | `/api/v1/admin/status` | Verify access to an administrative resource |

### Revoke Admin Role

**Endpoint:**

`PATCH /api/v1/admin/users/{id}/revoke`

Changes the target user's role from `ADMIN` to `USER`.

**Authentication:**

- A valid Supabase JWT is required.
- The requesting user must have the `ADMIN` role.
- The target user is identified by their numeric database user ID, not their Supabase authentication UUID.

**Request body:**

No request body is required.

**Example request:**

```http
PATCH /api/v1/admin/users/3/revoke
Authorization: Bearer <ADMIN_SUPABASE_JWT>
```

**Example PowerShell request:**

```powershell
$baseUrl = "http://localhost:8080"
$adminToken = "<ADMIN_SUPABASE_JWT>"
$targetUserId = 3

Invoke-RestMethod `
    -Method Patch `
    -Uri "$baseUrl/api/v1/admin/users/$targetUserId/revoke" `
    -Headers @{
        Authorization = "Bearer $adminToken"
    }
```

Use designated test accounts when testing role revocation.

Do not commit real authentication tokens or credentials.

**Expected successful response:**

`200 OK`

```json
{
  "id": 3,
  "role": "USER",
  "message": "User does not have admin privileges"
}
```

The response does not expose the target user's email address,
authentication UUID, or other account information.

### Revocation Behavior

- The target user's role is updated in the database.
- Existing account information is preserved.
- The target user remains authenticated but no longer has administrative privileges.
- Administrative authorization checks use the current database role.
- Revocation is idempotent.
- Revoking a user who already has the USER role returns 200 OK without performing an unnecessary database update.
- A nonexistent target user returns 404 Not Found.
- Unauthorized requests do not execute the revocation operation.

Use designated administrator test accounts and avoid revoking
the last administrator.

### Admin Status Endpoint

**Endpoint:**

`GET /api/v1/admin/status`

Provides a read-only administrative resource that can be used
to verify whether an authenticated user currently has
administrative privileges.

The endpoint does not modify user information or database records.

**Authentication:**

- A valid Supabase JWT is required.
- The requesting user must currently have the ADMIN role.
- The backend checks the user's current database role on each administrative request.

**Example request:**

```http
GET /api/v1/admin/status
Authorization: Bearer <ADMIN_SUPABASE_JWT>
```

**Example PowerShell request:**

```powershell
$baseUrl = "http://localhost:8080"
$adminToken = "<ADMIN_SUPABASE_JWT>"

Invoke-RestMethod `
    -Method Get `
    -Uri "$baseUrl/api/v1/admin/status" `
    -Headers @{
        Authorization = "Bearer $adminToken"
    }
```

**Expected successful response:**

`200 OK`

```json
{
  "role": "ADMIN",
  "message": "Admin access granted"
}
```

**Expected HTTP responses:**

| HTTP Status | Description |
|---|---|
| `200 OK` | Authenticated user currently has administrative privileges |
| `401 Unauthorized` | Authentication token is missing or invalid |
| `403 Forbidden` | Authenticated user does not have administrative privileges |

A previously authorized administrator receives `403 Forbidden`
after their role is revoked, even if they continue using
the same valid JWT.

### Demonstrating Admin Access Revocation

This demonstration verifies the behavior required by Issue #27:
revoke a user's administrative role and demonstrate that
subsequent administrative requests return `403 Forbidden`.

#### Prerequisites

- A running backend connected to the intended test database.
- Database migrations `003_add_user_roles.sql` and `004_secure_users_permissions.sql` applied.
- Two designated test accounts with the ADMIN role.
- A valid Supabase JWT for each test account.
- The numeric database user ID of the administrator whose privileges will be revoked.

Admin A performs the revocation.

Admin B is the target of the revocation.

Use only authorized test accounts and an approved test
environment.

Do not revoke privileges from real administrators or the
last administrator.

#### Step 1: Start the Backend

From the repository root:

```powershell
.\gradlew.bat bootRun
```

In a separate PowerShell terminal, verify the backend is running:

```powershell
Invoke-RestMethod http://localhost:8080/actuator/health
```

Expected response:

```json
{
  "status": "UP"
}
```

#### Step 2: Configure Demonstration Variables

```powershell
$baseUrl = "http://localhost:8080"
$adminAToken = "<ADMIN_A_SUPABASE_JWT>"
$adminBToken = "<ADMIN_B_SUPABASE_JWT>"
$adminBId = 3
```

Replace the placeholders with valid authentication tokens
and the actual numeric database ID of Admin B.

Keep authentication tokens private.

Do not commit tokens or include them in screenshots,
reports, or shared terminal logs.

#### Step 3: Verify Admin B Has Administrative Access

```powershell
Invoke-RestMethod `
    -Method Get `
    -Uri "$baseUrl/api/v1/admin/status" `
    -Headers @{
        Authorization = "Bearer $adminBToken"
    }
```

Expected status:

`200 OK`

Expected response:

```json
{
  "role": "ADMIN",
  "message": "Admin access granted"
}
```

#### Step 4: Admin A Revokes Admin B's Privileges

```powershell
Invoke-RestMethod `
    -Method Patch `
    -Uri "$baseUrl/api/v1/admin/users/$adminBId/revoke" `
    -Headers @{
        Authorization = "Bearer $adminAToken"
    }
```

Expected status:

`200 OK`

Example response:

```json
{
  "id": 3,
  "role": "USER",
  "message": "User does not have admin privileges"
}
```

#### Step 5: Admin B Retries Using the Same JWT

Do not sign in again or refresh Admin B's authentication token.

```powershell
try {
    $response = Invoke-WebRequest `
        -UseBasicParsing `
        -Method Get `
        -Uri "$baseUrl/api/v1/admin/status" `
        -Headers @{
            Authorization = "Bearer $adminBToken"
        }

    Write-Host "HTTP Status: $([int]$response.StatusCode)"
} catch {
    if ($_.Exception.Response) {
        Write-Host "HTTP Status: $([int]$_.Exception.Response.StatusCode)"
    } else {
        throw
    }
}
```

Expected output:

```text
HTTP Status: 403
```

The authentication token remains valid, but the user's
current database role no longer authorizes administrative
access.

#### Step 6: Verify Regular Authenticated Access Remains Available

Using the same token, request a regular authenticated resource:

```powershell
$response = Invoke-WebRequest `
    -UseBasicParsing `
    -Method Get `
    -Uri "$baseUrl/api/v1/items" `
    -Headers @{
        Authorization = "Bearer $adminBToken"
    }

Write-Host "HTTP Status: $([int]$response.StatusCode)"
```

Expected output:

```text
HTTP Status: 200
```

This demonstrates that revocation removes administrative
privileges without disabling the user's account or ordinary
authenticated access.

#### Step 7: Verify Admin A Retains Administrative Access

```powershell
Invoke-RestMethod `
    -Method Get `
    -Uri "$baseUrl/api/v1/admin/status" `
    -Headers @{
        Authorization = "Bearer $adminAToken"
    }
```

Expected status:

`200 OK`

Expected response:

```json
{
  "role": "ADMIN",
  "message": "Admin access granted"
}
```

#### Expected Demonstration Results

| Step | Requesting User | Operation | Expected Status |
|---|---|---|---|
| 1 | Admin B | Access admin status endpoint before revocation | `200 OK` |
| 2 | Admin A | Revoke Admin B's administrative privileges | `200 OK` |
| 3 | User B | Access admin status endpoint using the same JWT | `403 Forbidden` |
| 4 | User B | Access regular authenticated resource | `200 OK` |
| 5 | Admin A | Access admin status endpoint | `200 OK` |

To repeat the demonstration, an authorized database
administrator must restore the designated test account's
administrative role in the approved test environment.

The before-and-after administrative authorization sequence
has been verified through automated HTTP integration tests.

### Admin API Error Handling

| HTTP Status | Description |
|---|---|
| `200 OK` | Successful administrative access or role revocation |
| `400 Bad Request` | Invalid user ID format |
| `401 Unauthorized` | Missing or invalid authentication token |
| `403 Forbidden` | Authenticated requesting user does not have administrative privileges |
| `404 Not Found` | Target user does not exist |

### Admin Implementation Structure

The administrative role management implementation is located in:

`src/main/kotlin/com/lostnfound/api/user/`

| File | Responsibility |
|---|---|
| `User.kt` | User model containing the user's role |
| `UserRole.kt` | Defines the supported USER and ADMIN roles |
| `UserRepository.kt` | Database user lookup and role revocation |
| `AdminUserService.kt` | Business logic for administrative role revocation |
| `AdminUserController.kt` | REST endpoint and revocation response |
| `AdminStatusController.kt` | Read-only endpoint for verifying administrative access |

The administrative security implementation is located in:

`src/main/kotlin/com/lostnfound/api/config/`

| File | Responsibility |
|---|---|
| `AdminAuthorizationService.kt` | Checks the authenticated user's current database role |
| `SecurityConfig.kt` | Protects administrative endpoints using Spring Security |

### Admin Role Revocation Testing

The administrative role revocation implementation includes
20 automated tests across three test classes.

| Test Class | Number of Tests | Purpose |
|---|---:|---|
| `AdminUserServiceTest.kt` | 5 | Business logic, idempotency, and missing-user handling |
| `AdminRoleRevocationPersistenceTest.kt` | 8 | Database lookup, role persistence, and preservation of user information |
| `AdminRoleRevocationHttpTest.kt` | 7 | HTTP routing, authentication, authorization, and response codes |
| **Total** | **20** | |

The service tests use Mockito to verify business logic.

The persistence tests use an isolated H2 in-memory database
and the actual role migration to verify database updates.

The HTTP tests use Spring MVC and the application's Spring
Security configuration with mocked JWT decoding and
repository operations.

Run the service tests:

```powershell
.\gradlew.bat test --tests "com.lostnfound.api.user.AdminUserServiceTest"
```

Run the database persistence tests:

```powershell
.\gradlew.bat test --tests "com.lostnfound.api.user.AdminRoleRevocationPersistenceTest"
```

Run the HTTP integration tests:

```powershell
.\gradlew.bat test --tests "com.lostnfound.api.user.AdminRoleRevocationHttpTest"
```

Run all admin role revocation tests together:

```powershell
.\gradlew.bat test --tests "com.lostnfound.api.user.AdminUserServiceTest" --tests "com.lostnfound.api.user.AdminRoleRevocationPersistenceTest" --tests "com.lostnfound.api.user.AdminRoleRevocationHttpTest"
```

### Admin Role Revocation Test Results

All 20 targeted automated tests passed successfully.

| Metric | Result |
|---|---:|
| Total tests | 20 |
| Passed | 20 |
| Failures | 0 |
| Skipped | 0 |

These tests do not require live Supabase credentials.

### Admin Access Revocation HTTP Integration Testing

Issue #27 introduces `AdminAccessRevocationHttpTest.kt`,
containing nine additional HTTP integration tests.

The test class verifies the actual administrative controllers,
revocation service, authorization service, and Spring
Security filter chain.

JWT decoding and repository operations are mocked.

The mocked repository maintains the target user's current
role so the tests can verify authorization changes following
a revocation request.

| Test Scenario | Expected Result |
|---|---|
| Administrator accesses the admin status endpoint | `200 OK` |
| Regular user accesses the admin status endpoint | `403 Forbidden` |
| Unauthenticated user accesses the admin status endpoint | `401 Unauthorized` |
| Invalid token accesses the admin status endpoint | `401 Unauthorized` |
| Revoked administrator retries with the same token | `200 OK` before revocation, `403 Forbidden` afterward |
| Revoked administrator attempts to revoke another user | `403 Forbidden` |
| Revoked administrator accesses a regular authenticated resource | `200 OK` before and after revocation |
| Another administrator retains administrative access | `200 OK` |
| Unauthenticated user accesses a regular authenticated resource | `401 Unauthorized` |

The regular authenticated test endpoint is registered only
within the test application context.

It is not exposed as a production API endpoint.

Run the Issue #27 HTTP integration tests:

```powershell
.\gradlew.bat test --tests "com.lostnfound.api.user.AdminAccessRevocationHttpTest"
```

### Admin Access Revocation Test Results

All nine targeted HTTP integration tests passed successfully.

| Metric | Result |
|---|---:|
| Total tests | 9 |
| Passed | 9 |
| Failures | 0 |
| Errors | 0 |
| Skipped | 0 |

The tests confirm that administrative privileges are evaluated
using the user's current role rather than relying exclusively
on the original authentication token.

### Combined Admin Feature Testing

The revocation and admin access verification features
introduce 29 automated tests across four test classes.

| Test Class | Tests |
|---|---:|
| `AdminUserServiceTest.kt` | 5 |
| `AdminRoleRevocationPersistenceTest.kt` | 8 |
| `AdminRoleRevocationHttpTest.kt` | 7 |
| `AdminAccessRevocationHttpTest.kt` | 9 |
| **Total** | **29** |

Run all four test classes:

```powershell
.\gradlew.bat test --tests "com.lostnfound.api.user.AdminUserServiceTest" --tests "com.lostnfound.api.user.AdminRoleRevocationPersistenceTest" --tests "com.lostnfound.api.user.AdminRoleRevocationHttpTest" --tests "com.lostnfound.api.user.AdminAccessRevocationHttpTest"
```

### Historical Backend Regression Test Results

The full backend regression suite was executed on
December 7, 2026, using:

```powershell
.\gradlew.bat clean test
```

Results:

| Metric | Result |
|---|---:|
| Total tests | 99 |
| Passed | 98 |
| Failures | 0 |
| Errors | 0 |
| Skipped | 1 |
| Build status | SUCCESSFUL |

The skipped test is `SupabaseDatabaseConnectionTests`,
which is an optional live database connection test.

All executed tests passed successfully.

These historical results precede the general listing creation
implementation.

The latest full regression results are documented in the
Testing section.

### Admin Integration Verification

The automated tests verify administrative authorization,
role revocation, HTTP response codes, and preservation
of regular authenticated access.

The live verification procedure includes:

- Confirming that the required role migrations are applied to the intended Supabase database.
- Preparing two authorized administrator test accounts.
- Obtaining valid Supabase authentication tokens.
- Running the before-and-after revocation demonstration against the running backend.
- Confirming that the target administrator receives 403 Forbidden using the same JWT after revocation.
- Confirming that the target user retains access to regular authenticated resources.
- Confirming that the other administrator retains administrative privileges.

The automated HTTP tests use mocked JWT decoding and
repository operations, while the persistence tests use H2.

These tests do not replace live PostgreSQL and Supabase
verification.

### Related Admin Issues

- Admin user roles: https://github.com/438-Lost-N-found/Lost-N-Found-backend/issues/29
- Revoke admin access: https://github.com/438-Lost-N-found/Lost-N-Found-backend/issues/30
- Demonstrate 403 after revocation: https://github.com/438-Lost-N-found/Lost-N-Found-backend/issues/27

---

## Deployment

### Backend API

The backend is hosted on Render.

https://lost-n-found-api-db9e.onrender.com

### Health Endpoint

https://lost-n-found-api-db9e.onrender.com/actuator/health

Expected response:

```json
{
  "status": "UP"
}
```

### Frontend Application

The frontend application is hosted on Render.

https://lost-n-found-frontend-1yqv.onrender.com/

### Deployment Configuration

Production credentials must be configured through the
hosting provider's environment variables.

Do not commit database passwords, authentication tokens,
OAuth client secrets, or private environment files.

The deployed frontend origin must be included in the
backend's allowed CORS origins.

The new listing creation implementation has been verified
locally against live Supabase PostgreSQL.

Verification of this implementation through the deployed
application remains pending.

---

## Remaining Listing Features

Basic LOST and FOUND listing creation is implemented and
verified.

Image upload and frontend listing creation are separate
upcoming implementation tasks.

### Image Upload and Storage

- Implement image storage.
- Associate uploaded images with listing records.
- Validate supported image formats and file sizes.
- Enforce authenticated listing ownership.
- Handle failed uploads appropriately.
- Implement secure image retrieval.

### Frontend Listing Creation

- Implement a reusable LOST and FOUND listing creation form.
- Connect the form to `POST /api/v1/items`.
- Validate required fields.
- Display loading, success, and error states.
- Implement image selection and preview.
- Refresh listings after successful creation.
- Display listing images on the homepage and item details screen.
- Verify web and Android integration.

### Related Frontend Issue

Implement Lost and Found listing creation with image upload:

https://github.com/438-Lost-N-found/Lost-N-Found-FrontEnd/issues/32

---

## Related Project

Campus Lost & Found is a CST 438 group project.

Frontend repository:

https://github.com/438-Lost-N-found/Lost-N-Found-FrontEnd

Backend repository:

https://github.com/438-Lost-N-found/Lost-N-Found-backend

Lost Item Listing API issue:

https://github.com/438-Lost-N-found/Lost-N-Found-backend/issues/4

## Listing Image Upload API

The Lost & Found backend supports uploading and retrieving images for both LOST and FOUND listings using Supabase Storage.

### Features

- Authenticated image uploads.
- Only listing owners can upload photos to their listings.
- Up to five photos per listing.
- Maximum file size of 5 MB per image.
- Supported formats: JPEG, PNG, and WebP.
- File signature and content type validation.
- Private Supabase Storage bucket.
- Temporary signed URLs for image retrieval.
- Persistent photo metadata in PostgreSQL.
- Automatic cover photo assignment.

### API Endpoints

| Method | Endpoint | Description |
|---|---|---|
| POST | `/api/v1/items` | Create a LOST or FOUND listing |
| POST | `/api/v1/items/{id}/photos` | Upload a photo to an existing listing |
| GET | `/api/v1/items/{id}/photos` | Retrieve listing photos |

All endpoints require authentication.

The photo upload endpoint accepts multipart form data using the field name `file`.

A successful upload returns HTTP 201 Created with the photo ID, listing ID, signed image URL, content type, file size, display order, cover photo status, and creation timestamp.

### Supabase Storage Configuration

Create a private Supabase Storage bucket named `listing-images` with the following configuration:

- Public access: Disabled
- Maximum file size: 5 MB
- Allowed MIME types: `image/jpeg`, `image/png`, `image/webp`

Configure the following backend environment variables:

```properties
SUPABASE_STORAGE_BUCKET=listing-images
SUPABASE_SERVICE_ROLE_KEY=<supabase-service-role-key>
```

The service role key must remain server-side and must never be committed to Git or exposed to the frontend.

Signed image URLs expire after 3,600 seconds.

### Database Migration

Apply the following migration before using the image upload endpoints:

```text
database/migrations/005_add_listing_photos.sql
```

The migration creates the `listing_photos` table, which stores:

- Photo ID
- Associated listing ID
- Storage object path
- Content type
- File size
- Display order
- Creation timestamp

The migration also enables row-level security and restricts direct access by anonymous and authenticated Supabase client roles.

### Testing

Run the backend automated tests:

```bash
./gradlew test
```

On Windows:

```powershell
.\gradlew.bat test
```

Image-specific automated tests include:

- `ImageValidationServiceTest.java` — 34 tests
- `ListingPhotoPersistenceTest.java` — 42 tests

### Manual Verification

The following functionality was verified locally using the frontend, Spring Boot backend, and hosted Supabase services:

- Authenticated listing creation.
- Successful image upload with HTTP 201 Created.
- Persistent photo metadata.
- Signed image URL retrieval.
- Homepage cover photo rendering.
- Item details image rendering.
- Listing creation with an image through the frontend.
- Listing and image persistence after browser refresh.
- Placeholder rendering for listings without photos.

### Known Limitations

- Advanced image decoding and metadata sanitization are not implemented.
- Deleting listing metadata does not automatically remove the corresponding Storage objects.
- Native Android image uploads and production deployment require additional verification.
- Additional automated endpoint authorization and storage failure tests are recommended.

### Related Frontend Issue

[Issue #32 — Implement Lost and Found listing creation with image upload](https://github.com/438-Lost-N-found/Lost-N-Found-FrontEnd/issues/32)