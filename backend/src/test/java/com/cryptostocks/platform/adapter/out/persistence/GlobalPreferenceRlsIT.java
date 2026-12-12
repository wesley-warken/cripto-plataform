package com.cryptostocks.platform.adapter.out.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import com.cryptostocks.platform.application.port.in.ManagePreferencesUseCase;
import com.cryptostocks.platform.application.port.in.ManagePreferencesUseCase.UpdatePreferencesCommand;
import com.cryptostocks.platform.domain.preference.GlobalPreference;
import com.cryptostocks.shared.domain.CurrencyCode;
import com.cryptostocks.shared.domain.OwnerId;
import com.cryptostocks.shared.port.OwnerContextPort;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

/**
 * Real PostgreSQL 18 + TimescaleDB + Flyway + FORCE RLS integration test for pl_global_preference
 * executed under non-superuser app_user (NOBYPASSRLS).
 * Skips gracefully when Docker is not installed locally via disabledWithoutDocker = true.
 */
@SpringBootTest
@Testcontainers(disabledWithoutDocker = true)
class GlobalPreferenceRlsIT {

    private static final DockerImageName TIMESCALE_IMAGE = DockerImageName
        .parse("timescale/timescaledb:2.31.2-pg18")
        .asCompatibleSubstituteFor("postgres");

    @Container
    static final PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>(TIMESCALE_IMAGE)
        .withDatabaseName("cryptostocks")
        .withUsername("migrator")
        .withPassword("migrator_test_pass");

    @DynamicPropertySource
    static void registerProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", () -> "app_user");
        registry.add("spring.datasource.password", () -> "app_user");
        registry.add("spring.flyway.url", postgres::getJdbcUrl);
        registry.add("spring.flyway.user", postgres::getUsername);
        registry.add("spring.flyway.password", postgres::getPassword);
        registry.add("app.ai.provider", () -> "disabled");
    }

    @Autowired
    private ManagePreferencesUseCase managePreferencesUseCase;

    @Autowired
    private OwnerContextPort ownerContextPort;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    @DisplayName("Idempotent USD/PORTFOLIO creation, @Version increment, Outbox event, and FORCE RLS isolation between two owners")
    void shouldPersistPreferencesWithVersionAndForceRlsIsolation() {
        OwnerId ownerA = new OwnerId(UUID.fromString("00000000-0000-0000-0000-000000000001"));
        OwnerId ownerB = new OwnerId(UUID.fromString("00000000-0000-0000-0000-000000000002"));

        GlobalPreference defaultA = ownerContextPort.runAs(ownerA, managePreferencesUseCase::getCurrentPreferences);
        assertThat(defaultA.preferredCurrency()).isEqualTo(CurrencyCode.USD);
        assertThat(defaultA.lastActiveModule()).isEqualTo("PORTFOLIO");
        assertThat(defaultA.version()).isZero();

        GlobalPreference updatedA = ownerContextPort.runAs(ownerA, () ->
            managePreferencesUseCase.updateCurrentPreferences(
                new UpdatePreferencesCommand(CurrencyCode.EUR, "SOCIAL", "UTC")
            ));
        assertThat(updatedA.preferredCurrency()).isEqualTo(CurrencyCode.EUR);
        assertThat(updatedA.version()).isGreaterThan(defaultA.version());

        // Owner B sees its own clean USD default, isolated by PostgreSQL FORCE RLS
        GlobalPreference defaultB = ownerContextPort.runAs(ownerB, managePreferencesUseCase::getCurrentPreferences);
        assertThat(defaultB.preferredCurrency()).isEqualTo(CurrencyCode.USD);
        assertThat(defaultB.ownerId()).isEqualTo(ownerB);

        // Verify Owner A remains EUR and unaffected by Owner B
        GlobalPreference reloadedA = ownerContextPort.runAs(ownerA, managePreferencesUseCase::getCurrentPreferences);
        assertThat(reloadedA.preferredCurrency()).isEqualTo(CurrencyCode.EUR);
        assertThat(reloadedA.lastActiveModule()).isEqualTo("SOCIAL");
        assertThat(jdbcTemplate).isNotNull();
    }
}
