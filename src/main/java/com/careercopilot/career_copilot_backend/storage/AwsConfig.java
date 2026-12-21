package com.careercopilot.career_copilot_backend.storage;

import com.careercopilot.career_copilot_backend.config.CopilotProperties;
import java.net.URI;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.AwsCredentialsProvider;
import software.amazon.awssdk.auth.credentials.DefaultCredentialsProvider;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.dynamodb.DynamoDbClient;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

/**
 * AWS SDK clients, created only when the matching storage is switched on.
 *
 * On AWS the default credentials chain finds the ECS task role by itself.
 * When copilot.storage.endpoint is set (DynamoDB Local, LocalStack), we point
 * the clients there and use dummy credentials, which local emulators accept.
 */
@Configuration
public class AwsConfig {

    @Bean(destroyMethod = "close")
    @ConditionalOnProperty(name = "copilot.storage.type", havingValue = "dynamodb")
    DynamoDbClient dynamoDbClient(CopilotProperties props) {
        var builder = DynamoDbClient.builder()
                .region(Region.of(props.storage().region()))
                .credentialsProvider(credentials(props));
        if (hasEndpoint(props)) {
            builder.endpointOverride(URI.create(props.storage().endpoint()));
        }
        return builder.build();
    }

    @Bean(destroyMethod = "close")
    @ConditionalOnProperty(name = "copilot.storage.files", havingValue = "s3")
    S3Client s3Client(CopilotProperties props) {
        var builder = S3Client.builder()
                .region(Region.of(props.storage().region()))
                .credentialsProvider(credentials(props));
        if (hasEndpoint(props)) {
            builder.endpointOverride(URI.create(props.storage().endpoint())).forcePathStyle(true);
        }
        return builder.build();
    }

    @Bean(destroyMethod = "close")
    @ConditionalOnProperty(name = "copilot.storage.files", havingValue = "s3")
    S3Presigner s3Presigner(CopilotProperties props) {
        var builder = S3Presigner.builder()
                .region(Region.of(props.storage().region()))
                .credentialsProvider(credentials(props));
        if (hasEndpoint(props)) {
            builder.endpointOverride(URI.create(props.storage().endpoint()));
        }
        return builder.build();
    }

    private static boolean hasEndpoint(CopilotProperties props) {
        return props.storage().endpoint() != null && !props.storage().endpoint().isBlank();
    }

    private static AwsCredentialsProvider credentials(CopilotProperties props) {
        return hasEndpoint(props)
                ? StaticCredentialsProvider.create(AwsBasicCredentials.create("local", "local"))
                : DefaultCredentialsProvider.builder().build();
    }
}
