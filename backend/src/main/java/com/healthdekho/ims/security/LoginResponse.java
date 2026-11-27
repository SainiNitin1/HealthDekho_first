package com.healthdekho.ims.security;

import java.time.Instant;

public record LoginResponse(String accessToken, String tokenType, Instant expiresAt, Long customerId, String fullName) {
}
