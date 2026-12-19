import { request } from './applicationsApi.js';

function trimOrNull(value) {
  if (typeof value !== 'string') return null;
  const trimmed = value.trim();
  return trimmed === '' ? null : trimmed;
}

export function scheduleInterview(form) {
  return request('/recruiter/interviews', {
    method: 'POST',
    body: JSON.stringify({
      applicationId: Number(form.applicationId),
      interviewRound: form.interviewRound,
      interviewDate: form.interviewDate,
      interviewTime: form.interviewTime,
      interviewMode: form.interviewMode,
      meetingLink: form.interviewMode === 'ONLINE' ? trimOrNull(form.meetingLink) : null,
      location: form.interviewMode === 'OFFLINE' ? trimOrNull(form.location) : null,
      instructions: trimOrNull(form.instructions),
    }),
  });
}

export function fetchRecruiterInterviews() {
  return request('/recruiter/interviews');
}

export function updateInterview(id, form) {
  return request(`/recruiter/interviews/${id}`, {
    method: 'PUT',
    body: JSON.stringify({
      interviewRound: form.interviewRound,
      interviewDate: form.interviewDate,
      interviewTime: form.interviewTime,
      interviewMode: form.interviewMode,
      meetingLink: form.interviewMode === 'ONLINE' ? trimOrNull(form.meetingLink) : null,
      location: form.interviewMode === 'OFFLINE' ? trimOrNull(form.location) : null,
      instructions: trimOrNull(form.instructions),
      ...(form.status ? { status: form.status } : {}),
    }),
  });
}

export function cancelInterview(id) {
  return request(`/recruiter/interviews/${id}/cancel`, {
    method: 'PATCH',
  });
}

export function updateInterviewStatus(id, status) {
  return request(`/recruiter/interviews/${id}/status`, {
    method: 'PATCH',
    body: JSON.stringify({ status }),
  });
}

export function fetchStudentInterviews() {
  return request('/student/interviews');
}
