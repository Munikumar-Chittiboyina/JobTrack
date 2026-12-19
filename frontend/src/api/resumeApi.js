import { ApiError } from './applicationsApi.js';
import { clearAuthSession, getAuthToken } from './tokenStorage.js';

const API_BASE_URL = (import.meta.env.VITE_API_BASE_URL || '/api').replace(/\/$/, '');

let resumeUnauthorizedHandler = null;

export function setResumeUnauthorizedHandler(handler) {
  resumeUnauthorizedHandler = handler;
}

async function authorizedFetch(path, options = {}) {
  const token = getAuthToken();
  let response;
  try {
    response = await fetch(`${API_BASE_URL}${path}`, {
      ...options,
      headers: {
        ...(token ? { Authorization: `Bearer ${token}` } : {}),
        ...(options.headers || {}),
      },
    });
  } catch {
    throw new ApiError(
      'Unable to reach the backend server. Ensure Spring Boot is running on port 8080.',
      0
    );
  }

  if (response.status === 401) {
    clearAuthSession();
    if (typeof resumeUnauthorizedHandler === 'function') {
      resumeUnauthorizedHandler('Your session has expired. Please sign in again.');
    }
    throw new ApiError('Your session has expired. Please sign in again.', 401);
  }

  return response;
}

async function parseErrorResponse(response) {
  try {
    const data = await response.json();
    return new ApiError(
      data?.message || `Request failed with status ${response.status}.`,
      response.status,
      data?.fieldErrors || null
    );
  } catch {
    return new ApiError(`Request failed with status ${response.status}.`, response.status);
  }
}

export async function uploadStudentResume(file) {
  const formData = new FormData();
  formData.append('file', file);

  const response = await authorizedFetch('/student/resume', {
    method: 'POST',
    body: formData,
  });

  if (!response.ok) {
    throw await parseErrorResponse(response);
  }
  return response.json();
}

export async function deleteStudentResume() {
  const response = await authorizedFetch('/student/resume', {
    method: 'DELETE',
  });

  if (!response.ok) {
    throw await parseErrorResponse(response);
  }
  return response.json();
}

export async function fetchStudentResumeBlob({ download = false } = {}) {
  const query = download ? '?download=true' : '';
  const response = await authorizedFetch(`/student/resume${query}`);
  if (!response.ok) {
    throw await parseErrorResponse(response);
  }
  return response.blob();
}

export async function fetchApplicantResumeBlob(applicationId, { download = false } = {}) {
  const query = download ? '?download=true' : '';
  const response = await authorizedFetch(`/recruiter/applicants/${applicationId}/resume${query}`);
  if (!response.ok) {
    throw await parseErrorResponse(response);
  }
  return response.blob();
}

export function openPdfBlob(blob) {
  const url = URL.createObjectURL(blob);
  const popup = window.open(url, '_blank', 'noopener,noreferrer');
  if (!popup) {
    URL.revokeObjectURL(url);
    throw new Error('Popup blocked. Please allow popups or use Download Resume.');
  }
  window.setTimeout(() => URL.revokeObjectURL(url), 60_000);
}

export function downloadPdfBlob(blob, fileName = 'resume.pdf') {
  const url = URL.createObjectURL(blob);
  const link = document.createElement('a');
  link.href = url;
  link.download = fileName || 'resume.pdf';
  document.body.appendChild(link);
  link.click();
  document.body.removeChild(link);
  window.setTimeout(() => URL.revokeObjectURL(url), 10_000);
}
