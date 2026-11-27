package com.healthdekho.ims.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/** Typed, validated view of the {@code app.*} configuration. */
@Validated
@ConfigurationProperties(prefix = "app")
public record AppProperties(
        @NotBlank String timeZone,
        @NotNull @Valid Security security,
        @NotNull @Valid Ai ai) {

    public record Security(
            @NotNull @Valid Jwt jwt,
            @NotEmpty @Valid List<CustomerCredential> customerCredentials) {
    }

    public record Jwt(
            @NotBlank @Size(min = 32, message = "must be at least 32 characters") String secret,
            @Min(1) long ttlMinutes) {
    }

    /**
     * Sign-in credentials for one customer. The customers table stores no password, so customers are
     * authenticated against these configured credentials and matched to their customers row by e-mail.
     * The password is held only as an encoded hash, e.g. {@code {bcrypt}$2a$10$...}.
     */
    public record CustomerCredential(
            @NotBlank @Email String email,
            @NotBlank String passwordHash) {
    }

    public record Ai(
            @NotBlank String modelName,
            @NotBlank String modelVersion,
            @NotBlank String promptVersion,
            @Min(1) int timeoutSeconds,
            @Min(1) int maxRecommendations) {
    }
}
