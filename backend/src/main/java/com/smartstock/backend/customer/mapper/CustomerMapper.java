package com.smartstock.backend.customer.mapper;

import com.smartstock.backend.customer.dto.CustomerCreateRequest;
import com.smartstock.backend.customer.dto.CustomerResponse;
import com.smartstock.backend.customer.dto.CustomerUpdateRequest;
import com.smartstock.backend.customer.entity.Customer;
import org.springframework.stereotype.Component;

@Component
public class CustomerMapper {
    public Customer toEntity(CustomerCreateRequest request, String normalizedEmail, String normalizedPhone) {
        return new Customer(
            request.name(), request.email(), normalizedEmail, request.phone(), normalizedPhone, request.address()
        );
    }

    public void updateEntity(Customer customer, CustomerUpdateRequest request,
                             String normalizedEmail, String normalizedPhone) {
        customer.updateDetails(
            request.name(), request.email(), normalizedEmail, request.phone(), normalizedPhone, request.address()
        );
    }

    public CustomerResponse toResponse(Customer customer) {
        return new CustomerResponse(
            customer.getId(), customer.getName(), customer.getEmail(), customer.getPhone(), customer.getAddress(),
            customer.isActive(), customer.getVersion(), customer.getCreatedAt(), customer.getUpdatedAt()
        );
    }
}