package com.nextrisk.asset.repository;

import com.nextrisk.asset.entity.Asset;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AssetRepository extends JpaRepository<Asset, Long> {

    List<Asset> findAllByOrderByIdAsc();

    List<Asset> findByBusinessServiceIdOrderByIdAsc(Long businessServiceId);

    long countByBusinessServiceId(Long businessServiceId);
}
