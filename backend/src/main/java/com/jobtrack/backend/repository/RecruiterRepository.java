package com.jobtrack.backend.repository;

import com.jobtrack.backend.entity.Recruiter;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface RecruiterRepository extends JpaRepository<Recruiter, Long> {

    boolean existsByEmailIgnoreCase(String email);

    Optional<Recruiter> findByEmailIgnoreCase(String email);
}
