import React from 'react';
import {
  Zap,
  Flame,
  Droplets,
  Home,
  Wifi,
  Smartphone,
  Layers,
} from 'lucide-react';

export const CATEGORY_COLORS: Record<string, string> = {
  ELEKTRIK: '#EAB308',
  SU: '#06B6D4',
  DOGALGAZ: '#F97316',
  INTERNET: '#3B82F6',
  TELEFON: '#8B5CF6',
  KIRA: '#EC4899',
  DIGER: '#10B981',
};

export function CategoryIcon({
  category,
  color,
  size = 16,
  badgeSize = 'md',
}: {
  category: string;
  color?: string;
  size?: number;
  badgeSize?: 'sm' | 'md';
}) {
  const hex = color || CATEGORY_COLORS[category] || '#10B981';

  const IconComp = (() => {
    switch (category) {
      case 'ELEKTRIK':
        return Zap;
      case 'DOGALGAZ':
        return Flame;
      case 'SU':
        return Droplets;
      case 'KIRA':
        return Home;
      case 'INTERNET':
        return Wifi;
      case 'TELEFON':
        return Smartphone;
      default:
        return Layers;
    }
  })();

  const boxClass = badgeSize === 'sm' ? 'w-7 h-7 rounded-lg' : 'w-8 h-8 rounded-xl';

  return (
    <span
      className={`inline-flex shrink-0 items-center justify-center ${boxClass}`}
      style={{
        backgroundColor: `${hex}1F`,
        border: `1px solid ${hex}40`,
        color: hex,
      }}
    >
      <IconComp size={size} strokeWidth={2} />
    </span>
  );
}
