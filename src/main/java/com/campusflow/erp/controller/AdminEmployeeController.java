package com.campusflow.erp.controller;

import com.campusflow.erp.entity.enums.RecordStatus;
import com.campusflow.erp.exception.BusinessValidationException;
import com.campusflow.erp.exception.ConflictException;
import com.campusflow.erp.service.AcademicService;
import com.campusflow.erp.service.EmployeeService;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDate;

@Controller
@RequestMapping("/admin/employees")
public class AdminEmployeeController {

    private final EmployeeService employeeService;
    private final AcademicService academicService;

    public AdminEmployeeController(EmployeeService employeeService, AcademicService academicService) {
        this.employeeService = employeeService;
        this.academicService = academicService;
    }

    @GetMapping
    public String listEmployees(@RequestParam(required = false) Long departmentId,
                                @RequestParam(required = false) RecordStatus status,
                                @RequestParam(required = false) String keyword,
                                @RequestParam(defaultValue = "0") int page,
                                Model model) {
        model.addAttribute("pageTitle", "Non-Teaching Employees");
        model.addAttribute("activeMenu", "employees");
        model.addAttribute("employeesPage", employeeService.searchEmployees(
                departmentId, status, keyword, PageRequest.of(page, 12, Sort.by("employeeId").ascending())));
        model.addAttribute("departments", academicService.findAllDepartments());
        model.addAttribute("statuses", RecordStatus.values());
        model.addAttribute("departmentId", departmentId);
        model.addAttribute("status", status);
        model.addAttribute("keyword", keyword);
        return "admin/employees";
    }

    @PostMapping("/save")
    public String saveEmployee(@RequestParam(required = false) Long id,
                               @RequestParam String employeeId,
                               @RequestParam String name,
                               @RequestParam String email,
                               @RequestParam(required = false) String phone,
                               @RequestParam(required = false) Long departmentId,
                               @RequestParam String designation,
                               @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate joiningDate,
                               @RequestParam(defaultValue = "ACTIVE") RecordStatus status,
                               @RequestParam(required = false) String address,
                               RedirectAttributes ra) {
        try {
            employeeService.saveEmployee(id, employeeId, name, email, phone, departmentId, designation, joiningDate, status, address);
            ra.addFlashAttribute("toastSuccess", "Employee saved successfully.");
        } catch (ConflictException | BusinessValidationException ex) {
            ra.addFlashAttribute("toastError", ex.getMessage());
        }
        return "redirect:/admin/employees";
    }

    @PostMapping("/{id}/delete")
    public String deleteEmployee(@PathVariable Long id, RedirectAttributes ra) {
        employeeService.deleteEmployee(id);
        ra.addFlashAttribute("toastSuccess", "Employee record deleted.");
        return "redirect:/admin/employees";
    }
}
