package com.smartstock.backend.sales.repository;

import com.smartstock.backend.sales.entity.BusinessSettings;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

import java.util.List;
import java.util.Optional;

public interface BusinessSettingsRepository extends Repository<BusinessSettings, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from BusinessSettings s order by s.id")
    List<BusinessSettings> findAllForUpdate();

    Optional<BusinessSettings> findFirstByOrderByIdAsc();
}