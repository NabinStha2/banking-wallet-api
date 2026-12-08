package com.nabin.bankingwallet;

import static org.assertj.core.api.Assertions.assertThat;
import com.nabin.bankingwallet.auth.dto.response.LoginResponse;
import com.nabin.bankingwallet.user.Role;
import com.nabin.bankingwallet.user.entity.User;
import com.nabin.bankingwallet.user.repository.UserRepository;
import tools.jackson.databind.ObjectMapper;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Executors;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "app.admin.email=", "app.admin.password=", "app.security.max-failed-attempts=2",
        "app.rate-limit.auth-requests=200", "spring.mail.host=localhost"
})
@ActiveProfiles("test")
class BankingWalletApiApplicationTests {
    private static final String SIGNING_KEY = UUID.randomUUID().toString();
    private static final String PASSWORD = UUID.randomUUID().toString();
    private final HttpClient http = HttpClient.newHttpClient();
    @LocalServerPort int port;
    @Autowired UserRepository users;
    @Autowired PasswordEncoder encoder;
    @Autowired ObjectMapper json;
    @Autowired JdbcClient db;
    private User user;

    @DynamicPropertySource
    static void testDatabase(DynamicPropertyRegistry props) {
        String url = System.getProperty("wallet.test.mysql-url", "jdbc:tc:mysql:9.4.0:///wallet_test");
        props.add("spring.datasource.url", () -> url);
        props.add("spring.datasource.username", () -> System.getProperty("wallet.test.mysql-user", "test"));
        props.add("spring.datasource.password", () -> System.getProperty("wallet.test.mysql-password", "test"));
        props.add("app.jwt.secret", () -> SIGNING_KEY);
    }

    @BeforeEach
    void makeUser() {
        user = new User();
        user.setEmail(UUID.randomUUID() + "@example.invalid");
        user.setFullName("Integration test");
        user.setEmailVerified(true);
        user.setUserRole(Role.USER);
        user.setPasswordHash(encoder.encode(PASSWORD));
        users.saveAndFlush(user);
    }

    @Test
    void sessionRotationAndLogoutApplyAcrossHttpRequests() throws Exception {
        LoginResponse first = login();
        assertThat(get("/accounts", first.accessToken()).statusCode()).isEqualTo(200);
        assertThat(get("/admin/accounts", first.accessToken()).statusCode()).isEqualTo(403);
        assertThat(get("/accounts", first.refreshToken()).statusCode()).isEqualTo(401);
        assertThat(post("/auth/refresh", first.accessToken(), null, null).statusCode()).isEqualTo(401);
        var rotated = post("/auth/refresh", first.refreshToken(), null, null);
        assertThat(rotated.statusCode()).isEqualTo(200);
        LoginResponse next = json.readValue(rotated.body(), LoginResponse.class);
        assertThat(post("/auth/refresh", first.refreshToken(), null, null).statusCode()).isEqualTo(401);
        assertThat(get("/accounts", next.accessToken()).statusCode()).isEqualTo(401);

        LoginResponse independent = login();
        assertThat(post("/auth/logout", independent.accessToken(), null, null).statusCode()).isEqualTo(204);
        assertThat(post("/auth/refresh", independent.refreshToken(), null, null).statusCode()).isEqualTo(401);
        assertThat(get("/accounts", independent.accessToken()).statusCode()).isEqualTo(401);
    }

    @Test
    void failedLoginCountersCommitAndSuccessfulLoginResetsThem() throws Exception {
        assertThat(loginWith("incorrect").statusCode()).isEqualTo(401);
        assertThat(users.findById(user.getId()).orElseThrow().getFailedLoginAttempts()).isEqualTo(1);
        login();
        assertThat(users.findById(user.getId()).orElseThrow().getFailedLoginAttempts()).isZero();
        assertThat(loginWith("incorrect").statusCode()).isEqualTo(401);
        assertThat(loginWith("incorrect").statusCode()).isEqualTo(401);
        assertThat(loginWith(PASSWORD).statusCode()).isEqualTo(423);
    }

    @Test
    void moneyWritesRequireAuthorityAndReplayOnlyTheOriginalPosting() throws Exception {
        String token = login().accessToken();
        long source = newAccount(token);
        long another = newAccount(token);
        Map<String, String> money = Map.of("amount", "2.00");
        String path = "/accounts/" + source;
        assertThat(post(path + "/deposit", token, money, "fund").statusCode()).isEqualTo(403);
        db.sql("UPDATE accounts SET balance = 10 WHERE id = ?").param(source).update();
        assertThat(post(path + "/withdraw", token, money, null).statusCode()).isEqualTo(400);
        var first = post(path + "/withdraw", token, money, "purchase");
        assertThat(first.statusCode()).isEqualTo(201);
        var replay = post(path + "/withdraw", token, money, "purchase");
        assertThat(replay.statusCode()).isEqualTo(201);
        assertThat(json.readTree(replay.body())).isEqualTo(json.readTree(first.body()));
        assertThat(post("/accounts/" + another + "/withdraw", token, money, "purchase").statusCode()).isEqualTo(409);
        assertThat(db.sql("SELECT balance FROM accounts WHERE id = ?").param(source)
                .query(BigDecimal.class).single()).isEqualByComparingTo("8.00");
        assertThat(db.sql("SELECT COUNT(*) FROM audit_logs WHERE action = 'WITHDRAWAL' AND actor_user_id = ?")
                .param(user.getId()).query(Long.class).single()).isEqualTo(1);
    }

