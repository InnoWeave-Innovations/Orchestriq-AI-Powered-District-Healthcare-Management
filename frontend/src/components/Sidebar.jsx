import { BarChart3, Building2, GitBranch, X } from 'lucide-react';

const NAV_ITEMS = [
  { id: 'network', label: 'Facility Network', icon: Building2 },
  { id: 'demand', label: 'Demand Model', icon: BarChart3 },
  { id: 'workflows', label: 'Workflows', icon: GitBranch },
];

export default function Sidebar({ activeSection, onSelect, mobileOpen, onClose }) {
  const navContent = (
    <div className="flex h-full flex-col bg-[#161b20]">
      {/* Brand mark */}
      <div className="flex h-14 shrink-0 items-center justify-between border-b border-[#2c353d] px-4">
        <a href="#top" onClick={onClose} className="flex items-center gap-2.5">
          <span className="flex h-7 w-7 items-center justify-center rounded-sm border border-[#323f49] bg-[#1b2126] text-[#8399a8]">
            <svg width="14" height="14" viewBox="0 0 16 16" fill="none" aria-hidden="true">
              <rect x="6.5" y="1.5" width="3" height="13" fill="currentColor" />
              <rect x="1.5" y="6.5" width="13" height="3" fill="currentColor" />
            </svg>
          </span>
          <div className="leading-none">
            <p className="text-[13px] font-semibold tracking-[0.06em] text-[#d4dae0]">
              ORCHESTRIQ
            </p>
            <p className="font-mono-data mt-1 text-[9px] tracking-[0.1em] text-[#76828c]">
              STAFF PORTAL
            </p>
          </div>
        </a>

        <button
          type="button"
          onClick={onClose}
          aria-label="Close navigation"
          className="flex h-7 w-7 cursor-pointer items-center justify-center rounded-sm text-[#76828c] hover:bg-[#222930] hover:text-[#d4dae0] lg:hidden"
        >
          <X className="h-4 w-4" />
        </button>
      </div>

      {/* 3 core sections */}
      <nav aria-label="Core sections" className="flex-1 space-y-0.5 p-3">
        <p className="font-mono-data mb-2 px-2.5 text-[10px] uppercase tracking-[0.12em] text-[#64707a]">
          Core Overview
        </p>
        {NAV_ITEMS.map((item) => {
          const Icon = item.icon;
          const isActive = activeSection === item.id;
          return (
            <a
              key={item.id}
              href={`#${item.id}`}
              onClick={() => {
                onSelect(item.id);
                onClose();
              }}
              className={`flex items-center gap-2.5 rounded-sm border px-2.5 py-2 text-[13px] font-medium transition-colors ${
                isActive
                  ? 'border-[#33404a] bg-[#222930] text-[#d4dae0]'
                  : 'border-transparent text-[#9aa5af] hover:bg-[#1c2329] hover:text-[#d4dae0]'
              }`}
            >
              <Icon
                className={`h-4 w-4 shrink-0 ${
                  isActive ? 'text-[#8399a8]' : 'text-[#64707a]'
                }`}
              />
              <span>{item.label}</span>
            </a>
          );
        })}
      </nav>

      {/* Bottom district meta */}
      <div className="border-t border-[#2c353d] p-3">
        <div className="rounded-sm border border-[#232b32] bg-[#1b2126] p-3">
          <div className="flex items-center justify-between">
            <span className="font-mono-data text-[10px] uppercase tracking-[0.08em] text-[#76828c]">
              District
            </span>
            <span className="flex items-center gap-1.5 text-[10px] text-[#8399a8]">
              <span className="h-1.5 w-1.5 rounded-full bg-[#8399a8]" />
              Internal
            </span>
          </div>
          <p className="mt-1.5 text-xs font-medium text-[#d4dae0]">
            Chennai District, TN
          </p>
          <p className="font-mono-data mt-0.5 text-[11px] text-[#76828c]">
            8 PHCs · 8 CHCs
          </p>
        </div>
      </div>
    </div>
  );

  return (
    <>
      <aside className="fixed inset-y-0 left-0 z-30 hidden w-56 border-r border-[#2c353d] lg:block">
        {navContent}
      </aside>

      {mobileOpen && (
        <div className="fixed inset-0 z-50 lg:hidden">
          <div
            className="absolute inset-0 bg-black/60"
            onClick={onClose}
            aria-hidden="true"
          />
          <aside className="relative h-full w-60 border-r border-[#2c353d]">
            {navContent}
          </aside>
        </div>
      )}
    </>
  );
}
