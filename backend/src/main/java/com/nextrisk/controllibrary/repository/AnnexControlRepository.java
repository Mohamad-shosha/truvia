package com.nextrisk.controllibrary.repository;

import com.nextrisk.controllibrary.entity.AnnexControl;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AnnexControlRepository extends JpaRepository<AnnexControl, Long> {

    List<AnnexControl> findAllByOrderByControlCodeAscIdAsc();

    Optional<AnnexControl> findByControlCodeIgnoreCase(String controlCode);

    boolean existsByControlCodeIgnoreCase(String controlCode);
}
