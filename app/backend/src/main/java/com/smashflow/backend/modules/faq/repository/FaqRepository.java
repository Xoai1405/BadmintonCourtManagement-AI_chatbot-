package com.smashflow.backend.modules.faq.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import com.smashflow.backend.modules.faq.model.Faq;
import com.smashflow.backend.modules.faq.model.enums.FaqStatus;

public interface FaqRepository extends
        JpaRepository<Faq, Long>,
        JpaSpecificationExecutor<Faq> {

    List<Faq> findByStatusOrderByUpdatedAtDesc(FaqStatus status);

    long countByStatus(FaqStatus status);
}