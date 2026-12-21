import { request } from './applicationsApi.js';

const AUTH_TIMEOUT_MS = 65000;

export function registerStudent({ fullName, email, password }) {
  return request('/auth/register', {
    method: 'POST',
    timeoutMs: AUTH_TIMEOUT_MS,
    body: JSON.stringify({
      fullName: (fullName || '').trim(),
      email: (email || '').trim().toLowerCase(),
      password: password || '',
    }),
  });
}

export function loginStudent({ email, password }) {
  return request('/auth/login', {
    method: 'POST',
    timeoutMs: AUTH_TIMEOUT_MS,
    body: JSON.stringify({
      email: (email || '').trim().toLowerCase(),
      password: password || '',
    }),
  });
}

export function fetchCurrentStudent() {
  return request('/auth/me', { timeoutMs: AUTH_TIMEOUT_MS });
}

export function fetchStudentProfile() {
  return request('/student/profile');
}

export function updateStudentProfile({
  fullName,
  email,
  title,
  targetRole,
  preferredLocation,
  availability,
  bio,
  skills,
}) {
  return request('/student/profile', {
    method: 'PUT',
    body: JSON.stringify({
      fullName: (fullName || '').trim(),
      email: (email || '').trim().toLowerCase(),
      title: (title || '').trim(),
      targetRole: (targetRole || '').trim(),
      preferredLocation: (preferredLocation || '').trim(),
      availability: (availability || '').trim(),
      bio: (bio || '').trim(),
      skills: Array.isArray(skills) ? skills : [],
    }),
  });
}

export function requestStudentPasswordReset(email) {
  return request('/auth/forgot-password', {
    method: 'POST',
    timeoutMs: AUTH_TIMEOUT_MS,
    body: JSON.stringify({
      email: (email || '').trim().toLowerCase(),
    }),
  });
}

export function validateStudentResetToken(token, { signal } = {}) {
  const params = new URLSearchParams({ token: token || '' });
  return request(`/auth/reset-password/validate?${params.toString()}`, { signal });
}

export function resetStudentPassword({ token, newPassword, confirmPassword }) {
  return request('/auth/reset-password', {
    method: 'POST',
    body: JSON.stringify({
      token: token || '',
      newPassword: newPassword || '',
      confirmPassword: confirmPassword || '',
    }),
  });
}
