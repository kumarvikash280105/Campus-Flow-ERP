package com.campusflow.erp.security;

import com.campusflow.erp.entity.Student;
import com.campusflow.erp.entity.Teacher;
import com.campusflow.erp.entity.User;
import com.campusflow.erp.repository.StudentRepository;
import com.campusflow.erp.repository.TeacherRepository;
import com.campusflow.erp.repository.UserRepository;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Service
public class CustomUserDetailsService implements UserDetailsService {

    private final UserRepository userRepository;
    private final StudentRepository studentRepository;
    private final TeacherRepository teacherRepository;

    public CustomUserDetailsService(UserRepository userRepository,
                                    StudentRepository studentRepository,
                                    TeacherRepository teacherRepository) {
        this.userRepository = userRepository;
        this.studentRepository = studentRepository;
        this.teacherRepository = teacherRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String identifier) throws UsernameNotFoundException {
        User user = resolveUserByIdentifier(identifier)
                .orElseThrow(() -> new UsernameNotFoundException("Invalid ID, username, or email: " + identifier));
        return new CustomUserDetails(user);
    }

    @Transactional(readOnly = true)
    public Optional<User> resolveUserByIdentifier(String identifier) {
        String key = identifier == null ? "" : identifier.trim();
        if (key.isEmpty()) {
            return Optional.empty();
        }
        return userRepository.findByUsername(key)
                .or(() -> userRepository.findByUsername(key.toLowerCase()))
                .or(() -> userRepository.findByUsername(key.toUpperCase()))
                .or(() -> userRepository.findByEmail(key.toLowerCase()))
                .or(() -> studentRepository.findByRegistrationNumberIgnoreCase(key).map(Student::getUser))
                .or(() -> studentRepository.findByRollNumberIgnoreCase(key).map(Student::getUser))
                .or(() -> teacherRepository.findByEmployeeIdIgnoreCase(key).map(Teacher::getUser));
    }
}
