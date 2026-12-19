-- JobTrack Safe Migration Guide: Associate Legacy job_applications with Students
-- ================================================================================
-- Hibernate (ddl-auto=update) adds the nullable `student_id` column and foreign key
-- automatically WITHOUT deleting or failing on any existing job_applications rows.
--
-- Follow these steps to safely assign legacy rows created before JWT auth:

-- 1. Back up the table first (run from shell, not inside SQL client):
--    mysqldump -u root -p jobtrack_db job_applications > job_applications_backup.sql

-- 2. Inspect existing students to find the rightful owner ID:
SELECT id, full_name, email, created_at FROM students ORDER BY id;

-- 3. Inspect legacy applications that do not yet belong to any student:
SELECT id, company_name, job_title, applied_date, student_id
FROM job_applications
WHERE student_id IS NULL
ORDER BY id;

-- 4. Assign legacy applications to the intended student (replace <STUDENT_ID>):
-- UPDATE job_applications
-- SET student_id = <STUDENT_ID>
-- WHERE student_id IS NULL;

-- 5. Verify no orphaned rows remain (expected count = 0):
SELECT COUNT(*) AS unassigned_count FROM job_applications WHERE student_id IS NULL;

-- 6. Optional hardening AFTER unassigned_count = 0:
--    Enforce NOT NULL at the database level.
-- ALTER TABLE job_applications
-- MODIFY COLUMN student_id BIGINT NOT NULL;
