package com.nextrisk.asset.repository;

import com.nextrisk.asset.entity.ServiceAssetDependency;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ServiceAssetDependencyRepository extends JpaRepository<ServiceAssetDependency, Long> {

    List<ServiceAssetDependency> findAllByOrderByIdAsc();

    List<ServiceAssetDependency> findByBusinessServiceIdOrderByIdAsc(Long businessServiceId);

    List<ServiceAssetDependency> findByAssetIdOrderByIdAsc(Long assetId);

    boolean existsByBusinessServiceIdAndAssetId(Long businessServiceId, Long assetId);
}
