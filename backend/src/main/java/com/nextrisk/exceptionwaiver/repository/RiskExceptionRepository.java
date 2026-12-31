package com.nextrisk.exceptionwaiver.repository;

import com.nextrisk.exceptionwaiver.entity.RiskException;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RiskExceptionRepository extends JpaRepository<RiskException, Long> {
    Optional<RiskException> findByExceptionCode(String exceptionCode);
    List<RiskException> findAllByOrderByExceptionCodeAsc();
}
