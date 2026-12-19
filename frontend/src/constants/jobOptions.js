export const JOB_TYPE_OPTIONS = ['FULL_TIME', 'PART_TIME', 'INTERNSHIP', 'CONTRACT'];

export const JOB_STATUS_OPTIONS = ['DRAFT', 'PUBLISHED', 'CLOSED'];

export const JOB_TYPE_LABELS = {
  FULL_TIME: 'Full-time',
  PART_TIME: 'Part-time',
  INTERNSHIP: 'Internship',
  CONTRACT: 'Contract',
};

export const JOB_STATUS_LABELS = {
  DRAFT: 'Draft',
  PUBLISHED: 'Published',
  CLOSED: 'Closed',
};

export function formatJobType(jobType) {
  return JOB_TYPE_LABELS[jobType] || jobType || 'Not specified';
}

export function formatJobStatus(status) {
  return JOB_STATUS_LABELS[status] || status || 'Unknown';
}

export function getJobStatusClass(status) {
  return (status || '').toLowerCase();
}
