package com.nextrisk.asset.repository;

import com.nextrisk.asset.entity.BusinessService;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BusinessServiceRepository extends JpaRepository<BusinessService, Long> {

    List<BusinessService> findAllByOrderByIdAsc();
}
