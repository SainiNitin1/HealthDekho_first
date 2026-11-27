package com.healthdekho.ims.policy;

import com.healthdekho.ims.common.ResourceNotFoundException;
import com.healthdekho.ims.customer.CustomerService;
import com.healthdekho.ims.policy.PolicyDtos.PolicyDetailResponse;
import com.healthdekho.ims.policy.PolicyDtos.PolicyResponse;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class PolicyQueryService {

    private final CustomerPolicyRepository policyRepository;
    private final CustomerService customerService;

    public PolicyQueryService(CustomerPolicyRepository policyRepository, CustomerService customerService) {
        this.policyRepository = policyRepository;
        this.customerService = customerService;
    }

    /** Dashboard: the signed-in customer's own policies. */
    public List<PolicyResponse> policiesOf(Long customerId) {
        customerService.requireCustomer(customerId);
        return policyRepository.findAllForCustomer(customerId).stream()
                .map(PolicyResponse::from)
                .toList();
    }

    /** A policy with its schedule. Someone else's policy number looks exactly like one that does not exist. */
    public PolicyDetailResponse policyOf(Long customerId, String policyNumber) {
        customerService.requireCustomer(customerId);
        return policyRepository.findOwnedByNumber(customerId, policyNumber)
                .map(PolicyDetailResponse::from)
                .orElseThrow(() -> new ResourceNotFoundException("Policy not found."));
    }
}
