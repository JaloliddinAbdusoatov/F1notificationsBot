package testTgbot.F1notification.user;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/**
 * TZ 4.1: "users" table.
 *
 *  id          - Primary Key (auto-increment)
 *  chat_id     - Unique Telegram chat ID
 *  username    - Telegram username (nullable)
 *  first_name  - User first name (nullable) — required by TZ 3.1
 *  created_at  - First time the user opened the bot
 *  active      - Used for reminders (TZ 3.3: "all active users")
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "users", uniqueConstraints = {
        @UniqueConstraint(name = "uk_users_chat_id", columnNames = "chat_id")
})
public class UserEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "chat_id", nullable = false, unique = true)
    private Long chatId;

    @Column(name = "username")
    private String username;

    @Column(name = "first_name")
    private String firstName;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    /**
     * Reminders are sent only to "active" users (TZ 3.3).
     * Can be set to false if the user blocks the bot (Sprint 5).
     */
    @Column(name = "active", nullable = false)
    private boolean active = true;

    @PrePersist
    void prePersist() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
    }
}
