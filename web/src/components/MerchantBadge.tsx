import React from 'react';
import { Flame, Droplets, Zap, Wifi, Smartphone, Home, Building2, Tv } from 'lucide-react';

interface MerchantStyle {
  abbr: string;
  gradient: string;
  ring: string;
  Icon?: React.ComponentType<any>;
}

const KNOWN_MERCHANTS: { match: string[]; style: MerchantStyle }[] = [
  {
    match: ['igdaş', 'igdas', 'doğalgaz', 'dogalgaz', 'başkentgaz', 'izmirgaz'],
    style: {
      abbr: 'İG',
      gradient: 'from-orange-500 to-amber-500',
      ring: 'ring-orange-400/35',
      Icon: Flame,
    },
  },
  {
    match: ['iski', 'İskİ', 'aski', 'izsu', 'buski', 'su '],
    style: {
      abbr: 'İS',
      gradient: 'from-cyan-500 to-sky-500',
      ring: 'ring-cyan-400/35',
      Icon: Droplets,
    },
  },
  {
    match: ['ck ', 'boğaziçi', 'bogazici', 'enerjisa', 'bedaş', 'bedas', 'elektrik', 'ayedaş'],
    style: {
      abbr: 'CK',
      gradient: 'from-amber-400 to-yellow-500',
      ring: 'ring-yellow-400/40',
      Icon: Zap,
    },
  },
  {
    match: ['turknet', 'türknet', 'superonline', 'kablonet', 'ttnet', 'fiber'],
    style: {
      abbr: 'TN',
      gradient: 'from-blue-600 to-indigo-500',
      ring: 'ring-blue-400/35',
      Icon: Wifi,
    },
  },
  {
    match: ['turkcell', 'türkcell', 'vodafone', 'türk telekom', 'turk telekom', 'gsm'],
    style: {
      abbr: 'TC',
      gradient: 'from-violet-600 to-purple-500',
      ring: 'ring-violet-400/35',
      Icon: Smartphone,
    },
  },
  {
    match: ['kira', 'konut', 'ev ', 'apartman'],
    style: {
      abbr: 'KR',
      gradient: 'from-pink-600 to-rose-500',
      ring: 'ring-pink-400/35',
      Icon: Home,
    },
  },
  {
    match: ['aidat', 'site ', 'yönetim'],
    style: {
      abbr: 'AD',
      gradient: 'from-emerald-500 to-teal-500',
      ring: 'ring-emerald-400/35',
      Icon: Building2,
    },
  },
  {
    match: ['netflix', 'spotify', 'youtube', 'exxen', 'blutv', 'google ai', 'icloud'],
    style: {
      abbr: 'AB',
      gradient: 'from-rose-500 to-fuchsia-500',
      ring: 'ring-fuchsia-400/35',
      Icon: Tv,
    },
  },
];

export function MerchantBadge({
  title,
  fallbackColor,
}: {
  title: string;
  fallbackColor?: string;
}) {
  const lower = (title || '').toLowerCase();
  const matched = KNOWN_MERCHANTS.find((m) => m.match.some((k) => lower.includes(k)));

  if (matched) {
    const Icon = matched.style.Icon;
    return (
      <span
        className={`w-8 h-8 rounded-xl bg-gradient-to-br ${matched.style.gradient} ring-1 ${matched.style.ring} flex items-center justify-center text-white shadow-sm shrink-0`}
        title={title}
      >
        {Icon ? <Icon size={14} strokeWidth={2.2} /> : <span className="text-[11px] font-bold">{matched.style.abbr}</span>}
      </span>
    );
  }

  const words = (title || 'FT').trim().split(/\s+/);
  const initials =
    words.length >= 2
      ? `${words[0][0] || ''}${words[1][0] || ''}`.toUpperCase()
      : (title || 'FT').slice(0, 2).toUpperCase();

  return (
    <span
      className="w-8 h-8 rounded-xl flex items-center justify-center text-[11px] font-extrabold text-white shadow-sm ring-1 ring-white/20 shrink-0"
      style={{
        background: `linear-gradient(135deg, ${fallbackColor || '#3B82F6'}, #1E293B)`,
      }}
      title={title}
    >
      {initials}
    </span>
  );
}
