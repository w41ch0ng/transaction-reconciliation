package com.mwcm.reconciliation;

import java.util.List;
import java.util.Properties;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import org.apache.kafka.clients.admin.AdminClient;
import org.apache.kafka.clients.admin.AdminClientConfig;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.common.errors.TopicExistsException;
import org.springframework.boot.test.util.TestPropertyValues;
import org.springframework.context.ApplicationContextInitializer;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.env.ConfigurableEnvironment;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.kafka.KafkaContainer;
import org.testcontainers.lifecycle.Startables;
import org.testcontainers.postgresql.PostgreSQLContainer;

// Points every Spring test at PostgreSQL, Kafka, and Redis started for the test run.
public class TestcontainersInitialiser implements ApplicationContextInitializer<ConfigurableApplicationContext> {
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18");
    private static final KafkaContainer KAFKA = new KafkaContainer("apache/kafka:4.4.0");
    private static final GenericContainer<?> REDIS = new GenericContainer<>("redis:8.10.3").withExposedPorts(6379);

    static {
        Startables.deepStart(POSTGRES, KAFKA, REDIS).join();
    }

    @Override
    public void initialize(ConfigurableApplicationContext context) {
        TestPropertyValues.of(
                "spring.datasource.url=" + POSTGRES.getJdbcUrl(),
                "spring.datasource.username=" + POSTGRES.getUsername(),
                "spring.datasource.password=" + POSTGRES.getPassword(),
                "spring.kafka.bootstrap-servers=" + KAFKA.getBootstrapServers(),
                "spring.data.redis.host=" + REDIS.getHost(),
                "spring.data.redis.port=" + REDIS.getMappedPort(6379))
                .applyTo(context.getEnvironment());
        createTopics(context.getEnvironment());
    }

    private static void createTopics(ConfigurableEnvironment environment) {
        Properties properties = new Properties();
        properties.put(AdminClientConfig.BOOTSTRAP_SERVERS_CONFIG, KAFKA.getBootstrapServers());
        try (AdminClient admin = AdminClient.create(properties)) {
            createTopic(admin, environment.getProperty("app.kafka.transactions-topic"));
            createTopic(admin, environment.getProperty("app.kafka.transactions-dead-letter-topic"));
        }
    }

    private static void createTopic(AdminClient admin, String name) {
        try {
            admin.createTopics(List.of(new NewTopic(name, 1, (short) 1))).all().get(30, TimeUnit.SECONDS);
        } catch (ExecutionException exception) {
            if (!(exception.getCause() instanceof TopicExistsException)) {
                throw new IllegalStateException("Could not create Kafka topic " + name, exception);
            }
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Could not create Kafka topic " + name, exception);
        } catch (TimeoutException exception) {
            throw new IllegalStateException("Could not create Kafka topic " + name, exception);
        }
    }
}
