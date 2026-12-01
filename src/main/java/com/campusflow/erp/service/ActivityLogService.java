package com.campusflow.erp.service;

import com.campusflow.erp.entity.ActivityLog;
import com.campusflow.erp.entity.enums.OperationType;
import com.campusflow.erp.repository.ActivityLogRepository;
import com.campusflow.erp.security.CustomUserDetails;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class ActivityLogService {

    private final ActivityLogRepository activityLogRepository;

    public ActivityLogService(ActivityLogRepository activityLogRepository) {
        this.activityLogRepository = activityLogRepository;
    }

    @Transactional
    public void log(String action, String module, OperationType operationType, String relevantRecord, String details) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        Long userId = null;
        String username = "system";
        String role = "SYSTEM";

        if (auth != null && auth.getPrincipal() instanceof CustomUserDetails detailsUser) {
            userId = detailsUser.getId();
            username = detailsUser.getUsername();
            role = detailsUser.getRole().name();
        }
        logForUser(userId, username, role, action, module, operationType, relevantRecord, details);
    }

    @Transactional
    public void logForUser(Long userId, String username, String userRole,
                           String action, String module, OperationType operationType,
                           String relevantRecord, String details) {
        ActivityLog log = new ActivityLog();
        log.setUserId(userId);
        log.setUsername(username);
        log.setUserRole(userRole);
        log.setAction(action);
        log.setModule(module);
        log.setOperationType(operationType);
        log.setRelevantRecord(relevantRecord);
        log.setDetails(details);
        activityLogRepository.save(log);
    }

    @Transactional(readOnly = true)
    public List<ActivityLog> getRecentLogs() {
        return activityLogRepository.findTop10ByOrderByCreatedAtDesc();
    }

    @Transactional(readOnly = true)
    public Page<ActivityLog> searchLogs(String module, OperationType op, String keyword, Pageable pageable) {
        String cleanModule = (module == null || module.isBlank()) ? null : module.trim();
        String cleanKeyword = (keyword == null || keyword.isBlank()) ? null : keyword.trim();
        return activityLogRepository.searchLogs(cleanModule, op, cleanKeyword, pageable);
    }
}
