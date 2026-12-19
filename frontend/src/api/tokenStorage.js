const TOKEN_KEY = 'jobtrack_auth_token';
const ROLE_KEY = 'jobtrack_auth_role';

// sessionStorage keeps the token and UI role hint across refreshes in the current tab
// while clearing them automatically when the tab/browser closes.
// Authorization is always enforced server-side from the signed JWT role claim.
// (For maximum XSS hardening in production, prefer HttpOnly; Secure; SameSite cookies.)
export function getAuthToken() {
  try {
    return window.sessionStorage.getItem(TOKEN_KEY);
  } catch {
    return null;
  }
}

export function setAuthToken(token) {
  try {
    if (token) {
      window.sessionStorage.setItem(TOKEN_KEY, token);
    } else {
      window.sessionStorage.removeItem(TOKEN_KEY);
    }
  } catch {
    // Ignore storage quota/privacy-mode errors gracefully
  }
}

export function getAuthRole() {
  try {
    return window.sessionStorage.getItem(ROLE_KEY);
  } catch {
    return null;
  }
}

export function setAuthRole(role) {
  try {
    if (role) {
      window.sessionStorage.setItem(ROLE_KEY, role);
    } else {
      window.sessionStorage.removeItem(ROLE_KEY);
    }
  } catch {
    // Ignore storage quota/privacy-mode errors gracefully
  }
}

export function setAuthSession(token, role) {
  setAuthToken(token);
  setAuthRole(role);
}

export function clearAuthToken() {
  setAuthToken(null);
  setAuthRole(null);
}

export function clearAuthSession() {
  clearAuthToken();
}
