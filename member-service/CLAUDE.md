# CLAUDE.md

Guidance for Claude Code (claude.ai/code) when working in `member-service`. How to run it is in `README.md`.

## Overview

`member-service` holds the members of the platform and serves them over REST and a small Thymeleaf front end. Spring
Boot 4.1.2, Java 21, Maven, MongoDB. Base package `kitchen.sink.member`, port 8081 (`SERVER_PORT`). It has two roles:

- **Resource server:** every API checks the RS256 access token issued by `../auth-service`. It only holds the public key
  and never signs tokens.
- **Public OAuth 2 client of auth-service** (authorization code + PKCE) for the browser pages: login, callback, `/home`
  and logout.

Auth-service creates members here with `POST /members` after a registration commits.

## Architecture

`controller` → `service` (interface in `service/`, implementation in `service/impl/`) → `repository` → `entity`.
Constructor injection; DTOs and the entity are records; MapStruct (`mapper/MemberMapper`) maps between them. Other
packages: `client` (Feign client for auth-service), `config`, `exception`, `security`, `util` (`EmailNormalizer`,
`Pkce`).

Controller methods are package-private, except those with `@PreAuthorize`, which must be `public` for method security
to apply.

## Endpoints

| Endpoint | Access | Behaviour |
|---|---|---|
| `GET /members?pageNo=&pageSize=` | `profile:view:any` | `PaginatedResponse<MemberResponse>`, sorted by last name then first name. `pageNo` is 1-based (default 1, `@Min(1)`), `pageSize` default 10 (`@Min(1) @Max(50)`) |
| `GET /members/me` | `profile:view:self` | The caller's own member. The email is the token's `sub` (`@AuthenticationPrincipal(expression = "subject")`), normalized by `EmailNormalizer`; 404 through `MemberNotFoundException` |
| `POST /members` | open | Body `CreateMemberRequest` (`email`, `phoneNo`, `firstName`, optional `lastName`). 201 with a `MemberResponse`, 409 if the email exists |
| `GET /actuator/health` | public | |
| `GET /`, `GET /pages/**`, `GET /register`, `GET /oauth/login`, `GET /oauth/callback` | public | Welcome page, static files, redirect to auth-service's register page, OAuth client |
| `POST /oauth/logout` | `access-token` cookie | Revokes the session and clears the cookies |
| `GET /home` | `access-token` cookie | Page after login |

`POST /members` has no token check because auth-service has no service-client token. It must stay on the internal
network (no gateway or ingress route). The note on `MemberController#createMember` says the same.

Errors are `ErrorResponse(status, message, timestamp)`. `exception/GlobalExceptionHandler` maps
`MemberNotFoundException` and `NoResourceFoundException` to 404, `MemberAlreadyExistsException` to 409, validation and
unreadable or mistyped requests to 400, and anything else to a generic 500. It rethrows `AccessDeniedException` so the
403 is written by the security handlers. 401 and 403 from the filter chain use the same JSON shape
(`security/RestAuthenticationHandlers`).

## Security

`config/SecurityConfig`: stateless (no HTTP session), CSRF off, `@EnableMethodSecurity`. Public: `/actuator/health`,
the pages and OAuth endpoints in the table above, and `POST /members`. Everything else needs a valid bearer token. The
permission rules are `@PreAuthorize("hasAuthority('<permission>:<scope>')")` on `MemberController`; a new endpoint
without the annotation is open to any logged-in user.

**Token checks** (`config/JwtConfig`, settings in `JwtProperties` under `app.security.jwt`):

- RS256 signature with `public-key`, the PEM contents of `JWT_PUBLIC_KEY` (same value as in auth-service). No default.
  The app does not start unless it is an X.509 RSA public key of at least 2048 bits. A literal `\n` stands for a line
  break.
- Expiry, `iss` equal to `issuer` (`JWT_ISSUER`) and `aud` containing `audience` (`JWT_AUDIENCE`, default
  `member-service`). Every `oauth_client` in auth-service must list `member-service` in its `aud`.

