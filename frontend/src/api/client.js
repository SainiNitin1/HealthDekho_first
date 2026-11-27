import axios from 'axios';

const TOKEN_KEY = 'hd.session';

export const session = {
  read() {
    try {
      const raw = sessionStorage.getItem(TOKEN_KEY);
      if (!raw) return null;
      const saved = JSON.parse(raw);
      return new Date(saved.expiresAt) > new Date() ? saved : null;
    } catch {
      return null;
    }
  },
  write(value) {
    sessionStorage.setItem(TOKEN_KEY, JSON.stringify(value));
  },
  clear() {
    sessionStorage.removeItem(TOKEN_KEY);
  },
};

const http = axios.create({ baseURL: '/api', timeout: 40000 });

http.interceptors.request.use((config) => {
  const current = session.read();
  if (current) {
    config.headers.Authorization = `Bearer ${current.accessToken}`;
  }
  return config;
});

let onUnauthorized = () => {};
export function setUnauthorizedHandler(handler) {
  onUnauthorized = handler;
}

http.interceptors.response.use(
  (response) => response,
  (error) => {
    const isLogin = error.config?.url?.includes('/auth/login');
    if (error.response?.status === 401 && !isLogin) {
      onUnauthorized();
    }
    return Promise.reject(error);
  },
);

/** Turns any failed call into one sentence a customer can read. */
export function errorMessage(error, fallback = 'Something went wrong. Please try again.') {
  if (error.response?.data?.message) return error.response.data.message;
  if (error.code === 'ECONNABORTED') return 'The server took too long to respond. Please try again.';
  if (!error.response) return 'Cannot reach the server. Check your connection and try again.';
  return fallback;
}

export const api = {
  login: (email, password) => http.post('/auth/login', { email, password }).then((r) => r.data),
  me: () => http.get('/customers/me').then((r) => r.data),
  myPolicies: () => http.get('/policies').then((r) => r.data),
  policy: (policyNumber) => http.get(`/policies/${encodeURIComponent(policyNumber)}`).then((r) => r.data),
  availableProducts: () => http.get('/products/available').then((r) => r.data),
  registrationPreview: (productCode, startDate) =>
    http
      .get(`/products/${encodeURIComponent(productCode)}/registration-preview`, { params: { startDate } })
      .then((r) => r.data),
  registerPolicy: (body) => http.post('/policies', body).then((r) => r.data),
  recommend: (body) => http.post('/recommendations', body).then((r) => r.data),
};
