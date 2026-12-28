import { useEffect, useState } from 'react';
import {
  Check,
  Copy,
  FastForward,
  Lock,
  RotateCcw,
  Shield,
  ShieldAlert,
  ShieldCheck,
  Trash2,
} from 'lucide-react';
import { startAlarmSound, stopAlarmSound } from '../lib/alarmSound';
import { ADB_SET_OWNER_COMMAND } from '../lib/projectFiles';
import { MathChallengeModal, MathChallengePurpose } from './MathChallengeModal';

interface SavedSession {
  id: string;
  subject: string;
  durationMinutes: number;
  completedAtMillis: number;
  formattedDate: string;
}

interface ActiveSession {
  isActive: boolean;
  subject: string;
  totalMinutes: number;
  startTimeMillis: number;
  endTimeMillis: number;
}

const STORAGE_HISTORY_KEY = 'studylock_sim_history_v1';
const STORAGE_ACTIVE_KEY = 'studylock_sim_active_v1';
const STORAGE_OWNER_KEY = 'studylock_sim_device_owner_v1';

function formatArabicDate(ms: number): string {
  try {
    return new Intl.DateTimeFormat('ar-EG', {
      year: 'numeric',
      month: '2-digit',
      day: '2-digit',
      hour: '2-digit',
      minute: '2-digit',
    }).format(new Date(ms));
  } catch {
    return new Date(ms).toLocaleString();
  }
}

function formatArabicClock(ms: number): string {
  try {
    return new Intl.DateTimeFormat('ar-EG', {
      hour: '2-digit',
      minute: '2-digit',
    }).format(new Date(ms));
  } catch {
    return new Date(ms).toLocaleTimeString();
  }
}

function formatTimerClock(ms: number): string {
  const totalSeconds = Math.max(0, Math.ceil(ms / 1000));
  const hours = Math.floor(totalSeconds / 3600);
  const minutes = Math.floor((totalSeconds % 3600) / 60);
  const seconds = totalSeconds % 60;
  const pad = (n: number) => String(n).padStart(2, '0');
  if (hours > 0) {
    return `${pad(hours)}:${pad(minutes)}:${pad(seconds)}`;
  }
  return `${pad(minutes)}:${pad(seconds)}`;
}

function loadHistory(): SavedSession[] {
  try {
    const raw = localStorage.getItem(STORAGE_HISTORY_KEY);
    if (!raw) return [];
    const parsed = JSON.parse(raw);
    return Array.isArray(parsed) ? parsed : [];
  } catch {
    return [];
  }
}

function loadActiveSession(): ActiveSession | null {
  try {
    const raw = localStorage.getItem(STORAGE_ACTIVE_KEY);
    if (!raw) return null;
    const parsed = JSON.parse(raw) as ActiveSession;
    return parsed?.isActive ? parsed : null;
  } catch {
    return null;
  }
}

function loadDeviceOwner(): boolean {
  try {
    const raw = localStorage.getItem(STORAGE_OWNER_KEY);
    return raw === null ? true : raw === 'true';
  } catch {
    return true;
  }
}

const ENFORCED_POLICIES = [
  {
    api: 'setLockTaskPackages()',
    label: 'تفعيل Lock Task الفوري بدون تأكيد',
  },
  {
    api: 'LOCK_TASK_FEATURE_NONE',
    label: 'إخفاء أزرار الرئيسية والرجوع والتطبيقات الأخيرة',
  },
  {
    api: 'setStatusBarDisabled(true)',
    label: 'منع سحب شريط الحالة والإشعارات',
  },
  {
    api: 'setKeyguardDisabled(true)',
    label: 'تعطيل شاشة القفل المؤقتة للنظام',
  },
  {
    api: 'DISALLOW_CREATE_WINDOWS',
    label: 'منع النوافذ المنبثقة وشاشات المكالمات فوق التطبيق',
  },
  {
    api: 'DISALLOW_SAFE_BOOT',
    label: 'منع تجاوز القفل عبر الوضع الآمن (Safe Boot)',
  },
  {
    api: 'BOOT_COMPLETED Receiver',
    label: 'فتح تلقائي واستكمال العداد بعد إعادة التشغيل',
  },
];

