import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { CheckCircle2, Loader2, LogOut } from 'lucide-react';
import { useAuth } from '../context/AuthContext';
import { getRoleLabel } from '../utils/roleRoutes';

export default function RoleDashboardPage() {
  const navigate = useNavigate();
  const { user, logout } = useAuth();
  const [isLoggingOut, setIsLoggingOut] = useState(false);

  const handleLogout = async () => {
    setIsLoggingOut(true);
    await logout();
    navigate('/login', { replace: true });
  };

  return (
    <div className="flex min-h-screen flex-col bg-[#14181c] text-[#d4dae0]">
      <header className="flex h-14 items-center justify-between border-b border-[#2c353d] bg-[#161b20] px-5 sm:px-8">
        <div className="flex items-center gap-2.5">
          <span className="flex h-7 w-7 items-center justify-center rounded-sm border border-[#323f49] bg-[#1b2126] text-[#8399a8]">
            <svg width="13" height="13" viewBox="0 0 16 16" fill="none" aria-hidden="true">
              <rect x="6.5" y="1.5" width="3" height="13" fill="currentColor" />
              <rect x="1.5" y="6.5" width="13" height="3" fill="currentColor" />
            </svg>
          </span>
          <span className="text-[13px] font-semibold tracking-[0.06em] text-[#d4dae0]">
            ORCHESTRIQ
          </span>
          <span className="text-[#3b4752]">/</span>
          <span className="text-xs text-[#9aa5af]">
            {getRoleLabel(user?.role)}
          </span>
        </div>

        <button
          type="button"
          onClick={handleLogout}
          disabled={isLoggingOut}
          className="inline-flex cursor-pointer items-center gap-2 rounded-sm border border-[#2c353d] bg-[#1b2126] px-3.5 py-1.5 text-xs font-medium text-[#c2cad2] transition-colors hover:border-[#8399a8] hover:text-[#e1e6eb] disabled:cursor-not-allowed disabled:opacity-60"
        >
          {isLoggingOut ? (
            <Loader2 className="h-3.5 w-3.5 animate-spin" />
          ) : (
            <LogOut className="h-3.5 w-3.5" />
          )}
          <span>Logout</span>
        </button>
      </header>

      <main className="flex flex-1 items-center justify-center p-5">
        <section className="w-full max-w-lg rounded-sm border border-[#2c353d] bg-[#1b2126]">
          <div className="flex items-center gap-2.5 border-b border-[#232b32] bg-[#161b20] px-6 py-4">
            <CheckCircle2 className="h-5 w-5 shrink-0 text-[#6f857f]" />
            <h1 className="text-base font-semibold text-[#e1e6eb]">
              User Authenticated Successfully
            </h1>
          </div>

          <dl className="divide-y divide-[#232b32] px-6">
            <div className="flex flex-col gap-1 py-4 sm:flex-row sm:items-center sm:justify-between">
              <dt className="text-xs text-[#76828c]">Name</dt>
              <dd className="text-sm font-medium text-[#e1e6eb]">
                {user?.fullName || '—'}
              </dd>
            </div>

            <div className="flex flex-col gap-1 py-4 sm:flex-row sm:items-center sm:justify-between">
              <dt className="text-xs text-[#76828c]">Role</dt>
              <dd className="font-mono-data inline-flex w-fit rounded-xs border border-[#323f49] bg-[#14181c] px-2.5 py-0.5 text-xs text-[#8399a8]">
                {user?.role || '—'}
              </dd>
            </div>

            <div className="flex flex-col gap-1 py-4 sm:flex-row sm:items-center sm:justify-between">
              <dt className="text-xs text-[#76828c]">User ID</dt>
              <dd className="font-mono-data break-all text-xs text-[#c2cad2] sm:text-right">
                {user?.userId || '—'}
              </dd>
            </div>
          </dl>
        </section>
      </main>
    </div>
  );
}
