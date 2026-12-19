package com.jobtrack.backend.repository;

import com.jobtrack.backend.entity.Interview;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface InterviewRepository extends JpaRepository<Interview, Long> {

    @Query("""
            SELECT i FROM Interview i
            JOIN FETCH i.application a
            JOIN FETCH i.student s
            JOIN FETCH i.recruiter r
            WHERE r.id = :recruiterId
            ORDER BY i.interviewDate ASC, i.interviewTime ASC
            """)
    List<Interview> findByRecruiterId(@Param("recruiterId") Long recruiterId);

    @Query("""
            SELECT i FROM Interview i
            JOIN FETCH i.application a
            JOIN FETCH i.student s
            JOIN FETCH i.recruiter r
            WHERE i.id = :interviewId
              AND r.id = :recruiterId
            """)
    Optional<Interview> findByIdAndRecruiterId(
            @Param("interviewId") Long interviewId,
            @Param("recruiterId") Long recruiterId
    );

    @Query("""
            SELECT i FROM Interview i
            JOIN FETCH i.application a
            JOIN FETCH i.student s
            JOIN FETCH i.recruiter r
            WHERE s.id = :studentId
            ORDER BY i.interviewDate ASC, i.interviewTime ASC
            """)
    List<Interview> findByStudentId(@Param("studentId") Long studentId);

    @Query("""
            SELECT i.status, COUNT(i)
            FROM Interview i
            WHERE i.recruiter.id = :recruiterId
            GROUP BY i.status
            """)
    List<Object[]> countInterviewsByStatusForRecruiter(@Param("recruiterId") Long recruiterId);

    boolean existsByApplicationId(Long applicationId);
}
