package com.smartstock.backend.customer.service;

import com.smartstock.backend.common.exception.DuplicateResourceException;
import com.smartstock.backend.common.exception.FeatureNotImplementedException;
import com.smartstock.backend.common.exception.InvalidRequestException;
import com.smartstock.backend.common.exception.ResourceNotFoundException;
import com.smartstock.backend.common.web.PageResponse;
import com.smartstock.backend.customer.dto.CustomerCreateRequest;
import com.smartstock.backend.customer.dto.CustomerResponse;
import com.smartstock.backend.customer.dto.CustomerSaleSummaryResponse;
import com.smartstock.backend.customer.dto.CustomerSearchCriteria;
import com.smartstock.backend.customer.dto.CustomerUpdateRequest;
import com.smartstock.backend.customer.entity.Customer;
import com.smartstock.backend.customer.mapper.CustomerMapper;
import com.smartstock.backend.customer.port.CustomerSalesHistoryReader;
import com.smartstock.backend.customer.repository.CustomerRepository;
import com.smartstock.backend.customer.validation.OptionalEmailValidator;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.SQLException;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

@Service
public class CustomerServiceImpl implements CustomerService {
    private static final Set<String> SEARCH_SORT_FIELDS = Set.of("name", "createdAt", "updatedAt", "phone");
    private static final Set<String> HISTORY_SORT_FIELDS = Set.of("saleDate", "invoiceNumber", "totalAmount");
    private static final Pattern PHONE_PATTERN = Pattern.compile("^\\+?[0-9(). -]+$");

    private final CustomerRepository customerRepository;
    private final CustomerMapper customerMapper;
    private final Optional<CustomerSalesHistoryReader> salesHistoryReader;

    public CustomerServiceImpl(CustomerRepository customerRepository, CustomerMapper customerMapper,
                               Optional<CustomerSalesHistoryReader> salesHistoryReader) {
        this.customerRepository = customerRepository;
        this.customerMapper = customerMapper;
        this.salesHistoryReader = salesHistoryReader;
    }

    @Override
    @Transactional
    public CustomerResponse create(CustomerCreateRequest request) {
        String name = normalizeName(request.name());
        String email = normalizeEmail(request.email());
        String phone = normalizePhone(request.phone());
        String normalizedPhone = normalizePhoneKey(phone);
        validateFields(name, email, phone, request.address());
        ensureUnique(email, normalizedPhone, null);

        CustomerCreateRequest normalizedRequest = new CustomerCreateRequest(
            name, email, phone, normalizeOptional(request.address())
        );
        Customer customer = customerMapper.toEntity(normalizedRequest, email, normalizedPhone);
        return persist(customer);
    }

