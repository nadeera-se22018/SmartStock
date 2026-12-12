package com.smartstock.backend.sales.service;

import com.smartstock.backend.auth.entity.User;
import com.smartstock.backend.common.exception.BusinessRuleException;
import com.smartstock.backend.common.exception.InvalidRequestException;
import com.smartstock.backend.common.exception.ResourceNotFoundException;
import com.smartstock.backend.customer.entity.Customer;
import com.smartstock.backend.customer.repository.CustomerRepository;
import com.smartstock.backend.kafka.DomainEventEnvelope;
import com.smartstock.backend.kafka.PostCommitEventPublisher;
import com.smartstock.backend.kafka.SmartStockTopics;
import com.smartstock.backend.kafka.event.SaleCreatedEvent;
import com.smartstock.backend.product.entity.Product;
import com.smartstock.backend.product.repository.ProductRepository;
import com.smartstock.backend.sales.dto.PaymentCreateRequest;
import com.smartstock.backend.sales.dto.PaymentResponse;
import com.smartstock.backend.sales.dto.SaleCreateRequest;
import com.smartstock.backend.sales.dto.SaleItemRequest;
import com.smartstock.backend.sales.dto.SaleResponse;
import com.smartstock.backend.sales.entity.BusinessSettings;
import com.smartstock.backend.sales.entity.Payment;
import com.smartstock.backend.sales.entity.Sale;
import com.smartstock.backend.sales.entity.SaleItem;
import com.smartstock.backend.sales.entity.SaleStatus;
import com.smartstock.backend.sales.mapper.SaleMapper;
import com.smartstock.backend.sales.port.SaleStockLine;
import com.smartstock.backend.sales.port.SalesInventoryPort;
import com.smartstock.backend.sales.repository.PaymentRepository;
import com.smartstock.backend.sales.repository.SaleRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

@Service
public class SaleCommandWorker {
    private static final BigDecimal ZERO = new BigDecimal("0.0000");
    private static final int SCALE = 4;
    private static final int MAX_INTEGER_DIGITS = 15;

    private final SaleRepository saleRepository;
    private final PaymentRepository paymentRepository;
    private final ProductRepository productRepository;
    private final CustomerRepository customerRepository;
    private final InvoiceNumberGenerator invoiceNumberGenerator;
    private final SalePricingCalculator pricingCalculator;
    private final SalesInventoryPort inventoryPort;
    private final SaleMapper saleMapper;
    private final PostCommitEventPublisher eventPublisher;

    public SaleCommandWorker(
        SaleRepository saleRepository,
        PaymentRepository paymentRepository,
        ProductRepository productRepository,
        CustomerRepository customerRepository,
        InvoiceNumberGenerator invoiceNumberGenerator,
        SalePricingCalculator pricingCalculator,
        SalesInventoryPort inventoryPort,
        SaleMapper saleMapper
    ) {
        this(
            saleRepository,
            paymentRepository,
            productRepository,
            customerRepository,
            invoiceNumberGenerator,
            pricingCalculator,
            inventoryPort,
            saleMapper,
            PostCommitEventPublisher.noop()
        );
    }

    @Autowired
    public SaleCommandWorker(
        SaleRepository saleRepository,
        PaymentRepository paymentRepository,
        ProductRepository productRepository,
        CustomerRepository customerRepository,
        InvoiceNumberGenerator invoiceNumberGenerator,
        SalePricingCalculator pricingCalculator,
        SalesInventoryPort inventoryPort,
        SaleMapper saleMapper,
        PostCommitEventPublisher eventPublisher
    ) {
        this.saleRepository = saleRepository;
        this.paymentRepository = paymentRepository;
        this.productRepository = productRepository;
        this.customerRepository = customerRepository;
        this.invoiceNumberGenerator = invoiceNumberGenerator;
        this.pricingCalculator = pricingCalculator;
        this.inventoryPort = inventoryPort;
        this.saleMapper = saleMapper;
        this.eventPublisher = eventPublisher != null ? eventPublisher : PostCommitEventPublisher.noop();
    }

