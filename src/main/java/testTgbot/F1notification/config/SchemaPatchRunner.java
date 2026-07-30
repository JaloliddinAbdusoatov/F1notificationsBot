package testTgbot.F1notification.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Hibernate ddl-auto=update sometimes skips NOT NULL columns on existing tables.
 * This runner applies additive patches safely with IF NOT EXISTS.
 */
@Slf4j
@Component
@Order(1)
public class SchemaPatchRunner implements ApplicationRunner {

    private final JdbcTemplate jdbcTemplate;
    private final BotProperties botProperties;

    public SchemaPatchRunner(JdbcTemplate jdbcTemplate, BotProperties botProperties) {
        this.jdbcTemplate = jdbcTemplate;
        this.botProperties = botProperties;
    }

    @Override
    public void run(ApplicationArguments args) {
        int defaultReminder = Math.max(1, botProperties.reminderMinutesBefore());

        apply("ALTER TABLE users ADD COLUMN IF NOT EXISTS timezone varchar(64) NOT NULL DEFAULT 'UTC'");
        apply("ALTER TABLE users ADD COLUMN IF NOT EXISTS notify_race boolean NOT NULL DEFAULT true");
        apply("ALTER TABLE users ADD COLUMN IF NOT EXISTS notify_quali boolean NOT NULL DEFAULT true");
        apply("ALTER TABLE users ADD COLUMN IF NOT EXISTS notify_sprint boolean NOT NULL DEFAULT true");
        apply("ALTER TABLE users ADD COLUMN IF NOT EXISTS favorite_driver_number integer");
        apply("ALTER TABLE users ADD COLUMN IF NOT EXISTS favorite_team varchar(64)");
        apply("ALTER TABLE users ADD COLUMN IF NOT EXISTS reminder_minutes_before integer NOT NULL DEFAULT "
                + defaultReminder);

        apply("ALTER TABLE notification_log ADD COLUMN IF NOT EXISTS chat_id bigint NOT NULL DEFAULT 0");
        apply("""
                DO $$ BEGIN
                  IF EXISTS (
                    SELECT 1 FROM pg_constraint WHERE conname = 'uk_notification_session_kind'
                  ) THEN
                    ALTER TABLE notification_log DROP CONSTRAINT uk_notification_session_kind;
                  END IF;
                END $$;
                """);
        apply("""
                DO $$ BEGIN
                  IF NOT EXISTS (
                    SELECT 1 FROM pg_constraint WHERE conname = 'uk_notification_session_kind_chat'
                  ) THEN
                    ALTER TABLE notification_log
                      ADD CONSTRAINT uk_notification_session_kind_chat
                      UNIQUE (session_key, kind, chat_id);
                  END IF;
                END $$;
                """);

        log.info("Database schema patches applied");
    }

    private void apply(String sql) {
        try {
            jdbcTemplate.execute(sql);
        } catch (Exception e) {
            log.warn("Schema patch skipped: {} ({})", sql.lines().findFirst().orElse(sql), e.getMessage());
        }
    }
}