**Authorities:** `security/RbacAuthoritiesConverter` turns the `roles` claim, a list of
`{role, pgs, scope}` objects, into `ROLE_<role>` and `<pg>:<scope>` authorities. `pgs` entries are used as given, so
they may contain `:` or `.`. Scope `any` also grants `<pg>:self`. Tokens without a usable `roles` claim get no
permissions (403 on the protected APIs) until they are refreshed.

**Bearer token sources:** the bearer resolver reads the `Authorization` header. Only for `/home` and `/home/**` does it
also read the `access-token` cookie when there is no header. The cookie is never accepted for the REST APIs, because a
browser sends cookies by itself and that is what CSRF abuses. `POST /oauth/logout` is the one state-changing endpoint
that works from the cookie, and `SecurityConfig` requires the `access-token` cookie for it (a header alone is a 403 for
an authenticated caller, a 401 for an anonymous one); `SameSite=Lax` and POST-only keep other sites from triggering it.

**Entry point:** `/home` and `/home/**` without a valid token redirect to `/oauth/login`; every other path gets the JSON
401 from `RestAuthenticationHandlers`.

## OAuth client (login, register, logout)

Client id `app.oauth.client-id`, redirect URI `app.oauth.redirect-uri` (`http://localhost:8081/oauth/callback`), both
registered on the `oauth_client` in auth-service. Classes: `OAuthController` (`/oauth/**`), `OAuthClientService`
(`OAuthClientServiceImpl`), `AuthServiceClient` (Feign), `HomeController` (`/`, `/register`, `/home`),
`HomePageService` (`HomePageServiceImpl`).

1. `GET /oauth/login`: `OAuthClientService.start` creates a random PKCE verifier and `state`, calls auth-service's
   authorize endpoint and reads the 302 `Location` and its `request_id`. The browser is redirected to auth-service's
   hosted login page, and the verifier and state are stored in cookies.
2. `GET /oauth/callback`: the `code`, the `state` and both flow cookies must be present and the `state` must equal the
   cookie, otherwise the user goes to `/?error=token_failed` without any call to auth-service. Then the code and
   verifier are exchanged at `/oauth2/token`, the token cookies are set and the browser is redirected to `/home`. The
   flow cookies are deleted on success and on every failure.
3. `GET /home`: `HomePageService.load` returns the member's display name and, if the token has `profile:view:any`, a
   page of members (10 per page, `?pageNo=`, `?pageSize=` kept between 1 and 50). Without that authority the Members
   section is not rendered. The templates have no JavaScript and are styled by `static/pages/home.css`.
4. `POST /oauth/logout`: calls auth-service's `POST /auth/logout` with the access token from the cookie. On success it
   clears both token cookies and redirects (303) to `/`. If auth-service does not revoke the session, the cookies are
   kept (the user is still signed in) and the response is a `502` `ErrorResponse` with the message "An error occurred
   while logging you out." and no redirect.

`GET /register` is not OAuth: it redirects to `app.oauth.register-url`, auth-service's hosted register page.

**Cookies** (all built by `OAuthController.cookie(...)`: `HttpOnly`, `SameSite=Lax`, `Secure` when the request came over
https):

| Cookie | Path | Max-Age | Content |
|---|---|---|---|
| `oauth-verifier` | `/oauth` | 10 min | PKCE code verifier |
| `oauth-state` | `/oauth` | 10 min | `state`, compared on the callback (login CSRF) |
| `access-token` | `/` | the token's `expiresIn`, 900 s if missing | access JWT |
| `refresh-token` | `/` | 7 days | refresh token, set when auth-service returns one; nothing reads it |

A cookie is deleted by sending it again with an empty value, `Max-Age=0`, and the same path.

**Failures** redirect to `/?error=<reason>`; `HomeController.ERRORS` holds the messages: `unreachable`
(auth-service did not answer, Feign status ≤ 0), `authorize_failed`, `invalid_client` (authorize answered 400),
`token_failed`, and a generic text for any other value. The exception message, the cause and any detail from
auth-service are only logged, never sent to the browser.

