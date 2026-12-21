package com.careercopilot.career_copilot_backend.storage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.careercopilot.career_copilot_backend.common.ApiException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

/** Optimistic locking: many concurrent updates to one record must all land, none lost. */
class DocumentRepositoryTest {

    record Counter(String id, int value) {
    }

    static class CounterRepository extends DocumentRepository<Counter> {
        CounterRepository(DocumentStore store) {
            super(store, JsonMapper.builder().build(), "COUNTER", Counter.class, Counter::id);
        }

        @Override
        protected String label() {
            return "Counter";
        }
    }

    @Test
    void concurrentUpdatesAreNotLost() throws Exception {
        CounterRepository repo = new CounterRepository(new InMemoryDocumentStore());
        repo.create("u1", new Counter("c1", 0));
        int writers = 4;
        int perWriter = 25;
        try (ExecutorService pool = Executors.newFixedThreadPool(writers)) {
            List<Future<?>> futures = new ArrayList<>();
            for (int w = 0; w < writers; w++) {
                futures.add(pool.submit(() -> {
                    for (int i = 0; i < perWriter; i++) {
                        retryOnConflict(() -> repo.update("u1", "c1", c -> new Counter(c.id(), c.value() + 1)));
                    }
                }));
            }
            for (Future<?> f : futures) {
                f.get();
            }
        }
        assertThat(repo.get("u1", "c1").value()).isEqualTo(writers * perWriter);
    }

    @Test
    void dataIsScopedPerUser() {
        CounterRepository repo = new CounterRepository(new InMemoryDocumentStore());
        repo.create("alice", new Counter("c1", 1));
        assertThat(repo.find("bob", "c1")).isEmpty();
        assertThat(repo.list("bob")).isEmpty();
        assertThatThrownBy(() -> repo.create("alice", new Counter("c1", 2)))
                .isInstanceOf(ApiException.class).hasMessageContaining("already exists");
    }

    /** update() retries 5 times itself; under heavy contention the caller may need to retry too. */
    private static void retryOnConflict(Runnable action) {
        while (true) {
            try {
                action.run();
                return;
            } catch (ApiException e) {
                Thread.onSpinWait();
            }
        }
    }
}