    @Test
    void competingTransfersPreserveFundsAndTheDailyLimit() throws Exception {
        String token = login().accessToken();
        long source = newAccount(token);
        long destination = newAccount(token);
        db.sql("UPDATE accounts SET balance = 20, daily_limit = 10 WHERE id = ?").param(source).update();
        String recipient = db.sql("SELECT account_number FROM accounts WHERE id = ?")
                .param(destination).query(String.class).single();
        var transfer = Map.of("fromAccountId", source, "toAccountNumber", recipient, "amount", "6.00");
        try (var executor = Executors.newFixedThreadPool(2)) {
            var first = executor.submit(() -> post("/transfers", token, transfer, "first").statusCode());
            var second = executor.submit(() -> post("/transfers", token, transfer, "second").statusCode());
            assertThat(java.util.List.of(first.get(), second.get())).containsExactlyInAnyOrder(201, 422);
        }
        assertThat(db.sql("SELECT balance FROM accounts WHERE id = ?").param(source)
                .query(BigDecimal.class).single()).isEqualByComparingTo("14.00");
        assertThat(db.sql("SELECT balance FROM accounts WHERE id = ?").param(destination)
                .query(BigDecimal.class).single()).isEqualByComparingTo("6.00");
        assertThat(db.sql("SELECT COUNT(*) FROM transactions WHERE account_id IN (?, ?)")
                .params(source, destination).query(Long.class).single()).isEqualTo(2);
    }

    @Test
    void adminFreezeIsAuditedOnceAndAffectsWithdrawals() throws Exception {
        String owner = login().accessToken();
        long account = newAccount(owner);
        String path = "/accounts/" + account;
        db.sql("UPDATE accounts SET balance = 10 WHERE id = ?").param(account).update();

        makeUser();
        String other = login().accessToken();
        assertThat(get(path, other).statusCode()).isEqualTo(404);
        assertThat(post("/admin" + path + "/freeze", other, null, null).statusCode()).isEqualTo(403);

        // Login updates the row version. Change the role on a freshly loaded fixture.
        User admin = users.findById(user.getId()).orElseThrow();
        admin.setUserRole(Role.ADMIN);
        users.saveAndFlush(admin);
        assertThat(get("/admin/accounts", other).statusCode()).isEqualTo(401);
        String adminToken = login().accessToken();
        assertThat(post("/admin" + path + "/freeze", adminToken, null, null).statusCode()).isEqualTo(200);
        assertThat(post("/admin" + path + "/freeze", adminToken, null, null).statusCode()).isEqualTo(200);
        assertThat(db.sql("SELECT COUNT(*) FROM audit_logs WHERE actor_user_id = ? AND action = 'ACCOUNT_FROZEN'")
                .param(admin.getId()).query(Long.class).single()).isEqualTo(1);
        var blocked = post(path + "/withdraw", owner, Map.of("amount", "1.00"), "retry-withdraw");
        assertThat(blocked.statusCode()).isEqualTo(422);
        assertThat(json.readTree(blocked.body()).get("errorCode").asString()).isEqualTo("ACCOUNT_FROZEN");
        assertThat(post("/admin" + path + "/unfreeze", adminToken, null, null).statusCode()).isEqualTo(200);
        assertThat(post(path + "/withdraw", owner, Map.of("amount", "1.00"), "retry-withdraw").statusCode())
                .isEqualTo(201);
    }

    private long newAccount(String token) throws Exception {
        var created = post("/accounts", token, Map.of("currency", "USD"), null);
        assertThat(created.statusCode()).isEqualTo(201);
        return json.readTree(created.body()).get("id").asLong();
    }

    private LoginResponse login() throws Exception {
        var response = loginWith(PASSWORD);
        assertThat(response.statusCode()).isEqualTo(200);
        return json.readValue(response.body(), LoginResponse.class);
    }

    private HttpResponse<String> loginWith(String password) throws Exception {
        return post("/auth/login", null, Map.of("email", user.getEmail(), "password", password), null);
    }

    private HttpResponse<String> get(String path, String token) throws Exception {
        return http.send(request(path, token).GET().build(), HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> post(String path, String token, Object body, String key) throws Exception {
        var request = request(path, token);
        if (key != null) {
            request.header("Idempotency-Key", key);
        }
        var data = body == null ? HttpRequest.BodyPublishers.noBody()
                : HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body));
        return http.send(request.header("Content-Type", "application/json").POST(data).build(),
                HttpResponse.BodyHandlers.ofString());
    }

    private HttpRequest.Builder request(String path, String token) {
        var request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/api/v1" + path)).timeout(Duration.ofSeconds(15));
        if (token != null) {
            request.header("Authorization", "Bearer " + token);
        }
        return request;
    }
}
