package com.jobtrack.backend.service;

import com.jobtrack.backend.dto.LoginRequest;
import com.jobtrack.backend.dto.RecruiterAuthResponse;
import com.jobtrack.backend.dto.RecruiterRegistrationRequest;
import com.jobtrack.backend.dto.RecruiterResponse;
import com.jobtrack.backend.entity.Recruiter;
import com.jobtrack.backend.exception.DuplicateEmailException;
import com.jobtrack.backend.exception.InvalidCredentialsException;
import com.jobtrack.backend.exception.ResourceNotFoundException;
import com.jobtrack.backend.repository.RecruiterRepository;
import com.jobtrack.backend.security.JwtService;
import java.util.Locale;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RecruiterAuthService {

    private final RecruiterRepository recruiterRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public RecruiterAuthService(
            RecruiterRepository recruiterRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService
    ) {
        this.recruiterRepository = recruiterRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    @Transactional
    public RecruiterResponse register(RecruiterRegistrationRequest request) {
        String normalizedEmail = request.email().trim().toLowerCase(Locale.ROOT);
        if (recruiterRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new DuplicateEmailException(
                    "A recruiter account with email '" + normalizedEmail + "' already exists"
            );
        }

        Recruiter recruiter = new Recruiter();
        recruiter.setFullName(request.fullName().trim());
        recruiter.setEmail(normalizedEmail);
        recruiter.setPassword(passwordEncoder.encode(request.password()));
        recruiter.setCompanyName(request.companyName().trim());
        recruiter.setDesignation(request.designation().trim());

        Recruiter saved = recruiterRepository.save(recruiter);
        return RecruiterResponse.fromEntity(saved);
    }

    @Transactional(readOnly = true)
    public RecruiterAuthResponse login(LoginRequest request) {
        String normalizedEmail = request.email().trim().toLowerCase(Locale.ROOT);
        Recruiter recruiter = recruiterRepository.findByEmailIgnoreCase(normalizedEmail)
                .orElseThrow(() -> new InvalidCredentialsException("Invalid email or password"));

        if (!passwordEncoder.matches(request.password(), recruiter.getPassword())) {
            throw new InvalidCredentialsException("Invalid email or password");
        }

        String token = jwtService.generateRecruiterToken(recruiter);
        return RecruiterAuthResponse.of(
                token,
                jwtService.getExpirationMs(),
                RecruiterResponse.fromEntity(recruiter)
        );
    }

    @Transactional(readOnly = true)
    public RecruiterResponse getCurrentRecruiter(Long recruiterId) {
        Recruiter recruiter = recruiterRepository.findById(recruiterId)
                .orElseThrow(() -> new ResourceNotFoundException("Recruiter account not found"));
        return RecruiterResponse.fromEntity(recruiter);
    }
}
