import { Navigate } from 'react-router-dom';
import { Loader2 } from 'lucide-react';
import { useAuth } from '../context/AuthContext';
import { getDashboardPath, normalizeRole } from '../utils/roleRoutes';

export default function ProtectedRoute({ allowedRole, children }) {
  const { isAuthenticated, isVerifying, user } = useAuth();

  if (isVerifying) {
    return (
      <div className="flex min-h-screen items-center justify-center bg-[#14181c] text-[#9aa5af]">
        <div className="flex items-center gap-2.5 text-sm">
          <Loader2 className="h-4 w-4 animate-spin text-[#8399a8]" />
          <span className="font-mono-data text-xs">Verifying session...</span>
        </div>
      </div>
    );
  }

  if (!isAuthenticated || !user) {
    return <Navigate to="/login" replace />;
  }

  const userRole = normalizeRole(user.role);
  if (allowedRole && userRole !== allowedRole) {
    const redirectPath = getDashboardPath(userRole) || '/login';
    return <Navigate to={redirectPath} replace />;
  }

  return children;
}
