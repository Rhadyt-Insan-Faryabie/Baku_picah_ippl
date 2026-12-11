import axios from 'axios';

const api = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL || 'http://localhost:8000/api',
  headers: { 'Content-Type': 'application/json' },
});

// Attach bearer token if an admin is logged in.
api.interceptors.request.use((config) => {
  const token = localStorage.getItem('bp_admin_token');
  if (token) {
    config.headers.Authorization = `Bearer ${token}`;
  }
  return config;
});

api.interceptors.response.use(
  (response) => response,
  (error) => {
    if (error.response && error.response.status === 401 && window.location.pathname !== '/login') {
      localStorage.removeItem('bp_admin_token');
      localStorage.removeItem('bp_admin_user');
      window.location.href = '/login';
    }
    return Promise.reject(error);
  },
);

export default api;
