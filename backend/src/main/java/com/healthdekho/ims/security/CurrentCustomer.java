package com.healthdekho.ims.security;

import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.oauth2.jwt.Jwt;

/** Reads the signed-in customer's id from the access token. The id never comes from request input. */
public final class CurrentCustomer {

    private CurrentCustomer() {
    }

    public static Long id(Jwt jwt) {
        try {
            return Long.valueOf(jwt.getSubject());
        } catch (NumberFormatException | NullPointerException ex) {
            throw new BadCredentialsException("Token has no valid subject.");
        }
    }
}
