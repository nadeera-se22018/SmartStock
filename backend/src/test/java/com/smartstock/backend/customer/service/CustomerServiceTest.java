package com.smartstock.backend.customer.service;

import com.smartstock.backend.common.exception.DuplicateResourceException;
import com.smartstock.backend.common.exception.FeatureNotImplementedException;
import com.smartstock.backend.common.exception.InvalidRequestException;
import com.smartstock.backend.common.exception.ResourceNotFoundException;
import com.smartstock.backend.common.web.PageResponse;
import com.smartstock.backend.customer.dto.CustomerCreateRequest;
import com.smartstock.backend.customer.dto.CustomerSaleSummaryResponse;
import com.smartstock.backend.customer.dto.CustomerSearchCriteria;
import com.smartstock.backend.customer.dto.CustomerUpdateRequest;
import com.smartstock.backend.customer.entity.Customer;
import com.smartstock.backend.customer.mapper.CustomerMapper;
import com.smartstock.backend.customer.port.CustomerSalesHistoryReader;
import com.smartstock.backend.customer.repository.CustomerRepository;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.ArgumentMatchers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CustomerServiceTest {
    @Mock
    private CustomerRepository customerRepository;

    @Mock
    private CustomerSalesHistoryReader salesHistoryReader;

    private CustomerServiceImpl customerService;

    @BeforeEach
    void setUp() {
        customerService = new CustomerServiceImpl(
            customerRepository,
            new CustomerMapper(),
            Optional.of(salesHistoryReader)
        );
    }

    @Test
    void createNormalizesDisplayAndContactValues() {
        when(customerRepository.saveAndFlush(any(Customer.class))).thenAnswer(invocation -> {
            Customer saved = invocation.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", 7L);
            return saved;
        });

        var response = customerService.create(new CustomerCreateRequest(
            "  Taylor   Morgan ",
            "  TAYLOR@EXAMPLE.COM  ",
            " +1 (212) 555-0123 ",
            "  Main Street  "
        ));

        assertEquals(7L, response.id());
        assertEquals("Taylor Morgan", response.name());
        assertEquals("taylor@example.com", response.email());
        assertEquals("+1 (212) 555-0123", response.phone());
        assertEquals("Main Street", response.address());
        assertTrue(response.active());

        ArgumentCaptor<Customer> savedCustomer = ArgumentCaptor.forClass(Customer.class);
        verify(customerRepository).saveAndFlush(savedCustomer.capture());
        assertEquals("taylor@example.com", savedCustomer.getValue().getNormalizedEmail());
        assertEquals("12125550123", savedCustomer.getValue().getNormalizedPhone());
    }

    @Test
    void createConvertsBlankOptionalFieldsToNull() {
        when(customerRepository.saveAndFlush(any(Customer.class)))
            .thenAnswer(invocation -> invocation.getArgument(0));

        var response = customerService.create(new CustomerCreateRequest(
            "Taylor Morgan", "   ", "  ", "   "
        ));

        assertNull(response.email());
        assertNull(response.phone());
        assertNull(response.address());
        verify(customerRepository, never()).existsByNormalizedEmail(anyString());
        verify(customerRepository, never()).existsByNormalizedPhone(anyString());
    }

    @Test
    void createRejectsEmailAlreadyOwnedByInactiveCustomer() {
        when(customerRepository.existsByNormalizedEmail("taylor@example.com")).thenReturn(true);

        DuplicateResourceException exception = assertThrows(
            DuplicateResourceException.class,
            () -> customerService.create(new CustomerCreateRequest(
                "Taylor Morgan", " Taylor@Example.com ", null, null
            ))
        );

        assertEquals("CUSTOMER_CONTACT_ALREADY_EXISTS", exception.getCode());
        verify(customerRepository).existsByNormalizedEmail("taylor@example.com");
        verify(customerRepository, never()).saveAndFlush(any(Customer.class));
    }

    @Test
    void createRejectsNormalizedPhoneAlreadyOwnedByInactiveCustomer() {
        when(customerRepository.existsByNormalizedPhone("12125550123")).thenReturn(true);

        DuplicateResourceException exception = assertThrows(
            DuplicateResourceException.class,
            () -> customerService.create(new CustomerCreateRequest(
                "Taylor Morgan", null, "+1 (212) 555-0123", null
            ))
        );

        assertEquals("CUSTOMER_CONTACT_ALREADY_EXISTS", exception.getCode());
        verify(customerRepository).existsByNormalizedPhone("12125550123");
        verify(customerRepository, never()).saveAndFlush(any(Customer.class));
    }

    @Test
    void createRejectsInvalidPhone() {
        assertThrows(
            InvalidRequestException.class,
            () -> customerService.create(new CustomerCreateRequest(
                "Taylor Morgan", null, "+1 (212) ABC-0123", null
            ))
        );

        verify(customerRepository, never()).saveAndFlush(any(Customer.class));
    }

    @Test
    void createMapsContactUniqueConstraintRaceToStableConflict() {
        when(customerRepository.saveAndFlush(any(Customer.class))).thenThrow(
            new DataIntegrityViolationException(
                "Contact key conflict",
                new SQLException("Duplicate entry for key 'uk_customers_normalized_email'")
            )
        );

        DuplicateResourceException exception = assertThrows(
            DuplicateResourceException.class,
            () -> customerService.create(new CustomerCreateRequest(
                "Taylor Morgan", "taylor@example.com", null, null
            ))
        );

        assertEquals("CUSTOMER_CONTACT_ALREADY_EXISTS", exception.getCode());
    }

    @Test
    void createPropagatesUnrelatedDatabaseConstraintFailures() {
        DataIntegrityViolationException databaseFailure =
            new DataIntegrityViolationException("Other constraint");
        when(customerRepository.saveAndFlush(any(Customer.class))).thenThrow(databaseFailure);

        DataIntegrityViolationException exception = assertThrows(
            DataIntegrityViolationException.class,
            () -> customerService.create(new CustomerCreateRequest(
                "Taylor Morgan", "taylor@example.com", null, null
            ))
        );

        assertSame(databaseFailure, exception);
    }

    @Test
    void updateNormalizesAndAllowsTheCustomersOwnContacts() {
        Customer customer = customer(7L, true);
        when(customerRepository.findById(7L)).thenReturn(Optional.of(customer));
        when(customerRepository.saveAndFlush(customer)).thenReturn(customer);

        var response = customerService.update(7L, new CustomerUpdateRequest(
            "  Taylor   Morgan ",
            " TAYLOR@EXAMPLE.COM ",
            " +1 (212) 555-0123 ",
            " New address "
        ));

        assertEquals("Taylor Morgan", response.name());
        assertEquals("taylor@example.com", response.email());
        assertEquals("+1 (212) 555-0123", response.phone());
        assertEquals("New address", response.address());
        assertEquals("taylor@example.com", customer.getNormalizedEmail());
        assertEquals("12125550123", customer.getNormalizedPhone());

        verify(customerRepository).existsByNormalizedEmailAndIdNot("taylor@example.com", 7L);
        verify(customerRepository).existsByNormalizedPhoneAndIdNot("12125550123", 7L);
    }

    @Test
    void updateRejectsContactAlreadyOwnedByAnotherCustomer() {
        when(customerRepository.findById(7L)).thenReturn(Optional.of(customer(7L, true)));
        when(customerRepository.existsByNormalizedPhoneAndIdNot("12125550123", 7L))
            .thenReturn(true);

        DuplicateResourceException exception = assertThrows(
            DuplicateResourceException.class,
            () -> customerService.update(7L, new CustomerUpdateRequest(
                "Taylor Morgan", null, "+1 (212) 555-0123", null
            ))
        );

        assertEquals("CUSTOMER_CONTACT_ALREADY_EXISTS", exception.getCode());
        verify(customerRepository, never()).saveAndFlush(any(Customer.class));
    }

    @Test
    void updateRejectsMissingCustomer() {
        when(customerRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(
            ResourceNotFoundException.class,
            () -> customerService.update(99L, new CustomerUpdateRequest(
                "Taylor Morgan", null, null, null
            ))
        );

        verify(customerRepository, never()).saveAndFlush(any(Customer.class));
    }

    @Test
    void deactivateSoftlyAndIsIdempotent() {
        Customer customer = customer(7L, true);
        when(customerRepository.findById(7L)).thenReturn(Optional.of(customer));

        customerService.deactivate(7L);
        customerService.deactivate(7L);

        assertFalse(customer.isActive());
        verify(customerRepository, never()).delete(any(Customer.class));
    }

    @Test
    void deactivateRejectsMissingCustomer() {
        when(customerRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> customerService.deactivate(99L));

        verify(customerRepository, never()).delete(any(Customer.class));
    }

    @Test
    void searchAppliesPaginationSortAndMapsResults() {
        Customer customer = customer(7L, true);
        when(customerRepository.findAll(
            ArgumentMatchers.<Specification<Customer>>any(),
            any(Pageable.class)
        )).thenReturn(new PageImpl<>(
            List.of(customer),
            PageRequest.of(1, 10),
            21
        ));

        var result = customerService.search(new CustomerSearchCriteria(
            " (212) 555 ", true, 1, 10, "createdAt,desc"
        ));

        assertEquals(1, result.page());
        assertEquals(10, result.size());
        assertEquals(21, result.totalElements());
        assertEquals(3, result.totalPages());
        assertEquals(7L, result.content().getFirst().id());

        verify(customerRepository).findAll(
            ArgumentMatchers.<Specification<Customer>>any(),
            eq(PageRequest.of(1, 10, Sort.by(
                Sort.Order.desc("createdAt"),
                Sort.Order.asc("id")
            )))
        );
    }

    @Test
    void searchAppliesExplicitInactiveStatusFilter() {
        when(customerRepository.findAll(
            ArgumentMatchers.<Specification<Customer>>any(),
            any(Pageable.class)
        )).thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 20), 0));

        customerService.search(new CustomerSearchCriteria(null, false, 0, 20, "name"));

        @SuppressWarnings("unchecked")
        ArgumentCaptor<Specification<Customer>> specificationCaptor =
            (ArgumentCaptor<Specification<Customer>>) (ArgumentCaptor<?>)
                ArgumentCaptor.forClass(Specification.class);
        verify(customerRepository).findAll(specificationCaptor.capture(), any(Pageable.class));

        Root<Customer> root = mock(Root.class);
        CriteriaQuery<?> query = mock(CriteriaQuery.class);
        CriteriaBuilder criteriaBuilder = mock(CriteriaBuilder.class);
        Path<Object> activePath = mock(Path.class);
        Predicate basePredicate = mock(Predicate.class);
        Predicate activePredicate = mock(Predicate.class);
        Predicate combinedPredicate = mock(Predicate.class);

        when(criteriaBuilder.conjunction()).thenReturn(basePredicate);
        when(root.get("active")).thenReturn(activePath);
        when(criteriaBuilder.equal(activePath, Boolean.FALSE)).thenReturn(activePredicate);
        when(criteriaBuilder.and(basePredicate, activePredicate)).thenReturn(combinedPredicate);

        assertSame(
            combinedPredicate,
            specificationCaptor.getValue().toPredicate(root, query, criteriaBuilder)
        );
        verify(criteriaBuilder).equal(activePath, Boolean.FALSE);
    }

    @Test
    void searchRejectsInvalidSortAndPagination() {
        assertThrows(InvalidRequestException.class, () -> customerService.search(
            new CustomerSearchCriteria(null, true, 0, 20, "passwordHash")
        ));
        assertThrows(InvalidRequestException.class, () -> customerService.search(
            new CustomerSearchCriteria(null, true, 0, 101, "name")
        ));
        assertThrows(InvalidRequestException.class, () -> customerService.search(
            new CustomerSearchCriteria(null, true, -1, 20, "name")
        ));

        verify(customerRepository, never()).findAll(
            ArgumentMatchers.<Specification<Customer>>any(),
            any(Pageable.class)
        );
    }

    @Test
    void salesHistoryForInactiveCustomerDelegatesToPort() {
        when(customerRepository.findById(7L)).thenReturn(Optional.of(customer(7L, false)));

        PageResponse<CustomerSaleSummaryResponse> expected = new PageResponse<>(
            List.of(new CustomerSaleSummaryResponse(
                31L,
                "INV-31",
                Instant.parse("2026-12-01T10:00:00Z"),
                "RETURNED",
                new BigDecimal("25.00")
            )),
            0,
            20,
            1,
            1
        );
        when(salesHistoryReader.getSalesHistory(7L, 0, 20, "saleDate,desc"))
            .thenReturn(expected);

        var result = customerService.getSalesHistory(7L, 0, 20, "saleDate,desc");

        assertEquals(expected, result);
        verify(customerRepository).findById(7L);
        verify(salesHistoryReader).getSalesHistory(7L, 0, 20, "saleDate,desc");
    }

    @Test
    void salesHistoryReturnsNotImplementedWhenPortIsUnavailable() {
        customerService = new CustomerServiceImpl(
            customerRepository,
            new CustomerMapper(),
            Optional.empty()
        );
        when(customerRepository.findById(7L)).thenReturn(Optional.of(customer(7L, false)));

        assertThrows(
            FeatureNotImplementedException.class,
            () -> customerService.getSalesHistory(7L, 0, 20, "saleDate,desc")
        );
    }

    @Test
    void salesHistoryRejectsMissingCustomerAndDoesNotCallPort() {
        when(customerRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(
            ResourceNotFoundException.class,
            () -> customerService.getSalesHistory(99L, 0, 20, "saleDate,desc")
        );

        verify(salesHistoryReader, never()).getSalesHistory(
            any(Long.class), anyInt(), anyInt(), anyString()
        );
    }

    @Test
    void salesHistoryRejectsInvalidPaginationAndSortWithoutCallingPort() {
        when(customerRepository.findById(7L)).thenReturn(Optional.of(customer(7L, true)));

        assertThrows(
            InvalidRequestException.class,
            () -> customerService.getSalesHistory(7L, -1, 20, "saleDate,desc")
        );
        assertThrows(
            InvalidRequestException.class,
            () -> customerService.getSalesHistory(7L, 0, 20, "passwordHash,asc")
        );

        verify(salesHistoryReader, never()).getSalesHistory(
            eq(7L), anyInt(), anyInt(), anyString()
        );
    }

    private Customer customer(Long id, boolean active) {
        Customer customer = new Customer(
            "Taylor Morgan",
            "taylor@example.com",
            "taylor@example.com",
            "+1 (212) 555-0123",
            "12125550123",
            "Main Street"
        );
        if (!active) {
            customer.deactivate();
        }
        ReflectionTestUtils.setField(customer, "id", id);
        return customer;
    }
}