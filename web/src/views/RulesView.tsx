import React, { useState } from 'react';
import { Play, Plus, Trash2, Workflow } from 'lucide-react';
import { GoalItem, RuleItem } from '../types';
import { api } from '../api';
import { useTheme } from '../context/ThemeContext';
import { GlassCard } from '../components/GlassCard';

interface RulesViewProps {
  rules: RuleItem[];
  goals: GoalItem[];
  onRefresh: () => void;
  onToast: (msg: string) => void;
}

export function RulesView({ rules, goals, onRefresh, onToast }: RulesViewProps) {
  const { isDark } = useTheme();
  const [name, setName] = useState('');
  const [triggerType, setTriggerType] = useState('ON_INCOME_ADDED');
  const [thresholdValue, setThresholdValue] = useState('0');
  const [actionType, setActionType] = useState('ALLOCATE_GOAL_PCT');
  const [targetId, setTargetId] = useState(goals[0]?.id || '');
  const [actionParam, setActionParam] = useState('15');

  const handleAdd = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!name.trim()) return;
    await api.createRule({
      name: name.trim(),
      triggerType,
      thresholdValue: Number(thresholdValue) || 0,
      actionType,
      targetId,
      actionParam: Number(actionParam) || 15,
      enabled: true,
    });
    setName('');
    onToast('Otomasyon kuralı eklendi.');
    onRefresh();
  };

  const handleEvaluate = async () => {
    const res = await api.evaluateRules();
    onToast(`${res.evaluated} kural tarandı • ${res.triggered} kural tetiklendi.`);
    onRefresh();
  };

  const inputCls = `px-3 py-2 rounded-xl border text-[13px] outline-none ${
    isDark
      ? 'bg-slate-950/70 border-white/10 text-slate-100'
      : 'bg-white border-slate-200 text-slate-900'
  }`;

  return (
    <div className="space-y-4">
      {/* Builder Card */}
      <GlassCard>
        <div className="flex flex-wrap items-center justify-between gap-2 mb-4">
          <div className="flex items-center gap-2 text-[13px] font-semibold text-slate-400">
            <Workflow size={16} className="text-sky-400" />
            <span>Yeni No-Code Otomasyon Kuralı Oluştur</span>
          </div>
          <button
            onClick={handleEvaluate}
            className="inline-flex items-center gap-1.5 px-3.5 py-1.5 rounded-xl bg-sky-500 hover:bg-sky-400 text-white text-xs font-semibold shadow"
          >
            <Play size={13} /> Kuralları Şimdi Değerlendir
          </button>
        </div>

        <form onSubmit={handleAdd} className="grid grid-cols-1 md:grid-cols-6 gap-3">
          <input
            value={name}
            onChange={(e) => setName(e.target.value)}
            placeholder="Kural adı (örn: Maaş %15 Hedef)"
            className={`${inputCls} md:col-span-2`}
          />
          <select value={triggerType} onChange={(e) => setTriggerType(e.target.value)} className={inputCls}>
            <option value="ON_INCOME_ADDED" className={isDark ? 'bg-slate-900' : 'bg-white'}>Gelir Eklendiğinde</option>
            <option value="ON_BILL_SPIKE" className={isDark ? 'bg-slate-900' : 'bg-white'}>Fatura Ort. Aşım (%)</option>
            <option value="ON_BILL_OVERDUE" className={isDark ? 'bg-slate-900' : 'bg-white'}>Gecikmiş Fatura</option>
          </select>
          <select value={actionType} onChange={(e) => setActionType(e.target.value)} className={inputCls}>
            <option value="ALLOCATE_GOAL_PCT" className={isDark ? 'bg-slate-900' : 'bg-white'}>Kumbaraya % Aktar</option>
            <option value="TIGHTEN_DAILY_LIMIT_PCT" className={isDark ? 'bg-slate-900' : 'bg-white'}>Günlük Limiti % Sıkılaştır</option>
            <option value="NOTIFY_URGENT" className={isDark ? 'bg-slate-900' : 'bg-white'}>Acil Uyarı Üret</option>
          </select>
          <input
            value={actionParam}
            onChange={(e) => setActionParam(e.target.value)}
            placeholder="Oran (%)"
            className={`${inputCls} tabular-nums`}
          />
          <button
            type="submit"
            className="inline-flex items-center justify-center gap-1.5 px-4 py-2 rounded-xl bg-emerald-600 hover:bg-emerald-500 text-white text-xs font-semibold"
          >
            <Plus size={14} /> Kural Ekle
          </button>
        </form>
      </GlassCard>

      {/* Rules List */}
      <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
        {rules.map((r) => (
          <GlassCard key={r.id} hoverable>
            <div className="flex items-start justify-between gap-3">
              <div>
                <div className="font-bold text-[14px]">{r.name}</div>
                <div className="text-[12px] text-sky-400 font-medium mt-1">{r.triggerDisplay}</div>
                <div className="text-[12px] text-emerald-400 font-medium">{r.actionDisplay}</div>
                <div className="text-[11px] text-slate-500 mt-2">
                  Tetiklenme: {r.fireCount} kez {r.lastFired ? `• Son: ${r.lastFired}` : ''}
                </div>
              </div>
              <div className="flex items-center gap-2 shrink-0">
                <button
                  onClick={async () => {
                    await api.toggleRule(r.id);
                    onRefresh();
                  }}
                  className={`px-2.5 py-1 rounded-full text-[11px] font-bold border ${
                    r.enabled
                      ? 'bg-emerald-500/15 border-emerald-400/30 text-emerald-400'
                      : 'bg-slate-500/15 border-slate-500/30 text-slate-400'
                  }`}
                >
                  {r.enabled ? 'Aktif' : 'Pasif'}
                </button>
                <button
                  onClick={async () => {
                    await api.deleteRule(r.id);
                    onRefresh();
                  }}
                  className="p-1.5 rounded-lg text-slate-400 hover:text-rose-400 hover:bg-rose-500/10"
                >
                  <Trash2 size={14} />
                </button>
              </div>
            </div>
          </GlassCard>
        ))}
      </div>
    </div>
  );
}
