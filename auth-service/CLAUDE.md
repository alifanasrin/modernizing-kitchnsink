# CLAUDE.md

Guidance for Claude Code (claude.ai/code) when working in `auth-service`. Setup and how to run it are in `README.md`.

## Overview

`auth-service` is the authorization server and identity store of the platform. Spring Boot 4.1.2, Java 21, Maven
(`./mvnw`), MongoDB (database `auth-db`). Base package `kitchen.sink.demo` (the checkout directory and package keep the
old `demo` name), port 8080. It:

- registers members (password, hosted register page) and creates the same member in `../member-service`;
- is the OAuth 2.1 authorization server for registered public clients (authorization code + PKCE, hosted login page,
  refresh tokens) and signs RS256 access tokens;
- holds the roles, permission groups and member-to-role mapping that go into the tokens;
- deactivates accounts and revokes sessions.

`../member-service` verifies the tokens with the public key and serves the member data. Nothing else reads this
service's tokens.

## Commands

```bash
./mvnw spring-boot:run                       # run on http://localhost:8080 (MongoDB, JWT_PRIVATE_KEY and JWT_PUBLIC_KEY needed)
./mvnw clean package                         # build the jar into target/
./mvnw test                                  # all tests except the ones tagged "integration"
./mvnw test -DexcludedTestGroups=none        # also the integration tests (need MongoDB at localhost:27017)
./mvnw test -Dtest=ClassName#methodName      # one test
```

Add `-Djacoco.skip=true` if the JDK is newer than the bundled JaCoCo. Surefire's `argLine` loads the Mockito agent with
JaCoCo (`@{argLine} -javaagent:... -Xshare:off`) and the compiler's `annotationProcessorPaths` order (Lombok,
`lombok-mapstruct-binding`, MapStruct) is required; keep both when editing `pom.xml`. No linter or formatter is set up.

## Architecture

`controller` → `service` (interface in `service/`, implementation in `service/impl/`) → `repository` (Spring Data
`MongoRepository`, with `*Custom` interfaces and `repository/impl` for atomic `MongoTemplate` operations) → `entity`.
Other packages: `client` (Feign client for member-service), `config`, `constant`, `dto/request`, `dto/response`
(records), `enumeration`, `exception`, `mapper`, `security`, `util`. Constructor injection everywhere.

Responsibilities are split by interface:

- `AuthService` proves identity (password) and logs out; `AuthorizationCodeService` runs the authorize step and issues
  codes; `TokenExchangeService` hands a token request to the `GrantHandler` of its grant type.
- `SessionService` only changes sessions (start, rotate the refresh token hash, revoke); it never creates or checks
  tokens.
- `SessionTokenIssuer` builds a `TokenResponse` for a session; `AccessTokenIssuer` is the token contract (`JwtService`
  is the RS256 implementation); `AccessResolver` (`RbacAccessResolver`) reads the member's roles for the token.
- Configuration: `SecurityConfig` (filter chain), `JwtConfig` (keys, encoder, decoder), `PasswordEncoderConfig`,
  `AuthenticationConfig`, `MongoConfig`.

Controller methods are package-private, except those with `@PreAuthorize`, which must be `public` for method security
to apply. Entities carry small behaviour (`Member.canLogIn`, `Role.create`, `AuthorizationGrant.provenBy`,
`OAuthClient.allows`).

## Endpoints

| Endpoint | Access | Behaviour |
|---|---|---|
| `POST /member/register` | public | `RegistrationRequest` → 200 `RegistrationResponse`; 400, 409, 500 or 503 on failure |
| `POST /member/deactivate/{email}` | `account:deactivate:self` | 204, see Deactivation |
| `GET /login`, `GET /register` | public | Hosted pages (Thymeleaf `templates/login.html`, `register.html`) |
| `POST /login` | public, form-encoded | `email`, `password`, `request_id`; 302 to the client with the code, or 303 back to `/login` |
| `GET /oauth2/authorize` | public | Starts the flow; 302 to the login page |
| `POST /oauth2/token` | public, JSON | `authorization_code` and `refresh_token` grants |
| `POST /auth/logout` | bearer token | 204; revokes the token's session |
| `POST /roles`, `GET /roles`, `DELETE /roles/{roleName}` | `role:update:any`, `role:view:any`, `role:delete:any` | Role management |
| `PUT /roles/{roleName}/permission-codes` | `role:update:any` | Replaces a role's permission groups |
| `POST /members/{email}/roles/assign` | `role:update:any` | Replaces a member's roles |
| `/actuator/health`, `/openapi.yaml`, Swagger UI | public | |

