import { request } from './applicationsApi.js';

export function fetchRecruiterAnalytics({ months = 6, signal } = {}) {
  const params = new URLSearchParams();
  if (months) {
    params.set('months', String(months));
  }
  const queryString = params.toString();
  return request(`/recruiter/analytics${queryString ? `?${queryString}` : ''}`, { signal });
}
