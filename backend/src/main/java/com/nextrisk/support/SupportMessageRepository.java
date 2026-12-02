package com.nextrisk.support;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SupportMessageRepository extends JpaRepository<SupportMessage, Long> {

    List<SupportMessage> findByTicket_IdOrderByCreatedAtAscIdAsc(Long ticketId);
}
