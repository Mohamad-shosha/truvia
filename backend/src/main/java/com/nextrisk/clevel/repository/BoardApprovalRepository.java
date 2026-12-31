package com.nextrisk.clevel.repository;

import com.nextrisk.clevel.entity.BoardApproval;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BoardApprovalRepository extends JpaRepository<BoardApproval, Long> {

    List<BoardApproval> findAllByOrderByCreatedAtDescIdDesc();

    boolean existsByDecisionCodeIgnoreCase(String decisionCode);
}
