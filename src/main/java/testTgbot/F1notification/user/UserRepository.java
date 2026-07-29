package testTgbot.F1notification.user;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<UserEntity, Long> {

    Optional<UserEntity> findByChatId(Long chatId);

    boolean existsByChatId(Long chatId);

    /** TZ 3.3: fetch all active users for reminders. */
    List<UserEntity> findAllByActiveTrue();
}
