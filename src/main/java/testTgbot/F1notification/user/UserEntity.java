package testTgbot.F1notification.user;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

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

    @Column(name = "active", nullable = false)
    private boolean active = true;

    @Column(name = "language", nullable = false, length = 2)
    private String language = "en";

    @Column(name = "timezone", nullable = false, length = 64)
    private String timezone = "UTC";

    @Column(name = "notify_race", nullable = false)
    private boolean notifyRace = true;

    @Column(name = "notify_quali", nullable = false)
    private boolean notifyQuali = true;

    @Column(name = "notify_sprint", nullable = false)
    private boolean notifySprint = true;

    @Column(name = "favorite_driver_number")
    private Integer favoriteDriverNumber;

    @Column(name = "favorite_team", length = 64)
    private String favoriteTeam;

    /** Minutes before session start to send a reminder. */
    @Column(name = "reminder_minutes_before", nullable = false)
    private int reminderMinutesBefore = 15;

    @PrePersist
    void prePersist() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
        if (timezone == null || timezone.isBlank()) {
            timezone = "UTC";
        }
        if (reminderMinutesBefore < 1) {
            reminderMinutesBefore = 15;
        }
    }
}
