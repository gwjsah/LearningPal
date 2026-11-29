import React, { createContext, useContext, useState, useEffect, useCallback } from 'react';
import { authService } from '../services/authService';
import { studentService } from '../services/studentService';

// shortcut: JWT stored in localStorage for dev convenience; upgrade to HttpOnly SameSite=Strict cookies with reverse proxy for production XSS defense.
const TOKEN_KEY = 'learningpal_token';

function clearClientSessionArtifacts() {
  try {
    sessionStorage.clear();
    localStorage.removeItem('learningpal_last_path');
    localStorage.removeItem('learningpal_redirect');
    localStorage.removeItem('learningpal_user');
    Object.keys(localStorage).forEach((key) => {
      if (key.startsWith('lp_attempt_draft_') || key.startsWith('learningpal_pal_ach_')) {
        localStorage.removeItem(key);
      }
    });
  } catch {
    // Ignore storage access errors in restricted iframe/browser modes
  }
}

const AuthContext = createContext(null);

export function AuthProvider({ children }) {
  const [user, setUser] = useState(null);
  const [token, setToken] = useState(() => localStorage.getItem(TOKEN_KEY));
  const [loading, setLoading] = useState(true);

  // Restore authenticated session on initial application load
  useEffect(() => {
    let isMounted = true;

    async function restoreSession() {
      const storedToken = localStorage.getItem(TOKEN_KEY);
      if (!storedToken) {
        if (isMounted) setLoading(false);
        return;
      }

      try {
        const currentUser = await authService.me();
        if (isMounted) {
          setUser(currentUser);
          setToken(storedToken);
        }
      } catch (err) {
        console.warn('Session restoration failed or token expired:', err.message);
        localStorage.removeItem(TOKEN_KEY);
        clearClientSessionArtifacts();
        if (isMounted) {
          setUser(null);
          setToken(null);
        }
      } finally {
        if (isMounted) setLoading(false);
      }
    }

    restoreSession();

    const handleStorageChange = (e) => {
      if (e.key === TOKEN_KEY || e.key === null) {
        const nextToken = localStorage.getItem(TOKEN_KEY);
        if (!nextToken) {
          setToken(null);
          setUser(null);
        } else {
          setToken(nextToken);
        }
      }
    };
    window.addEventListener('storage', handleStorageChange);

    return () => {
      isMounted = false;
      window.removeEventListener('storage', handleStorageChange);
    };
  }, []);

  /**
   * Logs in a user, saves token to localStorage, and updates state.
   */
  const login = useCallback(async ({ email, password }) => {
    const response = await authService.login({ email, password });
    if (response.token) {
      localStorage.setItem(TOKEN_KEY, response.token);
      setToken(response.token);
      setUser(response.user);
    }
    return response;
  }, []);

  /**
   * Registers a user.
   * Note: Students receive a token and are logged in immediately.
   * Teachers receive token=null and are NOT logged in (awaiting admin approval).
   */
  const signup = useCallback(async ({ fullName, email, institutionCode, password, role, palName, palStyle, palColor }) => {
    const response = await authService.signup({
      fullName,
      email,
      institutionCode,
      password,
      role,
      palName,
      palStyle,
      palColor,
    });
    if (response.token) {
      localStorage.setItem(TOKEN_KEY, response.token);
      setToken(response.token);
      setUser(response.user);
    }
    return response;
  }, []);

  /**
   * Updates the authenticated student's Pal mascot preferences and syncs AuthContext state.
   */
  const updatePal = useCallback(async ({ palName, palStyle, palColor, palEnabled, palQuietInQuiz, palAccessory }) => {
    const updatedUser = await studentService.updatePal({
      palName,
      palStyle,
      palColor,
      palEnabled,
      palQuietInQuiz,
      palAccessory,
    });
    setUser(updatedUser);
    return updatedUser;
  }, []);

  /**
   * Updates the authenticated user's display name and syncs AuthContext state.
   */
  const updateProfile = useCallback(async ({ fullName }) => {
    const updatedUser = await authService.updateProfile({ fullName });
    setUser(updatedUser);
    return updatedUser;
  }, []);

  /**
   * Clears token, user context, and any cached navigation/redirect artifacts.
   */
  const logout = useCallback(() => {
    localStorage.removeItem(TOKEN_KEY);
    clearClientSessionArtifacts();
    setToken(null);
    setUser(null);
  }, []);

  const value = {
    user,
    token,
    loading,
    isAuthenticated: !!token && !!user,
    login,
    signup,
    updatePal,
    updateProfile,
    logout,
  };

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth() {
  const context = useContext(AuthContext);
  if (!context) {
    throw new Error('useAuth must be used within an AuthProvider');
  }
  return context;
}

