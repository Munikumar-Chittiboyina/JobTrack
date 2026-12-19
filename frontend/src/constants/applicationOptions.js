export const STATUS_OPTIONS = [
  'APPLIED',
  'SHORTLISTED',
  'INTERVIEW',
  'SELECTED',
  'OFFER',
  'REJECTED',
  'SAVED',
];

export const RECRUITER_APPLICANT_STATUS_OPTIONS = [
  'APPLIED',
  'SHORTLISTED',
  'INTERVIEW',
  'SELECTED',
  'REJECTED',
];

export const WORK_MODE_OPTIONS = ['REMOTE', 'HYBRID', 'ON_SITE'];

export const STATUS_LABELS = {
  APPLIED: 'Applied',
  SHORTLISTED: 'Shortlisted',
  INTERVIEW: 'Interview',
  SELECTED: 'Selected',
  OFFER: 'Offer',
  REJECTED: 'Rejected',
  SAVED: 'Saved',
};

export const WORK_MODE_LABELS = {
  REMOTE: 'Remote',
  HYBRID: 'Hybrid',
  ON_SITE: 'On-site',
};

export function formatStatus(status) {
  return STATUS_LABELS[status] || status || 'Unknown';
}

export function formatWorkMode(workMode) {
  return WORK_MODE_LABELS[workMode] || workMode || 'Not specified';
}

export function getStatusClass(status) {
  return (status || '').toLowerCase();
}

export function formatDate(dateString) {
  if (!dateString) return '—';
  // Ensure ISO date-only strings parse as local calendar date instead of shifting timezone
  const normalized = /^\d{4}-\d{2}-\d{2}$/.test(dateString)
    ? `${dateString}T00:00:00`
    : dateString;
  const parsed = new Date(normalized);
  if (Number.isNaN(parsed.getTime())) return dateString;
  return parsed.toLocaleDateString('en-US', {
    month: 'short',
    day: 'numeric',
    year: 'numeric',
  });
}

export function formatDateTime(dateTimeString) {
  if (!dateTimeString) return '—';
  const parsed = new Date(dateTimeString);
  if (Number.isNaN(parsed.getTime())) return dateTimeString;
  return parsed.toLocaleString('en-US', {
    month: 'short',
    day: 'numeric',
    year: 'numeric',
    hour: 'numeric',
    minute: '2-digit',
  });
}

export function getTodayIsoDate() {
  const now = new Date();
  const year = now.getFullYear();
  const month = String(now.getMonth() + 1).padStart(2, '0');
  const day = String(now.getDate()).padStart(2, '0');
  return `${year}-${month}-${day}`;
}

export const INITIAL_PROFILE = {
  fullName: 'Aarav Sharma',
  title: 'Full Stack Developer',
  email: 'aarav.sharma@example.com',
  location: 'Bengaluru, India',
  targetRole: 'Software Engineer (React & Java Spring Boot)',
  experience: '2 years',
  availability: 'Immediate / 30 days notice',
  bio: 'Full-stack engineer focused on clean React interfaces, Java 21 Spring Boot REST APIs, and reliable MySQL-backed systems.',
  skills: ['React.js', 'JavaScript', 'Java 21', 'Spring Boot', 'MySQL', 'REST APIs', 'CSS3', 'Git'],
};
