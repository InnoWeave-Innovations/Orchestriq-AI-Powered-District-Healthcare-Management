import { BrowserRouter, Navigate, Route, Routes } from 'react-router-dom';
import { AuthProvider } from './context/AuthContext';
import ProtectedRoute from './components/ProtectedRoute';
import LandingPage from './pages/LandingPage';
import LoginPage from './pages/LoginPage';
import RoleDashboardPage from './pages/RoleDashboardPage';
import { ROLE_ROUTES } from './utils/roleRoutes';

export default function App() {
  return (
    <BrowserRouter>
      <AuthProvider>
        <Routes>
          <Route path="/" element={<LandingPage />} />
          <Route path="/login" element={<LoginPage />} />

          <Route
            path={ROLE_ROUTES.DISTRICT_ADMIN}
            element={
              <ProtectedRoute allowedRole="DISTRICT_ADMIN">
                <RoleDashboardPage />
              </ProtectedRoute>
            }
          />
          <Route
            path={ROLE_ROUTES.HOSPITAL_ADMIN}
            element={
              <ProtectedRoute allowedRole="HOSPITAL_ADMIN">
                <RoleDashboardPage />
              </ProtectedRoute>
            }
          />
          <Route
            path={ROLE_ROUTES.HOSPITAL_STAFF}
            element={
              <ProtectedRoute allowedRole="HOSPITAL_STAFF">
                <RoleDashboardPage />
              </ProtectedRoute>
            }
          />
          <Route
            path={ROLE_ROUTES.DOCTOR}
            element={
              <ProtectedRoute allowedRole="DOCTOR">
                <RoleDashboardPage />
              </ProtectedRoute>
            }
          />

          <Route path="*" element={<Navigate to="/" replace />} />
        </Routes>
      </AuthProvider>
    </BrowserRouter>
  );
}
