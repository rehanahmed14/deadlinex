function escapeHtml(str) {
  if (str === null || str === undefined) return '';
  return String(str)
    .replaceAll('&', '&amp;')
    .replaceAll('<', '&lt;')
    .replaceAll('>', '&gt;')
    .replaceAll('"', '&quot;')
    .replaceAll("'", '&#39;');
}

function showToast(message, type = 'info') {
  let container = document.getElementById('toastContainer');
  if (!container) {
    container = document.createElement('div');
    container.id = 'toastContainer';
    container.className = 'toast-container';
    document.body.appendChild(container);
  }
  const toast = document.createElement('div');
  toast.className = `toast toast-${type}`;
  toast.textContent = message;
  container.appendChild(toast);
  setTimeout(() => toast.remove(), 3800);
}

function requireAuth() {
  if (!api.getUser()) {
    window.location.href = 'login.html';
    return false;
  }
  return true;
}

function applyTheme(theme) {
  const mode = theme === 'light' ? 'light' : 'dark';
  document.documentElement.setAttribute('data-theme', mode);
  localStorage.setItem('dx_theme', mode);
  const icon = document.getElementById('themeIcon');
  if (icon) {
    icon.setAttribute('data-lucide', mode === 'dark' ? 'sun' : 'moon');
    if (window.lucide) lucide.createIcons();
  }
}

function formatDateTime(iso) {
  if (!iso) return '-';
  const d = new Date(iso);
  return d.toLocaleString(undefined, {
    month: 'short', day: 'numeric', hour: '2-digit', minute: '2-digit'
  });
}

function formatDurationMinutes(minutes) {
  if (!minutes && minutes !== 0) return '-';
  const h = Math.floor(minutes / 60);
  const m = minutes % 60;
  if (h === 0) return `${m}m`;
  if (m === 0) return `${h}h`;
  return `${h}h ${m}m`;
}

function formatSecondsClock(totalSec) {
  const s = Math.max(0, Math.floor(totalSec || 0));
  const hrs = String(Math.floor(s / 3600)).padStart(2, '0');
  const mins = String(Math.floor((s % 3600) / 60)).padStart(2, '0');
  const secs = String(s % 60).padStart(2, '0');
  return `${hrs}:${mins}:${secs}`;
}

function priorityBadgeHtml(level, score) {
  const lvl = (level || 'LOW').toLowerCase();
  const label = `${level || 'LOW'}${score !== undefined ? ` (${Math.round(score)})` : ''}`;
  return `<span class="badge badge-${lvl}">${escapeHtml(label)}</span>`;
}

function statusBadgeHtml(status) {
  if (status === 'COMPLETED') return '<span class="badge badge-completed">Completed</span>';
  if (status === 'IN_PROGRESS') return '<span class="badge badge-progress">In Progress</span>';
  return '<span class="badge badge-pending">Pending</span>';
}

let timerInterval = null;
let activeStudySession = null;

async function refreshStudyTimerWidget() {
  const clockEl = document.getElementById('sidebarTimerClock');
  const titleEl = document.getElementById('sidebarTimerTitle');
  const actionsEl = document.getElementById('sidebarTimerActions');
  if (!clockEl || !actionsEl) return;

  try {
    activeStudySession = await api.get('/api/sessions/active');
  } catch {
    activeStudySession = null;
  }

  if (timerInterval) {
    clearInterval(timerInterval);
    timerInterval = null;
  }

  if (!activeStudySession) {
    titleEl.textContent = 'No active session';
    clockEl.textContent = '00:00:00';
    actionsEl.innerHTML = `<button type="button" class="btn btn-primary btn-sm" id="quickStartTimerBtn" style="width:100%">Start Focus</button>`;
    document.getElementById('quickStartTimerBtn')?.addEventListener('click', async () => {
      try {
        await api.post('/api/sessions/start', { taskId: null, notes: 'Quick study session' });
        showToast('Study session started', 'success');
        await refreshStudyTimerWidget();
      } catch (err) {
        showToast(err.message, 'error');
      }
    });
    return;
  }

  titleEl.textContent = activeStudySession.taskTitle || 'General Study';
  let seconds = activeStudySession.durationSeconds || 0;
  clockEl.textContent = formatSecondsClock(seconds);

  if (activeStudySession.status === 'RUNNING') {
    timerInterval = setInterval(() => {
      seconds += 1;
      clockEl.textContent = formatSecondsClock(seconds);
    }, 1000);
    actionsEl.innerHTML = `
      <div style="display:flex;gap:0.4rem;">
        <button type="button" class="btn btn-secondary btn-sm" id="pauseTimerBtn" style="flex:1">Pause</button>
        <button type="button" class="btn btn-danger btn-sm" id="stopTimerBtn" style="flex:1">Stop</button>
      </div>`;
    document.getElementById('pauseTimerBtn').addEventListener('click', async () => {
      await api.patch(`/api/sessions/${activeStudySession.id}/pause`);
      await refreshStudyTimerWidget();
    });
  } else {
    actionsEl.innerHTML = `
      <div style="display:flex;gap:0.4rem;">
        <button type="button" class="btn btn-primary btn-sm" id="resumeTimerBtn" style="flex:1">Resume</button>
        <button type="button" class="btn btn-danger btn-sm" id="stopTimerBtn" style="flex:1">Stop</button>
      </div>`;
    document.getElementById('resumeTimerBtn').addEventListener('click', async () => {
      await api.patch(`/api/sessions/${activeStudySession.id}/resume`);
      await refreshStudyTimerWidget();
    });
  }

  document.getElementById('stopTimerBtn')?.addEventListener('click', async () => {
    await api.patch(`/api/sessions/${activeStudySession.id}/stop`);
    showToast('Study session saved', 'success');
    await refreshStudyTimerWidget();
    if (typeof window.onStudySessionStopped === 'function') {
      window.onStudySessionStopped();
    }
  });
}

