package ru.rudnev.notificationservice.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Настройка OpenAPI-спецификации, которую отображает Swagger UI. */
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI notificationServiceOpenApi() {
        return new OpenAPI().info(new Info()
                .title("Notification Service API")
                .version("1.0")
                .description("REST API отправки email-уведомлений пользователям. "
                        + "Те же уведомления сервис отправляет автоматически "
                        + "при получении событий из Kafka (topic user-events)."));
    }
}