    @Transactional
    public SaleResponse create(SaleCreateRequest request, String idempotencyKey, String requestHash) {
        validateRequest(request);
        User actor = authenticatedUser();
        Customer customer = resolveCustomer(request.customerId());
        Map<Long, Product> products = lockProducts(request.items());
        BusinessSettings settings = invoiceNumberGenerator.lockSettings();
        BigDecimal taxRate = settings.getTaxRate();
        List<PreparedLine> preparedLines = new ArrayList<>();
        BigDecimal subtotal = ZERO;
        BigDecimal discountAmount = ZERO;
        BigDecimal taxAmount = ZERO;
        BigDecimal totalAmount = ZERO;

        for (SaleItemRequest item : request.items()) {
            BigDecimal discountRate = item.discountRate() == null ? ZERO : item.discountRate();
            if (discountRate.signum() > 0 && !canApplyDiscount(actor)) {
                throw new AccessDeniedException("Only managers and administrators may apply a discount.");
            }
            Product product = products.get(item.productId());
            SaleLineAmounts amounts = pricingCalculator.calculate(
                item.quantity(), product.getSellingPrice(), discountRate, taxRate
            );
            preparedLines.add(new PreparedLine(product, item.quantity(), discountRate, amounts));
            subtotal = checkedAdd(subtotal, amounts.subtotal());
            discountAmount = checkedAdd(discountAmount, amounts.discountAmount());
            taxAmount = checkedAdd(taxAmount, amounts.taxAmount());
            totalAmount = checkedAdd(totalAmount, amounts.total());
        }

        List<PaymentCreateRequest> initialPayments = request.payments() == null ? List.of() : request.payments();
        BigDecimal amountPaid = validateInitialPayments(initialPayments, totalAmount);
        String customerName = customer == null ? null : customer.getName();
        Sale sale = new Sale(
            customer,
            actor,
            invoiceNumberGenerator.allocate(settings),
            idempotencyKey,
            requestHash,
            subtotal,
            discountAmount,
            taxAmount,
            totalAmount,
            settings.getCurrencyCode(),
            settings.getBusinessName(),
            settings.getAddress(),
            settings.getPhone(),
            settings.getEmail(),
            customerName,
            customer == null ? null : customer.getEmail(),
            customer == null ? null : customer.getAddress(),
            normalizeOptional(request.notes())
        );
        for (PreparedLine line : preparedLines) {
            SaleLineAmounts amounts = line.amounts();
            sale.addItem(new SaleItem(
                line.product(), line.quantity(), line.product().getSellingPrice(), line.product().getCostPrice(),
                line.discountRate(), taxRate, amounts.subtotal(), amounts.discountAmount(), amounts.taxAmount(),
                amounts.total()
            ));
        }
        sale.recordAmountPaid(amountPaid);
        saleRepository.saveAndFlush(sale);

        List<SaleStockLine> stockLines = preparedLines.stream()
            .map(line -> new SaleStockLine(line.product().getId(), line.quantity()))
            .toList();
        inventoryPort.deductForSale(sale.getId(), actor.getId(), stockLines);

        for (PaymentCreateRequest paymentRequest : initialPayments) {
            sale.addPayment(new Payment(
                actor,
                paymentRequest.paymentMethod(),
                paymentRequest.amount(),
                normalizeOptional(paymentRequest.referenceNumber()),
                null,
                null
            ));
        }
        saleRepository.saveAndFlush(sale);
        String aggregateId = String.valueOf(sale.getId());
        eventPublisher.publish(
            SmartStockTopics.SALES_CREATED,
            aggregateId,
            DomainEventEnvelope.of(
                "SALE_CREATED",
                SmartStockTopics.SALES_CREATED,
                "SALE",
                aggregateId,
                new SaleCreatedEvent(
                    sale.getId(),
                    sale.getInvoiceNumber(),
                    customer == null ? null : customer.getId(),
                    actor.getId(),
                    sale.getTotalAmount(),
                    sale.getAmountPaid(),
                    sale.getPaymentStatus().name(),
                    sale.getCurrencyCode(),
                    preparedLines.size(),
                    sale.getSaleDate() == null ? Instant.now() : sale.getSaleDate()
                )
            )
        );
        return saleMapper.toResponse(sale);
    }

    @Transactional
    public PaymentResponse recordPayment(
        Long saleId,
        PaymentCreateRequest request,
        String idempotencyKey,
        String requestHash
    ) {
        if (saleId == null || saleId <= 0 || request == null || request.paymentMethod() == null) {
            throw new InvalidRequestException("A valid sale and payment are required.");
        }
        validateAmount(request.amount());
        if (request.referenceNumber() != null && request.referenceNumber().length() > 100) {
            throw new InvalidRequestException("Payment reference must not exceed 100 characters.");
        }
        User actor = authenticatedUser();
        Sale sale = saleRepository.findLockedById(saleId).orElseThrow(() ->
            new ResourceNotFoundException("RESOURCE_NOT_FOUND", "Sale with id '" + saleId + "' was not found."));
        if (sale.getStatus() == SaleStatus.CANCELLED) {
            throw new BusinessRuleException("SALE_NOT_PAYABLE", "Cancelled sales cannot receive payments.");
        }
        BigDecimal due = sale.getAmountDue();
        if (request.amount().compareTo(due) > 0) {
            throw new BusinessRuleException("PAYMENT_EXCEEDS_AMOUNT_DUE", "Payment cannot exceed the amount due.");
        }
        Payment payment = paymentRepository.save(new Payment(
            actor,
            request.paymentMethod(),
            request.amount(),
            normalizeOptional(request.referenceNumber()),
            idempotencyKey,
            requestHash
        ));
        sale.addPayment(payment);
        sale.recordAmountPaid(sale.getAmountPaid().add(request.amount()));
        saleRepository.saveAndFlush(sale);
        return saleMapper.toPaymentResponse(payment);
    }

