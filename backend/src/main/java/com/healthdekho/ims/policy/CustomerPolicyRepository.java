package com.healthdekho.ims.policy;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CustomerPolicyRepository extends JpaRepository<CustomerPolicy, Long> {

    @Query("""
            select p from CustomerPolicy p
            join fetch p.product
            where p.customer.customerId = :customerId
            order by p.startDate desc, p.policyNumber desc
            """)
    List<CustomerPolicy> findAllForCustomer(@Param("customerId") Long customerId);

    @Query("""
            select p from CustomerPolicy p
            join fetch p.product
            left join fetch p.installments
            where p.policyNumber = :policyNumber and p.customer.customerId = :customerId
            """)
    Optional<CustomerPolicy> findOwnedByNumber(@Param("customerId") Long customerId,
                                               @Param("policyNumber") String policyNumber);

    @Query("select p.product.productId from CustomerPolicy p where p.customer.customerId = :customerId")
    Set<Long> findProductIdsByCustomerId(@Param("customerId") Long customerId);

    boolean existsByCustomerCustomerIdAndProductProductId(Long customerId, Long productId);
}
