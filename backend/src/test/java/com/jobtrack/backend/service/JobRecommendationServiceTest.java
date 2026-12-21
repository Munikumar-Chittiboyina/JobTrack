package com.jobtrack.backend.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

import com.jobtrack.backend.dto.RecommendedJobResponse;
import com.jobtrack.backend.entity.Job;
import com.jobtrack.backend.entity.JobStatus;
import com.jobtrack.backend.entity.JobType;
import com.jobtrack.backend.entity.Recruiter;
import com.jobtrack.backend.entity.Student;
import com.jobtrack.backend.entity.WorkMode;
import com.jobtrack.backend.repository.JobRepository;
import com.jobtrack.backend.repository.StudentRepository;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class JobRecommendationServiceTest {

    @Mock
    private StudentRepository studentRepository;

    @Mock
    private JobRepository jobRepository;

    @InjectMocks
    private JobRecommendationService recommendationService;

    private Job job(Long id, String title, String location, WorkMode mode, String skills, String description) {
        Recruiter recruiter = new Recruiter();
        recruiter.setId(9L);
        recruiter.setFullName("Priya Nair");
        Job j = new Job();
        j.setId(id);
        j.setRecruiter(recruiter);
        j.setJobTitle(title);
        j.setCompanyName("Acme " + id);
        j.setLocation(location);
        j.setWorkMode(mode);
        j.setJobType(JobType.FULL_TIME);
        j.setJobDescription(description);
        j.setRequiredSkills(skills);
        j.setStatus(JobStatus.PUBLISHED);
        j.setCreatedAt(LocalDateTime.of(2026, 12, 20, 10, id.intValue()));
        return j;
    }

    @Test
    void getRecommendedJobs_whenStudentProfileHasNoPreferences_returnsEmptyList() {
        Student student = new Student();
        student.setId(1L);
        when(studentRepository.findById(1L)).thenReturn(Optional.of(student));

        List<RecommendedJobResponse> result = recommendationService.getRecommendedJobs(1L);

        assertTrue(result.isEmpty());
    }

    @Test
    void getRecommendedJobs_returnsDifferentPersonalizedResultsPerStudent() {
        Student backendStudent = new Student();
        backendStudent.setId(1L);
        backendStudent.setSkills("Java, Spring Boot, MySQL");
        backendStudent.setTargetRole("Backend Developer");
        backendStudent.setPreferredLocation("Hyderabad");

        Student dataStudent = new Student();
        dataStudent.setId(2L);
        dataStudent.setSkills("Python, SQL, Tableau");
        dataStudent.setTargetRole("Data Analyst");
        dataStudent.setPreferredLocation("Remote");

        Job javaJob = job(1L, "Java Backend Developer", "Hyderabad, India", WorkMode.HYBRID,
                "Java, Spring Boot, MySQL", "Build Spring Boot APIs.");
        Job dataJob = job(2L, "Data Analyst", "Remote", WorkMode.REMOTE,
                "Python, SQL, Tableau", "Analyze business metrics.");
        Job salesJob = job(3L, "Enterprise Account Executive", "Mumbai", WorkMode.ON_SITE,
                "Salesforce, Negotiation", "Close B2B deals.");

        when(studentRepository.findById(1L)).thenReturn(Optional.of(backendStudent));
        when(studentRepository.findById(2L)).thenReturn(Optional.of(dataStudent));
        when(jobRepository.findByStatusOrderByCreatedAtDesc(JobStatus.PUBLISHED))
                .thenReturn(List.of(javaJob, dataJob, salesJob));

        List<RecommendedJobResponse> backendRecs = recommendationService.getRecommendedJobs(1L);
        List<RecommendedJobResponse> dataRecs = recommendationService.getRecommendedJobs(2L);

        assertEquals(1, backendRecs.size());
        assertEquals(1L, backendRecs.get(0).job().id());
        assertEquals(100, backendRecs.get(0).matchScore());
        assertTrue(backendRecs.get(0).roleMatch());
        assertTrue(backendRecs.get(0).locationMatch());

        assertEquals(1, dataRecs.size());
        assertEquals(2L, dataRecs.get(0).job().id());
        assertEquals(100, dataRecs.get(0).matchScore());
        assertTrue(dataRecs.get(0).roleMatch());
        assertTrue(dataRecs.get(0).locationMatch());
    }

    @Test
    void getRecommendedJobs_whenJobOmitsRequiredSkills_usesFallbackDescriptionMatching() {
        Student student = new Student();
        student.setId(3L);
        student.setSkills("React.js, TypeScript");
        student.setTargetRole("Frontend Engineer");

        Job jobNoSkills = job(10L, "Frontend Engineer", "Bengaluru", WorkMode.HYBRID,
                null, "Build modern web apps using React and TypeScript.");

        when(studentRepository.findById(3L)).thenReturn(Optional.of(student));
        when(jobRepository.findByStatusOrderByCreatedAtDesc(JobStatus.PUBLISHED))
                .thenReturn(List.of(jobNoSkills));

        List<RecommendedJobResponse> recs = recommendationService.getRecommendedJobs(3L);

        assertEquals(1, recs.size());
        assertEquals(List.of("React.js", "TypeScript"), recs.get(0).matchedSkills());
        assertTrue(recs.get(0).roleMatch());
        assertTrue(recs.get(0).matchScore() > 0);
    }
}
