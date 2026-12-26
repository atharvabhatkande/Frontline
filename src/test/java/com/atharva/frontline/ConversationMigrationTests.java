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
class ConversationMigrationTests {
    @Autowired private DataSource dataSource;
    @Autowired private JdbcTemplate jdbc;

    @Test
    void upgradesVersionSixWithoutLosingMessagesFromDuplicateChats() {
        String schema = "conversation_" + UUID.randomUUID().toString().replace("-", "");
        Flyway upgraded = Flyway.configure().dataSource(dataSource).schemas(schema).cleanDisabled(false).load();
        try {
            Flyway.configure().dataSource(dataSource).schemas(schema).target("6").load().migrate();
            jdbc.update("insert into " + schema + ".ticket (id, ticket_number, ticket_status, priority) "
                    + "values (100, 'LEGACY-CHAT', 'OPEN', 'LOW')");
            jdbc.update("insert into " + schema + ".chat (id, ticket_id) values (20, 100), (21, 100)");
            jdbc.update("insert into " + schema + ".history (id, chat_id, message) "
                    + "values (30, 21, 'first retained message'), (31, 20, 'second retained message')");

            assertThat(upgraded.migrate().migrationsExecuted).isEqualTo(1);
            assertThat(jdbc.queryForList("select message from " + schema + ".history where chat_id = 20 order by id",
                    String.class)).containsExactly("first retained message", "second retained message");
            assertThat(jdbc.queryForObject("select is_active from " + schema + ".chat where id = 20", Boolean.class)).isTrue();
            assertThatThrownBy(() -> jdbc.update("insert into " + schema + ".chat (ticket_id, is_active) values (100, true)"))
                    .isInstanceOf(DuplicateKeyException.class);
        } finally {
            upgraded.clean();
        }
    }
}