    @Override
    @Transactional(readOnly = true)
    public CustomerResponse getById(Long id) {
        return customerMapper.toResponse(findCustomer(id));
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<CustomerResponse> search(CustomerSearchCriteria criteria) {
        validatePage(criteria.page(), criteria.size());
        Pageable pageable = PageRequest.of(
            criteria.page(), criteria.size(), resolveSort(criteria.sort(), SEARCH_SORT_FIELDS, "name", Sort.Direction.ASC)
        );
        Specification<Customer> specification = (root, query, cb) -> cb.conjunction();
        if (criteria.search() != null && !criteria.search().isBlank()) {
            String term = criteria.search().trim().toLowerCase(Locale.ROOT);
            String nameTerm = "%" + term + "%";
            String phoneTerm = criteria.search().replaceAll("\\D", "");
            specification = specification.and((root, query, cb) -> {
                if (phoneTerm.isEmpty()) {
                    return cb.like(cb.lower(root.get("name")), nameTerm);
                }
                return cb.or(
                    cb.like(cb.lower(root.get("name")), nameTerm),
                    cb.like(root.get("normalizedPhone"), "%" + phoneTerm + "%")
                );
            });
        }
        if (criteria.active() != null) {
            specification = specification.and((root, query, cb) ->
                cb.equal(root.get("active"), criteria.active()));
        }
        Page<CustomerResponse> page = customerRepository.findAll(specification, pageable)
            .map(customerMapper::toResponse);
        return PageResponse.from(page);
    }

    @Override
    @Transactional
    public CustomerResponse update(Long id, CustomerUpdateRequest request) {
        Customer customer = findCustomer(id);
        String name = normalizeName(request.name());
        String email = normalizeEmail(request.email());
        String phone = normalizePhone(request.phone());
        String normalizedPhone = normalizePhoneKey(phone);
        validateFields(name, email, phone, request.address());
        ensureUnique(email, normalizedPhone, id);

        CustomerUpdateRequest normalizedRequest = new CustomerUpdateRequest(
            name, email, phone, normalizeOptional(request.address())
        );
        customerMapper.updateEntity(customer, normalizedRequest, email, normalizedPhone);
        return persist(customer);
    }

    @Override
    @Transactional
    public void deactivate(Long id) {
        findCustomer(id).deactivate();
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<CustomerSaleSummaryResponse> getSalesHistory(
        Long customerId, int page, int size, String sort
    ) {
        findCustomer(customerId);
        validatePage(page, size);
        Sort historySort = resolveSort(sort, HISTORY_SORT_FIELDS, "saleDate", Sort.Direction.DESC);
        String order = historySort.iterator().next().getDirection().name().toLowerCase(Locale.ROOT);
        String normalizedSort = historySort.iterator().next().getProperty() + "," + order;
        return salesHistoryReader.orElseThrow(() -> new FeatureNotImplementedException(
            "Customer sales history is unavailable until the sales module provides its history adapter."
        )).getSalesHistory(customerId, page, size, normalizedSort);
    }

    private CustomerResponse persist(Customer customer) {
        try {
            return customerMapper.toResponse(customerRepository.saveAndFlush(customer));
        } catch (DataIntegrityViolationException exception) {
            if (isContactConstraintViolation(exception)) {
                throw contactAlreadyExists();
            }
            throw exception;
        }
    }

    private Customer findCustomer(Long id) {
        return customerRepository.findById(id).orElseThrow(() ->
            new ResourceNotFoundException("RESOURCE_NOT_FOUND", "Customer with id '" + id + "' was not found."));
    }

    private void ensureUnique(String email, String normalizedPhone, Long id) {
        boolean emailExists = email != null && (id == null
            ? customerRepository.existsByNormalizedEmail(email)
            : customerRepository.existsByNormalizedEmailAndIdNot(email, id));
        boolean phoneExists = normalizedPhone != null && (id == null
            ? customerRepository.existsByNormalizedPhone(normalizedPhone)
            : customerRepository.existsByNormalizedPhoneAndIdNot(normalizedPhone, id));
        if (emailExists || phoneExists) {
            throw contactAlreadyExists();
        }
    }

    private void validateFields(String name, String email, String phone, String address) {
        if (name == null || name.isBlank() || name.length() > 180) {
            throw new InvalidRequestException("Customer name is required and must not exceed 180 characters.");
        }
        if (email != null && (email.length() > 255 || !OptionalEmailValidator.isValidAddress(email))) {
            throw new InvalidRequestException("Customer email must be a valid email address.");
        }
        if (phone != null) {
            String digits = phone.replaceAll("\\D", "");
            if (phone.length() > 50 || !PHONE_PATTERN.matcher(phone).matches()
                || digits.length() < 7 || digits.length() > 15) {
                throw new InvalidRequestException("Customer phone must contain 7 to 15 digits and valid separators.");
            }
        }
        if (address != null && address.length() > 500) {
            throw new InvalidRequestException("Customer address must not exceed 500 characters.");
        }
    }

    private String normalizeName(String name) {
        return name == null ? null : name.trim().replaceAll("\\s+", " ");
    }

    private String normalizeEmail(String email) {
        String normalized = normalizeOptional(email);
        return normalized == null ? null : normalized.toLowerCase(Locale.ROOT);
    }

    private String normalizePhone(String phone) {
        return normalizeOptional(phone);
    }

    private String normalizePhoneKey(String phone) {
        return phone == null ? null : phone.replaceAll("\\D", "");
    }

    private String normalizeOptional(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }

    private void validatePage(int page, int size) {
        if (page < 0 || size < 1 || size > 100) {
            throw new InvalidRequestException("Page must be non-negative and size must be between 1 and 100.");
        }
    }

    private Sort resolveSort(String sort, Set<String> allowedFields, String defaultField,
                              Sort.Direction defaultDirection) {
        String value = sort == null || sort.isBlank() ? defaultField : sort.trim();
        String[] parts = value.split(",", -1);
        if (parts.length > 2) {
            throw new InvalidRequestException("The requested sort is invalid.");
        }
        String field = parts[0].trim();
        if (!allowedFields.contains(field)) {
            throw new InvalidRequestException("The requested sort is invalid.");
        }
        Sort.Direction direction = defaultDirection;
        if (parts.length == 2) {
            try {
                direction = Sort.Direction.fromString(parts[1].trim());
            } catch (IllegalArgumentException exception) {
                throw new InvalidRequestException("The requested sort direction is invalid.");
            }
        }
        return Sort.by(new Sort.Order(direction, field), Sort.Order.asc("id"));
    }

    private boolean isContactConstraintViolation(Throwable exception) {
        for (Throwable cause = exception; cause != null; cause = cause.getCause()) {
            if (cause instanceof ConstraintViolationException violation
                && isContactConstraintName(violation.getConstraintName())) {
                return true;
            }
            if (cause instanceof SQLException sqlException) {
                for (SQLException current = sqlException; current != null; current = current.getNextException()) {
                    if (containsContactConstraint(current.getMessage())) {
                        return true;
                    }
                }
            }
            if (containsContactConstraint(cause.getMessage())) {
                return true;
            }
        }
        return false;
    }

    private boolean containsContactConstraint(String message) {
        if (message == null) {
            return false;
        }
        String normalized = message.toLowerCase(Locale.ROOT);
        return normalized.contains("uk_customers_normalized_email")
            || normalized.contains("uk_customers_normalized_phone");
    }

    private boolean isContactConstraintName(String constraintName) {
        return containsContactConstraint(constraintName);
    }

    private DuplicateResourceException contactAlreadyExists() {
        return new DuplicateResourceException(
            "CUSTOMER_CONTACT_ALREADY_EXISTS", "A customer with this email or phone already exists."
        );
    }
}