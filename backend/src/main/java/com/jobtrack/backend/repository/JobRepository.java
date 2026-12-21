package com.jobtrack.backend.repository;

import com.jobtrack.backend.entity.Job;
import com.jobtrack.backend.entity.JobStatus;
import com.jobtrack.backend.entity.JobType;
import com.jobtrack.backend.entity.WorkMode;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface JobRepository extends JpaRepository<Job, Long> {

    @EntityGraph(attributePaths = "recruiter")
    List<Job> findByRecruiterIdOrderByCreatedAtDesc(Long recruiterId);

    Optional<Job> findByIdAndRecruiterId(Long id, Long recruiterId);

    @EntityGraph(attributePaths = "recruiter")
    List<Job> findByStatusOrderByCreatedAtDesc(JobStatus status);

    Optional<Job> findByIdAndStatus(Long id, JobStatus status);

    @Query("""
            SELECT j FROM Job j
            JOIN FETCH j.recruiter
            WHERE j.recruiter.id = :recruiterId
              AND (:status IS NULL OR j.status = :status)
              AND (
                  :search IS NULL
                  OR LOWER(j.jobTitle) LIKE LOWER(CONCAT('%', :search, '%'))
                  OR LOWER(j.companyName) LIKE LOWER(CONCAT('%', :search, '%'))
                  OR LOWER(COALESCE(j.requiredSkills, '')) LIKE LOWER(CONCAT('%', :search, '%'))
              )
            ORDER BY j.createdAt DESC
            """)
    List<Job> searchRecruiterJobs(
            @Param("recruiterId") Long recruiterId,
            @Param("search") String search,
            @Param("status") JobStatus status
    );

    @Query("""
            SELECT j FROM Job j
            JOIN FETCH j.recruiter
            WHERE j.status = com.jobtrack.backend.entity.JobStatus.PUBLISHED
              AND (:jobType IS NULL OR j.jobType = :jobType)
              AND (:workMode IS NULL OR j.workMode = :workMode)
              AND (
                  :search IS NULL
                  OR LOWER(j.jobTitle) LIKE LOWER(CONCAT('%', :search, '%'))
                  OR LOWER(j.companyName) LIKE LOWER(CONCAT('%', :search, '%'))
                  OR LOWER(COALESCE(j.requiredSkills, '')) LIKE LOWER(CONCAT('%', :search, '%'))
                  OR LOWER(COALESCE(j.location, '')) LIKE LOWER(CONCAT('%', :search, '%'))
              )
            ORDER BY j.createdAt DESC
            """)
    List<Job> searchPublishedJobs(
            @Param("search") String search,
            @Param("jobType") JobType jobType,
            @Param("workMode") WorkMode workMode
    );

    @Query("""
            SELECT j.status, COUNT(j)
            FROM Job j
            WHERE j.recruiter.id = :recruiterId
            GROUP BY j.status
            """)
    List<Object[]> countJobsByStatusForRecruiter(@Param("recruiterId") Long recruiterId);

    @Query("""
            SELECT j.id, j.jobTitle, j.status, COUNT(a.id)
            FROM Job j
            LEFT JOIN JobApplication a ON a.job = j
            WHERE j.recruiter.id = :recruiterId
            GROUP BY j.id, j.jobTitle, j.status, j.createdAt
            ORDER BY COUNT(a.id) DESC, j.createdAt DESC
            """)
    List<Object[]> findJobPostingStatsForRecruiter(@Param("recruiterId") Long recruiterId);
}
