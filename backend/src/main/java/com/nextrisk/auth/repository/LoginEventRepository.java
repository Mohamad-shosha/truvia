package com.nextrisk.auth.repository;

import com.nextrisk.auth.entity.LoginEvent;
import java.time.Instant;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface LoginEventRepository extends JpaRepository<LoginEvent, Long> {

    /** Most recent sign-ins of one user, newest first. */
    @Query("select e.createdAt from LoginEvent e where e.user.id = :userId order by e.createdAt desc")
    List<Instant> findRecentLoginTimes(@Param("userId") Long userId, Pageable page);

    /** Marks a session as active now (called on every token refresh). */
    @Modifying
    @Query("update LoginEvent e set e.lastActiveAt = :now where e.familyId = :familyId")
    int touch(@Param("familyId") String familyId, @Param("now") Instant now);

    /** Sign-ins of one user since a point in time, oldest first (session spans for working hours). */
    @Query("select e from LoginEvent e where e.user.id = :userId and "
            + "(e.createdAt >= :from or e.lastActiveAt >= :from) order by e.createdAt asc")
    List<com.nextrisk.auth.entity.LoginEvent> findSessionsSince(@Param("userId") Long userId, @Param("from") Instant from);

    java.util.Optional<com.nextrisk.auth.entity.LoginEvent> findFirstByFamilyId(String familyId);

    /** [userId, latest activity] for all users. */
    @Query("select e.user.id, max(coalesce(e.lastActiveAt, e.createdAt)) from LoginEvent e group by e.user.id")
    List<Object[]> lastActivityPerUser();

    /** Sign-in timestamps since a point in time (bucketed per day by the caller). */
    @Query("select e.createdAt from LoginEvent e where e.createdAt >= :from")
    List<Instant> findLoginTimesSince(@Param("from") Instant from);
}
