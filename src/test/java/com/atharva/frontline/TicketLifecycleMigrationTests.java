package com.atharva.frontline;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;

import javax.sql.DataSource;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;

@SpringBootTest
class TicketLifecycleMigrationTests {
    @Autowired private DataSource dataSource;
    @Autowired private JdbcTemplate jdbc;

    @Test
    void upgradesLegacyTicketsAndReleasesConflictingAssignmentsBeforeAddingConstraint() {
        String schema = "ticket_test_" + UUID.randomUUID().toString().replace("-", "");
        Flyway latest = Flyway.configure().dataSource(dataSource).schemas(schema).target("6").cleanDisabled(false).load();
        try {
            Flyway.configure().dataSource(dataSource).schemas(schema).target("5").load().migrate();
            jdbc.update("insert into " + schema + ".ticket (id, ticket_status) values (100, 'ASSIGNED'), (101, 'OPEN')");
            jdbc.update("insert into " + schema + ".users (id, username, password) values (1, 'first', 'fixture'), (2, 'second', 'fixture')");
            jdbc.update("insert into " + schema + ".ticket_assignment (ticket_id, agent_id, is_current_agent) "
                    + "values (100, 1, true), (100, 2, true), (101, 1, true)");

            assertThat(latest.migrate().migrationsExecuted).isEqualTo(1);
            assertThat(jdbc.queryForObject("select ticket_status from " + schema + ".ticket where id = 100", String.class))
                    .isEqualTo("OPEN");
            assertThat(jdbc.queryForObject("select ticket_number from " + schema + ".ticket where id = 100", String.class))
                    .isEqualTo("LEGACY-100");
            assertThat(jdbc.queryForObject("select category from " + schema + ".ticket where id = 100", String.class))
                    .isEqualTo("GENERAL");
            assertThat(jdbc.queryForObject("select ticket_status from " + schema + ".ticket where id = 101", String.class))
                    .isEqualTo("ASSIGNED");
            assertThat(jdbc.queryForObject("select count(*) from " + schema
                    + ".ticket_assignment where ticket_id = 100 and assignment_status = 'ESCALATED'", Integer.class))
                    .isEqualTo(2);
            assertThatThrownBy(() -> jdbc.update("insert into " + schema
                    + ".ticket_assignment (ticket_id, agent_id, is_current_agent) values (101, 2, true)"))
                    .isInstanceOf(DuplicateKeyException.class);
        } finally {
            latest.clean();
        }
    }
}
