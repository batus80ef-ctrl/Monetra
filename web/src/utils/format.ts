const trCurrency = new Intl.NumberFormat('tr-TR', {
  minimumFractionDigits: 2,
  maximumFractionDigits: 2,
});

const trPercent = new Intl.NumberFormat('tr-TR', {
  minimumFractionDigits: 1,
  maximumFractionDigits: 1,
});

export function formatCurrency(amount: number, privacy = false): string {
  if (privacy) return '••••• ₺';
  const safe = Number.isFinite(amount) ? amount : 0;
  return `${trCurrency.format(safe)} ₺`;
}

export function formatCompactCurrency(amount: number, privacy = false): string {
  if (privacy) return '••• ₺';
  const abs = Math.abs(amount);
  const sign = amount < 0 ? '-' : '';
  if (abs >= 1_000_000) return `${sign}${trPercent.format(abs / 1_000_000)}M ₺`;
  if (abs >= 1000) return `${sign}${Math.round(abs / 1000)}k ₺`;
  return `${sign}${Math.round(abs)} ₺`;
}

export function formatPercent(pct: number): string {
  const safe = Number.isFinite(pct) ? pct : 0;
  return `%${trPercent.format(safe)}`;
}

export function formatSignedPercent(pct: number): string {
  const safe = Number.isFinite(pct) ? pct : 0;
  const abs = trPercent.format(Math.abs(safe));
  if (safe > 0) return `+%${abs}`;
  if (safe < 0) return `-%${abs}`;
  return `%${abs}`;
}
