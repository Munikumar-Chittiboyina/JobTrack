import { request } from './applicationsApi.js';

export function fetchRecruiterApplicants({
  jobId = 'ALL',
  search = '',
  status = 'ALL',
  hasResume = 'ALL',
  appliedFrom = '',
  appliedTo = '',
  signal,
} = {}) {
  const params = new URLSearchParams();
  if (search && search.trim() !== '') {
    params.set('search', search.trim());
  }
  if (status && status !== 'ALL') {
    params.set('status', status);
  }
  if (hasResume === 'UPLOADED') {
    params.set('hasResume', 'true');
  } else if (hasResume === 'MISSING') {
    params.set('hasResume', 'false');
  }
  if (appliedFrom && appliedFrom.trim() !== '') {
    params.set('appliedFrom', appliedFrom.trim());
  }
  if (appliedTo && appliedTo.trim() !== '') {
    params.set('appliedTo', appliedTo.trim());
  }
  const queryString = params.toString();
  const basePath =
    jobId && jobId !== 'ALL'
      ? `/recruiter/jobs/${jobId}/applicants`
      : '/recruiter/applicants';
  return request(`${basePath}${queryString ? `?${queryString}` : ''}`, { signal });
}

export function fetchRecruiterApplicantById(applicationId) {
  return request(`/recruiter/applicants/${applicationId}`);
}

export function updateApplicantStatus(applicationId, status) {
  return request(`/recruiter/applicants/${applicationId}/status`, {
    method: 'PATCH',
    body: JSON.stringify({ status }),
  });
}