    private Customer resolveCustomer(Long customerId) {
        if (customerId == null) {
            return null;
        }
        Customer customer = customerRepository.findByIdForUpdate(customerId).orElseThrow(() ->
            new ResourceNotFoundException("RESOURCE_NOT_FOUND", "Customer with id '" + customerId + "' was not found."));
        if (!customer.isActive()) {
            throw new BusinessRuleException("SALE_CUSTOMER_INACTIVE", "Inactive customers cannot be attached to a new sale.");
        }
        return customer;
    }

    private Map<Long, Product> lockProducts(List<SaleItemRequest> items) {
        Map<Long, Product> products = new TreeMap<>();
        for (SaleItemRequest item : items.stream().sorted(java.util.Comparator.comparing(SaleItemRequest::productId)).toList()) {
            Product product = productRepository.findByIdForUpdate(item.productId()).orElseThrow(() ->
                new ResourceNotFoundException("PRODUCT_NOT_FOUND", "Product with id '" + item.productId() + "' was not found."));
            if (!product.isActive()) {
                throw new BusinessRuleException("SALE_PRODUCT_INACTIVE", "Inactive products cannot be sold.");
            }
            products.put(product.getId(), product);
        }
        return products;
    }

    private BigDecimal validateInitialPayments(List<PaymentCreateRequest> payments, BigDecimal totalAmount) {
        BigDecimal amountPaid = ZERO;
        for (PaymentCreateRequest payment : payments) {
            if (payment == null || payment.paymentMethod() == null) {
                throw new InvalidRequestException("Each payment requires a payment method and amount.");
            }
            validateAmount(payment.amount());
            if (payment.referenceNumber() != null && payment.referenceNumber().length() > 100) {
                throw new InvalidRequestException("Payment reference must not exceed 100 characters.");
            }
            amountPaid = checkedAdd(amountPaid, payment.amount());
        }
        if (amountPaid.compareTo(totalAmount) > 0) {
            throw new BusinessRuleException("PAYMENT_EXCEEDS_AMOUNT_DUE", "Initial payments cannot exceed the sale total.");
        }
        return amountPaid;
    }

    private void validateRequest(SaleCreateRequest request) {
        if (request == null || request.items() == null || request.items().isEmpty() || request.items().size() > 100) {
            throw new InvalidRequestException("A sale must contain between 1 and 100 product lines.");
        }
        if (request.customerId() != null && request.customerId() <= 0) {
            throw new InvalidRequestException("Customer id must be positive.");
        }
        if (request.notes() != null && request.notes().length() > 2000) {
            throw new InvalidRequestException("Sale notes must not exceed 2000 characters.");
        }
        HashSet<Long> productIds = new HashSet<>();
        for (SaleItemRequest item : request.items()) {
            if (item == null || item.productId() == null || item.productId() <= 0) {
                throw new InvalidRequestException("Each sale line requires a positive product id.");
            }
            if (!productIds.add(item.productId())) {
                throw new InvalidRequestException("A product may appear only once in a sale.");
            }
            pricingCalculator.calculate(item.quantity(), BigDecimal.ZERO, item.discountRate() == null ? ZERO : item.discountRate(), ZERO);
        }
        if (request.payments() != null && request.payments().size() > 20) {
            throw new InvalidRequestException("A sale may include no more than 20 initial payments.");
        }
    }

    private void validateAmount(BigDecimal amount) {
        if (amount == null || amount.signum() <= 0 || amount.scale() > SCALE
            || amount.precision() - amount.scale() > MAX_INTEGER_DIGITS) {
            throw new InvalidRequestException("Payment amount must be positive and within DECIMAL(19,4) limits.");
        }
    }

    private BigDecimal checkedAdd(BigDecimal total, BigDecimal value) {
        BigDecimal sum = total.add(value).setScale(SCALE);
        if (sum.precision() - sum.scale() > MAX_INTEGER_DIGITS) {
            throw new InvalidRequestException("Sale total exceeds DECIMAL(19,4) limits.");
        }
        return sum;
    }

    private boolean canApplyDiscount(User actor) {
        return actor.getAuthorities().stream().map(GrantedAuthority::getAuthority)
            .anyMatch(role -> role.equals("ROLE_ADMIN") || role.equals("ROLE_MANAGER"));
    }

    private User authenticatedUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()
            || !(authentication.getPrincipal() instanceof User user) || user.getId() == null || !user.isActive()) {
            throw new BusinessRuleException("SALE_AUTHENTICATED_USER_REQUIRED", "An active authenticated user is required.");
        }
        return user;
    }

    private String normalizeOptional(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private record PreparedLine(Product product, BigDecimal quantity, BigDecimal discountRate, SaleLineAmounts amounts) {
    }
}