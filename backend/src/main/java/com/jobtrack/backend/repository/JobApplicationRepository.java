package com.jobtrack.backend.repository;

import com.jobtrack.backend.entity.ApplicationStatus;
import com.jobtrack.backend.entity.JobApplication;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface JobApplicationRepository extends JpaRepository<JobApplication, Long> {

    List<JobApplication> findByStudentIdOrderByAppliedDateDescCreatedAtDesc(Long studentId);

    Optional<JobApplication> findByIdAndStudentId(Long id, Long studentId);

    boolean existsByStudentIdAndJobId(Long studentId, Long jobId);

    boolean existsByJobId(Long jobId);

    @Query("""
            SELECT j FROM JobApplication j
            WHERE j.student.id = :studentId
              AND (:status IS NULL OR j.status = :status)
              AND (
                  :search IS NULL
                  OR LOWER(j.companyName) LIKE LOWER(CONCAT('%', :search, '%'))
                  OR LOWER(j.jobTitle) LIKE LOWER(CONCAT('%', :search, '%'))
              )
            ORDER BY j.appliedDate DESC, j.createdAt DESC
            """)
    List<JobApplication> searchStudentApplications(
            @Param("studentId") Long studentId,
            @Param("search") String search,
            @Param("status") ApplicationStatus status
    );

    @Query("""
            SELECT a FROM JobApplication a
            JOIN FETCH a.student s
            JOIN FETCH a.job jb
            WHERE jb.recruiter.id = :recruiterId
              AND (:jobId IS NULL OR jb.id = :jobId)
              AND (:status IS NULL OR a.status = :status)
              AND (
                  :hasResume IS NULL
                  OR (:hasResume = true AND s.resumeStorageKey IS NOT NULL AND TRIM(s.resumeStorageKey) <> '')
                  OR (:hasResume = false AND (s.resumeStorageKey IS NULL OR TRIM(s.resumeStorageKey) = ''))
              )
              AND (:appliedFrom IS NULL OR a.appliedDate >= :appliedFrom)
              AND (:appliedTo IS NULL OR a.appliedDate <= :appliedTo)
              AND (
                  :search IS NULL
                  OR LOWER(s.fullName) LIKE LOWER(CONCAT('%', :search, '%'))
                  OR LOWER(s.email) LIKE LOWER(CONCAT('%', :search, '%'))
                  OR LOWER(a.jobTitle) LIKE LOWER(CONCAT('%', :search, '%'))
                  OR LOWER(a.companyName) LIKE LOWER(CONCAT('%', :search, '%'))
              )
            ORDER BY a.appliedDate DESC, a.createdAt DESC
            """)
    List<JobApplication> findApplicantsForRecruiter(
            @Param("recruiterId") Long recruiterId,
            @Param("jobId") Long jobId,
            @Param("search") String search,
            @Param("status") ApplicationStatus status,
            @Param("hasResume") Boolean hasResume,
            @Param("appliedFrom") LocalDate appliedFrom,
            @Param("appliedTo") LocalDate appliedTo
    );

    @Query("""
            SELECT a FROM JobApplication a
            JOIN FETCH a.student s
            JOIN FETCH a.job jb
            WHERE a.id = :applicationId
              AND jb.recruiter.id = :recruiterId
            """)
    Optional<JobApplication> findByIdAndJobRecruiterId(
            @Param("applicationId") Long applicationId,
            @Param("recruiterId") Long recruiterId
    );

    @Query("""
            SELECT a.status, COUNT(a)
            FROM JobApplication a
            JOIN a.job jb
            WHERE jb.recruiter.id = :recruiterId
            GROUP BY a.status
            """)
    List<Object[]> countApplicationsByStatusForRecruiter(@Param("recruiterId") Long recruiterId);

    @Query("""
            SELECT a.appliedDate, a.status
            FROM JobApplication a
            JOIN a.job jb
            WHERE jb.recruiter.id = :recruiterId
              AND a.appliedDate >= :startDate
            """)
    List<Object[]> findApplicationTrendRowsForRecruiter(
            @Param("recruiterId") Long recruiterId,
            @Param("startDate") LocalDate startDate
    );
}
