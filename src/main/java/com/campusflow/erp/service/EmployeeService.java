package com.campusflow.erp.service;

import com.campusflow.erp.entity.Department;
import com.campusflow.erp.entity.Employee;
import com.campusflow.erp.entity.enums.OperationType;
import com.campusflow.erp.entity.enums.RecordStatus;
import com.campusflow.erp.exception.ConflictException;
import com.campusflow.erp.exception.ResourceNotFoundException;
import com.campusflow.erp.repository.DepartmentRepository;
import com.campusflow.erp.repository.EmployeeRepository;
import com.campusflow.erp.util.PhoneValidationUtils;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

@Service
public class EmployeeService {

    private final EmployeeRepository employeeRepository;
    private final DepartmentRepository departmentRepository;
    private final ActivityLogService activityLogService;

    public EmployeeService(EmployeeRepository employeeRepository,
                           DepartmentRepository departmentRepository,
                           ActivityLogService activityLogService) {
        this.employeeRepository = employeeRepository;
        this.departmentRepository = departmentRepository;
        this.activityLogService = activityLogService;
    }

    @Transactional(readOnly = true)
    public Page<Employee> searchEmployees(Long deptId, RecordStatus status, String keyword, Pageable pageable) {
        String kw = (keyword == null || keyword.isBlank()) ? null : keyword.trim();
        return employeeRepository.searchEmployees(deptId, status, kw, pageable);
    }

    @Transactional(readOnly = true)
    public Employee getEmployee(Long id) {
        return employeeRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Employee not found"));
    }

    @Transactional
    public Employee saveEmployee(Long id, String employeeId, String name, String email, String phone,
                                 Long departmentId, String designation, LocalDate joiningDate,
                                 RecordStatus status, String address) {
        String cleanEmpId = employeeId.trim().toUpperCase();
        String cleanEmail = email.trim().toLowerCase();

        if (id == null) {
            if (employeeRepository.existsByEmployeeIdIgnoreCase(cleanEmpId)) {
                throw new ConflictException("Employee ID already exists: " + cleanEmpId);
            }
            if (employeeRepository.existsByEmailIgnoreCase(cleanEmail)) {
                throw new ConflictException("Employee email already exists: " + cleanEmail);
            }
        }

        Employee emp = (id != null) ? getEmployee(id) : new Employee();
        emp.setEmployeeId(cleanEmpId);
        emp.setName(name.trim());
        emp.setEmail(cleanEmail);
        emp.setPhone(PhoneValidationUtils.validateOptionalIndianPhone(phone, "Phone number"));
        if (departmentId != null) {
            Department dept = departmentRepository.findById(departmentId)
                    .orElseThrow(() -> new ResourceNotFoundException("Department not found"));
            emp.setDepartment(dept);
        } else {
            emp.setDepartment(null);
        }
        emp.setDesignation(designation.trim());
        emp.setJoiningDate(joiningDate);
        emp.setStatus(status != null ? status : RecordStatus.ACTIVE);
        emp.setAddress(address);

        Employee saved = employeeRepository.save(emp);
        activityLogService.log((id == null ? "Created" : "Updated") + " employee",
                "Employee", id == null ? OperationType.CREATE : OperationType.UPDATE,
                saved.getEmployeeId() + " - " + saved.getName(), null);
        return saved;
    }

    @Transactional
    public void deleteEmployee(Long id) {
        Employee emp = getEmployee(id);
        employeeRepository.delete(emp);
        activityLogService.log("Deleted employee", "Employee", OperationType.DELETE, emp.getEmployeeId(), null);
    }
}
