package com.healthdekho.ims.customer;

import com.healthdekho.ims.common.Ages;
import com.healthdekho.ims.common.ResourceNotFoundException;
import java.time.Clock;
import java.time.LocalDate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class CustomerService {

    private final CustomerRepository customerRepository;
    private final Clock clock;

    public CustomerService(CustomerRepository customerRepository, Clock clock) {
        this.customerRepository = customerRepository;
        this.clock = clock;
    }

    /** Loads the signed-in customer. The customers table has no status column, so every stored customer may continue. */
    public Customer requireCustomer(Long customerId) {
        return customerRepository.findById(customerId)
                .orElseThrow(() -> new ResourceNotFoundException("Customer not found."));
    }

    public CustomerResponse profile(Long customerId) {
        Customer customer = requireCustomer(customerId);
        return CustomerResponse.from(customer, Ages.at(customer.getDateOfBirth(), LocalDate.now(clock)));
    }
}
