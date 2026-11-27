import { Navigate, Outlet, Route, Routes, useLocation } from 'react-router-dom';
import { useAuth } from './auth/AuthContext';
import Header from './components/Header';
import DashboardPage from './pages/DashboardPage';
import LoginPage from './pages/LoginPage';
import PolicyPage from './pages/PolicyPage';
import RegisterPage from './pages/RegisterPage';

function SignedInLayout() {
  const { current } = useAuth();
  const location = useLocation();
  if (!current) {
    return <Navigate to="/login" replace state={{ from: location.pathname + location.search }} />;
  }
  return (
    <>
      <Header />
      <main className="page">
        <Outlet />
      </main>
    </>
  );
}

export default function App() {
  return (
    <Routes>
      <Route path="/login" element={<LoginPage />} />
      <Route element={<SignedInLayout />}>
        <Route path="/dashboard" element={<DashboardPage />} />
        <Route path="/register/:productCode" element={<RegisterPage />} />
        <Route path="/policies/:policyNumber" element={<PolicyPage />} />
      </Route>
      <Route path="*" element={<Navigate to="/dashboard" replace />} />
    </Routes>
  );
}
