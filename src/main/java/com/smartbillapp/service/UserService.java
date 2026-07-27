package com.smartbillapp.service;

import com.smartbillapp.dto.RegisterRequest;
import com.smartbillapp.dto.UserSummaryDTO;
import com.smartbillapp.exception.ResourceNotFoundException;
import com.smartbillapp.model.User;
import com.smartbillapp.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public UserService(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public UserSummaryDTO registerUser(RegisterRequest request) {
        if (userRepository.existsByEmail(request.getEmail())) {
            throw new IllegalArgumentException("Email is already registered!");
        }

        User user = new User(
                request.getEmail().toLowerCase().trim(),
                passwordEncoder.encode(request.getPassword()),
                request.getFullName().trim()
        );

        User savedUser = userRepository.save(user);
        return new UserSummaryDTO(savedUser.getId(), savedUser.getEmail(), savedUser.getFullName());
    }

    @Transactional(readOnly = true)
    public UserSummaryDTO getUserSummaryByEmail(String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with email: " + email));
        return new UserSummaryDTO(user.getId(), user.getEmail(), user.getFullName());
    }
}