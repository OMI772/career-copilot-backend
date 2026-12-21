package com.careercopilot.career_copilot_backend.storage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.careercopilot.career_copilot_backend.config.CopilotProperties;
import java.net.URI;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;

/** The DynamoDB adapter against DynamoDB Local in Docker. Skipped when Docker is not running. */
@Testcontainers(disabledWithoutDocker = true)
class DynamoDbDocumentStoreTest {

    @Container
    static final GenericContainer<?> DYNAMO = new GenericContainer<>("amazon/dynamodb-local:2.6.1")
            .withExposedPorts(8000);

    static DynamoDbClient client;
    static DynamoDbDocumentStore store;

    @BeforeAll
    static void setUp() {
        String endpoint = "http://" + DYNAMO.getHost() + ":" + DYNAMO.getMappedPort(8000);
        client = DynamoDbClient.builder()
                .endpointOverride(URI.create(endpoint))
                .region(Region.EU_WEST_1)
                .credentialsProvider(StaticCredentialsProvider.create(AwsBasicCredentials.create("local", "local")))
                .build();
        CopilotProperties props = new CopilotProperties(null, "http://localhost", false,
                new CopilotProperties.Storage("dynamodb", "local", "data", "copilot-test", true, null,
                        "eu-west-1", endpoint),
                null, new CopilotProperties.Security(false, "me"), null);
        store = new DynamoDbDocumentStore(client, props);
    }

    @AfterAll
    static void tearDown() {
        client.close();
    }

    @Test
    void putGetListDeleteWithVersions() {
        assertThat(store.put("u1", "SESSION", "s1", "{\"a\":1}", 0)).isEqualTo(1);
        assertThat(store.put("u1", "SESSION", "s1", "{\"a\":2}", 1)).isEqualTo(2);
        store.put("u1", "SESSION", "s2", "{\"a\":3}", 0);
        store.put("u1", "APPLICATION", "app1", "{}", 0);
        store.put("u2", "SESSION", "s9", "{}", 0);

        assertThat(store.get("u1", "SESSION", "s1")).get()
                .extracting(StoredDocument::json, StoredDocument::version).containsExactly("{\"a\":2}", 2L);
        assertThat(store.list("u1", "SESSION")).extracting(StoredDocument::id).containsExactlyInAnyOrder("s1", "s2");

        assertThatThrownBy(() -> store.put("u1", "SESSION", "s1", "{}", 1))
                .isInstanceOf(VersionConflictException.class);
        assertThatThrownBy(() -> store.put("u1", "SESSION", "s2", "{}", 0))
                .isInstanceOf(VersionConflictException.class);

        assertThat(store.delete("u1", "SESSION", "s1")).isTrue();
        assertThat(store.delete("u1", "SESSION", "s1")).isFalse();
        assertThat(store.get("u1", "SESSION", "s1")).isEmpty();
    }
}
