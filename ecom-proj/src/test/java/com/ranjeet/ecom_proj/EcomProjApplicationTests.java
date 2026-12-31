package com.ranjeet.ecom_proj;

import com.ranjeet.ecom_proj.repo.AccountRepo;
import com.ranjeet.ecom_proj.repo.ProductRepo;
import com.ranjeet.ecom_proj.security.JwtConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpMethod;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.http.HttpHeaders.*;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@TestPropertySource(locations = "classpath:security-test.properties")
@AutoConfigureMockMvc
class EcomProjApplicationTests {
    private static final String EMAIL = "buyer@example.com";
    private static final String PASSWORD = "sample-password-123";
    private static final String CREDENTIALS = """
            {"email":"buyer@example.com","password":"sample-password-123"}
            """;

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired AccountRepo accounts;
    @Autowired ProductRepo products;
    @Autowired JdbcTemplate jdbc;
    @Autowired PasswordEncoder passwords;
    @Autowired JwtEncoder encoder;

    @BeforeEach
    void resetDatabase() {
        products.deleteAll();
        accounts.deleteAll();
    }

    @Test
    void contextLoads() {
    }

    @Test
    void registrationIgnoresSuppliedRoleAndDoesNotExposePasswords() throws Exception {
        mvc.perform(post("/api/auth/register").contentType(APPLICATION_JSON).content("""
                        {"email":"Buyer@example.com","password":"sample-password-123","role":"ADMIN"}
                        """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.email").value(EMAIL))
                .andExpect(jsonPath("$.data.role").value("CUSTOMER"))
                .andExpect(jsonPath("$.data.password").doesNotExist())
                .andExpect(jsonPath("$.data.passwordHash").doesNotExist());

        String hash = accounts.findByEmail(EMAIL).orElseThrow().getPasswordHash();
        assertNotEquals(PASSWORD, hash);
        assertTrue(passwords.matches(PASSWORD, hash));
        mvc.perform(post("/api/auth/register").contentType(APPLICATION_JSON).content(CREDENTIALS))
                .andExpect(status().isConflict());
        mvc.perform(get("/api/auth/me").header(AUTHORIZATION, login()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.role").value("CUSTOMER"))
                .andExpect(jsonPath("$.data.email").value(EMAIL));
    }

    @Test
    void rejectsInvalidRegistrationAndBadCredentials() throws Exception {
        mvc.perform(post("/api/auth/register").contentType(APPLICATION_JSON)
                        .content(CREDENTIALS.replace(PASSWORD, "short")))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/auth/register").contentType(APPLICATION_JSON)
                        .content(CREDENTIALS.replace(EMAIL, "invalid")))
                .andExpect(status().isBadRequest());
        register();
        for (String input : List.of(CREDENTIALS.replace(PASSWORD, "wrong"),
                CREDENTIALS.replace(EMAIL, "unknown@example.com"))) {
            mvc.perform(post("/api/auth/login").contentType(APPLICATION_JSON).content(input))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.message").value("Invalid email or password"))
                    .andExpect(jsonPath("$.data.accessToken").doesNotExist());
        }
    }

    @Test
    void publicCatalogAndAnonymousWriteRestrictions() throws Exception {
        mvc.perform(get("/api/products")).andExpect(status().isOk());
        mvc.perform(get("/api/products/search").param("keyword", "phone"))
                .andExpect(status().isOk());
        mvc.perform(get("/api/auth/me")).andExpect(status().isUnauthorized());
        mvc.perform(product(HttpMethod.POST, "/api/product", "Phone"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string(WWW_AUTHENTICATE, "Bearer"))
                .andExpect(jsonPath("$.status").value(401));
        mvc.perform(product(HttpMethod.PUT, "/api/product/1", "Tablet"))
                .andExpect(status().isUnauthorized());
        mvc.perform(delete("/api/product/1")).andExpect(status().isUnauthorized());
    }

    @Test
    void customersCannotCreateEditOrDeleteProducts() throws Exception {
        register();
        String customer = login();
        mvc.perform(product(HttpMethod.POST, "/api/product", "Phone").header(AUTHORIZATION, customer))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.status").value(403));
        mvc.perform(product(HttpMethod.PUT, "/api/product/1", "Tablet").header(AUTHORIZATION, customer))
                .andExpect(status().isForbidden());
        mvc.perform(delete("/api/product/1").header(AUTHORIZATION, customer))
                .andExpect(status().isForbidden());
        assertEquals(0, products.count());
    }

    @Test
    void adminCanManageProductsAndImagesRemainPublic() throws Exception {
        register();
        String customer = login();
        assertEquals(1, jdbc.update("UPDATE accounts SET account_role = 'ADMIN' WHERE email = ?", EMAIL));
        String admin = login();
        mvc.perform(get("/api/auth/me").header(AUTHORIZATION, admin))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.role").value("ADMIN"));
        MvcResult created = mvc.perform(product(HttpMethod.POST, "/api/product", "Phone")
                        .header(AUTHORIZATION, admin))
                .andExpect(status().isCreated()).andReturn();
        String path = created.getResponse().getHeader(LOCATION);
        assertNotNull(path);
        mvc.perform(get(path)).andExpect(status().isOk()).andExpect(jsonPath("$.data.name").value("Phone"));
        mvc.perform(get(path + "/image")).andExpect(status().isOk())
                .andExpect(content().bytes(new byte[]{1, 2, 3}));
        mvc.perform(product(HttpMethod.PUT, path, "Tablet").header(AUTHORIZATION, admin))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.name").value("Tablet"));
        mvc.perform(delete(path).header(AUTHORIZATION, customer)).andExpect(status().isForbidden());
        mvc.perform(delete(path).header(AUTHORIZATION, admin)).andExpect(status().isNoContent());
        mvc.perform(get(path)).andExpect(status().isNotFound());
    }

    @Test
    void rejectsMalformedExpiredAndInvalidTokens() throws Exception {
        Instant now = Instant.now();
        String valid = token(JwtConfig.ISSUER, JwtConfig.AUDIENCE, now.plusSeconds(300));
        int signatureStart = valid.lastIndexOf('.') + 1;
        String changed = valid.substring(0, signatureStart)
                + (valid.charAt(signatureStart) == 'A' ? "B" : "A") + valid.substring(signatureStart + 1);
        for (String badToken : List.of("broken", changed,
                token(JwtConfig.ISSUER, JwtConfig.AUDIENCE, now.minusSeconds(5)),
                token(JwtConfig.ISSUER, JwtConfig.AUDIENCE, null),
                token("urn:another-service", JwtConfig.AUDIENCE, now.plusSeconds(60)),
                token(JwtConfig.ISSUER, "another-api", now.plusSeconds(60)))) {
            mvc.perform(delete("/api/product/1").header(AUTHORIZATION, "Bearer " + badToken))
                    .andExpect(status().isUnauthorized());
        }
    }

    @Test
    void corsAllowsLocalFrontendPreflightOnlyForConfiguredOrigin() throws Exception {
        mvc.perform(options("/api/product").header(ORIGIN, "http://localhost:5173")
                        .header(ACCESS_CONTROL_REQUEST_METHOD, "POST")
                        .header(ACCESS_CONTROL_REQUEST_HEADERS, "authorization,content-type"))
                .andExpect(status().isOk())
                .andExpect(header().string(ACCESS_CONTROL_ALLOW_ORIGIN, "http://localhost:5173"));
        mvc.perform(options("/api/product").header(ORIGIN, "https://example.com")
                        .header(ACCESS_CONTROL_REQUEST_METHOD, "POST"))
                .andExpect(status().isForbidden());
    }

    private void register() throws Exception {
        mvc.perform(post("/api/auth/register").contentType(APPLICATION_JSON).content(CREDENTIALS))
                .andExpect(status().isCreated());
    }

    private String login() throws Exception {
        MvcResult result = mvc.perform(post("/api/auth/login").contentType(APPLICATION_JSON)
                        .content(CREDENTIALS))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.data.expiresIn").value(900))
                .andExpect(jsonPath("$.data.accessToken").isNotEmpty()).andReturn();
        assertNull(result.getRequest().getSession(false));
        return "Bearer " + json.readTree(result.getResponse().getContentAsString())
                .path("data").path("accessToken").asString();
    }

    private String token(String issuer, String audience, Instant expiry) {
        JwtClaimsSet.Builder claims = JwtClaimsSet.builder()
                .subject(EMAIL).issuer(issuer).audience(List.of(audience))
                .claim("role", "ADMIN").issuedAt(Instant.now().minusSeconds(120));
        if (expiry != null) {
            claims.expiresAt(expiry);
        }
        return encoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).build(), claims.build())).getTokenValue();
    }

    private MockMultipartHttpServletRequestBuilder product(HttpMethod method, String path, String name) {
        String body = """
                {"name":"%s","desc":"Sample","brand":"Acme","category":"Electronics",
                 "price":500,"releaseDate":"2026-01-01","available":true,"quantity":2}
                """.formatted(name);
        return multipart(method, path)
                .file(new MockMultipartFile("product", "", "application/json", body.getBytes(StandardCharsets.UTF_8)))
                .file(new MockMultipartFile("imageFile", "phone.png", "image/png", new byte[]{1, 2, 3}));
    }
}
