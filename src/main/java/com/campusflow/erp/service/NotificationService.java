package com.campusflow.erp.service;

import com.campusflow.erp.entity.Notification;
import com.campusflow.erp.entity.User;
import com.campusflow.erp.entity.enums.NotificationType;
import com.campusflow.erp.entity.enums.Role;
import com.campusflow.erp.exception.ResourceNotFoundException;
import com.campusflow.erp.exception.UnauthorizedActionException;
import com.campusflow.erp.repository.NotificationRepository;
import com.campusflow.erp.repository.UserRepository;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class NotificationService {

    public static final long STUDENT_NOTIFICATION_TTL_HOURS = 48;

    private final NotificationRepository notificationRepository;
    private final UserRepository userRepository;

    public NotificationService(NotificationRepository notificationRepository, UserRepository userRepository) {
        this.notificationRepository = notificationRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public void notifyUser(User recipient, String title, String message, NotificationType type, String linkUrl) {
        if (recipient == null) return;
        Notification notification = new Notification();
        notification.setRecipient(recipient);
        notification.setTitle(title);
        notification.setMessage(message);
        notification.setType(type != null ? type : NotificationType.INFO);
        notification.setLinkUrl(linkUrl);
        notificationRepository.save(notification);
    }

    @Transactional
    public void notifyUsers(List<User> recipients, String title, String message, NotificationType type, String linkUrl) {
        if (recipients == null || recipients.isEmpty()) return;
        for (User recipient : recipients) {
            notifyUser(recipient, title, message, type, linkUrl);
        }
    }

    @Transactional
    public void notifyAdmins(String title, String message, NotificationType type, String linkUrl) {
        List<User> admins = userRepository.findByRoleAndActiveTrue(Role.ROLE_ADMIN);
        notifyUsers(admins, title, message, type, linkUrl);
    }

    @Transactional
    public List<Notification> getRecentNotifications(Long userId) {
        purgeExpiredStudentNotificationsForUser(userId);
        return notificationRepository.findTop8ByRecipientIdOrderByCreatedAtDesc(userId);
    }

    @Transactional
    public Page<Notification> getNotifications(Long userId, Pageable pageable) {
        purgeExpiredStudentNotificationsForUser(userId);
        return notificationRepository.findByRecipientIdOrderByCreatedAtDesc(userId, pageable);
    }

    @Transactional
    public long getUnreadCount(Long userId) {
        purgeExpiredStudentNotificationsForUser(userId);
        return notificationRepository.countByRecipientIdAndReadFalse(userId);
    }

    /**
     * Automatically removes student notifications older than 48 hours on startup and every 15 minutes.
     */
    @Scheduled(fixedDelay = 900_000)
    @EventListener(ApplicationReadyEvent.class)
    @Transactional
    public int purgeExpiredStudentNotifications() {
        return notificationRepository.deleteExpiredByRole(Role.ROLE_STUDENT, studentExpiryCutoff());
    }

    @Transactional
    public int purgeExpiredStudentNotificationsForUser(Long userId) {
        if (userId == null) return 0;
        return notificationRepository.deleteExpiredForUserByRole(userId, Role.ROLE_STUDENT, studentExpiryCutoff());
    }

    private LocalDateTime studentExpiryCutoff() {
        return LocalDateTime.now().minusHours(STUDENT_NOTIFICATION_TTL_HOURS);
    }

    @Transactional
    public void markAsRead(Long notificationId, Long userId) {
        Notification notification = notificationRepository.findById(notificationId)
                .orElseThrow(() -> new ResourceNotFoundException("Notification not found"));
        if (!notification.getRecipient().getId().equals(userId)) {
            throw new UnauthorizedActionException("Cannot modify another user's notification.");
        }
        notification.setRead(true);
        notificationRepository.save(notification);
    }

    @Transactional
    public int markAllAsRead(Long userId) {
        return notificationRepository.markAllAsRead(userId);
    }
}
