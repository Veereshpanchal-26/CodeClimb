export const CONTEST_STATUS_META = {
  DRAFT: { label: 'Draft', tone: 'draft' },
  UPCOMING: { label: 'Upcoming', tone: 'upcoming' },
  ONGOING: { label: 'Live Now', tone: 'ongoing' },
  COMPLETED: { label: 'Completed', tone: 'completed' },
  CANCELLED: { label: 'Cancelled', tone: 'cancelled' }
};

export const SCORING_MODE_LABELS = {
  POINTS: 'Points + Penalty',
  BINARY: 'Pass/Fail (1 pt) + Penalty'
};

export function getContestStatusMeta(status) {
  const key = typeof status === 'string' ? status.toUpperCase() : '';
  return CONTEST_STATUS_META[key] || { label: status || 'Unknown', tone: 'draft' };
}

export function getScoringModeLabel(mode) {
  const key = typeof mode === 'string' ? mode.toUpperCase() : '';
  return SCORING_MODE_LABELS[key] || mode || 'Points';
}

export function formatContestDateTime(isoUtc) {
  if (!isoUtc || typeof isoUtc !== 'string') return 'TBD';
  const parsed = new Date(isoUtc);
  if (Number.isNaN(parsed.getTime())) return 'TBD';
  return new Intl.DateTimeFormat(undefined, {
    month: 'short',
    day: 'numeric',
    year: 'numeric',
    hour: 'numeric',
    minute: '2-digit',
    timeZoneName: 'short'
  }).format(parsed);
}

export function formatDuration(minutes) {
  const mins = Number(minutes);
  if (!Number.isFinite(mins) || mins <= 0) return '—';
  const total = Math.floor(mins);
  const days = Math.floor(total / 1440);
  const hours = Math.floor((total % 1440) / 60);
  const rem = total % 60;
  const parts = [];
  if (days > 0) parts.push(`${days}d`);
  if (hours > 0) parts.push(`${hours}h`);
  if (rem > 0 || parts.length === 0) parts.push(`${rem}m`);
  return parts.join(' ');
}

export function formatCountdown(targetIsoUtc, nowMs = Date.now()) {
  if (!targetIsoUtc) return '—';
  const targetMs = new Date(targetIsoUtc).getTime();
  if (!Number.isFinite(targetMs)) return '—';
  const diffSec = Math.max(0, Math.floor((targetMs - nowMs) / 1000));
  if (diffSec === 0) return '00:00:00';
  const days = Math.floor(diffSec / 86400);
  const hours = Math.floor((diffSec % 86400) / 3600);
  const minutes = Math.floor((diffSec % 3600) / 60);
  const seconds = diffSec % 60;
  const pad = (n) => String(n).padStart(2, '0');
  if (days > 0) {
    return `${days}d ${pad(hours)}:${pad(minutes)}:${pad(seconds)}`;
  }
  return `${pad(hours)}:${pad(minutes)}:${pad(seconds)}`;
}

export function utcIsoToLocalInput(isoUtc) {
  if (!isoUtc) return '';
  const date = new Date(isoUtc);
  if (Number.isNaN(date.getTime())) return '';
  const pad = (n) => String(n).padStart(2, '0');
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}T${pad(date.getHours())}:${pad(date.getMinutes())}`;
}

export function localInputToUtcIso(localValue) {
  if (!localValue || typeof localValue !== 'string') return '';
  const date = new Date(localValue);
  if (Number.isNaN(date.getTime())) return '';
  return date.toISOString();
}

export function computeDurationMinutes(startLocal, endLocal) {
  if (!startLocal || !endLocal) return 0;
  const startMs = new Date(startLocal).getTime();
  const endMs = new Date(endLocal).getTime();
  if (!Number.isFinite(startMs) || !Number.isFinite(endMs) || endMs <= startMs) return 0;
  return Math.round((endMs - startMs) / 60000);
}

export function filterContestsByStatus(contests, filter = 'ALL') {
  if (!Array.isArray(contests)) return [];
  const key = typeof filter === 'string' ? filter.toUpperCase() : 'ALL';
  if (!key || key === 'ALL') return contests;
  return contests.filter((c) => (c?.status || '').toUpperCase() === key);
}

export function validateContestForm(form) {
  const errors = {};
  if (!form?.title || !form.title.trim()) {
    errors.title = 'Contest title is required.';
  } else if (form.title.trim().length > 160) {
    errors.title = 'Title must not exceed 160 characters.';
  }

  if (!form?.description || !form.description.trim()) {
    errors.description = 'Contest description is required.';
  } else if (form.description.length > 5000) {
    errors.description = 'Description must not exceed 5000 characters.';
  }

  if (form?.rules && form.rules.length > 4000) {
    errors.rules = 'Rules must not exceed 4000 characters.';
  }

  if (!form?.startTimeLocal) {
    errors.startTimeLocal = 'Start time is required.';
  }
  if (!form?.endTimeLocal) {
    errors.endTimeLocal = 'End time is required.';
  }

  const duration = computeDurationMinutes(form?.startTimeLocal, form?.endTimeLocal);
  if (form?.startTimeLocal && form?.endTimeLocal) {
    const startMs = new Date(form.startTimeLocal).getTime();
    const endMs = new Date(form.endTimeLocal).getTime();
    if (!Number.isFinite(startMs) || !Number.isFinite(endMs)) {
      errors.endTimeLocal = 'Enter valid start and end timestamps.';
    } else if (endMs <= startMs) {
      errors.endTimeLocal = 'End time must be after start time.';
    } else if (duration > 10080) {
      errors.endTimeLocal = 'Contest duration cannot exceed 7 days.';
    }
  }

  const penalty = Number(form?.penaltyMinutes ?? 10);
  if (!Number.isInteger(penalty) || penalty < 0 || penalty > 120) {
    errors.penaltyMinutes = 'Penalty must be an integer between 0 and 120 minutes.';
  }

  if (!Array.isArray(form?.selectedProblems) || form.selectedProblems.length === 0) {
    errors.selectedProblems = 'Select at least one problem for the contest.';
  } else {
    for (const item of form.selectedProblems) {
      const pts = Number(item.points);
      if (!Number.isInteger(pts) || pts < 1 || pts > 10000) {
        errors.selectedProblems = 'Each problem must have integer points between 1 and 10000.';
        break;
      }
    }
  }

  return errors;
}
