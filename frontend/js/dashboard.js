let weeklyChart = null;

async function loadDashboard() {
  const ready = await initAppShell('dashboard');
  if (!ready) return;

  try {
    const data = await api.get('/api/dashboard');

    document.getElementById('welcomeHeading').textContent = `Welcome back, ${data.userName}`;
    document.getElementById('currentDateText').textContent = data.collegeName
      ? `${data.currentDate} • ${data.collegeName}`
      : data.currentDate;

    document.getElementById('statTotalTasks').textContent = data.totalTasks;
    document.getElementById('statCompletedTasks').textContent = data.completedTasks;
    document.getElementById('statPendingTasks').textContent = data.pendingTasks;
    document.getElementById('statOverdueTasks').textContent = data.overdueTasks;
    document.getElementById('completionPctText').textContent = `${data.completionPercentage}%`;
    document.getElementById('completionBar').style.width = `${data.completionPercentage}%`;

    renderTaskSummaryList('priorityTasksList', data.todaysPriorityTasks, 'No pending priority tasks. Add a task to get started.');
    renderTaskSummaryList('upcomingDeadlinesList', data.upcomingDeadlines, 'No upcoming deadlines.');
    renderWeeklyChart(data.weeklyProductivity || []);
  } catch (err) {
    showToast(err.message, 'error');
  }
}

function renderTaskSummaryList(containerId, tasks, emptyMessage) {
  const el = document.getElementById(containerId);
  if (!el) return;
  if (!tasks || tasks.length === 0) {
    el.innerHTML = `<div class="empty-state">${escapeHtml(emptyMessage)}</div>`;
    return;
  }

  el.innerHTML = tasks.map((t) => `
    <div class="task-card" style="padding:0.85rem 1rem;">
      <div>
        <div style="font-weight:600;color:var(--text-primary);">${escapeHtml(t.title)}</div>
        <div class="task-meta">
          <span>${escapeHtml(t.subject)}</span>
          <span>Due ${formatDateTime(t.deadline)}</span>
          <span>Est. ${formatDurationMinutes(t.estimatedMinutes)}</span>
        </div>
      </div>
      <div class="task-actions">
        ${priorityBadgeHtml(t.priorityLevel, t.priorityScore)}
        <button type="button" class="btn btn-success btn-sm" onclick="quickCompleteTask(${t.id})">Complete</button>
      </div>
    </div>
  `).join('');
}

async function quickCompleteTask(id) {
  try {
    await api.patch(`/api/tasks/${id}/complete`);
    showToast('Task marked completed', 'success');
    await loadDashboard();
  } catch (err) {
    showToast(err.message, 'error');
  }
}

function renderWeeklyChart(days) {
  const ctx = document.getElementById('weeklyChart');
  if (!ctx || !window.Chart) return;
  if (weeklyChart) weeklyChart.destroy();

  weeklyChart = new Chart(ctx, {
    type: 'bar',
    data: {
      labels: days.map((d) => d.label),
      datasets: [
        {
          label: 'Completed Tasks',
          data: days.map((d) => d.completedTasks),
          backgroundColor: '#7C6CF0',
          borderRadius: 6
        },
        {
          label: 'Study Minutes',
          data: days.map((d) => d.studyMinutes),
          backgroundColor: '#22C55E',
          borderRadius: 6
        }
      ]
    },
    options: {
      responsive: true,
      maintainAspectRatio: false,
      plugins: {
        legend: { labels: { color: '#94A3B8' } }
      },
      scales: {
        x: { ticks: { color: '#94A3B8' }, grid: { display: false } },
        y: { beginAtZero: true, ticks: { color: '#94A3B8' }, grid: { color: 'rgba(148,163,184,0.12)' } }
      }
    }
  });
}

function setupQuickAddModal() {
  const openBtn = document.getElementById('quickAddBtn');
  const modal = document.getElementById('quickTaskModal');
  const closeBtn = document.getElementById('closeQuickModalBtn');
  const form = document.getElementById('quickTaskForm');
  if (!openBtn || !modal || !form) return;

  openBtn.addEventListener('click', () => {
    modal.classList.add('open');
    document.getElementById('qtTitle').focus();
  });
  closeBtn?.addEventListener('click', () => modal.classList.remove('open'));
  modal.addEventListener('click', (e) => {
    if (e.target === modal) modal.classList.remove('open');
  });

  form.addEventListener('submit', async (e) => {
    e.preventDefault();
    const submitBtn = form.querySelector('button[type="submit"]');
    submitBtn.disabled = true;
    try {
      const dateVal = document.getElementById('qtDate').value;
      const timeVal = document.getElementById('qtTime').value || '23:59';
      await api.post('/api/tasks', {
        title: document.getElementById('qtTitle').value.trim(),
        description: document.getElementById('qtDescription').value.trim() || null,
        subject: document.getElementById('qtSubject').value.trim(),
        category: document.getElementById('qtCategory').value,
        deadline: `${dateVal}T${timeVal}:00`,
        estimatedMinutes: parseInt(document.getElementById('qtMinutes').value, 10),
        difficulty: document.getElementById('qtDifficulty').value,
        status: 'PENDING'
      });
      modal.classList.remove('open');
      form.reset();
      showToast('Task added and prioritized', 'success');
      await loadDashboard();
    } catch (err) {
      showToast(err.message, 'error');
    } finally {
      submitBtn.disabled = false;
    }
  });
}

document.addEventListener('DOMContentLoaded', () => {
  setupQuickAddModal();
  loadDashboard();
});
