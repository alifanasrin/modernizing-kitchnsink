# member-service

Member APIs and a small browser front end for the membership platform. It is a resource server (it checks the RS256
access tokens that `../auth-service` issues) and a public OAuth 2 client of auth-service (authorization code + PKCE).

Spring Boot 4.1.2, Java 21, Maven, MongoDB. Port `8081`.

## What it serves

| Endpoint | Access | What it does |
|---|---|---|
| `GET /members?pageNo=1&pageSize=10` | bearer token with `profile:view:any` | Page of members sorted by last name, then first name (`pageNo` from 1, `pageSize` 1 to 50) |
| `GET /members/me` | bearer token with `profile:view:self` | The caller's own member (the email is the token's `sub`); 404 if there is none |
| `POST /members` | open (internal network only) | Creates a member; called by auth-service after a registration. 201, or 409 if the email exists |
| `GET /actuator/health` | public | Health check |
| `GET /` | public | Welcome page with Login and Register |
| `GET /register` | public | Redirects to auth-service's hosted register page |
| `GET /oauth/login`, `GET /oauth/callback` | public | Start and finish the login with auth-service |
| `GET /home` | `access-token` cookie | Page shown after login; lists members when the token has `profile:view:any` |
| `POST /oauth/logout` | `access-token` cookie | Revokes the session at auth-service and clears the cookies |

Every other request needs `Authorization: Bearer <access token>`. Errors are JSON: `{"status", "message", "timestamp"}`.

## Run it locally

Start the pieces in this order: MongoDB, auth-service, member-service.

### 1. Prerequisites

| Requirement | Notes |
|---|---|
| JDK 21 or newer | `java -version` |
| Maven 3.9+ | `mvn -v` |
| MongoDB | Database `member-db` is created on first write. See step 2 for standalone or replica set |
| auth-service on `http://localhost:8080` | Needed to log in. Not needed to start member-service |
| auth-service's **public** key | The same PEM auth-service signs with. member-service never holds the private key |

### 2. Start MongoDB

A **standalone** server is enough for local work. It cannot run transactions, so turn them off when you start the
service (step 5):

```bash
docker run -d --name mongo -p 27017:27017 mongo:7
```

For transactions (as in production) use a single-node **replica set** instead:

```bash
docker run -d --name mongo -p 27017:27017 mongo:7 --replSet rs0
docker exec mongo mongosh --eval 'rs.initiate({_id: "rs0", members: [{_id: 0, host: "localhost:27017"}]})'
export MONGODB_URI="mongodb://localhost:27017/?replicaSet=rs0"
```

### 3. Give the service auth-service's public key

The key is passed as the PEM **contents** (not a file path) in `JWT_PUBLIC_KEY`. There is no default: the service
refuses to start without a valid RSA public key of at least 2048 bits.

```bash
export JWT_PUBLIC_KEY="$(cat ../auth-service/keys/public.pem)"
```

If you generate a new pair for auth-service, give auth-service the private key as `JWT_PRIVATE_KEY` and this service the
public one:

```bash
openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048 -out private.pem   # PKCS#8, for auth-service
openssl pkey -in private.pem -pubout -out public.pem                            # X.509, for member-service
```

A value written on one line with a literal `\n` between the PEM lines also works.

### 4. Register this service as a client in auth-service

Login only works when auth-service knows this service. In auth-service's database (`auth-db`) add a document to
`oauth_client`:

```js
db.getSiblingDB("auth-db").oauth_client.insertOne({
  clientId: "5aeaf2312d8a55033ecdefcn",
  name: "member-service",
  aud: ["auth-service", "member-service"],
  redirectUris: ["http://localhost:8081/oauth/callback"],
  active: true
})
```

- `clientId` must equal `OAUTH_CLIENT_ID` (default above) and the redirect URI must equal `OAUTH_REDIRECT_URI`, exactly.
- `aud` must contain `member-service` (this service rejects tokens without it) and `auth-service` (auth-service's own
  logout call checks it).
- The user must have a role in auth-service that grants `profile:view:self`, and `profile:view:any` to see the member
  list. Roles are managed through auth-service's `/roles` APIs.

### 5. Start member-service

```bash
export MONGO_TRANSACTIONS_ENABLED=false     # only for a standalone MongoDB
mvn spring-boot:run                         # http://localhost:8081
```

