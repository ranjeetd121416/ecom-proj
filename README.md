# E-commerce product API

A Java 25 and Spring Boot 4.1.2 backend for a MySQL product catalog. Anyone can browse products, search and view images. Spring Security checks a signed JWT before allowing an administrator to create, update or delete products.

## Access rules

| Request | No token | Customer | Admin |
| --- | --- | --- | --- |
| `POST /api/auth/register` and `POST /api/auth/login` | Public | Public | Public |
| `GET /api/products` and `GET /api/products/search` | Allowed | Allowed | Allowed |
| `GET /api/product/{id}` and `GET /api/product/{id}/image` | Allowed | Allowed | Allowed |
| `GET /api/auth/me` | 401 | Allowed | Allowed |
| `POST /api/product` | 401 | 403 | 201 on success |
| `PUT /api/product/{id}` | 401 | 403 | 200 on success |
| `DELETE /api/product/{id}` | 401 | 403 | 204 on success |

Omit the Authorization header for public requests. If a client sends an expired or invalid bearer token, the security filter returns 401 even on public routes.

## Start locally

Install JDK 25, set `JAVA_HOME`, and create an empty MySQL database named `ecom_db`. Use a dedicated MySQL user with access to this database. Hibernate creates or updates the tables on startup.

From the repository root, run the following in Windows PowerShell. Adjust the username for your database.

```powershell
cd ecom-proj
$env:DB_USERNAME = "ecom_user"
$dbPassword = Read-Host "MySQL password" -AsSecureString
$env:DB_PASSWORD = [System.Net.NetworkCredential]::new("", $dbPassword).Password

$key = New-Object byte[] 32
$rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
$rng.GetBytes($key)
$rng.Dispose()
$env:ECOM_JWT_SECRET = [Convert]::ToBase64String($key)

.\mvnw.cmd spring-boot:run
```

The default JDBC URL is `jdbc:mysql://localhost:3306/ecom_db`. Set `DB_URL` to override it. On macOS or Linux, set the same environment variables, generate the key with `export ECOM_JWT_SECRET="$(openssl rand -base64 32)"`, and run `sh mvnw spring-boot:run` in the directory containing the POM.

The server listens at `http://localhost:8080`. The frontend origin `http://localhost:5173` is allowed. A frontend must include an admin bearer token on product writes. Keep the server signing key private. Regenerating it invalidates all previous tokens.

## Try the API in Postman

1. Send `POST /api/auth/register` with a JSON body containing `email` and `password`. Use your own test email and a password of 12–128 characters. The response includes `data.id`, `data.email` and `data.role`. Public registration always creates a customer. Reusing an email returns 409.
2. Send the same JSON to `POST /api/auth/login`. Copy `data.accessToken`. In Postman, choose **Authorization → Bearer Token** and paste the token without the word `Bearer`.
3. Send `GET /api/auth/me` with that token. It should show `CUSTOMER`. Try `POST /api/product` without a token and then with the customer token. Expect 401 and 403 respectively.
4. To exercise admin permissions in your own local database, register a second account you control. Verify its ID and email against the successful registration response. In MySQL Workbench, replace both example values below with that account's values and confirm exactly one row changes.

```sql
USE ecom_db;
UPDATE accounts
SET account_role = 'ADMIN'
WHERE id = 42
  AND email = 'catalog-admin@example.com'
  AND account_role = 'CUSTOMER';
```

5. Log in again as the promoted user. Confirm `GET /api/auth/me` shows `ADMIN` with the new token. There is no public role-change endpoint.
6. Send `POST /api/product` using the admin token and **Body → form-data**. Add a text part named `product` with its part content type set to `application/json`, plus a file part named `imageFile` containing an image. Let Postman set the multipart boundary. Example product part:

```json
{
  "name": "Headphones",
  "desc": "Over-ear headphones",
  "brand": "Studio",
  "category": "Audio",
  "price": 2499,
  "releaseDate": "2026-10-21",
  "available": true,
  "quantity": 4
}
```

7. Use the returned `data.id` to fetch the product and its image. For `PUT /api/product/{id}`, send the updated product as the same JSON part. The image is optional on update. Use `DELETE /api/product/{id}` only for a disposable product.

## How a request travels through the code

Follow these files in order to trace a login and a protected write.

1. [AuthController](ecom-proj/src/main/java/com/ranjeet/ecom_proj/controller/AuthController.java) accepts registration and login requests. [Account](ecom-proj/src/main/java/com/ranjeet/ecom_proj/model/Account.java) defaults to `CUSTOMER`. The application stores salted PBKDF2 password hashes and never returns them in the API.
2. [AuthService](ecom-proj/src/main/java/com/ranjeet/ecom_proj/service/AuthService.java) passes the submitted credentials to `AuthenticationManager`. Its `DaoAuthenticationProvider` loads the account via `UserDetailsService` and checks the password with `PasswordEncoder`.
3. On a successful login, `JwtEncoder` signs a 15-minute access token with HS256. It includes the email as the subject, the role from the authenticated account, the issuer, audience and timestamps. A JWT payload is readable. Never put passwords in it.
4. On a later request, Spring Security's built-in `BearerTokenAuthenticationFilter` reads `Authorization: Bearer <token>`. The [JWT decoder](ecom-proj/src/main/java/com/ranjeet/ecom_proj/security/JwtConfig.java) checks the signature, expiry and expected claims. The [security configuration](ecom-proj/src/main/java/com/ranjeet/ecom_proj/security/SecurityConfig.java) maps the signed `ADMIN` role to `ROLE_ADMIN` for this request.
5. The authorization rules check `hasRole("ADMIN")` before a write reaches [ProductController](ecom-proj/src/main/java/com/ranjeet/ecom_proj/controller/ProductController.java). Missing or invalid credentials give 401. A valid customer token gives 403. An authorized request proceeds to the service, repository and MySQL.

The backend keeps no login session. Roles are a snapshot at login, so an already issued token keeps its permissions until it expires. Log in again to obtain updated permissions. This project issues access tokens only and does not implement refresh or immediate per-token revocation.

## Automated checks

From the folder containing `pom.xml`, run `.\mvnw.cmd test` on Windows or `sh mvnw test` on macOS/Linux. The suite uses an isolated in-memory H2 database and a test-only key. It exercises registration, login, token validation, role checks, CORS and multipart product operations.
