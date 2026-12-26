package com.atharva.frontline;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

import javax.sql.DataSource;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
class CredentialMigrationTests {
    @Autowired private DataSource dataSource;
    @Autowired private JdbcTemplate jdbc;

    @Test
    void upgradesFromVersionFourAndRevokesOnlyLegacyCredentials() {
        String schema = "credential_test_" + UUID.randomUUID().toString().replace("-", "");
        Flyway upgrade = Flyway.configure().dataSource(dataSource).schemas(schema)
                .target("5").cleanDisabled(false).load();
        try {
            Flyway.configure().dataSource(dataSource).schemas(schema).target("4").load().migrate();
            jdbc.update("insert into " + schema + ".customer (username, password) values (?, ?)",
                    "siddhijaiswal@frontline.com", "test-fixture");
            jdbc.update("insert into " + schema + ".refresh_token (username, refresh_token) values (?, ?)",
                    "siddhijaiswal@frontline.com", "legacy-refresh");
            jdbc.update("insert into " + schema + ".invitation (username, code, role) values (?, ?, ?)",
                    "swapnilpatil@frontline.com", "legacy", "SUPER_ADMIN");

            assertThat(upgrade.migrate().migrationsExecuted).isEqualTo(1);
            assertThat(jdbc.queryForObject("select count(*) from " + schema + ".invitation", Integer.class)).isZero();
            assertThat(jdbc.queryForObject("select count(*) from " + schema + ".refresh_token", Integer.class)).isZero();
            assertThat(jdbc.queryForObject("select count(*) from " + schema + ".customer", Integer.class)).isEqualTo(1);
        } finally {
            upgrade.clean();
        }
    }
}