`SecurityConfig` is stateless (no HTTP session, CSRF off), `@EnableMethodSecurity`. Public paths are listed in its
`PUBLIC_GET`, `PUBLIC_POST` and `PUBLIC_ANY_METHOD` arrays; everything else needs `Authorization: Bearer <jwt>`. **The
permission rules are `@PreAuthorize("hasAuthority('<permission>:<scope>')")` on the controller methods; a new endpoint
without the annotation is open to any logged-in user.** The bearer resolver ignores the `Authorization` header on public
paths, so an expired token sent to `/login` or `/oauth2/token` does not turn into a 401. 401 and 403 are written as
`ErrorResponse` JSON by `security/RestAuthenticationHandlers`; `GlobalExceptionHandler` rethrows `AccessDeniedException`
so the 403 still comes from there. The hosted pages carry a CSP of `default-src 'self'; script-src 'self'; style-src
'self'; frame-ancestors 'none'; base-uri 'none'` with no `form-action`, because the login form's 302 goes to the client's
redirect URI. That is why the pages use `static/pages/register.js` and `auth.css` and no inline scripts.

## Registration and member-service

`MemberServiceImpl.registerUser` is one `@Transactional` method:

1. Normalize the email (`util/EmailNormalizer`), check the password (`PasswordPolicy`), hash it, save the `Member`.
2. Call member-service's `POST /members` through the Feign client `client/MemberServiceClient` with a
   `CreateMemberRequest` (`email`, `phoneNo`, `firstName`, `lastName`; never the password or its hash). Base URL
   `app.member-service.url` (`MEMBER_SERVICE_URL`, default `http://localhost:8081`); connect timeout 2 s, read timeout
   3 s under `spring.cloud.openfeign.client.config.member-service`. The call is synchronous and carries no token.
3. Assign the default role `USER` (`Constant.DEFAULT_ROLE`) through `MemberRoleService.assign`.

Nothing catches a failure, so the transaction rolls back (on a replica set; on a standalone MongoDB `@Transactional` is
ignored and the saved member stays). `GlobalExceptionHandler` answers: member-service 409 → 409 "Member Already Exist";
member-service 503 or no answer (status -1) → 503 "Registration is temporarily unavailable, please try again later";
any other Feign error → 500; a `DuplicateKeyException` on the email → 409; an unknown `USER` role →
`InvalidRoleRequestException` → 400 (so the `USER` role must exist). Causes are only logged. There is no retry; a failure
after member-service accepted the member leaves that member there. `CreateMemberRequest` must stay in sync with
member-service's.

Spring Cloud is on release train 2025.1.3 (Oakwood), which supports Boot 4.1, so the compatibility verifier stays on.

## OAuth 2.1 authorization code + PKCE

Clients are `OAuthClient` documents (collection `oauth_client`): `clientId`, `name`, `aud` (audiences of its tokens),
exact-match `redirectUris`, `active`. All clients are public (no secret). There is no API to manage them; insert
documents directly.

