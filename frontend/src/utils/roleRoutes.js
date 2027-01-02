export const ROLE_ROUTES = {
  DISTRICT_ADMIN: '/dashboard/district-admin',
  HOSPITAL_ADMIN: '/dashboard/hospital-admin',
  HOSPITAL_STAFF: '/dashboard/hospital-staff',
  DOCTOR: '/dashboard/doctor',
};

export const ROLE_LABELS = {
  DISTRICT_ADMIN: 'District Administrator',
  HOSPITAL_ADMIN: 'Hospital Administrator',
  HOSPITAL_STAFF: 'Hospital Staff',
  DOCTOR: 'Doctor',
};

export function normalizeRole(role) {
  return typeof role === 'string' ? role.trim().toUpperCase() : '';
}

export function getDashboardPath(role) {
  const key = normalizeRole(role);
  return ROLE_ROUTES[key] ?? null;
}

export function getRoleLabel(role) {
  const key = normalizeRole(role);
  return ROLE_LABELS[key] ?? (role || 'Unknown Role');
}
