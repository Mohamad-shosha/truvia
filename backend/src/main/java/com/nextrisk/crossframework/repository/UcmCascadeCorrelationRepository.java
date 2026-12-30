package com.nextrisk.crossframework.repository;

import com.nextrisk.crossframework.entity.UcmCascadeCorrelation;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UcmCascadeCorrelationRepository extends JpaRepository<UcmCascadeCorrelation, Long> {

    List<UcmCascadeCorrelation> findAllByOrderByCreatedAtDescIdDesc();
}
