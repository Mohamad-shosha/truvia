package com.nextrisk.clevel.repository;

import com.nextrisk.clevel.entity.RegulatoryPosture;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RegulatoryPostureRepository extends JpaRepository<RegulatoryPosture, Long> {

    List<RegulatoryPosture> findAllByOrderByIdAsc();
}
