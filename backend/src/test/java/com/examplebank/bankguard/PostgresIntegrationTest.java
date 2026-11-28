package com.examplebank.bankguard;

import java.security.SecureRandom;
import java.util.Base64;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.MountableFile;

@Testcontainers
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
abstract class PostgresIntegrationTest {
    static String randomSecret() {
        byte[] bytes = new byte[32];
        new SecureRandom().nextBytes(bytes);
        return Base64.getEncoder().encodeToString(bytes);
    }

    static final String RUNTIME_PASSWORD = randomSecret();
    static final String API_KEY = randomSecret();
    static final String ANALYST_PASSWORD = randomSecret();
    static final String ADMIN_PASSWORD = randomSecret();
    static final String JWT_SECRET = randomSecret();

    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine")
            .withPassword(randomSecret())
            .withEnv("BANKGUARD_DB_PASSWORD", RUNTIME_PASSWORD)
            .withCopyFileToContainer(MountableFile.forHostPath("dev/init-runtime.sh", 0644),
                    "/docker-entrypoint-initdb.d/10-runtime.sh");

    @DynamicPropertySource
    static void configure(DynamicPropertyRegistry props) {
        props.add("BANKGUARD_DB_URL", POSTGRES::getJdbcUrl);
        props.add("POSTGRES_USER", POSTGRES::getUsername);
        props.add("POSTGRES_PASSWORD", POSTGRES::getPassword);
        props.add("BANKGUARD_DB_PASSWORD", () -> RUNTIME_PASSWORD);
        props.add("BANKGUARD_ADMIN_USERNAME", () -> "demo-admin");
        props.add("BANKGUARD_ANALYST_USERNAME", () -> "demo-analyst");
        props.add("BANKGUARD_ADMIN_PASSWORD", () -> ADMIN_PASSWORD);
        props.add("BANKGUARD_ANALYST_PASSWORD", () -> ANALYST_PASSWORD);
        props.add("BANKGUARD_JWT_SECRET", () -> JWT_SECRET);
        props.add("BANKGUARD_API_KEY", () -> API_KEY);
    }
}
