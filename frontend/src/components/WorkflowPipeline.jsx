import { useState } from 'react';
import { ChevronRight } from 'lucide-react';
import { WORKFLOW_PIPELINES } from '../data/systemData';

export default function WorkflowPipeline() {
  const [activeId, setActiveId] = useState(WORKFLOW_PIPELINES[0].id);
  const current =
    WORKFLOW_PIPELINES.find((wf) => wf.id === activeId) ?? WORKFLOW_PIPELINES[0];

  return (
    <section
      id="workflows"
      className="scroll-mt-18 rounded-sm border border-[#2c353d] bg-[#1b2126]"
    >
      <div className="flex flex-wrap items-center justify-between gap-3 border-b border-[#232b32] px-4 py-3">
        <div className="flex items-center gap-2.5">
          <span className="font-mono-data text-[10px] text-[#8399a8]">03</span>
          <h2 className="text-[13px] font-semibold text-[#d4dae0]">
            Operational Workflows
          </h2>
          <span className="font-mono-data rounded-sm border border-[#2c353d] bg-[#151a1f] px-2 py-0.5 text-[10px] text-[#8399a8]">
            {current.tag}
          </span>
        </div>

        <div
          role="tablist"
          aria-label="Operational workflows"
          className="flex flex-wrap gap-1 rounded-sm border border-[#232b32] bg-[#14181c] p-0.5"
        >
          {WORKFLOW_PIPELINES.map((wf) => {
            const active = wf.id === current.id;
            return (
              <button
                key={wf.id}
                type="button"
                role="tab"
                aria-selected={active}
                onClick={() => setActiveId(wf.id)}
                className={`cursor-pointer rounded-xs px-2.5 py-1 text-[11px] font-medium transition-colors ${
                  active
                    ? 'bg-[#252e36] text-[#d4dae0]'
                    : 'text-[#76828c] hover:text-[#c2cad2]'
                }`}
              >
                {wf.label}
              </button>
            );
          })}
        </div>
      </div>

      <div role="tabpanel" className="overflow-x-auto p-4">
        <div className="flex min-w-[700px] items-stretch gap-1.5">
          {current.stages.map((stage, idx) => (
            <div key={stage.step} className="flex flex-1 items-center gap-1.5">
              <div className="flex h-full flex-1 flex-col justify-between rounded-sm border border-[#2c353d] bg-[#161b20] p-3">
                <div className="flex items-center justify-between gap-2">
                  <span className="font-mono-data text-[10px] text-[#8399a8]">
                    {stage.step}
                  </span>
                  <span className="font-mono-data rounded-xs bg-[#222930] px-1.5 py-0.5 text-[9px] text-[#9aa5af]">
                    {stage.actor}
                  </span>
                </div>
                <p className="mt-2.5 text-[13px] font-semibold text-[#d4dae0]">
                  {stage.name}
                </p>
                <p className="mt-0.5 text-[11px] text-[#76828c]">{stage.detail}</p>
              </div>
              {idx < current.stages.length - 1 && (
                <ChevronRight
                  className="h-4 w-4 shrink-0 text-[#3d4b57]"
                  aria-hidden="true"
                />
              )}
            </div>
          ))}
        </div>
      </div>
    </section>
  );
}
