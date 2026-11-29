package com.examplebank.bankguard;

import java.security.SecureRandom;
import java.util.Base64;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.utility.MountableFile;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
abstract class PostgresIntegrationTest {
    static String randomSecret() {
        byte[] bytes = new byte[32];
        new SecureRandom().nextBytes(bytes);
        return Base64.getEncoder().encodeToString(bytes);
    }

    static final String RUNTIME_PASSWORD = System.getenv().getOrDefault("BANKGUARD_TEST_DB_PASSWORD", randomSecret());
    static final String API_KEY = randomSecret();
    static final String ANALYST_PASSWORD = randomSecret();
    static final String ADMIN_PASSWORD = randomSecret();
    static final String JWT_SECRET = randomSecret();

    record Database(String url, String owner, String password) {}

    private static class LocalDatabase {
        // Started only when the dedicated CI service is absent. Ryuk owns JVM-exit cleanup.
        static final Database INSTANCE = start();

        private static Database start() {
            var container = new PostgreSQLContainer<>("postgres:16-alpine")
                    .withPassword(randomSecret())
                    .withEnv("BANKGUARD_DB_PASSWORD", RUNTIME_PASSWORD)
                    .withCopyFileToContainer(MountableFile.forHostPath("dev/init-runtime.sh", 0644),
                            "/docker-entrypoint-initdb.d/10-runtime.sh");
            container.start();
            return new Database(container.getJdbcUrl(), container.getUsername(), container.getPassword());
        }
    }

    static Database database() {
        String url = System.getenv("BANKGUARD_TEST_DB_URL");
        if (url == null) return LocalDatabase.INSTANCE;
        return new Database(url, System.getenv().getOrDefault("BANKGUARD_TEST_DB_OWNER", "bankguard"),
                System.getenv().getOrDefault("BANKGUARD_TEST_DB_OWNER_PASSWORD", ""));
    }

    @DynamicPropertySource
    static void configure(DynamicPropertyRegistry props) {
        Database database = database();
        props.add("BANKGUARD_DB_URL", database::url);
        props.add("POSTGRES_USER", database::owner);
        props.add("POSTGRES_PASSWORD", database::password);
        props.add("BANKGUARD_DB_PASSWORD", () -> RUNTIME_PASSWORD);
        props.add("BANKGUARD_ADMIN_USERNAME", () -> "demo-admin");
        props.add("BANKGUARD_ANALYST_USERNAME", () -> "demo-analyst");
        props.add("BANKGUARD_ADMIN_PASSWORD", () -> ADMIN_PASSWORD);
        props.add("BANKGUARD_ANALYST_PASSWORD", () -> ANALYST_PASSWORD);
        props.add("BANKGUARD_JWT_SECRET", () -> JWT_SECRET);
        props.add("BANKGUARD_API_KEY", () -> API_KEY);
    }
}
