export const INTERVIEW_ROUND_OPTIONS = ['TECHNICAL', 'HR', 'MANAGERIAL', 'FINAL'];

export const INTERVIEW_MODE_OPTIONS = ['ONLINE', 'OFFLINE'];

export const INTERVIEW_STATUS_OPTIONS = [
  'SCHEDULED',
  'RESCHEDULED',
  'COMPLETED',
  'CANCELLED',
];

const ROUND_LABELS = {
  TECHNICAL: 'Technical',
  HR: 'HR',
  MANAGERIAL: 'Managerial',
  FINAL: 'Final',
};

const MODE_LABELS = {
  ONLINE: 'Online',
  OFFLINE: 'Offline',
};

const STATUS_LABELS = {
  SCHEDULED: 'Scheduled',
  RESCHEDULED: 'Rescheduled',
  COMPLETED: 'Completed',
  CANCELLED: 'Cancelled',
};

export function formatInterviewRound(round) {
  return ROUND_LABELS[round] || round || 'Unknown';
}

export function formatInterviewMode(mode) {
  return MODE_LABELS[mode] || mode || 'Unknown';
}

export function formatInterviewStatus(status) {
  return STATUS_LABELS[status] || status || 'Unknown';
}

export function getInterviewStatusClass(status) {
  return (status || '').toLowerCase();
}

export function formatInterviewTime(timeString) {
  if (!timeString) return '—';
  const match = /^(\d{2}):(\d{2})/.exec(timeString);
  if (!match) return timeString;
  const hour24 = Number(match[1]);
  const minutes = match[2];
  const suffix = hour24 >= 12 ? 'PM' : 'AM';
  const hour12 = hour24 % 12 === 0 ? 12 : hour24 % 12;
  return `${hour12}:${minutes} ${suffix}`;
}

export function toTimeInputValue(timeString) {
  if (!timeString) return '10:00';
  const match = /^(\d{2}:\d{2})/.exec(timeString);
  return match ? match[1] : '10:00';
}
