import { Clock, Menu } from 'lucide-react';

export default function TopBar({ onMenuOpen }) {
  return (
    <header className="sticky top-0 z-20 flex h-14 items-center justify-between gap-3 border-b border-[#2c353d] bg-[#161b20]/95 px-4 backdrop-blur-xs sm:px-6">
      <div className="flex min-w-0 items-center gap-3">
        <button
          type="button"
          onClick={onMenuOpen}
          aria-label="Open navigation menu"
          className="flex h-8 w-8 shrink-0 cursor-pointer items-center justify-center rounded-sm border border-[#2c353d] text-[#9aa5af] hover:border-[#8399a8]/70 hover:text-[#d4dae0] lg:hidden"
        >
          <Menu className="h-4 w-4" />
        </button>

        <div className="flex items-center gap-2 truncate text-[13px]">
          <span className="font-semibold tracking-[0.04em] text-[#d4dae0] lg:hidden">
            ORCHESTRIQ
          </span>
          <span className="hidden text-[#76828c] lg:inline">ORCHESTRIQ</span>
          <span className="hidden text-[#3b4752] lg:inline">/</span>
          <span className="truncate font-medium text-[#c2cad2]">
            District Healthcare Operations
          </span>
        </div>
      </div>

      <div className="flex shrink-0 items-center gap-2">
        <span className="font-mono-data hidden items-center gap-1.5 rounded-sm border border-[#2c353d] bg-[#1b2126] px-2.5 py-1 text-[11px] text-[#8399a8] sm:inline-flex">
          <Clock className="h-3 w-3" />
          <span>IST · 00:00 Daily Run</span>
        </span>
      </div>
    </header>
  );
}
