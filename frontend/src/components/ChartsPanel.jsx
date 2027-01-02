import {
  Area,
  Bar,
  Cell,
  ComposedChart,
  Pie,
  PieChart,
  ReferenceLine,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from 'recharts';
import {
  FACILITY_SPLIT,
  RISK_BANDS,
  THRESHOLD_SCHEMATIC,
} from '../data/systemData';

function WarmTooltip({ active, payload, label }) {
  if (!active || !payload?.length) return null;
  return (
    <div className="rounded-sm border border-[#34404a] bg-[#161b20] px-3 py-2 text-xs shadow-lg">
      {label && (
        <p className="font-mono-data mb-1 text-[10px] uppercase tracking-[0.06em] text-[#76828c]">
          {label}
        </p>
      )}
      {payload.map((entry) => (
        <p
          key={entry.name}
          className="font-mono-data flex items-center justify-between gap-4 text-[11px] text-[#d4dae0]"
        >
          <span className="flex items-center gap-1.5 text-[#9aa5af]">
            <span
              className="inline-block h-1.5 w-1.5 rounded-full"
              style={{ backgroundColor: entry.color }}
            />
            {entry.name}
          </span>
          <span>{entry.value}</span>
        </p>
      ))}
    </div>
  );
}

export default function CoreChartsRow() {
  return (
    <div className="grid gap-4 xl:grid-cols-12">
      {/* CORE DETAIL 01: Facility Network */}
      <section
        id="network"
        className="scroll-mt-18 flex flex-col rounded-sm border border-[#2c353d] bg-[#1b2126] xl:col-span-5"
      >
        <div className="flex items-center justify-between border-b border-[#232b32] px-4 py-3">
          <div className="flex items-center gap-2">
            <span className="font-mono-data text-[10px] text-[#8399a8]">01</span>
            <h2 className="text-[13px] font-semibold text-[#d4dae0]">
              Facility Network
            </h2>
          </div>
          <span className="font-mono-data text-[10px] text-[#76828c]">
            Chennai District
          </span>
        </div>

        <div className="flex flex-1 flex-col justify-between gap-5 p-4">
          <div className="flex flex-wrap items-center gap-5 sm:flex-nowrap">
            <div className="relative h-[156px] w-[156px] shrink-0">
              <ResponsiveContainer width="100%" height="100%">
                <PieChart>
                  <Pie
                    data={FACILITY_SPLIT}
                    dataKey="count"
                    nameKey="name"
                    innerRadius={48}
                    outerRadius={70}
                    stroke="#1b2126"
                    strokeWidth={3}
                    paddingAngle={2}
                  >
                    {FACILITY_SPLIT.map((item) => (
                      <Cell key={item.name} fill={item.color} />
                    ))}
                  </Pie>
                  <Tooltip content={<WarmTooltip />} />
                </PieChart>
              </ResponsiveContainer>
              <div className="pointer-events-none absolute inset-0 flex flex-col items-center justify-center">
                <span className="font-mono-data text-2xl font-semibold leading-none text-[#d4dae0]">
                  16
                </span>
                <span className="font-mono-data mt-1 text-[9px] tracking-[0.08em] text-[#76828c]">
                  FACILITIES
                </span>
              </div>
            </div>

            <div className="flex-1 space-y-3.5">
              {FACILITY_SPLIT.map((item) => (
                <div key={item.name} className="space-y-1">
                  <div className="flex items-center justify-between text-xs">
                    <span className="flex items-center gap-2 font-semibold text-[#d4dae0]">
                      <span
                        className="h-2.5 w-2.5 rounded-xs"
                        style={{ backgroundColor: item.color }}
                      />
                      {item.name}
                    </span>
                    <span className="font-mono-data text-[#d4dae0]">
                      {item.count} <span className="text-[#76828c]">(50%)</span>
                    </span>
                  </div>
                  <p className="pl-4.5 text-[11px] text-[#76828c]">{item.fullName}</p>
                </div>
              ))}
            </div>
          </div>

          {/* 3 tight summary stats */}
          <div className="grid grid-cols-3 gap-2 border-t border-[#232b32] pt-3.5">
            <div className="rounded-xs bg-[#151a1f] px-3 py-2">
              <p className="text-[10px] text-[#76828c]">Roles</p>
              <p className="font-mono-data mt-0.5 text-sm font-semibold text-[#d4dae0]">
                4
              </p>
            </div>
            <div className="rounded-xs bg-[#151a1f] px-3 py-2">
              <p className="text-[10px] text-[#76828c]">Designations</p>
              <p className="font-mono-data mt-0.5 text-sm font-semibold text-[#d4dae0]">
                16
              </p>
            </div>
            <div className="rounded-xs bg-[#151a1f] px-3 py-2">
              <p className="text-[10px] text-[#76828c]">Alerts</p>
              <p className="font-mono-data mt-0.5 text-sm font-semibold text-[#8399a8]">
                In-App
              </p>
            </div>
          </div>
        </div>
      </section>

      {/* CORE DETAIL 02: Medicine Demand & Stock-Risk Model */}
      <section
        id="demand"
        className="scroll-mt-18 flex flex-col rounded-sm border border-[#2c353d] bg-[#1b2126] xl:col-span-7"
      >
        <div className="flex flex-wrap items-center justify-between gap-2 border-b border-[#232b32] px-4 py-3">
          <div className="flex items-center gap-2">
            <span className="font-mono-data text-[10px] text-[#8399a8]">02</span>
            <h2 className="text-[13px] font-semibold text-[#d4dae0]">
              Medicine Demand & Risk Thresholds
            </h2>
          </div>
          <span className="font-mono-data rounded-sm border border-[#2c353d] bg-[#151a1f] px-2 py-0.5 text-[10px] text-[#9aa5af]">
            90D → 30D · SCHEMATIC
          </span>
        </div>

        <div className="flex-1 px-3 pt-4 pb-2">
          <div className="h-[205px] w-full">
            <ResponsiveContainer width="100%" height="100%">
              <ComposedChart
                data={THRESHOLD_SCHEMATIC}
                margin={{ top: 10, right: 48, left: -16, bottom: 0 }}
              >
                <defs>
                  <linearGradient id="steelStockFill" x1="0" y1="0" x2="0" y2="1">
                    <stop offset="5%" stopColor="#8399a8" stopOpacity={0.22} />
                    <stop offset="95%" stopColor="#8399a8" stopOpacity={0.01} />
                  </linearGradient>
                </defs>
                <XAxis
                  dataKey="day"
                  tick={{ fill: '#76828c', fontSize: 10, fontFamily: 'JetBrains Mono' }}
                  axisLine={{ stroke: '#232b32' }}
                  tickLine={false}
                />
                <YAxis
                  domain={[0, 100]}
                  tick={{ fill: '#76828c', fontSize: 10, fontFamily: 'JetBrains Mono' }}
                  axisLine={false}
                  tickLine={false}
                />
                <Tooltip content={<WarmTooltip />} cursor={{ fill: '#222930', opacity: 0.5 }} />
                <ReferenceLine
                  y={75}
                  stroke="#8399a8"
                  strokeDasharray="3 3"
                  label={{
                    value: 'MAX',
                    position: 'right',
                    fill: '#8399a8',
                    fontSize: 9,
                    fontFamily: 'JetBrains Mono',
                  }}
                />
                <ReferenceLine
                  y={35}
                  stroke="#a38b62"
                  strokeDasharray="3 3"
                  label={{
                    value: 'REORDER',
                    position: 'right',
                    fill: '#a38b62',
                    fontSize: 9,
                    fontFamily: 'JetBrains Mono',
                  }}
                />
                <ReferenceLine
                  y={18}
                  stroke="#9c6a64"
                  strokeDasharray="3 3"
                  label={{
                    value: 'MIN',
                    position: 'right',
                    fill: '#9c6a64',
                    fontSize: 9,
                    fontFamily: 'JetBrains Mono',
                  }}
                />
                <Bar
                  dataKey="usage"
                  name="Daily Usage"
                  barSize={10}
                  radius={[1, 1, 0, 0]}
                >
                  {THRESHOLD_SCHEMATIC.map((entry) => (
                    <Cell
                      key={entry.day}
                      fill={entry.spike ? '#9c6a64' : '#2e3942'}
                    />
                  ))}
                </Bar>
                <Area
                  type="monotone"
                  dataKey="stock"
                  name="Usable Stock"
                  stroke="#8399a8"
                  strokeWidth={1.75}
                  fill="url(#steelStockFill)"
                  dot={false}
                  activeDot={{ r: 3.5, fill: '#d4dae0', stroke: '#8399a8' }}
                />
              </ComposedChart>
            </ResponsiveContainer>
          </div>
        </div>

        {/* Days-of-stock 4-tier bar */}
        <div className="border-t border-[#232b32] px-4 py-3.5">
          <div className="mb-2 flex items-center justify-between">
            <span className="font-mono-data text-[10px] uppercase tracking-[0.08em] text-[#76828c]">
              Days-of-Stock Risk Bands
            </span>
            <span className="font-mono-data text-[10px] text-[#76828c]">
              Spike &gt; 3× ADU
            </span>
          </div>
          <div className="flex h-2 w-full overflow-hidden rounded-xs bg-[#151a1f]">
            {RISK_BANDS.map((band) => (
              <div
                key={band.level}
                style={{ width: `${band.width}%`, backgroundColor: band.color }}
                title={`${band.level}: ${band.range}`}
              />
            ))}
          </div>
          <div className="mt-2.5 grid grid-cols-2 gap-2 sm:grid-cols-4">
            {RISK_BANDS.map((band) => (
              <div key={band.level} className="flex items-center gap-2">
                <span
                  className="h-2 w-2 shrink-0 rounded-xs"
                  style={{ backgroundColor: band.color }}
                />
                <span className="font-mono-data text-[10px] text-[#c2cad2]">
                  {band.level}
                </span>
                <span className="font-mono-data text-[10px] text-[#76828c]">
                  {band.range}
                </span>
              </div>
            ))}
          </div>
        </div>
      </section>
    </div>
  );
}
