package com.nextrisk.clevel.repository;

import com.nextrisk.clevel.entity.ServiceExposure;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ServiceExposureRepository extends JpaRepository<ServiceExposure, Long> {

    List<ServiceExposure> findAllByOrderByResidualAleUsdDescIdAsc();

    Optional<ServiceExposure> findByServiceCodeIgnoreCase(String serviceCode);

    boolean existsByServiceCodeIgnoreCase(String serviceCode);
}
