package testTgbot.F1notification.bot;

import org.junit.jupiter.api.Test;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

class ChatUpdateExecutorTests {

    @Test
    void aBlockedChatDoesNotDelayAnotherChatOrReorderItsOwnUpdates() throws Exception {
        var releaseFirst = new CountDownLatch(1);
        var firstStarted = new CountDownLatch(1);
        var nextInSameChat = new CountDownLatch(1);
        var otherChat = new CountDownLatch(1);
        try (var executor = new ChatUpdateExecutor()) {
            try {
                executor.submit(11L, () -> {
                    firstStarted.countDown();
                    try {
                        releaseFirst.await(5, TimeUnit.SECONDS);
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    }
                });
                executor.submit(11L, nextInSameChat::countDown);
                executor.submit(12L, otherChat::countDown);

                assertThat(firstStarted.await(3, TimeUnit.SECONDS)).isTrue();
                assertThat(otherChat.await(3, TimeUnit.SECONDS)).isTrue();
                assertThat(nextInSameChat.getCount()).isEqualTo(1);
                releaseFirst.countDown();
                assertThat(nextInSameChat.await(3, TimeUnit.SECONDS)).isTrue();
            } finally {
                releaseFirst.countDown();
            }
        }
    }
}