Or build and run the jar:

```bash
mvn clean package -DskipTests
java -jar target/member-service-0.0.1-SNAPSHOT.jar
```

### 6. Check that it is up

```bash
curl http://localhost:8081/actuator/health      # {"groups":["liveness","readiness"],"status":"UP"}
curl -i http://localhost:8081/members           # 401: a token is required
```

Open `http://localhost:8081/` and click **Login**. With auth-service running you are sent to its login page and back to
`/home`. With auth-service stopped the welcome page shows "The sign-in service could not be reached".

## Configuration

Every setting is in `src/main/resources/application.yaml` and can be overridden with an environment variable.

| Variable | Default | Meaning |
|---|---|---|
| `SERVER_PORT` | `8081` | HTTP port |
| `JWT_PUBLIC_KEY` | none, required | PEM contents of auth-service's public key |
| `JWT_ISSUER` | `http://localhost:8080/auth-service` | Required `iss` of tokens; equal to auth-service's `JWT_ISSUER` |
| `JWT_AUDIENCE` | `member-service` | Value that must be in the token's `aud` |
| `MONGODB_URI` | `mongodb://localhost:27017` | MongoDB connection string |
| `MONGODB_DATABASE` | `member-db` | This service's own database (not auth-service's) |
| `MONGO_TRANSACTIONS_ENABLED` | `true` | `false` on a standalone MongoDB; transactions need a replica set |
| `OAUTH_CLIENT_ID` | `5aeaf2312d8a55033ecdefcn` | Client id registered in auth-service |
| `OAUTH_REDIRECT_URI` | `http://localhost:8081/oauth/callback` | Redirect URI registered in auth-service |
| `BASEURL` | `http://localhost:8080` | Base URL of auth-service for the Feign client (every call overrides it with its own endpoint URL) |
| `OAUTH_AUTHORIZE_URL` | `http://localhost:8080/oauth2/authorize` | auth-service's authorize endpoint |
| `OAUTH_TOKEN_URL` | `http://localhost:8080/oauth2/token` | auth-service's token endpoint |
| `OAUTH_LOGOUT_URL` | `http://localhost:8080/auth/logout` | auth-service's logout endpoint |
| `OAUTH_REGISTER_URL` | `http://localhost:8080/register` | auth-service's hosted register page |

Calls to auth-service time out after 2 s to connect and 3 s to read.

## Tests

```bash
mvn test                              # all tests; no MongoDB needed
mvn test -Dtest=SecurityConfigTest    # one class
mvn test -Dtest=OAuthControllerTest#logout_isPostOnly   # one method
```

Tests are signed with a throwaway key pair in `src/test/resources/test-keys`; its public key is in
`src/test/resources/jwt-test.properties`. If the JDK is newer than the bundled JaCoCo supports, the build prints
"Unsupported class file major version" while instrumenting; add `-Djacoco.skip=true` to silence it. The coverage
report is written to `target/site/jacoco` otherwise.

## Troubleshooting

| Symptom | Cause |
|---|---|
| Fails at startup with "app.security.jwt.public-key ... must be set" | `JWT_PUBLIC_KEY` is empty |
| Fails at startup with "The JWT key is not a PEM 'PUBLIC KEY'" or "at least 2048 bits" | Wrong key type or size; use an X.509 RSA public key |
| Every request with a token is 401 | `JWT_PUBLIC_KEY` is not auth-service's key, or `iss` / `aud` does not match `JWT_ISSUER` / `JWT_AUDIENCE` |
| 403 on `/members` or `/members/me` | The token has no role with `profile:view:any` / `profile:view:self`; tokens issued before a role change need a refresh |
| `/oauth/login` returns to `/?error=unreachable` | auth-service is not running or `BASEURL` / `OAUTH_*_URL` are wrong |
| `/?error=invalid_client` | The client is not registered in auth-service (step 4) |
| `/?error=token_failed` | State mismatch, expired code (10 min flow cookies, 60 s code) or a refused exchange |
| Reads fail with "Transaction numbers are only allowed on a replica set member" | Standalone MongoDB: set `MONGO_TRANSACTIONS_ENABLED=false` |
| Logout returns 502 | auth-service did not revoke the session; you are still signed in, try again |
