function initAuthPage() {
  const savedTheme = localStorage.getItem('dx_theme') || 'dark';
  document.documentElement.setAttribute('data-theme', savedTheme);
  if (window.lucide) lucide.createIcons();

  const loginForm = document.getElementById('loginForm');
  const otpForm = document.getElementById('otpForm');
  const fillDemoBtn = document.getElementById('fillDemoBtn');
  let pendingOtpEmail = '';

  if (fillDemoBtn) {
    fillDemoBtn.addEventListener('click', () => {
      document.getElementById('email').value = 'student@deadlinex.edu';
      document.getElementById('password').value = 'Student@2026';
    });
  }

  document.getElementById('backToLoginBtn')?.addEventListener('click', () => {
    otpForm?.classList.add('hidden');
    loginForm?.classList.remove('hidden');
    document.getElementById('authError')?.classList.add('hidden');
  });

  if (loginForm) {
    loginForm.addEventListener('submit', async (e) => {
      e.preventDefault();
      const btn = loginForm.querySelector('button[type="submit"]');
      const errBox = document.getElementById('authError');
      errBox.classList.add('hidden');
      btn.disabled = true;
      btn.textContent = 'Checking credentials...';

      const email = document.getElementById('email').value.trim();

      try {
        const res = await api.post('/api/auth/login', {
          email,
          password: document.getElementById('password').value
        });

        if (res.otpRequired) {
          pendingOtpEmail = email;
          loginForm.classList.add('hidden');
          otpForm.classList.remove('hidden');
          const info = document.getElementById('otpInfo');
          info.textContent = res.devOtp
            ? `${res.message} Code: ${res.devOtp}`
            : res.message;
          document.getElementById('otpCode').value = res.devOtp || '';
          document.getElementById('otpCode').focus();
          return;
        }

        api.setSession(res.user);
        if (res.user?.themePreference) {
          localStorage.setItem('dx_theme', res.user.themePreference);
        }
        window.location.href = 'dashboard.html';
      } catch (err) {
        errBox.textContent = err.message;
        errBox.classList.remove('hidden');
      } finally {
        btn.disabled = false;
        btn.textContent = 'Log in';
      }
    });
  }

  if (otpForm) {
    otpForm.addEventListener('submit', async (e) => {
      e.preventDefault();
      const btn = otpForm.querySelector('button[type="submit"]');
      const errBox = document.getElementById('authError');
      errBox.classList.add('hidden');
      btn.disabled = true;
      btn.textContent = 'Verifying...';

      try {
        const res = await api.post('/api/auth/verify-login-otp', {
          email: pendingOtpEmail || document.getElementById('email').value.trim(),
          otp: document.getElementById('otpCode').value.trim()
        });
        api.setSession(res.user);
        if (res.user?.themePreference) {
          localStorage.setItem('dx_theme', res.user.themePreference);
        }
        window.location.href = 'dashboard.html';
      } catch (err) {
        errBox.textContent = err.message;
        errBox.classList.remove('hidden');
        btn.disabled = false;
        btn.textContent = 'Verify & Log in';
      }
    });
  }

  const registerForm = document.getElementById('registerForm');
  if (registerForm) {
    registerForm.addEventListener('submit', async (e) => {
      e.preventDefault();
      const btn = registerForm.querySelector('button[type="submit"]');
      const errBox = document.getElementById('authError');
      errBox.classList.add('hidden');

      const password = document.getElementById('password').value;
      const confirmPassword = document.getElementById('confirmPassword').value;
      if (password !== confirmPassword) {
        errBox.textContent = 'Password and confirm password do not match.';
        errBox.classList.remove('hidden');
        return;
      }

      btn.disabled = true;
      btn.textContent = 'Creating account...';

      try {
        const res = await api.post('/api/auth/register', {
          fullName: document.getElementById('fullName').value.trim(),
          email: document.getElementById('email').value.trim(),
          password,
          confirmPassword,
          collegeName: document.getElementById('collegeName').value.trim() || null
        });
        api.setSession(res.user);
        window.location.href = 'dashboard.html';
      } catch (err) {
        errBox.textContent = err.message;
        errBox.classList.remove('hidden');
        btn.disabled = false;
        btn.textContent = 'Create account';
      }
    });
  }
}

document.addEventListener('DOMContentLoaded', initAuthPage);