export function AndroidSimulator({ onOpenWorkflow }: { onOpenWorkflow: () => void }) {
  const [isDeviceOwner, setIsDeviceOwner] = useState<boolean>(loadDeviceOwner);
  const [history, setHistory] = useState<SavedSession[]>(loadHistory);
  const [activeSession, setActiveSession] = useState<ActiveSession | null>(loadActiveSession);

  const [subject, setSubject] = useState('');
  const [durationStr, setDurationStr] = useState('45');
  const [formError, setFormError] = useState('');
  const [showAdbBox, setShowAdbBox] = useState(false);
  const [copiedAdb, setCopiedAdb] = useState(false);

  const [nowMs, setNowMs] = useState(() => Date.now());
  const [extraMinutesStr, setExtraMinutesStr] = useState('15');
  const [extraError, setExtraError] = useState('');
  const [alarmActive, setAlarmActive] = useState(false);
  const [rebootStage, setRebootStage] = useState<'none' | 'shutting_down' | 'relaunching'>('none');
  const [toastMsg, setToastMsg] = useState('');

  const [mathModal, setMathModal] = useState<{ open: boolean; purpose: MathChallengePurpose }>({
    open: false,
    purpose: 'emergency_unlock',
  });

  // Sync localStorage
  useEffect(() => {
    try {
      localStorage.setItem(STORAGE_OWNER_KEY, String(isDeviceOwner));
    } catch {
      // ignore
    }
  }, [isDeviceOwner]);

  useEffect(() => {
    try {
      localStorage.setItem(STORAGE_HISTORY_KEY, JSON.stringify(history));
    } catch {
      // ignore
    }
  }, [history]);

  useEffect(() => {
    try {
      if (activeSession) {
        localStorage.setItem(STORAGE_ACTIVE_KEY, JSON.stringify(activeSession));
      } else {
        localStorage.removeItem(STORAGE_ACTIVE_KEY);
      }
    } catch {
      // ignore
    }
  }, [activeSession]);

  // Countdown tick while locked
  useEffect(() => {
    if (!activeSession) {
      stopAlarmSound();
      setAlarmActive(false);
      return;
    }

    const timer = window.setInterval(() => {
      const current = Date.now();
      setNowMs(current);
      if (current >= activeSession.endTimeMillis && !alarmActive) {
        setAlarmActive(true);
        startAlarmSound();
      }
    }, 250);

    return () => window.clearInterval(timer);
  }, [activeSession, alarmActive]);

  useEffect(() => {
    return () => stopAlarmSound();
  }, []);

  function showToast(message: string) {
    setToastMsg(message);
    window.setTimeout(() => setToastMsg((prev) => (prev === message ? '' : prev)), 3200);
  }

  function handleStartStudy() {
    const trimmedSubject = subject.trim();
    const duration = Number.parseInt(durationStr.trim(), 10);

    if (!trimmedSubject) {
      setFormError('يرجى إدخال اسم المادة أولاً.');
      return;
    }
    if (Number.isNaN(duration) || duration < 1 || duration > 720) {
      setFormError('يرجى إدخال مدة صحيحة (من 1 إلى 720 دقيقة).');
      return;
    }

    setFormError('');
    const now = Date.now();
    const session: ActiveSession = {
      isActive: true,
      subject: trimmedSubject,
      totalMinutes: duration,
      startTimeMillis: now,
      endTimeMillis: now + duration * 60_000,
    };
    setNowMs(now);
    setAlarmActive(false);
    stopAlarmSound();
    setActiveSession(session);
  }

  function handleFastForwardToZero() {
    if (!activeSession) return;
    const expiredAt = Date.now() - 250;
    setNowMs(Date.now());
    setActiveSession({
      ...activeSession,
      endTimeMillis: expiredAt,
    });
    setAlarmActive(true);
    startAlarmSound();
  }

  function handleSimulateReboot() {
    if (!activeSession) return;
    setRebootStage('shutting_down');
    window.setTimeout(() => {
      setRebootStage('relaunching');
      window.setTimeout(() => {
        setNowMs(Date.now());
        setRebootStage('none');
        showToast('تم استلام BOOT_COMPLETED وإعادة فتح LockActivity تلقائياً مع استكمال العداد.');
      }, 1100);
    }, 950);
  }

  function handleExtendSession() {
    if (!activeSession) return;
    const extra = Number.parseInt(extraMinutesStr.trim(), 10);
    if (Number.isNaN(extra) || extra < 1 || extra > 360) {
      setExtraError('أدخل عدداً صحيحاً من 1 إلى 360 دقيقة.');
      return;
    }

    setExtraError('');
    stopAlarmSound();
    setAlarmActive(false);

    const now = Date.now();
    const baseTime = Math.max(now, activeSession.endTimeMillis);
    setNowMs(now);
    setActiveSession({
      ...activeSession,
      totalMinutes: activeSession.totalMinutes + extra,
      endTimeMillis: baseTime + extra * 60_000,
    });
    showToast(`تم تمديد الجلسة بمقدار ${extra} دقيقة مع استمرار القفل الصارم.`);
  }

  function handleFinishAndSave() {
    if (!activeSession) return;
    stopAlarmSound();
    setAlarmActive(false);
    const now = Date.now();
    const newRecord: SavedSession = {
      id: `${now}-${Math.random().toString(36).slice(2, 8)}`,
      subject: activeSession.subject,
      durationMinutes: activeSession.totalMinutes,
      completedAtMillis: now,
      formattedDate: formatArabicDate(now),
    };
    setHistory((prev) => [newRecord, ...prev]);
    setActiveSession(null);
    setSubject('');
    showToast('تم إيقاف Lock Task وحفظ الجلسة في السجل المحلي.');
  }

  function handleMathSolved() {
    const purpose = mathModal.purpose;
    setMathModal({ open: false, purpose: 'emergency_unlock' });

    if (purpose === 'emergency_unlock') {
      stopAlarmSound();
      setAlarmActive(false);
      setActiveSession(null);
      showToast('تم حل المسألة الرياضية وفك القفل الطارئ.');
    } else {
      setIsDeviceOwner(false);
      showToast('تم إلغاء صلاحية Device Owner. يمكنك الآن حذف التطبيق.');
    }
  }

  async function handleCopyAdb() {
    try {
      await navigator.clipboard.writeText(ADB_SET_OWNER_COMMAND);
      setCopiedAdb(true);
      window.setTimeout(() => setCopiedAdb(false), 1800);
    } catch {
      // ignore
    }
  }

  const remainingMs = activeSession ? Math.max(0, activeSession.endTimeMillis - nowMs) : 0;
  const totalSpanMs = activeSession
    ? Math.max(1000, activeSession.endTimeMillis - activeSession.startTimeMillis)
    : 1;
  const progressPercent = activeSession
    ? Math.min(100, Math.max(0, (remainingMs / totalSpanMs) * 100))
    : 0;
  const isTimeUp = Boolean(activeSession && remainingMs <= 0);
  const totalHistoryMinutes = history.reduce((acc, item) => acc + item.durationMinutes, 0);

  return (
    <div className="mx-auto grid w-full max-w-[1200px] grid-cols-1 gap-10 px-6 py-8 lg:grid-cols-[minmax(0,1fr)_400px] lg:items-start">
      {/* Right column in RTL: Context, live policy enforcement & simulator controls */}
      <div className="space-y-8">
        <div>
          <h1 className="max-w-2xl text-3xl font-bold tracking-tight text-[#E6EAF2] [text-wrap:balance]">
            تطبيق قفل الدراسة الفائق الصرامة لأندرويد
          </h1>
          <p className="mt-3 max-w-2xl text-[15px] leading-relaxed text-[#9AA5B8]">
            مشروع Kotlin أصلي كامل يعتمد على صلاحيات{' '}
            <span className="font-mono text-[13px] text-[#E6EAF2]">DevicePolicyManager</span>{' '}
            لتطبيق وضع <span className="font-mono text-[13px] text-[#E6EAF2]">Enterprise Kiosk Mode</span>{' '}
            بدون إمكانية الخروج أثناء الدراسة، مع إعادة فتح تلقائي بعد إعادة التشغيل وتحدي رياضي عشوائي للطوارئ.
          </p>

          <div className="mt-4 flex flex-wrap items-center gap-2 text-xs text-[#667288]">
            <span className="font-mono">com.studylock.kiosk</span>
            <span aria-hidden="true">·</span>
            <span>minSdk 26 / targetSdk 34</span>
            <span aria-hidden="true">·</span>
            <span>34 ملف مشروع كامل</span>
            <span aria-hidden="true">·</span>
            <button
              type="button"
              onClick={onOpenWorkflow}
              className="text-[#10B981] underline-offset-4 hover:underline"
            >
              ملف بناء GitHub Actions APK
            </button>
          </div>
        </div>

        {/* Toast feedback */}
        {toastMsg && (
          <div
            role="status"
            className="animate-fade-in rounded-xl border border-[#232B3B] bg-[#121721] px-4 py-3 text-sm text-[#10B981]"
          >
            {toastMsg}
          </div>
        )}

        {/* Simulator utility controls */}
        <div className="border-t border-[#232B3B] pt-6">
          <h2 className="text-sm font-semibold text-[#E6EAF2]">
            أدوات اختبار المحاكي
          </h2>
          <p className="mt-1 text-xs text-[#667288]">
            اختبر سلوك Device Owner وإعادة التشغيل والمنبه مباشرة على الهاتف المجاور.
          </p>

          <div className="mt-4 flex flex-wrap gap-2.5">
            <button
              type="button"
              onClick={() => setIsDeviceOwner((v) => !v)}
              className="inline-flex h-10 items-center gap-2 rounded-lg border border-[#232B3B] bg-[#121721] px-3.5 text-xs font-medium text-[#E6EAF2] transition-colors hover:bg-[#181F2D] whitespace-nowrap"
            >
              <Shield className="h-3.5 w-3.5 text-[#10B981]" />
              {isDeviceOwner ? 'تحويل إلى وضع غير مفعّل' : 'تفعيل وضع Device Owner'}
            </button>

            <button
              type="button"
              disabled={!activeSession || rebootStage !== 'none'}
              onClick={handleSimulateReboot}
              className="inline-flex h-10 items-center gap-2 rounded-lg border border-[#232B3B] bg-[#121721] px-3.5 text-xs font-medium text-[#E6EAF2] transition-colors hover:bg-[#181F2D] disabled:cursor-not-allowed disabled:opacity-40 whitespace-nowrap"
            >
              <RotateCcw className="h-3.5 w-3.5 text-[#F59E0B]" />
              محاكاة إعادة تشغيل الهاتف
            </button>

            <button
              type="button"
              disabled={!activeSession || isTimeUp}
              onClick={handleFastForwardToZero}
              className="inline-flex h-10 items-center gap-2 rounded-lg border border-[#232B3B] bg-[#121721] px-3.5 text-xs font-medium text-[#E6EAF2] transition-colors hover:bg-[#181F2D] disabled:cursor-not-allowed disabled:opacity-40 whitespace-nowrap"
            >
              <FastForward className="h-3.5 w-3.5 text-[#10B981]" />
              تقديم الوقت إلى 00:00
            </button>
          </div>
        </div>

        {/* Enforced policies breakdown */}
        <div className="border-t border-[#232B3B] pt-6">
          <div className="flex items-center justify-between gap-4">
            <h2 className="text-sm font-semibold text-[#E6EAF2]">
              سياسات القفل الصارم في أندرويد
            </h2>
            <span
              className={`text-xs font-medium ${
                activeSession && isDeviceOwner
                  ? 'text-[#10B981]'
                  : activeSession
                    ? 'text-[#F59E0B]'
                    : 'text-[#667288]'
              }`}
            >
              {activeSession && isDeviceOwner
                ? 'مطبّقة حالياً'
                : activeSession
                  ? 'وضع محدود (بدون Device Owner)'
                  : 'في وضع الاستعداد'}
            </span>
          </div>

          <div className="mt-4 divide-y divide-[#1C2331] border-y border-[#232B3B]">
            {ENFORCED_POLICIES.map((policy) => {
              const engaged = Boolean(activeSession && isDeviceOwner);
              return (
                <div
                  key={policy.api}
                  className="flex items-center justify-between gap-4 py-3 text-sm"
                >
                  <div className="min-w-0">
                    <div className="text-[13px] text-[#E6EAF2]">{policy.label}</div>
                    <div
                      dir="ltr"
                      className="mt-0.5 text-right font-mono text-[11px] text-[#667288]"
                    >
                      {policy.api}
                    </div>
                  </div>
                  <span
                    className={`shrink-0 text-xs whitespace-nowrap ${
                      engaged ? 'text-[#10B981]' : 'text-[#667288]'
                    }`}
                  >
                    {engaged ? 'مفعل' : 'جاهز'}
                  </span>
                </div>
              );
            })}
          </div>
        </div>
      </div>

      {/* Left column in RTL: Interactive Android device mockup */}
      <div className="mx-auto w-full max-w-[380px]">
        <div className="overflow-hidden rounded-[28px] border border-[#2A3346] bg-[#0B0E14] shadow-2xl shadow-black/50">
          {/* Android system status bar — HIDDEN completely when LockActivity is active */}
          {!activeSession ? (
            <div
              dir="ltr"
              className="flex h-8 items-center justify-between border-b border-[#1A202D] bg-[#0E121A] px-5 font-mono text-[11px] text-[#9AA5B8] tabular-nums"
            >
              <span>{formatArabicClock(nowMs)}</span>
              <span className="h-3 w-12 rounded-full bg-[#181F2D]" aria-hidden="true" />
              <span>Wi-Fi · 88%</span>
            </div>
          ) : (
            <div className="flex h-8 items-center justify-center bg-[#090C11] text-[10px] text-[#667288]">
              شريط الحالة والإشعارات معطّل (setStatusBarDisabled)
            </div>
          )}

          {/* Device Screen Content */}
          <div className="relative min-h-[600px] bg-[#0B0E14]">
            {/* Reboot Overlay Simulation */}
            {rebootStage !== 'none' && (
              <div className="absolute inset-0 z-30 flex flex-col items-center justify-center bg-[#05070A] p-6 text-center">
                <Lock className="h-8 w-8 text-[#10B981]" />
                <p className="mt-4 text-sm font-semibold text-[#E6EAF2]">
                  {rebootStage === 'shutting_down'
                    ? 'جاري إعادة تشغيل الهاتف…'
                    : 'BOOT_COMPLETED: إعادة فتح شاشة القفل فوراً…'}
                </p>
                <p className="mt-2 font-mono text-xs text-[#667288]" dir="ltr">
                  {rebootStage === 'shutting_down'
                    ? 'System Reboot'
                    : 'BootReceiver -> LockActivity'}
                </p>
              </div>
            )}

            {/* SCREEN 1: MainActivity */}
            {!activeSession && (
              <div className="flex h-full flex-col p-4">
                {/* Header */}
                <div className="mb-4 flex items-center gap-3">
                  <div className="flex h-9 w-9 shrink-0 items-center justify-center rounded-xl border border-[#232B3B] bg-[#121721]">
                    <Lock className="h-4 w-4 text-[#10B981]" />
                  </div>
                  <div className="min-w-0">
                    <div className="text-base font-bold text-[#E6EAF2]">
                      قفل الدراسة الصارم
                    </div>
                    <div className="text-[11px] text-[#667288]" dir="ltr">
                      Enterprise Kiosk Study Locker
                    </div>
                  </div>
                </div>

                {/* Device Owner Status Card */}
                <div className="mb-4 rounded-xl border border-[#232B3B] bg-[#121721] p-3.5">
                  <div className="flex items-start justify-between gap-2">
                    <div className="flex items-center gap-2">
                      {isDeviceOwner ? (
                        <ShieldCheck className="h-4 w-4 shrink-0 text-[#10B981]" />
                      ) : (
                        <ShieldAlert className="h-4 w-4 shrink-0 text-[#F59E0B]" />
                      )}
                      <span
                        className={`text-xs font-bold ${
                          isDeviceOwner ? 'text-[#10B981]' : 'text-[#F59E0B]'
                        }`}
                      >
                        {isDeviceOwner
                          ? 'مفعّل كمدير جهاز (Device Owner)'
                          : 'غير مفعّل كمدير جهاز'}
                      </span>
                    </div>
                  </div>

                  <p className="mt-1.5 text-[11px] leading-relaxed text-[#9AA5B8]">
                    {isDeviceOwner
                      ? 'القفل الفائق الصارم جاهز بالكامل — سيختفي شريط النظام والإشعارات وأزرار التنقل أثناء الدراسة.'
                      : 'سيعمل التطبيق في وضع تثبيت محدود. لتفعيل القفل الصارم نفّذ أمر ADB أدناه.'}
                  </p>

                  {isDeviceOwner ? (
                    <button
                      type="button"
                      onClick={() =>
                        setMathModal({ open: true, purpose: 'revoke_owner' })
                      }
                      className="mt-3 h-8 w-full rounded-lg border border-[#EF4444]/40 bg-transparent text-[11px] font-medium text-[#EF4444] transition-colors hover:bg-[#EF4444]/10 whitespace-nowrap"
                    >
                      إلغاء صلاحية Device Owner
                    </button>
                  ) : (
                    <div className="mt-2.5">
                      <button
                        type="button"
                        onClick={() => setShowAdbBox((s) => !s)}
                        className="text-[11px] font-medium text-[#10B981] hover:underline"
                      >
                        {showAdbBox ? 'إخفاء أمر ADB' : 'طريقة التفعيل (ADB)'}
                      </button>

                      {showAdbBox && (
                        <div className="mt-2 rounded-lg border border-[#232B3B] bg-[#0B0E14] p-2.5">
                          <code
                            dir="ltr"
                            className="block break-all font-mono text-[10px] text-[#10B981]"
                          >
                            {ADB_SET_OWNER_COMMAND}
                          </code>
                          <button
                            type="button"
                            onClick={handleCopyAdb}
                            className="mt-2 inline-flex items-center gap-1.5 rounded-md bg-[#181F2D] px-2.5 py-1 text-[10px] text-[#E6EAF2] hover:bg-[#232B3B]"
                          >
                            {copiedAdb ? (
                              <>
                                <Check className="h-3 w-3 text-[#10B981]" />
                                تم النسخ
                              </>
                            ) : (
                              <>
                                <Copy className="h-3 w-3" />
                                نسخ الأمر
                              </>
                            )}
                          </button>
                        </div>
                      )}
                    </div>
                  )}
                </div>

                {/* New Session Card */}
                <div className="mb-4 rounded-xl border border-[#232B3B] bg-[#121721] p-3.5">
                  <div className="text-xs font-bold text-[#E6EAF2]">
                    بدء جلسة دراسة جديدة
                  </div>

                  <label className="mt-3 block text-[11px] text-[#9AA5B8]">
                    اسم المادة
                  </label>
                  <input
                    type="text"
                    value={subject}
                    onChange={(e) => {
                      setSubject(e.target.value);
                      if (formError) setFormError('');
                    }}
                    placeholder="مثال: الرياضيات، الفيزياء، البرمجة…"
                    className="mt-1 h-10 w-full rounded-lg border border-[#232B3B] bg-[#0B0E14] px-3 text-xs text-[#E6EAF2] placeholder:text-[#667288] focus:border-[#10B981] focus:outline-none"
                  />

                  <label className="mt-3 block text-[11px] text-[#9AA5B8]">
                    مدة الجلسة (بالدقائق)
                  </label>
                  <input
                    type="number"
                    min={1}
                    max={720}
                    dir="ltr"
                    value={durationStr}
                    onChange={(e) => {
                      setDurationStr(e.target.value);
                      if (formError) setFormError('');
                    }}
                    className="mt-1 h-10 w-full rounded-lg border border-[#232B3B] bg-[#0B0E14] px-3 font-mono text-sm text-[#E6EAF2] focus:border-[#10B981] focus:outline-none tabular-nums"
                  />

                  <div className="mt-2 grid grid-cols-4 gap-1.5">
                    {[25, 45, 60, 90].map((mins) => (
                      <button
                        key={mins}
                        type="button"
                        onClick={() => setDurationStr(String(mins))}
                        className={`h-8 rounded-lg border text-[11px] font-medium transition-colors tabular-nums ${
                          durationStr === String(mins)
                            ? 'border-[#10B981] bg-[#162B24] text-[#10B981]'
                            : 'border-[#232B3B] bg-[#181F2D] text-[#9AA5B8] hover:text-[#E6EAF2]'
                        }`}
                      >
                        {mins} د
                      </button>
                    ))}
                  </div>

                  {formError && (
                    <p className="mt-2 text-[11px] text-[#EF4444]" role="alert">
                      {formError}
                    </p>
                  )}

                  <button
                    type="button"
                    onClick={handleStartStudy}
                    className="mt-4 h-11 w-full rounded-xl bg-[#10B981] text-sm font-bold text-[#06130E] transition-colors hover:bg-[#059669]"
                  >
                    بدء الدراسة
                  </button>
                </div>

                {/* History RecyclerView */}
                <div className="flex-1">
                  <div className="mb-2 flex items-center justify-between">
                    <span className="text-xs font-bold text-[#E6EAF2]">
                      سجل الجلسات الدراسية
                    </span>
                    <div className="flex items-center gap-2 text-[11px] text-[#667288] tabular-nums">
                      {history.length > 0 && (
                        <>
                          <span>
                            {history.length} جلسة · {totalHistoryMinutes} دقيقة
                          </span>
                          <button
                            type="button"
                            onClick={() => setHistory([])}
                            title="مسح السجل التجريبي"
                            className="text-[#667288] hover:text-[#EF4444]"
                          >
                            <Trash2 className="h-3.5 w-3.5" />
                          </button>
                        </>
                      )}
                    </div>
                  </div>

                  {history.length === 0 ? (
                    <div className="rounded-xl border border-[#232B3B] bg-[#121721] px-4 py-6 text-center text-[11px] leading-relaxed text-[#667288]">
                      لا توجد جلسات مسجلة بعد. ابدأ أول جلسة دراسة ليتم حفظها هنا تلقائياً.
                    </div>
                  ) : (
                    <div className="max-h-48 space-y-2 overflow-y-auto pl-0.5">
                      {history.map((item) => (
                        <div
                          key={item.id}
                          className="flex items-center justify-between gap-3 rounded-xl border border-[#232B3B] bg-[#121721] px-3.5 py-2.5"
                        >
                          <div className="min-w-0">
                            <div className="truncate text-xs font-semibold text-[#E6EAF2]">
                              {item.subject}
                            </div>
                            <div className="mt-0.5 text-[10px] text-[#667288] tabular-nums">
                              {item.formattedDate}
                            </div>
                          </div>
                          <div className="shrink-0 text-left">
                            <div className="font-mono text-sm font-bold text-[#10B981] tabular-nums">
                              {item.durationMinutes}
                            </div>
                            <div className="text-[10px] text-[#667288]">دقيقة</div>
                          </div>
                        </div>
                      ))}
                    </div>
                  )}
                </div>
              </div>
            )}

            {/* SCREEN 2: LockActivity (Strict Kiosk Mode) */}
            {activeSession && (
              <div className="flex min-h-[600px] flex-col p-5">
                {/* Top bar inside lock screen */}
                <div className="flex items-center justify-between gap-2">
                  <span
                    className={`text-[11px] font-bold ${
                      isDeviceOwner ? 'text-[#10B981]' : 'text-[#F59E0B]'
                    }`}
                  >
                    {isDeviceOwner
                      ? 'وضع القفل الصارم نشط'
                      : 'وضع الدراسة (محدود)'}
                  </span>

                  <button
                    type="button"
                    onClick={() =>
                      setMathModal({ open: true, purpose: 'emergency_unlock' })
                    }
                    className="h-8 rounded-lg border border-[#232B3B] bg-[#121721] px-3 text-[11px] font-medium text-[#EF4444] transition-colors hover:border-[#EF4444]/50 hover:bg-[#2B1618] whitespace-nowrap"
                  >
                    فك قفل طارئ
                  </button>
                </div>

                {/* Running Countdown State */}
                {!isTimeUp ? (
                  <div className="flex flex-1 flex-col items-center justify-center text-center">
                    <h2 className="text-xl font-bold text-[#E6EAF2]">
                      {activeSession.subject}
                    </h2>
                    <p className="mt-1.5 text-xs text-[#667288] tabular-nums">
                      المدة الإجمالية للجلسة: {activeSession.totalMinutes} دقيقة
                    </p>

                    <div
                      dir="ltr"
                      className="mt-8 font-mono text-6xl font-bold tracking-tight text-[#E6EAF2] tabular-nums"
                    >
                      {formatTimerClock(remainingMs)}
                    </div>

                    <div className="mt-7 h-1.5 w-full overflow-hidden rounded-full bg-[#1C2331]">
                      <div
                        className="h-full rounded-full bg-[#10B981] transition-all duration-300"
                        style={{ width: `${progressPercent}%` }}
                      />
                    </div>

                    <p className="mt-4 text-xs text-[#9AA5B8] tabular-nums">
                      تنتهي الجلسة في تمام الساعة{' '}
                      {formatArabicClock(activeSession.endTimeMillis)}
                    </p>
                  </div>
                ) : (
                  /* 00:00 End of Session State — EXACTLY two choices */
                  <div className="flex flex-1 flex-col justify-center">
                    <div className="rounded-2xl border border-[#232B3B] bg-[#121721] p-5">
                      <h2 className="text-center text-lg font-bold text-[#10B981]">
                        انتهى وقت الجلسة
                      </h2>
                      <p className="mt-1.5 text-center text-xs text-[#E6EAF2]">
                        المادة: {activeSession.subject} · المدة الحالية:{' '}
                        {activeSession.totalMinutes} دقيقة
                      </p>
                      <p className="mt-1 text-center text-[11px] leading-relaxed text-[#9AA5B8]">
                        اختر تمديد الدراسة أو إنهاء الجلسة وحفظها في السجل. يظل القفل نشطاً حتى تختار.
                      </p>

                      {/* Option 1: Extend */}
                      <label className="mt-5 block text-[11px] text-[#9AA5B8]">
                        إضافة دقائق إضافية
                      </label>
                      <div className="mt-1.5 flex items-center gap-2">
                        <input
                          type="number"
                          min={1}
                          max={360}
                          dir="ltr"
                          value={extraMinutesStr}
                          onChange={(e) => {
                            setExtraMinutesStr(e.target.value);
                            if (extraError) setExtraError('');
                          }}
                          className="h-10 min-w-0 flex-1 rounded-lg border border-[#232B3B] bg-[#0B0E14] px-3 font-mono text-sm text-[#E6EAF2] focus:border-[#F59E0B] focus:outline-none tabular-nums"
                        />
                        <button
                          type="button"
                          onClick={handleExtendSession}
                          className="h-10 shrink-0 rounded-lg bg-[#F59E0B] px-3.5 text-xs font-bold text-[#171206] transition-colors hover:bg-[#D97706] whitespace-nowrap"
                        >
                          تمديد الجلسة
                        </button>
                      </div>
                      {extraError && (
                        <p className="mt-1.5 text-[11px] text-[#EF4444]">
                          {extraError}
                        </p>
                      )}

                      <div className="my-5 h-px w-full bg-[#232B3B]" />

                      {/* Option 2: Finish & Save */}
                      <button
                        type="button"
                        onClick={handleFinishAndSave}
                        className="h-11 w-full rounded-xl bg-[#10B981] text-sm font-bold text-[#06130E] transition-colors hover:bg-[#059669]"
                      >
                        إنهاء وحفظ الجلسة
                      </button>
                    </div>
                  </div>
                )}
              </div>
            )}
          </div>

          {/* Android Navigation Bar — HIDDEN completely during Lock Task Mode */}
          {!activeSession ? (
            <div className="flex h-10 items-center justify-around border-t border-[#1A202D] bg-[#0E121A] text-[#667288]">
              <span className="h-2.5 w-2.5 rounded-xs border border-current" aria-hidden="true" />
              <span className="h-3 w-3 rounded-full border border-current" aria-hidden="true" />
              <span className="h-0 w-0 border-y-[5px] border-r-[8px] border-y-transparent border-r-current" aria-hidden="true" />
            </div>
          ) : (
            <div className="flex h-10 items-center justify-center border-t border-[#161B26] bg-[#090C11] text-[10px] text-[#667288]">
              أزرار الرئيسية والرجوع والتطبيقات الأخيرة مخفية تماماً (LOCK_TASK_FEATURE_NONE)
            </div>
          )}
        </div>
      </div>

      {/* Reusable Math Challenge Dialog */}
      <MathChallengeModal
        open={mathModal.open}
        purpose={mathModal.purpose}
        onCancel={() => setMathModal((m) => ({ ...m, open: false }))}
        onSolved={handleMathSolved}
      />
    </div>
  );
}
