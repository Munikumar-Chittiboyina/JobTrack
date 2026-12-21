import { request } from './applicationsApi.js';

export function fetchPublishedJobs({
  search = '',
  jobType = 'ALL',
  workMode = 'ALL',
  signal,
} = {}) {
  const params = new URLSearchParams();
  if (search && search.trim() !== '') {
    params.set('search', search.trim());
  }
  if (jobType && jobType !== 'ALL') {
    params.set('jobType', jobType);
  }
  if (workMode && workMode !== 'ALL') {
    params.set('workMode', workMode);
  }
  const queryString = params.toString();
  return request(`/jobs${queryString ? `?${queryString}` : ''}`, { signal });
}

export function fetchPublishedJobById(id) {
  return request(`/jobs/${id}`);
}

export function fetchRecommendedJobs({ signal } = {}) {
  return request('/jobs/recommended', { signal });
}

export function applyToJob(jobId) {
  return request(`/jobs/${jobId}/apply`, {
    method: 'POST',
  });
}
