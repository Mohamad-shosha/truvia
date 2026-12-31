package com.nextrisk.vendor.repository;

import com.nextrisk.vendor.entity.ThirdPartyVendor;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ThirdPartyVendorRepository extends JpaRepository<ThirdPartyVendor, Long> {
    Optional<ThirdPartyVendor> findByVendorCode(String vendorCode);
    List<ThirdPartyVendor> findAllByOrderByVendorCodeAsc();
}
