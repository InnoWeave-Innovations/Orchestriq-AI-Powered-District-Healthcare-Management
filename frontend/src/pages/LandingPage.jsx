import { useState } from 'react';
import { LogIn, Shield, X } from 'lucide-react';
import Sidebar from '../components/Sidebar';
import TopBar from '../components/TopBar';
import CoreChartsRow from '../components/ChartsPanel';
import WorkflowPipeline from '../components/WorkflowPipeline';

export default function LandingPage() {
  const [activeSection, setActiveSection] = useState('network');
  const [mobileMenuOpen, setMobileMenuOpen] = useState(false);
  const [loginNotice, setLoginNotice] = useState(false);

  const handleLoginClick = () => {
    setLoginNotice(true);
  };

  return (
    <div id="top" className="min-h-screen bg-[#14181c] text-[#d4dae0]">
      <Sidebar
        activeSection={activeSection}
        onSelect={setActiveSection}
        mobileOpen={mobileMenuOpen}
        onClose={() => setMobileMenuOpen(false)}
      />

      <div className="flex min-h-screen flex-col lg:pl-56">
        <TopBar onMenuOpen={() => setMobileMenuOpen(true)} />

        <main className="mx-auto w-full max-w-[1400px] flex-1 space-y-4 p-4 sm:p-6">
          {/* Dominant centered Login panel — front & center, not buried in the corner */}
          <section
            aria-label="Staff sign-in"
            className="rounded-sm border border-[#2c353d] bg-[#1b2126] px-5 py-8 sm:px-8 sm:py-10"
          >
            <div className="mx-auto flex max-w-xl flex-col items-center text-center">
              <span className="font-mono-data inline-flex items-center gap-1.5 rounded-sm border border-[#323f49] bg-[#161b20] px-2.5 py-1 text-[10px] uppercase tracking-[0.12em] text-[#8399a8]">
                <Shield className="h-3 w-3" />
                Authorized Hospital Members Only
              </span>

              <h1 className="mt-4 text-2xl font-semibold tracking-[-0.02em] text-[#e1e6eb] sm:text-[1.75rem]">
                ORCHESTRIQ Staff Portal
              </h1>

              <p className="mt-1.5 text-sm text-[#9aa5af]">
                Chennai District Healthcare Management · 8 PHCs &amp; 8 CHCs
              </p>

              <button
                type="button"
                onClick={handleLoginClick}
                className="mt-6 inline-flex min-w-[220px] cursor-pointer items-center justify-center gap-2.5 rounded-sm border border-[#8399a8] bg-[#8399a8] px-8 py-3 text-sm font-semibold tracking-[0.01em] text-[#14181c] transition-colors hover:border-[#95aab8] hover:bg-[#95aab8]"
              >
                <LogIn className="h-4 w-4" />
                <span>Login</span>
              </button>

              {loginNotice && (
                <div
                  role="status"
                  aria-live="polite"
                  className="mt-4 flex items-center gap-3 rounded-sm border border-[#323f49] bg-[#151a1f] px-3.5 py-2 text-xs text-[#c2cad2]"
                >
                  <span>
                    Login page not created yet · reserved for{' '}
                    <code className="font-mono-data text-[11px] text-[#8399a8]">
                      POST /api/v1/auth/login
                    </code>
                  </span>
                  <button
                    type="button"
                    onClick={() => setLoginNotice(false)}
                    aria-label="Dismiss notice"
                    className="cursor-pointer rounded-xs p-0.5 text-[#76828c] hover:text-[#d4dae0]"
                  >
                    <X className="h-3.5 w-3.5" />
                  </button>
                </div>
              )}
            </div>
          </section>

          {/* 3 Core Details: 01 Facility Network, 02 Demand & Risk, 03 Workflows */}
          <CoreChartsRow />
          <WorkflowPipeline />
        </main>

        <footer className="mt-2 flex flex-wrap items-center justify-between gap-2 border-t border-[#2c353d] bg-[#161b20] px-4 py-3 text-[11px] text-[#76828c] sm:px-6">
          <p className="font-mono-data">ORCHESTRIQ · Internal Portal</p>
          <p className="font-mono-data">Chennai District · 8 PHCs + 8 CHCs</p>
        </footer>
      </div>
    </div>
  );
}
