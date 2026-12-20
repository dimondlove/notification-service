
package ru.rudnev.notificationservice.integration;

import com.icegreen.greenmail.util.GreenMail;
import com.icegreen.greenmail.util.ServerSetup;

import jakarta.mail.internet.MimeMessage;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import org.springframework.kafka.core.KafkaTemplate;

import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.kafka.KafkaContainer;
import org.testcontainers.utility.DockerImageName;

import ru.rudnev.notificationservice.dto.UserEvent;
import ru.rudnev.notificationservice.dto.NotificationRequest;
import ru.rudnev.notificationservice.enums.UserEventType;

import java.util.concurrent.TimeUnit;

import static org.awaitility.Awaitility.await;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT
)
@Testcontainers
@AutoConfigureTestRestTemplate
class NotificationIntegrationTest {

    private static final String TOPIC = "user-events";

    private static final String TEST_EMAIL =
            "test@example.com";

    @Container
    static final KafkaContainer KAFKA =
            new KafkaContainer(
                    DockerImageName.parse("apache/kafka:3.8.0")
            );

    private static final GreenMail GREEN_MAIL =
            startGreenMail();

    private static GreenMail startGreenMail() {

        GreenMail greenMail = new GreenMail(
                new ServerSetup(
                        0,
                        "127.0.0.1",
                        ServerSetup.PROTOCOL_SMTP
                )
        );

        greenMail.start();

        // Регистрируем пользователя для SMTP-аутентификации
        greenMail.setUser(
                "test@example.com",
                "test@example.com",
                "test"
        );

        return greenMail;
    }

    @DynamicPropertySource
    static void configureProperties(
            DynamicPropertyRegistry registry
    ) {

        registry.add(
                "spring.kafka.bootstrap-servers",
                KAFKA::getBootstrapServers
        );

        registry.add(
                "spring.kafka.producer.key-serializer",
                () -> "org.apache.kafka.common.serialization.StringSerializer"
        );

        registry.add(
                "spring.kafka.producer.value-serializer",
                () -> "org.springframework.kafka.support.serializer.JacksonJsonSerializer"
        );

        registry.add(
                "spring.mail.host",
                () -> "127.0.0.1"
        );

        registry.add(
                "spring.mail.port",
                () -> GREEN_MAIL.getSmtp().getPort()
        );

        registry.add(
                "spring.mail.username",
                () -> "test@example.com"
        );

        registry.add(
                "spring.mail.password",
                () -> "test"
        );

        registry.add(
                "spring.mail.properties.mail.smtp.auth",
                () -> "true"
        );

        registry.add(
                "spring.mail.properties.mail.smtp.starttls.enable",
                () -> "false"
        );

        registry.add(
                "spring.mail.properties.mail.smtp.starttls.required",
                () -> "false"
        );
    }

    @Autowired
    private KafkaTemplate<String, UserEvent> kafkaTemplate;

    @Autowired
    private TestRestTemplate restTemplate;

    @BeforeEach
    void setUp() throws Exception {
        GREEN_MAIL.purgeEmailFromAllMailboxes();
    }

    @AfterEach
    void tearDown() throws Exception {
        GREEN_MAIL.purgeEmailFromAllMailboxes();
    }

    @Test
    void shouldSendEmailWhenUserCreatedThroughKafka()
            throws Exception {

        UserEvent event = new UserEvent(
                TEST_EMAIL,
                UserEventType.CREATED
        );

        kafkaTemplate.send(
                TOPIC,
                TEST_EMAIL,
                event
        ).get(10, TimeUnit.SECONDS);

        await()
                .atMost(15, TimeUnit.SECONDS)
                .untilAsserted(() -> {

                    MimeMessage[] messages =
                            GREEN_MAIL.getReceivedMessages();

                    assertEquals(1, messages.length);

                    assertEquals(
                            TEST_EMAIL,
                            messages[0].getAllRecipients()[0]
                                    .toString()
                    );

                    assertEquals(
                            "Регистрация аккаунта",
                            messages[0].getSubject()
                    );

                    assertTrue(
                            messages[0].getContent()
                                    .toString()
                                    .contains(
                                            "Ваш аккаунт на сайте "
                                                    + "Ваш сайт был успешно создан."
                                    )
                    );
                });
    }

    @Test
    void shouldSendEmailWhenUserDeletedThroughKafka()
            throws Exception {

        UserEvent event = new UserEvent(
                TEST_EMAIL,
                UserEventType.DELETED
        );

        kafkaTemplate.send(
                TOPIC,
                TEST_EMAIL,
                event
        ).get(10, TimeUnit.SECONDS);

        await()
                .atMost(15, TimeUnit.SECONDS)
                .untilAsserted(() -> {

                    MimeMessage[] messages =
                            GREEN_MAIL.getReceivedMessages();

                    assertEquals(1, messages.length);

                    assertEquals(
                            "Удаление аккаунта",
                            messages[0].getSubject()
                    );

                    assertTrue(
                            messages[0].getContent()
                                    .toString()
                                    .contains(
                                            "Здравствуйте! "
                                                    + "Ваш аккаунт был удалён."
                                    )
                    );
                });
    }

    @Test
    void shouldSendEmailThroughRestApi() {

        NotificationRequest request =
                new NotificationRequest(
                        TEST_EMAIL,
                        UserEventType.CREATED
                );

        ResponseEntity<String> response =
                restTemplate.postForEntity(
                        "/api/notifications/send",
                        request,
                        String.class
                );

        assertEquals(
                HttpStatus.OK,
                response.getStatusCode()
        );

        await()
                .atMost(5, TimeUnit.SECONDS)
                .untilAsserted(() -> {

                    MimeMessage[] messages =
                            GREEN_MAIL.getReceivedMessages();

                    assertEquals(1, messages.length);
                });
    }

    @Test
    void shouldReturnBadRequestForInvalidEmail() {

        NotificationRequest request =
                new NotificationRequest(
                        "invalid-email",
                        UserEventType.CREATED
                );

        ResponseEntity<String> response =
                restTemplate.postForEntity(
                        "/api/notifications/send",
                        request,
                        String.class
                );

        assertEquals(
                HttpStatus.BAD_REQUEST,
                response.getStatusCode()
        );
    }

    @Test
    void shouldExposeOpenApiDocumentation() {

        ResponseEntity<String> response =
                restTemplate.getForEntity(
                        "/v3/api-docs",
                        String.class
                );

        assertEquals(
                HttpStatus.OK,
                response.getStatusCode()
        );

        String body = response.getBody();

        assertTrue(
                body != null
                        && body.contains("/api/notifications/send")
                        && body.contains("Notification Service API")
        );
    }
}
