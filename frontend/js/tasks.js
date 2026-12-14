let allTasks = [];
let editingTaskId = null;
let currentPage = 0;
const PAGE_SIZE = 10;

async function initTasksPage() {
  const ready = await initAppShell('tasks');
  if (!ready) return;

  setupTaskModal();
  setupFilters();

  const params = new URLSearchParams(window.location.search);
  if (params.get('action') === 'new') {
    openTaskModal();
  }

  await fetchAndRenderTasks();
}

async function fetchAndRenderTasks(page = currentPage) {
  currentPage = page;
  const query = document.getElementById('searchInput')?.value.trim() || '';
  const subject = document.getElementById('subjectFilter')?.value || '';
  const category = document.getElementById('categoryFilter')?.value || '';
  const status = document.getElementById('statusFilter')?.value || '';
  const sortBy = document.getElementById('sortSelect')?.value || 'priority';

  const qs = new URLSearchParams();
  if (query) qs.set('query', query);
  if (subject) qs.set('subject', subject);
  if (category) qs.set('category', category);
  if (status) qs.set('status', status);
  qs.set('sortBy', sortBy);
  qs.set('page', String(currentPage));
  qs.set('size', String(PAGE_SIZE));

  try {
    const paged = await api.get(`/api/tasks/paged?${qs.toString()}`);
    allTasks = paged.content || [];
    populateSubjectFilter(allTasks);
    renderTasks(allTasks);
    renderPagination(paged);
  } catch (err) {
    showToast(err.message, 'error');
  }
}

function renderPagination(paged) {
  const nav = document.getElementById('tasksPagination');
  if (!nav) return;
  if (!paged || paged.totalElements === 0) {
    nav.innerHTML = '';
    return;
  }
  const totalPages = Math.max(1, paged.totalPages);
  nav.innerHTML = `
    <span style="font-size:0.88rem;color:var(--text-secondary);">
      Page ${paged.page + 1} of ${totalPages} (${paged.totalElements} tasks)
    </span>
    <div style="display:flex;gap:0.5rem;">
      <button type="button" class="btn btn-secondary btn-sm" ${paged.first ? 'disabled' : ''} onclick="fetchAndRenderTasks(${paged.page - 1})">Previous</button>
      <button type="button" class="btn btn-secondary btn-sm" ${paged.last ? 'disabled' : ''} onclick="fetchAndRenderTasks(${paged.page + 1})">Next</button>
    </div>
  `;
}

function populateSubjectFilter(tasks) {
  const select = document.getElementById('subjectFilter');
  if (!select) return;
  const current = select.value;
  const subjects = [...new Set(tasks.map((t) => t.subject))].sort();
  if (select.options.length <= 1 && subjects.length > 0) {
    subjects.forEach((s) => {
      const opt = document.createElement('option');
      opt.value = s;
      opt.textContent = s;
      select.appendChild(opt);
    });
    select.value = current;
  }
}

function renderTasks(tasks) {
  const container = document.getElementById('tasksListContainer');
  if (!container) return;

  if (!tasks || tasks.length === 0) {
    container.innerHTML = `<div class="card empty-state">No tasks match your filters. Click "Add Task" to create one.</div>`;
    return;
  }

  container.innerHTML = tasks.map((t) => {
    const score = Math.round(t.priorityScore || 0);
    const barColor = t.priorityLevel === 'CRITICAL' ? 'var(--danger)'
      : t.priorityLevel === 'HIGH' ? 'var(--warning)'
      : t.priorityLevel === 'MEDIUM' ? 'var(--info)' : 'var(--text-muted)';

    return `
      <div class="task-card ${t.status === 'COMPLETED' ? 'is-completed' : ''}">
        <div>
          <div style="display:flex;align-items:center;gap:0.6rem;flex-wrap:wrap;">
            <strong style="font-size:1.03rem;">${escapeHtml(t.title)}</strong>
            ${priorityBadgeHtml(t.priorityLevel, t.priorityScore)}
            ${statusBadgeHtml(t.status)}
            ${t.overdue ? '<span class="badge badge-critical">Overdue</span>' : ''}
          </div>
          <div class="task-meta">
            <span>Subject: <strong>${escapeHtml(t.subject)}</strong></span>
            <span>Category: ${escapeHtml(t.category.replace('_', ' '))}</span>
            <span>Deadline: ${formatDateTime(t.deadline)}</span>
            <span>Est: ${formatDurationMinutes(t.estimatedMinutes)}</span>
            <span>Difficulty: ${escapeHtml(t.difficulty)}</span>
          </div>
        </div>
        <div class="task-actions">
          <div class="priority-meter" title="Priority score ${score}/100">
            <div class="progress-track">
              <div class="progress-fill" style="width:${score}%;background:${barColor};"></div>
            </div>
            <span class="tabular" style="font-size:0.82rem;color:var(--text-secondary);">${score}</span>
          </div>
          <button type="button" class="btn btn-secondary btn-sm" onclick="viewTaskDetails(${t.id})">Details</button>
          ${t.status !== 'COMPLETED' ? `
            <button type="button" class="btn btn-primary btn-sm" onclick="startTaskStudy(${t.id})">Study</button>
            <button type="button" class="btn btn-success btn-sm" onclick="completeTask(${t.id})">Complete</button>
          ` : ''}
          <button type="button" class="btn btn-secondary btn-sm" onclick="openEditTask(${t.id})">Edit</button>
          <button type="button" class="btn btn-danger btn-sm" onclick="deleteTask(${t.id})">Delete</button>
        </div>
      </div>
    `;
  }).join('');
}

