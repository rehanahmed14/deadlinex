let calendarInstance = null;

async function initCalendarPage() {
  const ready = await initAppShell('calendar');
  if (!ready) return;

  document.getElementById('closeCalModalBtn')?.addEventListener('click', () => {
    document.getElementById('calendarEventModal').classList.remove('open');
  });

  try {
    const events = await api.get('/api/calendar');
    const calendarEl = document.getElementById('fullCalendar');
    if (!calendarEl || !window.FullCalendar) return;

    calendarInstance = new FullCalendar.Calendar(calendarEl, {
      initialView: 'dayGridMonth',
      headerToolbar: {
        left: 'prev,next today',
        center: 'title',
        right: 'dayGridMonth,timeGridWeek,timeGridDay'
      },
      height: 'auto',
      events: events.map((ev) => ({
        id: ev.id,
        title: ev.title,
        start: ev.start,
        end: ev.end,
        backgroundColor: ev.color,
        borderColor: ev.color,
        extendedProps: ev
      })),
      eventClick(info) {
        const p = info.event.extendedProps;
        const body = document.getElementById('calEventBody');
        body.innerHTML = `
          <p style="color:var(--text-primary);font-weight:600;font-size:1.05rem;">${escapeHtml(info.event.title)}</p>
          <div class="formula-row"><span>Type</span><strong>${escapeHtml(p.eventType.replace('_', ' '))}</strong></div>
          <div class="formula-row"><span>Subject</span><strong>${escapeHtml(p.subject)}</strong></div>
          <div class="formula-row"><span>Category</span><strong>${escapeHtml(p.category.replace('_', ' '))}</strong></div>
          <div class="formula-row"><span>Status</span><strong>${escapeHtml(p.status)}</strong></div>
          <div class="formula-row"><span>Priority</span><strong>${escapeHtml(p.priorityLevel)} (${Math.round(p.priorityScore || 0)})</strong></div>
          <div class="formula-row"><span>Duration</span><strong>${formatDurationMinutes(p.estimatedMinutes)}</strong></div>
        `;
        document.getElementById('calendarEventModal').classList.add('open');
      }
    });

    calendarInstance.render();
  } catch (err) {
    showToast(err.message, 'error');
  }
}

document.addEventListener('DOMContentLoaded', initCalendarPage);
