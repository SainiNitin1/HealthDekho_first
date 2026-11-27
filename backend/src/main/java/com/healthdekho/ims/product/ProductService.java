package com.healthdekho.ims.product;

import com.healthdekho.ims.common.Ages;
import com.healthdekho.ims.customer.Customer;
import com.healthdekho.ims.customer.CustomerService;
import com.healthdekho.ims.policy.CustomerPolicyRepository;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class ProductService {

    private final InsuranceProductRepository productRepository;
    private final CustomerPolicyRepository policyRepository;
    private final CustomerService customerService;
    private final Clock clock;

    public ProductService(InsuranceProductRepository productRepository, CustomerPolicyRepository policyRepository,
                          CustomerService customerService, Clock clock) {
        this.productRepository = productRepository;
        this.policyRepository = policyRepository;
        this.customerService = customerService;
        this.clock = clock;
    }

    /**
     * Policy discovery: active products the customer does not already hold. Each row says whether
     * the customer's age today is inside the product's entry-age range.
     */
    public List<ProductResponse> availableFor(Long customerId) {
        Customer customer = customerService.requireCustomer(customerId);
        int ageToday = Ages.at(customer.getDateOfBirth(), LocalDate.now(clock));
        return unregisteredActiveProducts(customerId).stream()
                .map(product -> ProductResponse.from(product, product.acceptsEntryAge(ageToday)))
                .toList();
    }

    /** Active products the customer has no policy for, in a stable display order. */
    public List<InsuranceProduct> unregisteredActiveProducts(Long customerId) {
        Set<Long> ownedProductIds = policyRepository.findProductIdsByCustomerId(customerId);
        return productRepository.findByActiveTrue().stream()
                .filter(product -> !ownedProductIds.contains(product.getProductId()))
                .sorted(Comparator.comparing(InsuranceProduct::getPolicyType)
                        .thenComparing(InsuranceProduct::getPolicyName))
                .toList();
    }
}
