let prodChart = null;
let subjectChart = null;
let estActualChart = null;

async function initAnalyticsPage() {
  const ready = await initAppShell('analytics');
  if (!ready) return;

  window.onStudySessionStopped = loadAnalytics;
  await loadAnalytics();
}

async function loadAnalytics() {
  try {
    const [data, sessions] = await Promise.all([
      api.get('/api/analytics'),
      api.get('/api/sessions')
    ]);

    document.getElementById('anTotal').textContent = data.totalTasks;
    document.getElementById('anCompleted').textContent = data.completedTasks;
    document.getElementById('anCompletionPct').textContent = `${data.completionPercentage}%`;
    document.getElementById('anStudyHours').textContent = `${data.totalStudyHours}h`;

    renderWeeklyProdChart(data.weeklyProductivity || []);
    renderSubjectDistChart(data.subjectDistribution || []);
    renderEstVsActualChart(data.estimatedVsActualByTask || []);
    renderSessionHistory(sessions || []);
  } catch (err) {
    showToast(err.message, 'error');
  }
}

function renderWeeklyProdChart(days) {
  const ctx = document.getElementById('anWeeklyChart');
  if (!ctx || !window.Chart) return;
  if (prodChart) prodChart.destroy();
  prodChart = new Chart(ctx, {
    type: 'line',
    data: {
      labels: days.map((d) => d.label),
      datasets: [
        {
          label: 'Study Minutes',
          data: days.map((d) => d.studyMinutes),
          borderColor: '#7C6CF0',
          backgroundColor: 'rgba(124,108,240,0.2)',
          fill: true,
          tension: 0.3
        },
        {
          label: 'Tasks Completed',
          data: days.map((d) => d.completedTasks),
          borderColor: '#22C55E',
          tension: 0.3
        }
      ]
    },
    options: {
      responsive: true,
      maintainAspectRatio: false,
      plugins: { legend: { labels: { color: '#94A3B8' } } },
      scales: {
        x: { ticks: { color: '#94A3B8' }, grid: { display: false } },
        y: { beginAtZero: true, ticks: { color: '#94A3B8' }, grid: { color: 'rgba(148,163,184,0.12)' } }
      }
    }
  });
}

function renderSubjectDistChart(items) {
  const ctx = document.getElementById('anSubjectChart');
  if (!ctx || !window.Chart) return;
  if (subjectChart) subjectChart.destroy();
  subjectChart = new Chart(ctx, {
    type: 'doughnut',
    data: {
      labels: items.map((i) => i.subject),
      datasets: [{
        data: items.map((i) => i.count),
        backgroundColor: ['#7C6CF0', '#22C55E', '#F59E0B', '#3B82F6', '#EF4444', '#A855F7']
      }]
    },
    options: {
      responsive: true,
      maintainAspectRatio: false,
      plugins: { legend: { position: 'bottom', labels: { color: '#94A3B8' } } }
    }
  });
}

function renderEstVsActualChart(rows) {
  const ctx = document.getElementById('anEstActualChart');
  if (!ctx || !window.Chart) return;
  if (estActualChart) estActualChart.destroy();
  estActualChart = new Chart(ctx, {
    type: 'bar',
    data: {
      labels: rows.map((r) => r.taskTitle.length > 18 ? r.taskTitle.slice(0, 18) + '...' : r.taskTitle),
      datasets: [
        { label: 'Estimated (min)', data: rows.map((r) => r.estimatedMinutes), backgroundColor: '#7C6CF0', borderRadius: 5 },
        { label: 'Actual (min)', data: rows.map((r) => r.actualMinutes), backgroundColor: '#22C55E', borderRadius: 5 }
      ]
    },
    options: {
      responsive: true,
      maintainAspectRatio: false,
      plugins: { legend: { labels: { color: '#94A3B8' } } },
      scales: {
        x: { ticks: { color: '#94A3B8' }, grid: { display: false } },
        y: { beginAtZero: true, ticks: { color: '#94A3B8' }, grid: { color: 'rgba(148,163,184,0.12)' } }
      }
    }
  });
}

function renderSessionHistory(sessions) {
  const el = document.getElementById('sessionHistoryList');
  if (!el) return;
  if (!sessions.length) {
    el.innerHTML = `<div class="empty-state">No study sessions recorded yet. Use "Start Focus" in the sidebar or "Study" on any task.</div>`;
    return;
  }
  el.innerHTML = sessions.slice(0, 12).map((s) => `
    <div class="formula-row">
      <div>
        <strong>${escapeHtml(s.taskTitle)}</strong>
        <div style="font-size:0.82rem;color:var(--text-secondary);">
          Started ${formatDateTime(s.startedAt)} • Status: ${escapeHtml(s.status)}
        </div>
      </div>
      <strong class="tabular">${formatSecondsClock(s.durationSeconds)}</strong>
    </div>
  `).join('');
}

document.addEventListener('DOMContentLoaded', initAnalyticsPage);
