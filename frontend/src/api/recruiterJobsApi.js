import { request } from './applicationsApi.js';

function trimOrNull(value) {
  if (typeof value !== 'string') return null;
  const trimmed = value.trim();
  return trimmed === '' ? null : trimmed;
}

export function toJobPayload(form) {
  return {
    jobTitle: (form.jobTitle || '').trim(),
    companyName: (form.companyName || '').trim(),
    location: trimOrNull(form.location),
    workMode: form.workMode,
    jobType: form.jobType,
    experienceRequired: trimOrNull(form.experienceRequired),
    salaryRange: trimOrNull(form.salaryRange),
    jobDescription: (form.jobDescription || '').trim(),
    requiredSkills: trimOrNull(form.requiredSkills),
    applicationDeadline: form.applicationDeadline ? form.applicationDeadline : null,
    ...(form.status ? { status: form.status } : {}),
  };
}

export function fetchRecruiterJobs({ search = '', status = 'ALL', signal } = {}) {
  const params = new URLSearchParams();
  if (search && search.trim() !== '') {
    params.set('search', search.trim());
  }
  if (status && status !== 'ALL') {
    params.set('status', status);
  }
  const queryString = params.toString();
  return request(`/recruiter/jobs${queryString ? `?${queryString}` : ''}`, { signal });
}

export function fetchRecruiterJobById(id) {
  return request(`/recruiter/jobs/${id}`);
}

export function createRecruiterJob(form) {
  return request('/recruiter/jobs', {
    method: 'POST',
    body: JSON.stringify(toJobPayload(form)),
  });
}

export function updateRecruiterJob(id, form) {
  return request(`/recruiter/jobs/${id}`, {
    method: 'PUT',
    body: JSON.stringify(toJobPayload(form)),
  });
}

export function deleteRecruiterJob(id) {
  return request(`/recruiter/jobs/${id}`, {
    method: 'DELETE',
  });
}

export function publishRecruiterJob(id) {
  return request(`/recruiter/jobs/${id}/publish`, {
    method: 'PATCH',
  });
}

export function closeRecruiterJob(id) {
  return request(`/recruiter/jobs/${id}/close`, {
    method: 'PATCH',
  });
}
