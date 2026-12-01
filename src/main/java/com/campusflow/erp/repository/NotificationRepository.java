package com.campusflow.erp.repository;

import com.campusflow.erp.entity.Notification;
import com.campusflow.erp.entity.enums.Role;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface NotificationRepository extends JpaRepository<Notification, Long> {
    List<Notification> findTop8ByRecipientIdOrderByCreatedAtDesc(Long recipientId);
    Page<Notification> findByRecipientIdOrderByCreatedAtDesc(Long recipientId, Pageable pageable);
    long countByRecipientIdAndReadFalse(Long recipientId);

    @Modifying
    @Query("UPDATE Notification n SET n.read = true WHERE n.recipient.id = :userId AND n.read = false")
    int markAllAsRead(@Param("userId") Long userId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("DELETE FROM Notification n WHERE n.recipient.role = :role AND n.createdAt <= :cutoff")
    int deleteExpiredByRole(@Param("role") Role role, @Param("cutoff") LocalDateTime cutoff);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("DELETE FROM Notification n WHERE n.recipient.id = :userId AND n.recipient.role = :role AND n.createdAt <= :cutoff")
    int deleteExpiredForUserByRole(@Param("userId") Long userId, @Param("role") Role role, @Param("cutoff") LocalDateTime cutoff);

    void deleteByRecipientId(Long recipientId);
}
