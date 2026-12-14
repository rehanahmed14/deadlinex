let currentPlan = null;

async function initPlannerPage() {
  const ready = await initAppShell('planner');
  if (!ready) return;

  document.getElementById('generateTodayBtn')?.addEventListener('click', () => generatePlan(1));
  document.getElementById('generateWeekBtn')?.addEventListener('click', () => generatePlan(7));
  document.getElementById('rescheduleForm')?.addEventListener('submit', submitReschedule);
  document.getElementById('closeRescheduleModalBtn')?.addEventListener('click', () => {
    document.getElementById('rescheduleModal').classList.remove('open');
  });

  await loadPlan(7);
}

async function loadPlan(days = 7) {
  try {
    currentPlan = await api.get(`/api/planner?days=${days}`);
    renderPlan(currentPlan);
  } catch (err) {
    showToast(err.message, 'error');
  }
}

async function generatePlan(days) {
  const overrideHoursInput = document.getElementById('overrideHoursInput')?.value;
  const overrideDailyHours = overrideHoursInput ? parseFloat(overrideHoursInput) : null;

  try {
    currentPlan = await api.post('/api/planner/generate', {
      startDate: new Date().toISOString().slice(0, 10),
      days,
      overrideDailyHours
    });
    showToast(`Generated ${days === 1 ? "today's" : 'weekly'} study timetable`, 'success');
    renderPlan(currentPlan);
  } catch (err) {
    showToast(err.message, 'error');
  }
}

function renderPlan(plan) {
  const warningsBox = document.getElementById('plannerWarnings');
  if (plan.warnings && plan.warnings.length > 0) {
    warningsBox.innerHTML = plan.warnings
      .map((w) => `<div class="alert alert-warning">${escapeHtml(w)}</div>`)
      .join('');
  } else {
    warningsBox.innerHTML = '';
  }

  document.getElementById('plannerSummaryText').textContent =
    `Scheduled ${formatDurationMinutes(plan.totalScheduledMinutes)} out of ${formatDurationMinutes(plan.totalAvailableMinutes)} available study time.`;

  const scheduleContainer = document.getElementById('scheduleTimeline');
  if (!plan.scheduledSessions || plan.scheduledSessions.length === 0) {
    scheduleContainer.innerHTML = `<div class="card empty-state">No study sessions scheduled yet. Click "Generate Weekly Plan" to distribute your tasks.</div>`;
  } else {
    const grouped = {};
    plan.scheduledSessions.forEach((s) => {
      grouped[s.scheduledDate] = grouped[s.scheduledDate] || [];
      grouped[s.scheduledDate].push(s);
    });

    scheduleContainer.innerHTML = Object.entries(grouped).map(([date, sessions]) => `
      <div class="card planner-day-group">
        <div class="planner-day-title">${escapeHtml(new Date(`${date}T00:00:00`).toLocaleDateString(undefined, {
          weekday: 'long', month: 'short', day: 'numeric'
        }))}</div>
        ${sessions.map((s) => `
          <div class="session-item ${s.completed ? 'session-done' : ''}">
            <div>
              <div style="font-weight:600;">${escapeHtml(s.taskTitle)}</div>
              <div class="task-meta">
                <span>${escapeHtml(s.subject)}</span>
                <span class="tabular">${s.startTime.slice(0, 5)} - ${s.endTime.slice(0, 5)} (${s.allocatedMinutes}m)</span>
                ${priorityBadgeHtml(s.priorityLevel)}
                ${s.manuallyRescheduled ? '<span class="badge badge-low">Manual</span>' : ''}
              </div>
            </div>
            <div class="task-actions">
              <button type="button" class="btn btn-success btn-sm" onclick="toggleSessionDone(${s.id})">
                ${s.completed ? 'Undo' : 'Done'}
              </button>
              <button type="button" class="btn btn-secondary btn-sm" onclick="openRescheduleModal(${s.id}, '${s.scheduledDate}', '${s.startTime.slice(0, 5)}', '${s.endTime.slice(0, 5)}')">
                Reschedule
              </button>
            </div>
          </div>
        `).join('')}
      </div>
    `).join('');
  }

  const unallocBox = document.getElementById('unallocatedTasksList');
  if (!plan.unallocatedTasks || plan.unallocatedTasks.length === 0) {
    unallocBox.innerHTML = `<p style="margin:0;">All pending tasks fit into your current schedule.</p>`;
  } else {
    unallocBox.innerHTML = plan.unallocatedTasks.map((t) => `
      <div class="formula-row">
        <div>
          <strong>${escapeHtml(t.title)}</strong>
          <div style="font-size:0.82rem;color:var(--text-secondary);">
            ${escapeHtml(t.subject)} • Due ${formatDateTime(t.deadline)}
          </div>
        </div>
        ${priorityBadgeHtml(t.priorityLevel, t.priorityScore)}
      </div>
    `).join('');
  }
}

async function toggleSessionDone(id) {
  try {
    await api.patch(`/api/planner/${id}/toggle-complete`);
    await loadPlan(7);
  } catch (err) {
    showToast(err.message, 'error');
  }
}

function openRescheduleModal(id, date, start, end) {
  document.getElementById('rescheduleSessionId').value = id;
  document.getElementById('rsDate').value = date;
  document.getElementById('rsStart').value = start;
  document.getElementById('rsEnd').value = end;
  document.getElementById('rescheduleModal').classList.add('open');
}

async function submitReschedule(e) {
  e.preventDefault();
  const id = document.getElementById('rescheduleSessionId').value;
  try {
    await api.put(`/api/planner/${id}`, {
      scheduledDate: document.getElementById('rsDate').value,
      startTime: document.getElementById('rsStart').value,
      endTime: document.getElementById('rsEnd').value
    });
    document.getElementById('rescheduleModal').classList.remove('open');
    showToast('Session rescheduled', 'success');
    await loadPlan(7);
  } catch (err) {
    showToast(err.message, 'error');
  }
}

document.addEventListener('DOMContentLoaded', initPlannerPage);
