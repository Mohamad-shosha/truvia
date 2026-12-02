package com.nextrisk.support;

import com.nextrisk.support.SupportEntities.Channel;
import com.nextrisk.support.SupportEntities.Status;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SupportTicketRepository extends JpaRepository<SupportTicket, Long> {

    List<SupportTicket> findByUser_IdOrderByUpdatedAtDescIdDesc(Long userId);

    List<SupportTicket> findAllByOrderByUpdatedAtDescIdDesc();

    List<SupportTicket> findByStatusOrderByUpdatedAtDescIdDesc(Status status);

    Optional<SupportTicket> findFirstByUser_IdAndChannelAndStatusNotOrderByUpdatedAtDesc(Long userId, Channel channel,
            Status status);
}
