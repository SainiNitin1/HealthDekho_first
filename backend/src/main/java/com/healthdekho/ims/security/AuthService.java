package com.healthdekho.ims.security;

import com.healthdekho.ims.config.AppProperties;
import com.healthdekho.ims.config.AppProperties.CustomerCredential;
import com.healthdekho.ims.customer.Customer;
import com.healthdekho.ims.customer.CustomerRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Signs customers in. The customers table has no password column, so each customer is authenticated
 * against the configured customer credentials ({@code app.security.customer-credentials}), which are
 * matched to the customers row by e-mail.
 */
@Service
public class AuthService {

    private static final String ISSUER = "healthdekho-ims";

    private final CustomerRepository customerRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtEncoder jwtEncoder;
    private final Duration tokenTtl;
    private final Clock clock;
    /** Configured password hash per lower-case e-mail address. */
    private final Map<String, String> passwordHashByEmail;
    /** Compared against when there is no account to check, so every outcome costs one hash check. */
    private final String decoyHash;

    public AuthService(CustomerRepository customerRepository, PasswordEncoder passwordEncoder, JwtEncoder jwtEncoder,
                       AppProperties properties, Clock clock) {
        this.customerRepository = customerRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtEncoder = jwtEncoder;
        this.tokenTtl = Duration.ofMinutes(properties.security().jwt().ttlMinutes());
        this.clock = clock;
        this.passwordHashByEmail = properties.security().customerCredentials().stream()
                .collect(Collectors.toUnmodifiableMap(credential -> normalise(credential.email()),
                        CustomerCredential::passwordHash));
        this.decoyHash = passwordEncoder.encode("decoy-" + System.nanoTime());
    }

    /** Checks the credentials and issues a short-lived access token. Every failure looks the same to the caller. */
    @Transactional(readOnly = true)
    public LoginResponse login(LoginRequest request) {
        Optional<Customer> found = customerRepository.findByEmailIgnoreCase(request.email().trim());
        Optional<String> configuredHash = found.map(customer -> passwordHashByEmail.get(normalise(customer.getEmail())));
        boolean passwordMatches = passwordEncoder.matches(request.password(), configuredHash.orElse(decoyHash));

        Customer customer = found
                .filter(candidate -> configuredHash.isPresent() && passwordMatches)
                .orElseThrow(() -> new BadCredentialsException("Invalid email or password."));

        Instant issuedAt = clock.instant();
        Instant expiresAt = issuedAt.plus(tokenTtl);
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(ISSUER)
                .subject(String.valueOf(customer.getCustomerId()))
                .issuedAt(issuedAt)
                .expiresAt(expiresAt)
                .build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        String token = jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
        return new LoginResponse(token, "Bearer", expiresAt, customer.getCustomerId(), customer.getCustomerName());
    }

    private static String normalise(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
