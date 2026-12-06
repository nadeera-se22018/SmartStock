package com.smartstock.backend.sales.service;

import com.smartstock.backend.sales.entity.BusinessSettings;
import com.smartstock.backend.sales.repository.BusinessSettingsRepository;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class InvoiceNumberGenerator {
    private final BusinessSettingsRepository settingsRepository;

    public InvoiceNumberGenerator(BusinessSettingsRepository settingsRepository) {
        this.settingsRepository = settingsRepository;
    }

    public BusinessSettings lockSettings() {
        List<BusinessSettings> settings = settingsRepository.findAllForUpdate();
        if (settings.size() != 1) {
            throw new IllegalStateException("Exactly one business settings row is required for sale processing.");
        }
        return settings.getFirst();
    }

    public String allocate(BusinessSettings settings) {
        if (settings.getNextInvoiceNumber() == null || settings.getNextInvoiceNumber() <= 0) {
            throw new IllegalStateException("The next invoice number must be positive.");
        }
        return settings.allocateInvoiceNumber();
    }
}