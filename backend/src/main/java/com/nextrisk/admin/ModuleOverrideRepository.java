package com.nextrisk.admin;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ModuleOverrideRepository extends JpaRepository<ModuleOverride, ModuleOverride.Key> {

    List<ModuleOverride> findByIdUserId(Long userId);
}
