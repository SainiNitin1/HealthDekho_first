package com.healthdekho.ims.policy;

import com.healthdekho.ims.policy.PolicyDtos.PolicyDetailResponse;
import com.healthdekho.ims.policy.PolicyDtos.PolicyResponse;
import com.healthdekho.ims.policy.PolicyDtos.RegisterPolicyRequest;
import com.healthdekho.ims.policy.PolicyDtos.RegistrationPreviewResponse;
import com.healthdekho.ims.security.CurrentCustomer;
import jakarta.validation.Valid;
import java.net.URI;
import java.time.LocalDate;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class PolicyController {

    private final PolicyQueryService queryService;
    private final PolicyRegistrationService registrationService;

    public PolicyController(PolicyQueryService queryService, PolicyRegistrationService registrationService) {
        this.queryService = queryService;
        this.registrationService = registrationService;
    }

    @GetMapping("/policies")
    public List<PolicyResponse> myPolicies(@AuthenticationPrincipal Jwt jwt) {
        return queryService.policiesOf(CurrentCustomer.id(jwt));
    }

    @GetMapping("/policies/{policyNumber}")
    public PolicyDetailResponse myPolicy(@AuthenticationPrincipal Jwt jwt, @PathVariable String policyNumber) {
        return queryService.policyOf(CurrentCustomer.id(jwt), policyNumber);
    }

    @GetMapping("/products/{productCode}/registration-preview")
    public RegistrationPreviewResponse preview(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable String productCode,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate) {
        return registrationService.preview(CurrentCustomer.id(jwt), productCode, startDate);
    }

    @PostMapping("/policies")
    public ResponseEntity<PolicyDetailResponse> register(@AuthenticationPrincipal Jwt jwt,
                                                         @Valid @RequestBody RegisterPolicyRequest request) {
        PolicyDetailResponse created = registrationService.register(CurrentCustomer.id(jwt), request);
        return ResponseEntity
                .created(URI.create("/api/policies/" + created.policy().policyNumber()))
                .body(created);
    }
}
