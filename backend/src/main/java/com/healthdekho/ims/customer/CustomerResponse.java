package com.healthdekho.ims.customer;

import java.time.LocalDate;

public record CustomerResponse(
        Long customerId,
        String fullName,
        String email,
        String phone,
        LocalDate dateOfBirth,
        int age) {

    public static CustomerResponse from(Customer customer, int age) {
        return new CustomerResponse(customer.getCustomerId(), customer.getCustomerName(), customer.getEmail(),
                customer.getPhoneNumber(), customer.getDateOfBirth(), age);
    }
}
