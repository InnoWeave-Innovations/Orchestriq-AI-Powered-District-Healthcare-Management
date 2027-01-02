export const FACILITY_SPLIT = [
  { name: 'PHC', fullName: 'Primary Health Centres', count: 8, color: '#8399a8' },
  { name: 'CHC', fullName: 'Community Health Centres', count: 8, color: '#6f857f' },
];

/* Illustrative schematic curve showing configured MAX / REORDER / MIN bands
   and >3x ADU spike rule — NOT live hospital inventory data. */
export const THRESHOLD_SCHEMATIC = [
  { day: 'D1', stock: 88, usage: 10 },
  { day: 'D10', stock: 82, usage: 11 },
  { day: 'D20', stock: 74, usage: 9 },
  { day: 'D30', stock: 63, usage: 12 },
  { day: 'D40', stock: 46, usage: 34, spike: true },
  { day: 'D50', stock: 37, usage: 10 },
  { day: 'D60', stock: 26, usage: 11 },
  { day: 'D70', stock: 16, usage: 10 },
  { day: 'D80', stock: 48, usage: 10 },
  { day: 'D90', stock: 58, usage: 11 },
];

export const RISK_BANDS = [
  { level: 'CRITICAL', range: '≤ 3d', width: 14, color: '#9c6a64' },
  { level: 'HIGH', range: '3–7d', width: 20, color: '#a38b62' },
  { level: 'MEDIUM', range: '7–15d', width: 28, color: '#6f857f' },
  { level: 'LOW', range: '> 15d', width: 38, color: '#8399a8' },
];

export const WORKFLOW_PIPELINES = [
  {
    id: 'transfer',
    label: 'Stock Transfer',
    tag: 'Batch-tracked',
    stages: [
      { step: '01', name: 'Request', actor: 'Authorized', detail: 'Ref # created' },
      { step: '02', name: 'Decision', actor: 'Approver', detail: 'Approve / Reject' },
      { step: '03', name: 'Dispatch', actor: 'Source', detail: 'Batch stock out' },
      { step: '04', name: 'Receipt', actor: 'Pharmacist', detail: 'Full / Partial / 0' },
      { step: '05', name: 'Reconcile', actor: 'Ledger', detail: 'STOCK_IN synced' },
    ],
  },
  {
    id: 'demand',
    label: 'Demand Run',
    tag: '00:00 IST',
    stages: [
      { step: '01', name: 'Trigger', actor: 'Cron / Admin', detail: 'Status: RUNNING' },
      { step: '02', name: 'History', actor: 'Daily Ledger', detail: '90d (min 7d)' },
      { step: '03', name: 'Forecast', actor: 'ADU Engine', detail: 'ADU × 30 days' },
      { step: '04', name: 'Risk & Spike', actor: 'Thresholds', detail: '> 3× ADU flag' },
      { step: '05', name: 'Complete', actor: 'Retry Policy', detail: 'Max 3× retry' },
    ],
  },
  {
    id: 'redistribution',
    label: 'Redistribution',
    tag: 'Decision-Support',
    stages: [
      { step: '01', name: 'Load Run', actor: 'District', detail: 'SUCCESS run only' },
      { step: '02', name: 'Donors', actor: 'Surplus', detail: 'Usable > MAX' },
      { step: '03', name: 'Recipients', actor: 'Shortage', detail: 'Usable < REORDER' },
      { step: '04', name: 'Match Qty', actor: 'Priority', detail: 'Critical first' },
      { step: '05', name: 'Review', actor: 'Admin', detail: 'No auto transfer' },
    ],
  },
  {
    id: 'beds',
    label: 'Bed Occupancy',
    tag: 'Facility Scope',
    stages: [
      { step: '01', name: 'Ward', actor: 'Admin', detail: 'Floor & status' },
      { step: '02', name: 'Register', actor: 'Staff', detail: '7 bed types' },
      { step: '03', name: 'Status', actor: 'Operations', detail: 'Avail / Maint / Blk' },
      { step: '04', name: 'Occupy', actor: 'Staff', detail: 'Start time logged' },
      { step: '05', name: 'Release', actor: 'Staff', detail: 'History updated' },
    ],
  },
  {
    id: 'doctors',
    label: 'Doctor Lifecycle',
    tag: '31d Window',
    stages: [
      { step: '01', name: 'Account', actor: 'Admin', detail: 'DOCTOR role' },
      { step: '02', name: 'Profile', actor: 'Registry', detail: 'Code + Reg. No.' },
      { step: '03', name: 'Assign', actor: 'Facility', detail: 'Specializations' },
      { step: '04', name: 'Schedule', actor: 'Weekly', detail: 'Effective dates' },
      { step: '05', name: 'Availability', actor: 'Net Time', detail: 'Schedule − Leave' },
    ],
  },
];
