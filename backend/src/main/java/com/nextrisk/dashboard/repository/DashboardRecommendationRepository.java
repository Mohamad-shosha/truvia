package com.nextrisk.dashboard.repository;

import com.nextrisk.dashboard.entity.DashboardRecommendation;
import com.nextrisk.dashboard.entity.DashboardRecommendation.Status;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DashboardRecommendationRepository extends JpaRepository<DashboardRecommendation, Long> {

    List<DashboardRecommendation> findByStatusOrderByCreatedAtDescIdDesc(Status status);

    List<DashboardRecommendation> findAllByOrderByCreatedAtDescIdDesc();
}
