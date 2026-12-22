package com.careercopilot.career_copilot_backend.storage;

import com.careercopilot.career_copilot_backend.config.CopilotProperties;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.dynamodb.model.AttributeDefinition;
import software.amazon.awssdk.services.dynamodb.model.AttributeValue;
import software.amazon.awssdk.services.dynamodb.model.BillingMode;
import software.amazon.awssdk.services.dynamodb.model.ConditionalCheckFailedException;
import software.amazon.awssdk.services.dynamodb.model.CreateTableRequest;
import software.amazon.awssdk.services.dynamodb.model.DeleteItemResponse;
import software.amazon.awssdk.services.dynamodb.model.KeySchemaElement;
import software.amazon.awssdk.services.dynamodb.model.KeyType;
import software.amazon.awssdk.services.dynamodb.model.PutItemRequest;
import software.amazon.awssdk.services.dynamodb.model.ResourceNotFoundException;
import software.amazon.awssdk.services.dynamodb.model.ReturnValue;
import software.amazon.awssdk.services.dynamodb.model.ScalarAttributeType;

/**
 * DynamoDB adapter using a single-table design:
 *
 *   pk (partition key) = "USER#<userId>"       every item of one user sits together
 *   sk (sort key)      = "<TYPE>#<id>"         e.g. "SESSION#ses_ab12", "APPLICATION#app_1"
 *   data               = the document as JSON
 *   version            = number, for optimistic locking
 *
 * "List all sessions of a user" is then one Query: pk = USER#me AND sk begins_with "SESSION#".
 */
@Component
@ConditionalOnProperty(name = "copilot.storage.type", havingValue = "dynamodb")
public class DynamoDbDocumentStore implements DocumentStore {

    private static final Logger log = LoggerFactory.getLogger(DynamoDbDocumentStore.class);

    private final DynamoDbClient dynamo;
    private final String table;

    public DynamoDbDocumentStore(DynamoDbClient dynamo, CopilotProperties props) {
        this.dynamo = dynamo;
        this.table = props.storage().tableName();
        if (props.storage().createTable()) {
            createTableIfMissing();
        }
    }

    @Override
    public Optional<StoredDocument> get(String userId, String type, String id) {
        Map<String, AttributeValue> item = dynamo.getItem(r -> r.tableName(table)
                .key(key(userId, type, id))
                .consistentRead(true)).item();
        return item == null || item.isEmpty() ? Optional.empty() : Optional.of(toDocument(item));
    }

    @Override
    public List<StoredDocument> list(String userId, String type) {
        return dynamo.queryPaginator(r -> r.tableName(table)
                        .keyConditionExpression("pk = :pk AND begins_with(sk, :prefix)")
                        .expressionAttributeValues(Map.of(
                                ":pk", s(pk(userId)),
                                ":prefix", s(type + "#")))
                        .consistentRead(true))
                .items().stream()
                .map(DynamoDbDocumentStore::toDocument)
                .toList();
    }

    @Override
    public long put(String userId, String type, String id, String json, long expectedVersion) {
        long next = expectedVersion + 1;
        PutItemRequest.Builder put = PutItemRequest.builder()
                .tableName(table)
                .item(Map.of(
                        "pk", s(pk(userId)),
                        "sk", s(sk(type, id)),
                        "data", s(json),
                        "version", n(next),
                        "updated_at", s(Instant.now().toString())));
        if (expectedVersion == 0) {
            put.conditionExpression("attribute_not_exists(pk)");
        } else {
            put.conditionExpression("version = :expected")
                    .expressionAttributeValues(Map.of(":expected", n(expectedVersion)));
        }
        try {
            dynamo.putItem(put.build());
            return next;
        } catch (ConditionalCheckFailedException e) {
            throw new VersionConflictException(type + " " + id + " changed since version " + expectedVersion);
        }
    }

    @Override
    public boolean delete(String userId, String type, String id) {
        DeleteItemResponse res = dynamo.deleteItem(r -> r.tableName(table)
                .key(key(userId, type, id))
                .returnValues(ReturnValue.ALL_OLD));
        return res.attributes() != null && !res.attributes().isEmpty();
    }

    private void createTableIfMissing() {
        try {
            dynamo.describeTable(r -> r.tableName(table));
        } catch (ResourceNotFoundException e) {
            log.info("Creating DynamoDB table {}", table);
            dynamo.createTable(CreateTableRequest.builder()
                    .tableName(table)
                    .billingMode(BillingMode.PAY_PER_REQUEST)
                    .attributeDefinitions(
                            AttributeDefinition.builder().attributeName("pk").attributeType(ScalarAttributeType.S).build(),
                            AttributeDefinition.builder().attributeName("sk").attributeType(ScalarAttributeType.S).build())
                    .keySchema(
                            KeySchemaElement.builder().attributeName("pk").keyType(KeyType.HASH).build(),
                            KeySchemaElement.builder().attributeName("sk").keyType(KeyType.RANGE).build())
                    .build());
            dynamo.waiter().waitUntilTableExists(r -> r.tableName(table));
        }
    }

    private static StoredDocument toDocument(Map<String, AttributeValue> item) {
        String sk = item.get("sk").s();
        String id = sk.substring(sk.indexOf('#') + 1);
        return new StoredDocument(id, item.get("data").s(), Long.parseLong(item.get("version").n()));
    }

    private static Map<String, AttributeValue> key(String userId, String type, String id) {
        return Map.of("pk", s(pk(userId)), "sk", s(sk(type, id)));
    }

    private static String pk(String userId) {
        return "USER#" + userId;
    }

    private static String sk(String type, String id) {
        return type + "#" + id;
    }

    private static AttributeValue s(String value) {
        return AttributeValue.builder().s(value).build();
    }

    private static AttributeValue n(long value) {
        return AttributeValue.builder().n(Long.toString(value)).build();
    }
}