function setupFilters() {
  ['searchInput', 'subjectFilter', 'categoryFilter', 'statusFilter', 'sortSelect'].forEach((id) => {
    const el = document.getElementById(id);
    if (!el) return;
    const evt = id === 'searchInput' ? 'input' : 'change';
    el.addEventListener(evt, () => fetchAndRenderTasks(0));
  });
}

function setupTaskModal() {
  const modal = document.getElementById('taskModal');
  const form = document.getElementById('taskForm');
  document.getElementById('openAddTaskBtn')?.addEventListener('click', () => openTaskModal());
  document.getElementById('closeTaskModalBtn')?.addEventListener('click', () => modal.classList.remove('open'));
  document.getElementById('closeDetailModalBtn')?.addEventListener('click', () => {
    document.getElementById('taskDetailModal').classList.remove('open');
  });

  form?.addEventListener('submit', async (e) => {
    e.preventDefault();
    const btn = form.querySelector('button[type="submit"]');
    btn.disabled = true;

    const payload = {
      title: document.getElementById('taskTitle').value.trim(),
      description: document.getElementById('taskDescription').value.trim() || null,
      subject: document.getElementById('taskSubject').value.trim(),
      category: document.getElementById('taskCategory').value,
      deadline: `${document.getElementById('taskDate').value}T${document.getElementById('taskTime').value}:00`,
      estimatedMinutes: parseInt(document.getElementById('taskMinutes').value, 10),
      difficulty: document.getElementById('taskDifficulty').value,
      status: document.getElementById('taskStatus').value
    };

    try {
      if (editingTaskId) {
        await api.put(`/api/tasks/${editingTaskId}`, payload);
        showToast('Task updated', 'success');
      } else {
        await api.post('/api/tasks', payload);
        showToast('Task created', 'success');
      }
      modal.classList.remove('open');
      await fetchAndRenderTasks();
    } catch (err) {
      showToast(err.message, 'error');
    } finally {
      btn.disabled = false;
    }
  });
}

function openTaskModal(task = null) {
  editingTaskId = task ? task.id : null;
  document.getElementById('taskModalTitle').textContent = task ? 'Edit Task' : 'Add Task';
  document.getElementById('taskTitle').value = task ? task.title : '';
  document.getElementById('taskDescription').value = task?.description || '';
  document.getElementById('taskSubject').value = task ? task.subject : '';
  document.getElementById('taskCategory').value = task ? task.category : 'ASSIGNMENT';
  if (task?.deadline) {
    const [d, t] = task.deadline.split('T');
    document.getElementById('taskDate').value = d;
    document.getElementById('taskTime').value = t.slice(0, 5);
  } else {
    document.getElementById('taskDate').value = new Date(Date.now() + 86400000).toISOString().slice(0, 10);
    document.getElementById('taskTime').value = '23:59';
  }
  document.getElementById('taskMinutes').value = task ? task.estimatedMinutes : 90;
  document.getElementById('taskDifficulty').value = task ? task.difficulty : 'MEDIUM';
  document.getElementById('taskStatus').value = task ? task.status : 'PENDING';
  document.getElementById('taskModal').classList.add('open');
  document.getElementById('taskTitle').focus();
}

function openEditTask(id) {
  const task = allTasks.find((t) => t.id === id);
  if (task) openTaskModal(task);
}

function viewTaskDetails(id) {
  const task = allTasks.find((t) => t.id === id);
  if (!task) return;
  const body = document.getElementById('taskDetailBody');
  body.innerHTML = `
    <p style="color:var(--text-primary);font-size:1.05rem;font-weight:600;">${escapeHtml(task.title)}</p>
    <p>${escapeHtml(task.description || 'No description provided.')}</p>
    <div class="formula-row"><span>Subject</span><strong>${escapeHtml(task.subject)}</strong></div>
    <div class="formula-row"><span>Category</span><strong>${escapeHtml(task.category.replace('_', ' '))}</strong></div>
    <div class="formula-row"><span>Deadline</span><strong>${formatDateTime(task.deadline)}</strong></div>
    <div class="formula-row"><span>Estimated Duration</span><strong>${formatDurationMinutes(task.estimatedMinutes)}</strong></div>
    <div class="formula-row"><span>Urgency Score (50%)</span><strong>${task.urgencyScore} / 100</strong></div>
    <div class="formula-row"><span>Difficulty Score (20%)</span><strong>${task.difficultyScore} / 100</strong></div>
    <div class="formula-row"><span>Time Requirement Score (30%)</span><strong>${task.timeRequirementScore} / 100</strong></div>
    <div class="formula-row"><span>Final Priority Score</span><strong>${task.priorityScore} (${task.priorityLevel})</strong></div>
  `;
  document.getElementById('taskDetailModal').classList.add('open');
}

async function completeTask(id) {
  try {
    await api.patch(`/api/tasks/${id}/complete`);
    showToast('Task marked completed', 'success');
    await fetchAndRenderTasks();
  } catch (err) {
    showToast(err.message, 'error');
  }
}

async function deleteTask(id) {
  if (!confirm('Delete this task permanently?')) return;
  try {
    await api.delete(`/api/tasks/${id}`);
    showToast('Task deleted', 'success');
    await fetchAndRenderTasks();
  } catch (err) {
    showToast(err.message, 'error');
  }
}

async function startTaskStudy(id) {
  try {
    await api.post('/api/sessions/start', { taskId: id, notes: 'Focused task session' });
    showToast('Study timer started for task', 'success');
    await refreshStudyTimerWidget();
  } catch (err) {
    showToast(err.message, 'error');
  }
}

document.addEventListener('DOMContentLoaded', initTasksPage);
