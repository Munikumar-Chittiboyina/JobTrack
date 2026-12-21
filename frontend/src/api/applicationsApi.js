import { clearAuthToken, getAuthToken } from './tokenStorage.js';

const API_BASE_URL = (import.meta.env.VITE_API_BASE_URL || '/api').replace(/\/$/, '');
const PUBLIC_AUTH_PATHS = new Set([
  '/auth/login',
  '/auth/register',
  '/auth/forgot-password',
  '/auth/reset-password/validate',
  '/auth/reset-password',
  '/recruiter/auth/login',
  '/recruiter/auth/register',
  '/recruiter/auth/forgot-password',
  '/recruiter/auth/reset-password/validate',
  '/recruiter/auth/reset-password',
  '/health',
]);

let unauthorizedHandler = null;

export function setUnauthorizedHandler(handler) {
  unauthorizedHandler = handler;
}

export class ApiError extends Error {
  constructor(message, status = 0, fieldErrors = null) {
    super(message);
    this.name = 'ApiError';
    this.status = status;
    this.fieldErrors = fieldErrors;
  }
}

async function parseResponseBody(response) {
  const contentType = response.headers.get('content-type') || '';
  if (response.status === 204) {
    return null;
  }
  if (contentType.includes('application/json')) {
    return response.json();
  }
  const text = await response.text();
  return text ? { message: text } : null;
}

const DEFAULT_TIMEOUT_MS = 30000;

export async function request(path, options = {}) {
  const { timeoutMs = DEFAULT_TIMEOUT_MS, headers: customHeaders, signal: callerSignal, ...rest } =
    options;
  const isPublicPath = PUBLIC_AUTH_PATHS.has(path.split('?')[0]);
  const token = isPublicPath ? null : getAuthToken();

  // Combine caller abort signal (search cancellation) with a request timeout
  const controller = new AbortController();
  let timedOut = false;
  const timeoutId =
    timeoutMs > 0
      ? setTimeout(() => {
          timedOut = true;
          controller.abort();
        }, timeoutMs)
      : null;

  const forwardAbort = () => controller.abort();
  if (callerSignal) {
    if (callerSignal.aborted) {
      if (timeoutId) clearTimeout(timeoutId);
      const abortErr = new DOMException('The operation was aborted.', 'AbortError');
      throw abortErr;
    }
    callerSignal.addEventListener('abort', forwardAbort, { once: true });
  }

  let response;
  try {
    response = await fetch(`${API_BASE_URL}${path}`, {
      ...rest,
      signal: controller.signal,
      headers: {
        ...(rest.body ? { 'Content-Type': 'application/json' } : {}),
        ...(token ? { Authorization: `Bearer ${token}` } : {}),
        ...(customHeaders || {}),
      },
    });
  } catch (err) {
    if (timedOut) {
      throw new ApiError(
        'The server took too long to respond. If it is waking up from sleep, please wait a few seconds and try again.',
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
    if (timeoutId) clearTimeout(timeoutId);
    if (callerSignal) {
      callerSignal.removeEventListener('abort', forwardAbort);
    }
  }

  const data = await parseResponseBody(response);

  if (response.status === 401 && !isPublicPath) {
    clearAuthToken();
    if (typeof unauthorizedHandler === 'function') {
      unauthorizedHandler(data?.message || 'Your session has expired. Please sign in again.');
    }
  }

  if (!response.ok) {
    const message = data?.message || `Request failed with status ${response.status}.`;
    throw new ApiError(message, response.status, data?.fieldErrors || null);
  }

  return data;
}

export function toApplicationPayload(form) {
  const trimOrNull = (value) => {
    if (typeof value !== 'string') return null;
    const trimmed = value.trim();
    return trimmed === '' ? null : trimmed;
  };

  return {
    companyName: (form.companyName || '').trim(),
    jobTitle: (form.jobTitle || '').trim(),
    location: trimOrNull(form.location),
    workMode: form.workMode,
    status: form.status,
    appliedDate: form.appliedDate,
    compensation: trimOrNull(form.compensation),
    jobUrl: trimOrNull(form.jobUrl),
    notes: trimOrNull(form.notes),
  };
}

export function checkHealth() {
  return request('/health');
}

export function fetchApplications({ search = '', status = 'ALL', signal } = {}) {
  const params = new URLSearchParams();
  if (search && search.trim() !== '') {
    params.set('search', search.trim());
  }
  if (status && status !== 'ALL') {
    params.set('status', status);
  }
  const queryString = params.toString();
  return request(`/applications${queryString ? `?${queryString}` : ''}`, { signal });
}

export function fetchApplicationById(id) {
  return request(`/applications/${id}`);
}

export function createApplication(payload) {
  return request('/applications', {
    method: 'POST',
    body: JSON.stringify(toApplicationPayload(payload)),
  });
}

export function updateApplication(id, payload) {
  return request(`/applications/${id}`, {
    method: 'PUT',
    body: JSON.stringify(toApplicationPayload(payload)),
  });
}

export function deleteApplication(id) {
  return request(`/applications/${id}`, {
    method: 'DELETE',
  });
}
