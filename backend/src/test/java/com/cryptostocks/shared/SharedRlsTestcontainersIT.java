package com.cryptostocks.shared;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

/**
 * Real PostgreSQL 18 + TimescaleDB 2.31.2 + Flyway (V001-V006, V070-V073) + FORCE ROW LEVEL SECURITY
 * integration test executed under non-superuser role app_user (NOBYPASSRLS).
 * Gracefully skipped when Docker is unavailable locally via disabledWithoutDocker = true.
 */
@Testcontainers(disabledWithoutDocker = true)
class SharedRlsTestcontainersIT {

    private static final DockerImageName TIMESCALE_IMAGE = DockerImageName
        .parse("timescale/timescaledb:2.31.2-pg18")
        .asCompatibleSubstituteFor("postgres");

    @Container
    static final PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>(TIMESCALE_IMAGE)
        .withDatabaseName("cryptostocks")
        .withUsername("migrator")
        .withPassword("migrator_test_pass");

    @Test
    @DisplayName("Flyway V001-V006 & V070-V073 succeed, forbid sh_market_quotes/sh_ohlcv_candles, and enforce FORCE RLS under app_user")
    void shouldVerifyFlywaySchemaAndForceRlsUnderAppUser() throws Exception {
        Flyway flyway = Flyway.configure()
            .dataSource(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword())
            .locations("classpath:db/migration")
            .load();
        var migrationResult = flyway.migrate();
        assertThat(migrationResult.migrationsExecuted).isEqualTo(10);

        // Verify Single Sources of Truth: ZERO sh_market_quotes or sh_ohlcv_candles
        try (Connection adminConn = DriverManager.getConnection(
                postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword());
             Statement st = adminConn.createStatement()) {

            ResultSet forbiddenTables = st.executeQuery("""
                SELECT table_name FROM information_schema.tables
                WHERE table_schema = 'public'
                  AND table_name IN ('sh_market_quotes', 'sh_ohlcv_candles')
                """);
            assertThat(forbiddenTables.next()).isFalse();

            // Verify app_user is NOSUPERUSER and NOBYPASSRLS
            ResultSet roleRs = st.executeQuery(
                "SELECT rolsuper, rolbypassrls FROM pg_roles WHERE rolname = 'app_user'");
            assertThat(roleRs.next()).isTrue();
            assertThat(roleRs.getBoolean("rolsuper")).isFalse();
            assertThat(roleRs.getBoolean("rolbypassrls")).isFalse();
        }

        // Connect strictly as non-superuser app_user (NOBYPASSRLS) and prove cross-owner isolation
        UUID ownerA = UUID.fromString("00000000-0000-0000-0000-000000000001");
        UUID ownerB = UUID.fromString("00000000-0000-0000-0000-000000000002");

        try (Connection appConn = DriverManager.getConnection(postgres.getJdbcUrl(), "app_user", "app_user")) {
            appConn.setAutoCommit(false);

            UUID btcAssetId;
            try (PreparedStatement ps = appConn.prepareStatement(
                    "SELECT id FROM sh_assets WHERE symbol = 'BTC' AND market_type = 'CRYPTO'");
                 ResultSet rs = ps.executeQuery()) {
                assertThat(rs.next()).isTrue();
                btcAssetId = rs.getObject(1, UUID.class);
            }

            // Transaction 1: Owner A inserts favorite and preference
            setOwner(appConn, ownerA);
            try (PreparedStatement ps = appConn.prepareStatement(
                    "INSERT INTO sh_user_favorites (owner_id, asset_id) VALUES (?, ?)")) {
                ps.setObject(1, ownerA);
                ps.setObject(2, btcAssetId);
                ps.executeUpdate();
            }
            try (PreparedStatement ps = appConn.prepareStatement(
                    "INSERT INTO pl_global_preference (owner_id, preferred_currency) VALUES (?, 'USD')")) {
                ps.setObject(1, ownerA);
                ps.executeUpdate();
            }
            appConn.commit();

            // Transaction 2: Owner B must see ZERO rows belonging to Owner A
            setOwner(appConn, ownerB);
            assertThat(countRows(appConn, "SELECT COUNT(*) FROM sh_user_favorites")).isZero();
            assertThat(countRows(appConn, "SELECT COUNT(*) FROM pl_global_preference")).isZero();
            assertThat(countRows(appConn, "SELECT COUNT(*) FROM pl_deep_chart_analysis")).isZero();

            // Owner B inserts own preference in BRL
            try (PreparedStatement ps = appConn.prepareStatement(
                    "INSERT INTO pl_global_preference (owner_id, preferred_currency) VALUES (?, 'BRL')")) {
                ps.setObject(1, ownerB);
                ps.executeUpdate();
            }
            appConn.commit();

            // Transaction 3: Owner A sees ONLY its own USD preference and 1 favorite
            setOwner(appConn, ownerA);
            assertThat(countRows(appConn, "SELECT COUNT(*) FROM sh_user_favorites")).isEqualTo(1);
            List<String> ownerACurrencies = new ArrayList<>();
            try (PreparedStatement ps = appConn.prepareStatement("SELECT preferred_currency FROM pl_global_preference");
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    ownerACurrencies.add(rs.getString(1));
                }
            }
            assertThat(ownerACurrencies).containsExactly("USD");
            appConn.commit();
        }
    }

    private void setOwner(Connection conn, UUID ownerId) throws Exception {
        try (PreparedStatement ps = conn.prepareStatement("SELECT sh_set_current_owner_id(?)")) {
            ps.setObject(1, ownerId);
            ps.execute();
        }
    }

    private int countRows(Connection conn, String sql) throws Exception {
        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            rs.next();
            return rs.getInt(1);
        }
    }
}
