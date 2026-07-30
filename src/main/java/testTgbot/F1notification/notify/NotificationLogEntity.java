package testTgbot.F1notification.notify;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "notification_log", uniqueConstraints = {
        @UniqueConstraint(name = "uk_notification_session_kind_chat",
                columnNames = {"session_key", "kind", "chat_id"})
})
public class NotificationLogEntity {

    /** chat_id used for global one-shot logs (e.g. results broadcast). */
    public static final long GLOBAL_CHAT_ID = 0L;

    public enum Kind {
        REMINDER,
        RESULTS
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "session_key", nullable = false)
    private Long sessionKey;

    @Enumerated(EnumType.STRING)
    @Column(name = "kind", nullable = false, length = 16)
    private Kind kind;

    @Column(name = "chat_id", nullable = false)
    private Long chatId = GLOBAL_CHAT_ID;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    public NotificationLogEntity(Long sessionKey, Kind kind, Long chatId) {
        this.sessionKey = sessionKey;
        this.kind = kind;
        this.chatId = chatId != null ? chatId : GLOBAL_CHAT_ID;
    }

    @PrePersist
    void prePersist() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
        if (chatId == null) {
            chatId = GLOBAL_CHAT_ID;
        }
    }
}
