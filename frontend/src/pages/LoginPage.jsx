import { useEffect, useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import {
  AlertCircle,
  ArrowLeft,
  Eye,
  EyeOff,
  Loader2,
  Lock,
  LogIn,
  ShieldCheck,
} from 'lucide-react';
import { useAuth } from '../context/AuthContext';
import { getDashboardPath } from '../utils/roleRoutes';

export default function LoginPage() {
  const navigate = useNavigate();
  const { isAuthenticated, isVerifying, login, user } = useAuth();

  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [showPassword, setShowPassword] = useState(false);
  const [isSubmitting, setIsSubmitting] = useState(false);
  const [error, setError] = useState('');

  // If a valid session already exists, redirect straight to the role dashboard
  useEffect(() => {
    if (!isVerifying && isAuthenticated && user?.role) {
      const target = getDashboardPath(user.role);
      if (target) {
        navigate(target, { replace: true });
      }
    }
  }, [isAuthenticated, isVerifying, user, navigate]);

  const handleSubmit = async (event) => {
    event.preventDefault();
    setError('');

    const trimmedEmail = email.trim();
    if (!trimmedEmail || !password) {
      setError('Please enter both your email address and password.');
      return;
    }

    setIsSubmitting(true);

    try {
      const loggedInUser = await login({
        email: trimmedEmail,
        password,
      });

      const targetPath = getDashboardPath(loggedInUser.role);
      if (!targetPath) {
        setError(`Unsupported account role: ${loggedInUser.role || 'unknown'}.`);
        return;
      }

      navigate(targetPath, { replace: true });
    } catch (err) {
      setError(err?.message || 'Authentication failed. Please try again.');
    } finally {
      setIsSubmitting(false);
    }
  };

  return (
    <div className="flex min-h-screen flex-col bg-[#14181c] text-[#d4dae0]">
      {/* Minimal top strip */}
      <header className="flex h-14 items-center justify-between border-b border-[#2c353d] bg-[#161b20] px-5 sm:px-8">
        <Link
          to="/"
          className="inline-flex items-center gap-2 text-xs font-medium text-[#9aa5af] transition-colors hover:text-[#d4dae0]"
        >
          <ArrowLeft className="h-3.5 w-3.5" />
          <span>Back to Overview</span>
        </Link>

        <span className="font-mono-data text-[10px] uppercase tracking-[0.12em] text-[#76828c]">
          Chennai District · Internal Access
        </span>
      </header>

      {/* Main split sign-in shell */}
      <main className="flex flex-1 items-center justify-center p-4 sm:p-8">
        <div className="grid w-full max-w-[880px] overflow-hidden rounded-sm border border-[#2c353d] bg-[#1b2126] md:grid-cols-12">
          {/* Left subtle identity panel */}
          <aside className="relative flex flex-col justify-between border-b border-[#2c353d] bg-[#161b20] p-7 md:col-span-5 md:border-r md:border-b-0 md:p-8">
            {/* Subtle structural grid accent */}
            <svg
              aria-hidden="true"
              className="pointer-events-none absolute right-0 bottom-0 h-40 w-40 opacity-[0.07]"
              viewBox="0 0 160 160"
              fill="none"
            >
              <path
                d="M0 40H160M0 80H160M0 120H160M40 0V160M80 0V160M120 0V160"
                stroke="#8399a8"
                strokeWidth="1"
              />
              <rect x="80" y="80" width="40" height="40" fill="#8399a8" />
            </svg>

            <div>
              <div className="flex items-center gap-2.5">
                <span className="flex h-8 w-8 items-center justify-center rounded-sm border border-[#323f49] bg-[#1b2126] text-[#8399a8]">
                  <svg
                    width="15"
                    height="15"
                    viewBox="0 0 16 16"
                    fill="none"
                    aria-hidden="true"
                  >
                    <rect x="6.5" y="1.5" width="3" height="13" fill="currentColor" />
                    <rect x="1.5" y="6.5" width="13" height="3" fill="currentColor" />
                  </svg>
                </span>
                <div className="leading-none">
                  <p className="text-sm font-semibold tracking-[0.08em] text-[#d4dae0]">
                    ORCHESTRIQ
                  </p>
                  <p className="font-mono-data mt-1 text-[9px] tracking-[0.12em] text-[#76828c]">
                    DISTRICT OPS
                  </p>
                </div>
              </div>

              <h1 className="mt-8 text-xl font-semibold leading-snug tracking-[-0.015em] text-[#e1e6eb]">
                Healthcare Staff Sign-In
              </h1>
              <p className="mt-2.5 text-[13px] leading-relaxed text-[#9aa5af]">
                Access your assigned district or facility workspace using your
                registered account credentials.
              </p>
            </div>

            <div className="relative z-10 mt-8 space-y-2.5 border-t border-[#232b32] pt-5 text-[11px] text-[#76828c]">
              <div className="flex items-center gap-2">
                <ShieldCheck className="h-3.5 w-3.5 shrink-0 text-[#8399a8]" />
                <span>Role &amp; facility scoped routing</span>
              </div>
              <div className="flex items-center gap-2">
                <Lock className="h-3.5 w-3.5 shrink-0 text-[#8399a8]" />
                <span>JWT session · revoked on logout</span>
              </div>
            </div>
          </aside>

          {/* Right clean form panel — Email & Password only */}
          <section className="flex flex-col justify-center p-7 md:col-span-7 md:p-10">
            <div className="mb-6">
              <p className="font-mono-data text-[10px] uppercase tracking-[0.12em] text-[#8399a8]">
                Authentication
              </p>
              <h2 className="mt-1.5 text-lg font-semibold text-[#e1e6eb]">
                Sign in to your account
              </h2>
            </div>

            {error && (
              <div
                role="alert"
                className="mb-5 flex items-start gap-2.5 rounded-sm border border-[#593c38] bg-[#241918] px-3.5 py-2.5 text-xs leading-relaxed text-[#dfb3ad]"
              >
                <AlertCircle className="mt-0.5 h-4 w-4 shrink-0 text-[#b87c74]" />
                <span>{error}</span>
              </div>
            )}

            <form onSubmit={handleSubmit} className="space-y-4" noValidate>
              <div>
                <label
                  htmlFor="email"
                  className="mb-1.5 block text-xs font-medium text-[#c2cad2]"
                >
                  Email address
                </label>
                <input
                  id="email"
                  name="email"
                  type="email"
                  autoComplete="email"
                  required
                  value={email}
                  onChange={(e) => setEmail(e.target.value)}
                  disabled={isSubmitting}
                  placeholder="name@orchestriq.gov.in"
                  className="w-full rounded-sm border border-[#2c353d] bg-[#14181c] px-3.5 py-2.5 text-sm text-[#e1e6eb] placeholder-[#58636d] transition-colors focus:border-[#8399a8] focus:outline-none disabled:opacity-60"
                />
              </div>

              <div>
                <label
                  htmlFor="password"
                  className="mb-1.5 block text-xs font-medium text-[#c2cad2]"
                >
                  Password
                </label>
                <div className="relative">
                  <input
                    id="password"
                    name="password"
                    type={showPassword ? 'text' : 'password'}
                    autoComplete="current-password"
                    required
                    value={password}
                    onChange={(e) => setPassword(e.target.value)}
                    disabled={isSubmitting}
                    placeholder="Enter your password"
                    className="w-full rounded-sm border border-[#2c353d] bg-[#14181c] py-2.5 pr-10 pl-3.5 text-sm text-[#e1e6eb] placeholder-[#58636d] transition-colors focus:border-[#8399a8] focus:outline-none disabled:opacity-60"
                  />
                  <button
                    type="button"
                    onClick={() => setShowPassword((prev) => !prev)}
                    aria-label={showPassword ? 'Hide password' : 'Show password'}
                    className="absolute inset-y-0 right-0 flex w-10 cursor-pointer items-center justify-center text-[#76828c] transition-colors hover:text-[#d4dae0]"
                  >
                    {showPassword ? (
                      <EyeOff className="h-4 w-4" />
                    ) : (
                      <Eye className="h-4 w-4" />
                    )}
                  </button>
                </div>
              </div>

              <button
                type="submit"
                disabled={isSubmitting}
                className="mt-2 inline-flex w-full cursor-pointer items-center justify-center gap-2 rounded-sm border border-[#8399a8] bg-[#8399a8] px-5 py-2.5 text-sm font-semibold text-[#14181c] transition-colors hover:border-[#95aab8] hover:bg-[#95aab8] disabled:cursor-not-allowed disabled:opacity-65"
              >
                {isSubmitting ? (
                  <>
                    <Loader2 className="h-4 w-4 animate-spin" />
                    <span>Authenticating...</span>
                  </>
                ) : (
                  <>
                    <LogIn className="h-4 w-4" />
                    <span>Sign In</span>
                  </>
                )}
              </button>
            </form>

            <p className="mt-6 border-t border-[#232b32] pt-4 text-[11px] text-[#64707a]">
              Accounts are provisioned by District or Hospital Administrators.
            </p>
          </section>
        </div>
      </main>

      <footer className="flex flex-wrap items-center justify-between gap-2 border-t border-[#2c353d] bg-[#161b20] px-5 py-3 text-[11px] text-[#76828c] sm:px-8">
        <span className="font-mono-data">ORCHESTRIQ · Staff Portal</span>
        <span className="font-mono-data">Chennai District · 8 PHCs + 8 CHCs</span>
      </footer>
    </div>
  );
}
