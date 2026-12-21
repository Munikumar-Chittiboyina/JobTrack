import { ApiError } from './applicationsApi.js';
import { clearAuthSession, getAuthToken } from './tokenStorage.js';

const API_BASE_URL = (import.meta.env.VITE_API_BASE_URL || '/api').replace(/\/$/, '');

let resumeUnauthorizedHandler = null;

export function setResumeUnauthorizedHandler(handler) {
  resumeUnauthorizedHandler = handler;
}

const RESUME_TIMEOUT_MS = 60000;

async function authorizedFetch(path, options = {}) {
  const { headers: customHeaders, signal: callerSignal, ...rest } = options;
  const token = getAuthToken();

  const controller = new AbortController();
  let timedOut = false;
  const timeoutId = setTimeout(() => {
    timedOut = true;
    controller.abort();
  }, RESUME_TIMEOUT_MS);

  const forwardAbort = () => controller.abort();
  if (callerSignal) {
    if (callerSignal.aborted) {
      clearTimeout(timeoutId);
      throw new DOMException('The operation was aborted.', 'AbortError');
    }
    callerSignal.addEventListener('abort', forwardAbort, { once: true });
  }

  let response;
  try {
    response = await fetch(`${API_BASE_URL}${path}`, {
      ...rest,
      signal: controller.signal,
      headers: {
        ...(token ? { Authorization: `Bearer ${token}` } : {}),
        ...(customHeaders || {}),
      },
    });
  } catch (err) {
    if (timedOut) {
      throw new ApiError(
        'The resume request timed out. Please check your connection and try again.',
        408
      );
    }
    if (err?.name === 'AbortError' || callerSignal?.aborted) {
      throw err;
    }
    throw new ApiError(
      'Unable to reach the server right now. Please check your internet connection and try again.',
      0
    );
  } finally {
    clearTimeout(timeoutId);
    if (callerSignal) {
      callerSignal.removeEventListener('abort', forwardAbort);
    }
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
