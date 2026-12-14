async function initNotificationsPage() {
  const ready = await initAppShell('notifications');
  if (!ready) return;

  document.getElementById('markAllReadBtn')?.addEventListener('click', async () => {
    try {
      await api.patch('/api/notifications/read-all');
      showToast('All notifications marked as read', 'success');
      await loadNotifications();
    } catch (err) {
      showToast(err.message, 'error');
    }
  });

  await loadNotifications();
}

async function loadNotifications() {
  try {
    const list = await api.get('/api/notifications');
    const container = document.getElementById('notificationsList');
    if (!list || list.length === 0) {
      container.innerHTML = `<div class="card empty-state">You have no deadline alerts right now.</div>`;
      return;
    }

    container.innerHTML = list.map((n) => `
      <div class="notif-item ${n.read ? '' : 'unread'}">
        <div>
          <div style="display:flex;align-items:center;gap:0.5rem;margin-bottom:0.25rem;">
            <strong>${escapeHtml(n.title)}</strong>
            ${n.type === 'OVERDUE' ? '<span class="badge badge-critical">Overdue</span>' : '<span class="badge badge-pending">Reminder</span>'}
          </div>
          <p style="margin-bottom:0.35rem;">${escapeHtml(n.message)}</p>
          <small style="color:var(--text-muted);">${formatDateTime(n.createdAt)}</small>
        </div>
        ${!n.read ? `<button type="button" class="btn btn-secondary btn-sm" onclick="markNotifRead(${n.id})">Mark read</button>` : '<span style="font-size:0.82rem;color:var(--text-muted);">Read</span>'}
      </div>
    `).join('');
  } catch (err) {
    showToast(err.message, 'error');
  }
}

async function markNotifRead(id) {
  try {
    await api.patch(`/api/notifications/${id}/read`);
    await loadNotifications();
  } catch (err) {
    showToast(err.message, 'error');
  }
}

document.addEventListener('DOMContentLoaded', initNotificationsPage);
