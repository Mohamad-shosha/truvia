package com.nextrisk.support;

import com.nextrisk.support.SupportDtos.AttachmentView;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SupportAttachmentRepository extends JpaRepository<SupportAttachment, Long> {

    /** Metadata only: never loads the file bytes when listing. */
    @Query("select new com.nextrisk.support.SupportDtos$AttachmentView(a.id, a.filename, a.contentType, a.sizeBytes) "
            + "from SupportAttachment a where a.ticket.id = :ticketId order by a.id")
    List<AttachmentView> findViewsByTicket(@Param("ticketId") Long ticketId);
}
