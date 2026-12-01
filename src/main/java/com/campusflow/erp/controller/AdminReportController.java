package com.campusflow.erp.controller;

import com.campusflow.erp.entity.enums.OperationType;
import com.campusflow.erp.service.AcademicService;
import com.campusflow.erp.service.ActivityLogService;
import com.campusflow.erp.service.AnalyticsService;
import com.campusflow.erp.service.ReportService;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

import java.util.Map;

@Controller
public class AdminReportController {

    private final ReportService reportService;
    private final AnalyticsService analyticsService;
    private final AcademicService academicService;
    private final ActivityLogService activityLogService;

    public AdminReportController(ReportService reportService,
                                 AnalyticsService analyticsService,
                                 AcademicService academicService,
                                 ActivityLogService activityLogService) {
        this.reportService = reportService;
        this.analyticsService = analyticsService;
        this.academicService = academicService;
        this.activityLogService = activityLogService;
    }

    @GetMapping("/admin/reports")
    public String reportsPage(@RequestParam(defaultValue = "students") String type,
                              @RequestParam(required = false) Long departmentId,
                              @RequestParam(required = false) String keyword,
                              Model model) {
        model.addAttribute("pageTitle", "Reports & Analytics");
        model.addAttribute("activeMenu", "reports");
        model.addAttribute("report", reportService.buildReport(type, departmentId, keyword));
        model.addAttribute("departments", academicService.findAllDepartments());
        model.addAttribute("selectedType", type);
        model.addAttribute("departmentId", departmentId);
        model.addAttribute("keyword", keyword);
        return "admin/reports";
    }

    @GetMapping("/admin/reports/export")
    public ResponseEntity<byte[]> exportReport(@RequestParam(defaultValue = "students") String type,
                                               @RequestParam(defaultValue = "xlsx") String format,
                                               @RequestParam(required = false) Long departmentId,
                                               @RequestParam(required = false) String keyword) {
        if ("pdf".equalsIgnoreCase(format)) {
            byte[] pdf = reportService.exportPdf(type, departmentId, keyword);
            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=campusflow-" + type + "-report.pdf")
                    .contentType(MediaType.APPLICATION_PDF)
                    .body(pdf);
        }
        byte[] xlsx = reportService.exportExcel(type, departmentId, keyword);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=campusflow-" + type + "-report.xlsx")
                .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(xlsx);
    }

    @GetMapping("/admin/activity-logs")
    public String activityLogs(@RequestParam(required = false) String module,
                               @RequestParam(required = false) OperationType operationType,
                               @RequestParam(required = false) String keyword,
                               @RequestParam(defaultValue = "0") int page,
                               Model model) {
        model.addAttribute("pageTitle", "System Activity Logs");
        model.addAttribute("activeMenu", "logs");
        model.addAttribute("logsPage", activityLogService.searchLogs(module, operationType, keyword, PageRequest.of(page, 20)));
        model.addAttribute("operationTypes", OperationType.values());
        model.addAttribute("selectedModule", module);
        model.addAttribute("selectedOp", operationType);
        model.addAttribute("keyword", keyword);
        return "admin/activity-logs";
    }

    @GetMapping("/api/admin/analytics")
    @ResponseBody
    public Map<String, Object> adminAnalytics() {
        return analyticsService.getAdminAnalytics();
    }
}
