package br.com.kauapereira.todolist.ai;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@Valid
@ConfigurationProperties(prefix = "app.ai.gemini")
public record GeminiProperties(
        @NotBlank
        String url,
        @NotBlank
        String model,
        String apiKey,
        @NotNull
        Duration connectTimeout,
        @NotNull
        Duration readTimeout
) {
}
