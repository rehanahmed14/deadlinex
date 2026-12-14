async function initProfilePage() {
  const ready = await initAppShell('profile');
  if (!ready) return;

  try {
    const [profile, availability] = await Promise.all([
      api.get('/api/auth/me'),
      api.get('/api/planner/availability')
    ]);

    document.getElementById('pfFullName').value = profile.fullName || '';
    document.getElementById('pfEmail').value = profile.email || '';
    document.getElementById('pfCollege').value = profile.collegeName || '';
    document.getElementById('pfDailyHours').value = profile.dailyStudyHours ?? 4.0;
    document.getElementById('pfTheme').value = profile.themePreference || 'dark';
    document.getElementById('pfWhatsappNumber').value = profile.whatsappNumber || '';
    document.getElementById('pfWhatsappEnabled').checked = Boolean(profile.whatsappEnabled);

    renderAvailabilityTable(availability);
  } catch (err) {
    showToast(err.message, 'error');
  }

  document.getElementById('profileForm')?.addEventListener('submit', async (e) => {
    e.preventDefault();
    try {
      const updated = await api.put('/api/auth/me', {
        fullName: document.getElementById('pfFullName').value.trim(),
        collegeName: document.getElementById('pfCollege').value.trim() || null,
        dailyStudyHours: parseFloat(document.getElementById('pfDailyHours').value),
        themePreference: document.getElementById('pfTheme').value,
        whatsappNumber: document.getElementById('pfWhatsappNumber').value.trim() || '',
        whatsappEnabled: document.getElementById('pfWhatsappEnabled').checked
      });
      localStorage.setItem('dx_user', JSON.stringify(updated));
      applyTheme(updated.themePreference);
      document.getElementById('topbarUserName').textContent = updated.fullName;
      showToast('Profile settings saved', 'success');
    } catch (err) {
      showToast(err.message, 'error');
    }
  });

  document.getElementById('testWhatsappBtn')?.addEventListener('click', async () => {
    try {
      const res = await api.post('/api/notifications/test-whatsapp', {});
      showToast(res.message, 'success');
    } catch (err) {
      showToast(err.message, 'error');
    }
  });

  document.getElementById('availabilityForm')?.addEventListener('submit', async (e) => {
    e.preventDefault();
    const rows = [...document.querySelectorAll('.avail-row')].map((row) => ({
      dayOfWeek: row.dataset.day,
      availableMinutes: parseInt(row.querySelector('.avail-mins').value, 10),
      preferredStartTime: row.querySelector('.avail-start').value,
      preferredEndTime: row.querySelector('.avail-end').value,
      active: row.querySelector('.avail-active').checked
    }));

    try {
      await api.put('/api/planner/availability', rows);
      showToast('Weekly study availability saved', 'success');
    } catch (err) {
      showToast(err.message, 'error');
    }
  });
}

function renderAvailabilityTable(items) {
  const container = document.getElementById('availabilityRows');
  if (!container) return;
  container.innerHTML = items.map((item) => `
    <div class="avail-row form-row" data-day="${item.dayOfWeek}" style="grid-template-columns:120px 1fr 1fr 1fr 80px;align-items:center;margin-bottom:0.65rem;">
      <strong>${item.dayOfWeek.charAt(0) + item.dayOfWeek.slice(1).toLowerCase()}</strong>
      <input type="number" class="form-control avail-mins" min="0" max="960" value="${item.availableMinutes}" aria-label="${item.dayOfWeek} minutes">
      <input type="time" class="form-control avail-start" value="${item.preferredStartTime.slice(0, 5)}" aria-label="${item.dayOfWeek} start time">
      <input type="time" class="form-control avail-end" value="${item.preferredEndTime.slice(0, 5)}" aria-label="${item.dayOfWeek} end time">
      <label style="display:flex;align-items:center;gap:0.4rem;">
        <input type="checkbox" class="avail-active" ${item.active ? 'checked' : ''}> Active
      </label>
    </div>
  `).join('');
}

document.addEventListener('DOMContentLoaded', initProfilePage);
