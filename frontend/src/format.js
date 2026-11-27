const money = new Intl.NumberFormat('en-IN', { style: 'currency', currency: 'INR', minimumFractionDigits: 2 });
const day = new Intl.DateTimeFormat('en-IN', { day: '2-digit', month: 'short', year: 'numeric' });

export const formatMoney = (value) => (value == null ? '—' : money.format(value));

// Dates arrive as yyyy-MM-dd; build a local date so the day never shifts with the time zone.
export function formatDate(value) {
  if (!value) return '—';
  const [y, m, d] = value.split('-').map(Number);
  return day.format(new Date(y, m - 1, d));
}

export function todayIso() {
  const now = new Date();
  const local = new Date(now.getTime() - now.getTimezoneOffset() * 60000);
  return local.toISOString().slice(0, 10);
}

const FREQUENCY = { MONTHLY: 'Monthly', QUARTERLY: 'Quarterly', HALF_YEARLY: 'Half-yearly', YEARLY: 'Yearly' };
const TYPE = { LIFE: 'Life', HEALTH: 'Health', MOTOR: 'Motor' };

export const frequencyLabel = (value) => FREQUENCY[value] ?? value;
export const typeLabel = (value) => TYPE[value] ?? value;

export function termLabel(months) {
  if (months % 12 === 0) return `${months / 12} ${months === 12 ? 'year' : 'years'}`;
  return `${months} months`;
}