async function initAppShell(activePage) {
  if (!requireAuth()) return false;

  const savedTheme = localStorage.getItem('dx_theme') || 'dark';
  applyTheme(savedTheme);

  const sidebar = document.getElementById('appSidebar');
  const overlay = document.getElementById('sidebarOverlay');
  const menuBtn = document.getElementById('mobileMenuBtn');

  if (menuBtn && sidebar && overlay) {
    const closeDrawer = () => {
      sidebar.classList.remove('open');
      overlay.classList.remove('open');
      menuBtn.setAttribute('aria-expanded', 'false');
    };
    menuBtn.addEventListener('click', () => {
      const opening = !sidebar.classList.contains('open');
      sidebar.classList.toggle('open', opening);
      overlay.classList.toggle('open', opening);
      menuBtn.setAttribute('aria-expanded', String(opening));
    });
    overlay.addEventListener('click', closeDrawer);
  }

  document.querySelectorAll('.sidebar-nav .nav-link').forEach((link) => {
    if (link.dataset.page === activePage) {
      link.classList.add('active');
    }
  });

  document.getElementById('themeToggleBtn')?.addEventListener('click', () => {
    const current = document.documentElement.getAttribute('data-theme') || 'dark';
    applyTheme(current === 'dark' ? 'light' : 'dark');
  });

  document.getElementById('logoutBtn')?.addEventListener('click', async () => {
    await api.logout();
  });

  const user = api.getUser();
  const userNameEl = document.getElementById('topbarUserName');
  if (userNameEl && user) {
    userNameEl.textContent = user.fullName;
  }

  await checkAndPopupNotifications();
  setInterval(checkAndPopupNotifications, 60000);

  await refreshStudyTimerWidget();
  if (window.lucide) lucide.createIcons();
  return true;
}

async function checkAndPopupNotifications() {
  try {
    const unread = await api.get('/api/notifications/unread-count');
    const badge = document.getElementById('sidebarNotifBadge');
    if (badge) {
      if (unread.unreadCount > 0) {
        badge.textContent = unread.unreadCount;
        badge.classList.remove('hidden');
      } else {
        badge.classList.add('hidden');
      }
    }

    if (unread.unreadCount > 0) {
      const list = await api.get('/api/notifications');
      const seenRaw = sessionStorage.getItem('dx_seen_notifs');
      const seen = new Set(seenRaw ? JSON.parse(seenRaw) : []);
      const freshUnread = (list || []).filter((n) => !n.read && !seen.has(n.id));

      freshUnread.slice(0, 3).forEach((n) => {
        showToast(`${n.title} — ${n.message}`, n.type === 'OVERDUE' ? 'error' : 'info');
        seen.add(n.id);
      });
      freshUnread.forEach((n) => seen.add(n.id));
      sessionStorage.setItem('dx_seen_notifs', JSON.stringify([...seen]));
    }
  } catch {
    // ignore background polling errors
  }
}
