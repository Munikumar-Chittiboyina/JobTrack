import { request } from './applicationsApi.js';

const AUTH_TIMEOUT_MS = 65000;

export function registerRecruiter({ fullName, email, password, companyName, designation }) {
  return request('/recruiter/auth/register', {
    method: 'POST',
    timeoutMs: AUTH_TIMEOUT_MS,
    body: JSON.stringify({
      fullName: (fullName || '').trim(),
      email: (email || '').trim().toLowerCase(),
      password: password || '',
      companyName: (companyName || '').trim(),
      designation: (designation || '').trim(),
    }),
  });
}

export function loginRecruiter({ email, password }) {
  return request('/recruiter/auth/login', {
    method: 'POST',
    timeoutMs: AUTH_TIMEOUT_MS,
    body: JSON.stringify({
      email: (email || '').trim().toLowerCase(),
      password: password || '',
    }),
  });
}

export function fetchCurrentRecruiter() {
  return request('/recruiter/auth/me', { timeoutMs: AUTH_TIMEOUT_MS });
}

export function requestRecruiterPasswordReset(email) {
  return request('/recruiter/auth/forgot-password', {
    method: 'POST',
    timeoutMs: AUTH_TIMEOUT_MS,
    body: JSON.stringify({
      email: (email || '').trim().toLowerCase(),
    }),
  });
}

export function validateRecruiterResetToken(token, { signal } = {}) {
  const params = new URLSearchParams({ token: token || '' });
  return request(`/recruiter/auth/reset-password/validate?${params.toString()}`, { signal });
}

export function resetRecruiterPassword({ token, newPassword, confirmPassword }) {
  return request('/recruiter/auth/reset-password', {
    method: 'POST',
    body: JSON.stringify({
      token: token || '',
      newPassword: newPassword || '',
      confirmPassword: confirmPassword || '',
    }),
  });
}
