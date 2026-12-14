const API_BASE = (window.location.protocol === 'file:' || window.location.port === '5500')
  ? 'http://localhost:8080'
  : '';

let refreshPromise = null;

const api = {
  setSession(user) {
    if (user) {
      localStorage.setItem('dx_user', JSON.stringify(user));
    }
  },

  clearSession() {
    localStorage.removeItem('dx_token');
    localStorage.removeItem('dx_user');
  },

  getUser() {
    try {
      const raw = localStorage.getItem('dx_user');
      return raw ? JSON.parse(raw) : null;
    } catch {
      return null;
    }
  },

  async tryRefreshToken() {
    if (!refreshPromise) {
      refreshPromise = fetch(`${API_BASE}/api/auth/refresh`, {
        method: 'POST',
        credentials: 'include'
      })
        .then(async (res) => {
          if (!res.ok) return false;
          const data = await res.json();
          if (data?.user) this.setSession(data.user);
          return true;
        })
        .catch(() => false)
        .finally(() => {
          refreshPromise = null;
        });
    }
    return refreshPromise;
  },

  async logout() {
    try {
      await fetch(`${API_BASE}/api/auth/logout`, {
        method: 'POST',
        credentials: 'include'
      });
    } finally {
      this.clearSession();
      window.location.href = 'login.html';
    }
  },

  async request(path, options = {}, retried = false) {
    const headers = { 'Content-Type': 'application/json', ...(options.headers || {}) };

    const res = await fetch(`${API_BASE}${path}`, {
      ...options,
      credentials: 'include',
      headers
    });

    if (res.status === 401 || res.status === 403) {
      const isAuthEndpoint = path.startsWith('/api/auth/login')
        || path.startsWith('/api/auth/register')
        || path.startsWith('/api/auth/refresh');
      if (!isAuthEndpoint && !retried) {
        const refreshed = await this.tryRefreshToken();
        if (refreshed) {
          return this.request(path, options, true);
        }
      }
      if (!isAuthEndpoint) {
        this.clearSession();
        window.location.href = 'login.html';
        throw new Error('Session expired. Please log in again.');
      }
    }

    if (res.status === 204) {
      return null;
    }

    const text = await res.text();
    let data = null;
    try {
      data = text ? JSON.parse(text) : null;
    } catch {
      data = { message: text };
    }

    if (!res.ok) {
      const detail = data?.fieldErrors
        ? Object.values(data.fieldErrors).join(', ')
        : (data?.message || `Request failed (${res.status})`);
      throw new Error(detail);
    }

    return data;
  },

  get(path) {
    return this.request(path, { method: 'GET' });
  },

  post(path, body) {
    return this.request(path, { method: 'POST', body: JSON.stringify(body ?? {}) });
  },

  put(path, body) {
    return this.request(path, { method: 'PUT', body: JSON.stringify(body ?? {}) });
  },

  patch(path, body) {
    return this.request(path, {
      method: 'PATCH',
      body: body !== undefined ? JSON.stringify(body) : undefined
    });
  },

  delete(path) {
    return this.request(path, { method: 'DELETE' });
  }
};