**Feign client** (`AuthServiceClient`, `@FeignClient(name = "auth-service", url = "${app.oauth.baseUrl}")`): the
annotation `url` is the base URL (`BASEURL`, default `http://localhost:8080`); there is no service discovery, so Spring
Cloud OpenFeign needs it to build the client. Every method takes the configured endpoint (`authorize-url`, `token-url`,
`logout-url`) as a `URI` first argument and Feign sends the call there. Settings under
`spring.cloud.openfeign.client.config.auth-service`: connect timeout 2 s, read timeout 3 s, `follow-redirects: false`
(the authorize 302 is read, not followed; Feign reports it as a `FeignException` with the `Location` header).
Spring Cloud is on release train 2025.1.3 (Oakwood), which supports Boot 4.1, so the compatibility verifier stays on.

Never log codes, verifiers, states, tokens or the `Authorization` header.

## Data

Own MongoDB database (`MONGODB_URI`, `MONGODB_DATABASE`, default `member-db`), not auth-service's `auth-db`.

- `entity/Member` (collection `member`) is a record: `id`, `email`, `phoneNo` (`phone_number`), `firstName`
  (`first_name`), `lastName` (`last_name`). It has no password hash. The unique index `uk_member_email` comes from
  `@Indexed` and is created at startup (`spring.data.mongodb.auto-index-creation`). There is no index for the sorted
  list.
- `MemberRepository` extends `MongoRepository`. `MemberService.createMember` is the only write: it maps the request with
  `MemberMapper` (email normalized, id left to MongoDB) and saves; a `DuplicateKeyException` becomes
  `MemberAlreadyExistsException` (409). `getMembers` and `findByEmail` are `@Transactional(readOnly = true)`.
- `config/MongoConfig` registers a `MongoTransactionManager` (client-default read and write concern, no commit time
  limit) when `app.mongo.transactions.enabled` is true or missing.
  Transactions need a replica set. On a standalone MongoDB set `MONGO_TRANSACTIONS_ENABLED=false`: no manager is created
  and `@Transactional` is ignored.
- Never log request data of `POST /members` (PII). `CreateMemberRequest.toString()` prints nothing.

## Tracing and logging

`spring-boot-micrometer-tracing-opentelemetry` and `feign-micrometer` are on the classpath without an exporter: trace ids
appear in logs and the W3C `traceparent` header is read from incoming requests and sent on calls to auth-service, but no
spans are exported. The log
pattern prints `[traceId=... spanId=...]`, blank outside a request. Log ids and outcomes, never secrets or PII.

## Tests

Run with `mvn test` (no MongoDB needed). Add `-Djacoco.skip=true` if the JDK is newer than the bundled JaCoCo supports.
Surefire's `argLine` loads the Mockito agent together with JaCoCo; keep it when editing the build.

- `MemberControllerTest`: `@WebMvcTest` with filters off. The caller of `/members/me` is set with a
  `JwtAuthenticationToken` in the `SecurityContextHolder`, because `@AuthenticationPrincipal` reads it.
- `SecurityConfigTest`: the real filter chain and decoder, tokens signed by `TestTokens` with the key pair in
  `src/test/resources/test-keys`; the public key is in `jwt-test.properties`.
- `OAuthControllerTest`, `HomeControllerTest`: controller tests for the OAuth client and pages.
- `OAuthClientServiceImplTest`, `AuthServiceClientTest`: a real Feign client against a local `HttpServer`. These tests
  use `@SpringJUnitConfig`, which does not load `application.yaml`, so they register `app.oauth.baseUrl` and
  `app.oauth.token-url` as dynamic properties.
- `MemberServiceImplTest`, `HomePageServiceImplTest`, `RbacAuthoritiesConverterTest`, `JwtConfigTest`,
  `MongoConfigTest`, `MemberMapperTest`, `EmailNormalizerTest`, `PkceTest`: unit tests.
- `MemberServiceApplicationTests`: full context; MongoDB is only contacted when a query runs.