1. **`GET /oauth2/authorize`** (`OAuthController` → `AuthorizationCodeService.authorize`): parameters `response_type=code`,
   `client_id`, `redirect_uri`, `code_challenge` (43-character base64url), `code_challenge_method=S256` (no `plain`) and
   an optional `state` (printable ASCII, max 512). An unknown or inactive client, or a redirect URI that is not an
   exact match, is a 400 and is never redirected to. Other bad parameters are a 302 to the redirect URI with `error`,
   `error_description`, the `state` and `iss`. A valid request is stored as an `AuthorizationGrant` (collection
   `oauth_authorization`, status `REQUESTED`) under a random `requestId` for 5 minutes, and the answer is a 302 to
   `app.oauth.login-url` (`OAUTH_LOGIN_URL`, default this service's `/login`) with `?request_id=`.
2. **`POST /login`** (`PageController` → `AuthService.login`): the form is a plain browser POST (the 302 with the code
   must be followed by the browser, which a `fetch` could not do). An unknown or expired request is refused before the
   member is looked up. After the password is accepted, `complete` turns the grant into a one-time code (60 s; only its
   SHA-256 is stored; the `requestId` is removed; status `CODE_ISSUED`) and the answer is a 302 to the redirect URI with
   `code`, `state` (if sent) and `iss` (RFC 9207), built by `ClientRedirects`. Failures are a 303 to
   `/login?request_id=...&error=invalid|invalid_input|expired` (`LoginError`). There is no second factor.
3. **`POST /oauth2/token`** (JSON body `TokenRequest` with `grantType`, `clientId`, `code`, `codeVerifier`,
   `refreshToken`; JSON on purpose, not form-encoded): `TokenExchangeServiceImpl` asks `GrantHandlerFactory` for the
   handler, calls `validateMandatoryParams` and `handle`. A new grant type is a new `GrantHandler` `@Service`; two
   handlers for one type fail at startup, an unknown type is a 400. Responses are `Cache-Control: no-store`.
   - `AuthorizationCodeGrantHandler`: `AuthorizationGrantStore.consumeCode` atomically moves the grant from
     `CODE_ISSUED` to `USED` (unexpired only), so a code works once. Then `grant.provenBy` checks the client id and the
     PKCE verifier (`Pkce.matches`), the client must be active and still allow the stored redirect URI, and the member
     must exist and be active. It then creates the session id, the access JWT and the refresh secret, saves the session
     (`SessionService.start`, only the refresh secret's hash) and records the `sessionId` on the grant. `handle` is
     `@Transactional(noRollbackFor = InvalidGrantException.class)`: a rollback would restore the burnt code and allow
     verifier guessing. A replayed code is a plain 400; nothing is revoked.
   - `RefreshTokenGrantHandler`: the client must be active; `SessionService.rotateRefreshToken` replaces the hash in one
     atomic `findAndModify` that matches the presented hash and the client id; the owner must exist and be active (else
     401). The session's expiry is not extended, and the new access token is capped at it. A refresh token that is
     unknown, already replaced or another client's is a 400; no session is revoked.
   - Every refusal of a grant is the same 400 "Invalid Grant Request".

## Tokens and sessions

- **Access token:** RS256 JWT, 15 minutes (`app.security.jwt.access-token-ttl`), never longer than the session.
  Claims: `iss` (`app.security.jwt.issuer`), `sub` = the member's email, `iat`, `exp`, `jti`, `aud` = the `aud` list of
  the client it was issued to, `azp` = the client id, `sid` = session id, `ip` = the IP the session started from (a claim
  only; requests are not compared with it), `roles` (see RBAC). The decoder (`JwtConfig`) checks signature, expiry,
  `iss`, and that `aud` contains `app.security.jwt.audience` (`JWT_AUDIENCE`, default `auth-service`). Every client's
  `aud` list therefore needs `auth-service`, and `member-service` to call that service.
- **Refresh token:** a random 256-bit secret that names nothing; the session is found by its SHA-256
  (`Session.refreshTokenHash`). Only hashes are stored. Lifetime `app.security.jwt.refresh-token-ttl` (1 day), which is
  also the session's lifetime. `TokenResponse(accessToken, tokenType, expiresIn, refreshToken, sessionId)`.
- **`Session`** (collection `session`): `userId` (the member's Mongo `_id`), `clientId`, `refreshTokenHash`,
  `createdAt`, `lastUsedAt`, `expiresAt`, `ipAddress`. No token is issued without a session and a registered client.
- **Logout:** `POST /auth/logout` decodes the bearer token (401 "Invalid or expired access token" if invalid or
  without `sid`) and deletes that session. Access tokens are checked statelessly, so a revoked session's access token
  works until it expires; its refresh token stops working at once.
- Config is `app.security.jwt.*` (`JwtProperties`). Keys are the PEM **contents** of `JWT_PRIVATE_KEY` (PKCS#8) and
  `JWT_PUBLIC_KEY` (X.509), at least 2048 bits, matching; `config/JwtKeys` parses them and the app does not start
  without a valid pair. A literal `\n` stands for a line break.

## Passwords

`PasswordPolicy`: 15 to 64 characters, counted in code points, fixed constants (not configuration); every character is
allowed, no trimming, truncating or normalization, no composition rules. `RegistrationRequest` and `LoginRequest` check
the same 15 to 64 in UTF-16 units. Hashing is SHA-256, Base64, then BCrypt (`Sha256BcryptPasswordEncoder`), stored as a
bare `$2a$...` string with no algorithm label; hashes are not migrated between schemes. Login runs through an
`AuthenticationManager` (`ProviderManager` + `PasswordAuthenticationProvider` + `MemberUserDetailsService`). A member
without a password or a deactivated one is treated as unknown. Every failure is the same 401 "Invalid email or
password", and an over-long password is refused before hashing. The response time is not equalized: an unknown email
answers faster than a wrong password. `RegistrationRequest`, `LoginRequest`, `TokenRequest` and `TokenResponse` redact
secrets in `toString()`; keep that.

## RBAC

- **Collections:** `permissions` (`name` such as `profile:view`, `shortcode`, the readable code roles reference, for example `profile:view`, `description`, timestamps),
  `role` (`name`, `scope` `SELF` or `ANY`, `permissionCodes` = permission shortcodes, timestamps) and `member_role`
  (`memberId`, `roleId` as ObjectIds, `createdAt`). `Member` has no roles field. The permission groups in use are `profile:read`,
  `profile:update`, `profile:view`, `account:deactivate`, `role:view`, `role:update` and `role:delete`. The application
  does not insert them or any role; those documents must exist in the database.
- **Token claim:** `RbacAccessResolver` reads the member's roles when a token is issued. `JwtService` writes `roles`, a
  list of `{role, pgs, scope}` objects (`Access.RoleGrant`), one per role: the role name, the role's `permissionCodes`
  as stored, and the role's own scope (`self` or `any`). Each role keeps its own scope; a member with no roles gets an
  empty list.
- **Authorities:** `RbacAuthoritiesConverter` (set on the `JwtAuthenticationConverter` in `SecurityConfig`) turns each
  entry into `ROLE_<role>` and, for every `pgs` entry, `<pg>:<scope>`; scope `any` also grants `<pg>:self`. An entry that
  is not an object, has no role name or has an unknown scope grants nothing. The `@PreAuthorize` rules compare these
  strings, for example `role:update:any`.
- **`POST /roles`** (`RoleService.create`, `@Transactional`): `RoleRequest(name, permissionCodes, scope)`; 201
  `RoleResponse`. A taken name is 409 "Role Already Exist"; unknown codes are a 400 with the role error body below.
- **`GET /roles`:** every role as `RoleDetailResponse` (`name`, `scope`, `permissions` as `PermissionDetail`,
  timestamps); no pagination.
- **`DELETE /roles/{roleName}`:** 204; 404 "Role not found"; 409 "Role is assigned to members" while any `member_role`
  references it. The check and the delete share one transaction; there is no guard against a concurrent assignment.
- **`PUT /roles/{roleName}/permission-codes`** (`RolePermissionServiceImpl.replace`): body `{"permissionGroups": [...]}`,
  replaces all codes of the role, 200 `RoleResponse`; 400 for unknown codes, 404 if the role is gone.
- **`POST /members/{email}/roles/assign`** (`MemberRoleServiceImpl.assign`): body `{"roles": [...]}` (not empty),
  **replaces all roles of the member**: roles outside the list are removed and each listed role is upserted. Unknown role
  names are a 400 and nothing changes; unknown member is 404. 200 `MemberRolesResponse(email, roles)`.
- **Role error body (400):** `InvalidRoleRequestException` carries a `RoleRequestErrors`, answered as
  `{"status":400,"message":"Invalid role request","errors":{"invalidRole":"...","invalidRoles":[...],"invalidPermissionCodes":[...]},"timestamp":...}`;
  only the entries that apply are present.

## Deactivation

`POST /member/deactivate/{email}` needs `account:deactivate:self`; the controller then checks whether the caller also has
`account:deactivate:any`. With scope `any` any account may be deactivated; with scope `self` the email must equal the
token's `sub` (normalized), otherwise 403 "You can only deactivate your own account", decided before the member is looked
up. Unknown member: 404. `MemberRepository.deactivate` sets `Member.deactivatedAt` with one atomic `$min` (repeat calls
keep the first time) and `SessionService.revokeAll` deletes the member's sessions, in one transaction. A deactivated
member cannot log in, exchange a code or refresh; access tokens already issued work until they expire. member-service is
not told.

## Data

- **Collections:** `member` (`email`, `phone_number`, `first_name`, `last_name`, `deactivated_at`, `password_hash`;
  `Member.id`, the Mongo `_id`, is the internal key, the email the public one), `oauth_client`, `oauth_authorization`,
  `session`, `permissions`, `role`, `member_role`. `docs/database-schema.md` has the diagram and
  `docs/database-schema-notes.md` the indexes the collections are expected to have: unique `member.email`, unique
  `oauth_client.clientId`, unique sparse `oauth_authorization.requestId` and `codeHash`, TTL indexes on
  `oauth_authorization.expiresAt` and `session.expiresAt`, unique `session.refreshTokenHash`.
- **Indexes and seed data:** the code declares no indexes (no `@Indexed`) and inserts no data, so the indexes above, the
  `permissions` documents, the `USER` role and the `oauth_client` documents must already exist in the database. The
  duplicate-email 409 depends on the unique email index, and abandoned grants and expired sessions are only removed if the
  TTL indexes exist.
- **`config/MongoConfig`:** removes the
  `_class` field from stored documents, and registers a `MongoTransactionManager` (client-default read and write
  concern, no commit time limit) when `app.mongo.transactions.enabled` is true or missing.
  Transactions need a replica set; on a standalone MongoDB set `MONGO_TRANSACTIONS_ENABLED=false` and `@Transactional` is
  ignored.
- One-time secrets and rotation use atomic `findAndModify` operations (`MongoAuthorizationGrantStore`,
  `SessionRepositoryImpl`, `MemberRepositoryImpl`), never a read followed by a write. A method that burns a one-time
  secret and then throws must be `@Transactional(noRollbackFor = ...)` for that exception. Keep anything that retries
  after a duplicate-key error out of transactions: that error aborts the whole Mongo transaction.

## Errors

`exception/GlobalExceptionHandler` answers with `ErrorResponse(status, message, timestamp)`: `AuthenticationFailedException`
401, `ForbiddenException` 403, `NotFoundException` and `NoResourceFoundException` 404, `ConflictException` and
`DuplicateKeyException` 409, `InvalidPasswordException`, `InvalidGrantException`, `InvalidAuthorizationRequestException`,
validation errors and unreadable requests 400 ("Malformed request"), `InvalidRoleRequestException` 400 with the role
error body, `FeignException` as described under Registration, anything else a generic 500. **A new domain exception needs
its own handler.** Messages must be safe to show to clients.

## Tracing, logging, API docs

- Tracing: `spring-boot-micrometer-tracing-opentelemetry` and `feign-micrometer` with no exporter. Trace ids appear in
  the logs (`[traceId=... spanId=...]`, blank outside a request) and the W3C `traceparent` header is read from incoming
  requests and sent to member-service.
- Logging: every deciding class has an SLF4J `log`: INFO for state changes, WARN for refusals and security events, DEBUG
  for request entry, ERROR for unexpected failures. Log ids (`userId`, `clientId`, session id), never secrets or PII: no
  passwords, codes, tokens, verifiers, request ids or email addresses.
- `src/main/resources/static/openapi.yaml` is a hand-written OpenAPI 3.0.3 spec (`/member/*`, `/oauth2/*`, `/auth/*`,
  `/roles*`, `/members/{email}/roles/assign`) served at `/openapi.yaml` and shown by Swagger UI
  (`springdoc.swagger-ui.url`); update it when endpoints or DTOs change.
- `docs/` holds Mermaid diagrams with notes: `oauth2-pkce-flow`, `login-flow`, `registration-flow`, `database-schema`,
  and the sibling notification-service schema. Update the `.mmd` source and the `.md` together; the `.mmd` files have no
  code fences, and `;`, `&`, `<` and `>` must be written as `#59;`, `#38;`, `#lt;` and `#gt;`.

## Tests

Tests mirror the main packages. Controller tests are `@WebMvcTest` with `GlobalExceptionHandler` in the
`@ContextConfiguration` and `@AutoConfigureMockMvc(addFilters = false)`; service tests use Mockito. `SecurityConfigTest`
exercises the real filter chain against the test-only `ProtectedProbeController` (`/probe`). `AuthApplicationTests` and
`TracePropagationTest` start the whole application and need no MongoDB (it is only contacted when a query runs). Tests tagged
`integration` (`MongoAuthorizationGrantStoreTest`, repository tests) need a real MongoDB and are skipped by default.
Tokens in tests are signed with the throwaway key pair in `src/test/resources/test-keys`, loaded through
`@TestPropertySource(locations = "classpath:jwt-test.properties")`.

`.claude/skills/` holds project skills: `spring-boot-junit-testing` (writing JUnit 5 tests for Spring Boot) and
`springboot-engineer`.
