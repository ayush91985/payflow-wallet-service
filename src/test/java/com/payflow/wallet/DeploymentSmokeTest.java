package com.payflow.wallet;

import static org.junit.jupiter.api.Assertions.*;
import java.math.BigDecimal;
import java.io.*;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpStatus;
import org.springframework.beans.factory.annotation.Autowired;
import com.payflow.wallet.dto.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
    "spring.datasource.url=jdbc:h2:mem:deployment;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
    "spring.datasource.driver-class-name=org.h2.Driver",
    "spring.jpa.hibernate.ddl-auto=create-drop",
    "spring.profiles.active=local-cache",
    "app.jwt.secret=integration-test-only-secret-01234567890123456789"
})
class DeploymentSmokeTest {
    @Autowired TestRestTemplate rest;
    @LocalServerPort int port;

    @Test void healthIsPublicAndWalletNeedsAuthentication() {
        assertEquals(HttpStatus.OK, rest.getForEntity("/actuator/health", String.class).getStatusCode());
        assertTrue(rest.getForEntity("/api/wallet/balance", String.class).getStatusCode().is4xxClientError());
    }

    @Test void registerAndReadBalanceWithLocalCache() {
        var auth = rest.postForObject("/api/auth/register",
            new RegisterRequest("Demo", "demo@test.invalid", "testpass123"), AuthResponse.class);
        assertNotNull(auth.token());
        var headers = new org.springframework.http.HttpHeaders();
        headers.setBearerAuth(auth.token());
        var request = new org.springframework.http.HttpEntity<Void>(headers);
        for (int i = 0; i < 2; i++) {
            var response = rest.exchange("/api/wallet/balance", org.springframework.http.HttpMethod.GET,
                request, BalanceResponse.class);
            assertEquals(HttpStatus.OK, response.getStatusCode());
            assertEquals(0, response.getBody().balance().compareTo(BigDecimal.ZERO));
        }
    }

    @Test void balanceCanRoundTripThroughRedisDefaultSerializer() throws Exception {
        var balance = new BalanceResponse("demo@test.invalid", new BigDecimal("12.34"));
        var bytes = new ByteArrayOutputStream();
        new ObjectOutputStream(bytes).writeObject(balance);
        var restored = new ObjectInputStream(new ByteArrayInputStream(bytes.toByteArray())).readObject();
        assertEquals(balance, restored);
    }
}
