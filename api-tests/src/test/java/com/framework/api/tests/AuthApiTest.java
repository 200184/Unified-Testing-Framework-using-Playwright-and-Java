package com.framework.api.tests;

import com.framework.api.ApiClient;
import com.framework.core.config.Credentials;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.notNullValue;

@Tag("api")
@DisplayName("Auth API")
class AuthApiTest {

    private final ApiClient api = ApiClient.create();

    @Test
    @Tag("smoke")
    @DisplayName("health endpoint reports UP")
    @Tag("read")
    void healthIsUp() {
        api.get("/api/health").then().statusCode(200).body("status", org.hamcrest.Matchers.equalTo("UP"));
    }

    @Test
    @DisplayName("valid credentials return a token")
    @Tag("TC-002")
    @Tag("read")
    void loginReturnsToken() {
        Credentials creds = Credentials.forTarget();
        String token = api.post("/api/login", Map.of(
                        "username", creds.username(),
                        "password", creds.password()))
                .then()
                .statusCode(200)
                .body("token", notNullValue())
                .extract().path("token");

        assertThat(token).hasSize(36);
    }

    @Test
    @DisplayName("invalid credentials return 401")
    @Tag("TC-004")
    void loginWithBadPasswordIsRejected() {
        Credentials creds = Credentials.forTarget();
        api.post("/api/login", Map.of("username", creds.username(), "password", "bad"))
                .then()
                .statusCode(401)
                .body("error", org.hamcrest.Matchers.equalTo("Invalid credentials"));
    }
}
