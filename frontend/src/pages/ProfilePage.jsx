import { useEffect, useRef, useState } from 'react';
import {
  deleteStudentResume,
  downloadPdfBlob,
  fetchStudentResumeBlob,
  uploadStudentResume,
} from '../api/resumeApi.js';
import { ResumePreviewModal } from '../components/ResumePreviewModal.jsx';
import { formatDateTime } from '../constants/applicationOptions.js';

const MAX_RESUME_BYTES = 5 * 1024 * 1024;

export function ProfilePage({
  profile,
  onUpdateProfile,
  onResumeUpdated,
  onNotify,
}) {
  const [form, setForm] = useState(profile);
  const [resumeBusy, setResumeBusy] = useState(false);
  const [resumeError, setResumeError] = useState('');
  const [resumeSuccess, setResumeSuccess] = useState('');
  const [previewBlob, setPreviewBlob] = useState(null);
  const fileInputRef = useRef(null);

  useEffect(() => {
    setForm((prev) => ({
      ...prev,
      fullName: profile.fullName,
      email: profile.email,
    }));
  }, [profile.fullName, profile.email]);

  const initials = form.fullName
    .split(' ')
    .filter(Boolean)
    .slice(0, 2)
    .map((part) => part[0].toUpperCase())
    .join('');

  const handleSubmit = (event) => {
    event.preventDefault();
    onUpdateProfile({
      ...form,
      fullName: form.fullName.trim() || profile.fullName,
    });
  };

  const handleFileChange = async (event) => {
    const file = event.target.files?.[0];
    event.target.value = '';
    if (!file) return;

    setResumeError('');
    setResumeSuccess('');

    if (!file.name.toLowerCase().endsWith('.pdf') || (file.type && file.type !== 'application/pdf')) {
      setResumeError('Only PDF files (.pdf) are allowed.');
      return;
    }
    if (file.size > MAX_RESUME_BYTES) {
      setResumeError('Resume file must be 5 MB or smaller.');
      return;
    }

    setResumeBusy(true);
    try {
      const updatedStudent = await uploadStudentResume(file);
      onResumeUpdated?.(updatedStudent);
      const msg = profile.hasResume
        ? `Resume replaced with "${updatedStudent.resumeFileName}".`
        : `Resume "${updatedStudent.resumeFileName}" uploaded successfully.`;
      setResumeSuccess(msg);
      onNotify?.(msg, 'success');
    } catch (err) {
      if (err?.status !== 401) {
        const msg = err?.message || 'Failed to upload resume.';
        setResumeError(msg);
        onNotify?.(msg, 'error');
      }
    } finally {
      setResumeBusy(false);
    }
  };

  const handleViewResume = async () => {
    setResumeBusy(true);
    setResumeError('');
    try {
      const blob = await fetchStudentResumeBlob({ download: false });
      setPreviewBlob(blob);
    } catch (err) {
      if (err?.status !== 401) {
        setResumeError(err?.message || 'Unable to view resume.');
      }
    } finally {
      setResumeBusy(false);
    }
  };

  const handleDownloadResume = async () => {
    setResumeBusy(true);
    setResumeError('');
    try {
      const blob = await fetchStudentResumeBlob({ download: true });
      downloadPdfBlob(blob, profile.resumeFileName || 'resume.pdf');
    } catch (err) {
      if (err?.status !== 401) {
        setResumeError(err?.message || 'Unable to download resume.');
      }
    } finally {
      setResumeBusy(false);
    }
  };

  const handleRemoveResume = async () => {
    const confirmed = window.confirm(
      `Remove your uploaded resume "${profile.resumeFileName || 'resume.pdf'}"?`
    );
    if (!confirmed) return;

    setResumeBusy(true);
    setResumeError('');
    setResumeSuccess('');
    try {
      const updatedStudent = await deleteStudentResume();
      onResumeUpdated?.(updatedStudent);
      setResumeSuccess('Resume removed from your profile.');
      onNotify?.('Resume removed', 'success');
    } catch (err) {
      if (err?.status !== 401) {
        const msg = err?.message || 'Unable to remove resume.';
        setResumeError(msg);
        onNotify?.(msg, 'error');
      }
    } finally {
      setResumeBusy(false);
    }
  };

  return (
    <div className="dashboard-stack">
      <div className="page-header">
        <div>
          <h1 className="page-heading">Profile</h1>
          <p className="page-subheading">
            Keep your target role, resume, and job search details organized.
          </p>
        </div>
      </div>

      <div className="profile-grid">
        <aside className="card profile-summary">
          <div className="profile-avatar-lg">{initials || 'JT'}</div>
          <div className="profile-name">{profile.fullName}</div>
          <div className="profile-role">{profile.title}</div>
          <p className="profile-bio">{profile.bio}</p>

          <div className="skill-tags">
            {profile.skills.map((skill) => (
              <span key={skill} className="skill-tag">
                {skill}
              </span>
            ))}
          </div>
        </aside>

        <div className="dashboard-stack">
          <section className="card">
            <div className="card-header">
              <div>
                <h2 className="card-title">Resume (PDF)</h2>
                <p className="card-subtitle">
                  Upload a PDF resume (max 5 MB). Stored privately and visible only to you and
                  recruiters for jobs you apply to.
                </p>
              </div>
              <span className={`badge ${profile.hasResume ? 'published' : 'badge-neutral'}`}>
                {profile.hasResume ? 'Uploaded' : 'Not Uploaded'}
              </span>
            </div>

            <div className="card-body">
              {resumeError && (
                <div className="form-error-banner" role="alert">
                  {resumeError}
                </div>
              )}

              {resumeSuccess && (
                <div className="auth-success-banner" role="status">
                  {resumeSuccess}
                </div>
              )}

              <input
                ref={fileInputRef}
                type="file"
                accept="application/pdf,.pdf"
                onChange={handleFileChange}
                style={{ display: 'none' }}
                aria-label="Select PDF resume"
              />

              <div className="health-panel">
                <div>
                  <div className="toggle-title">
                    {profile.hasResume
                      ? profile.resumeFileName || 'resume.pdf'
                      : 'No resume uploaded yet'}
                  </div>
                  <div className="health-status-msg">
                    {profile.hasResume
                      ? `Uploaded ${formatDateTime(profile.resumeUploadedAt)}`
                      : 'Accepted format: PDF · Maximum file size: 5 MB'}
                  </div>
                </div>

                <div style={{ display: 'flex', gap: '0.5rem', flexWrap: 'wrap' }}>
                  <button
                    type="button"
                    className="btn btn-primary btn-sm"
                    disabled={resumeBusy}
                    onClick={() => fileInputRef.current?.click()}
                  >
                    {resumeBusy && <span className="spinner spinner-sm" aria-hidden="true" />}
                    <span>
                      {profile.hasResume ? 'Replace Resume' : 'Upload PDF Resume'}
                    </span>
                  </button>

                  {profile.hasResume && (
                    <>
                      <button
                        type="button"
                        className="btn btn-secondary btn-sm"
                        disabled={resumeBusy}
                        onClick={handleViewResume}
                      >
                        View
                      </button>
                      <button
                        type="button"
                        className="btn btn-secondary btn-sm"
                        disabled={resumeBusy}
                        onClick={handleDownloadResume}
                      >
                        Download
                      </button>
                      <button
                        type="button"
                        className="btn btn-danger-ghost btn-sm"
                        disabled={resumeBusy}
                        onClick={handleRemoveResume}
                      >
                        Remove
                      </button>
                    </>
                  )}
                </div>
              </div>
            </div>
          </section>

          <section className="card">
            <div className="card-header">
              <div>
                <h2 className="card-title">Candidate Information</h2>
                <p className="card-subtitle">Saved locally in memory during this session</p>
              </div>
            </div>

            <form className="card-body" onSubmit={handleSubmit}>
              <div className="form-grid">
                <div className="form-field">
                  <label className="form-label" htmlFor="prof-name">
                    Full Name
                  </label>
                  <input
                    id="prof-name"
                    className="input"
                    value={form.fullName}
                    onChange={(e) => setForm({ ...form, fullName: e.target.value })}
                  />
                </div>

                <div className="form-field">
                  <label className="form-label" htmlFor="prof-title">
                    Headline / Title
                  </label>
                  <input
                    id="prof-title"
                    className="input"
                    value={form.title}
                    onChange={(e) => setForm({ ...form, title: e.target.value })}
                  />
                </div>

                <div className="form-field">
                  <label className="form-label" htmlFor="prof-email">
                    Email Address
                  </label>
                  <input
                    id="prof-email"
                    type="email"
                    className="input"
                    value={form.email}
                    onChange={(e) => setForm({ ...form, email: e.target.value })}
                  />
                </div>

                <div className="form-field">
                  <label className="form-label" htmlFor="prof-location">
                    Preferred Location
                  </label>
                  <input
                    id="prof-location"
                    className="input"
                    value={form.location}
                    onChange={(e) => setForm({ ...form, location: e.target.value })}
                  />
                </div>

                <div className="form-field">
                  <label className="form-label" htmlFor="prof-target">
                    Target Role
                  </label>
                  <input
                    id="prof-target"
                    className="input"
                    value={form.targetRole}
                    onChange={(e) => setForm({ ...form, targetRole: e.target.value })}
                  />
                </div>

                <div className="form-field">
                  <label className="form-label" htmlFor="prof-availability">
                    Availability / Notice Period
                  </label>
                  <input
                    id="prof-availability"
                    className="input"
                    value={form.availability}
                    onChange={(e) => setForm({ ...form, availability: e.target.value })}
                  />
                </div>

                <div className="form-field full">
                  <label className="form-label" htmlFor="prof-bio">
                    Professional Summary
                  </label>
                  <textarea
                    id="prof-bio"
                    className="textarea"
                    value={form.bio}
                    onChange={(e) => setForm({ ...form, bio: e.target.value })}
                  />
                </div>
              </div>

              <div style={{ marginTop: '1.25rem', display: 'flex', justifyContent: 'flex-end' }}>
                <button type="submit" className="btn btn-primary">
                  Save Profile
                </button>
              </div>
            </form>
          </section>
        </div>
      </div>

      <ResumePreviewModal
        blob={previewBlob}
        fileName={profile.resumeFileName || 'resume.pdf'}
        onClose={() => setPreviewBlob(null)}
      />
    </div>
  );
}
