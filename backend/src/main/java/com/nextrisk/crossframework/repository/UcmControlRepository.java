package com.nextrisk.crossframework.repository;

import com.nextrisk.crossframework.entity.UcmControl;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UcmControlRepository extends JpaRepository<UcmControl, Long> {

    List<UcmControl> findAllByOrderByIdAsc();
}
