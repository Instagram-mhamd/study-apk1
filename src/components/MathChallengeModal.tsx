import { FormEvent, useEffect, useState } from 'react';
import { generateMathProblem, MathProblem } from '../lib/mathChallenge';

export type MathChallengePurpose = 'emergency_unlock' | 'revoke_owner';

interface MathChallengeModalProps {
  open: boolean;
  purpose: MathChallengePurpose;
  onCancel: () => void;
  onSolved: () => void;
}

export function MathChallengeModal({
  open,
  purpose,
  onCancel,
  onSolved,
}: MathChallengeModalProps) {
  const [problem, setProblem] = useState<MathProblem>(() => generateMathProblem());
  const [inputValue, setInputValue] = useState('');
  const [errorMessage, setErrorMessage] = useState('');
  const [shakeKey, setShakeKey] = useState(0);

  useEffect(() => {
    if (open) {
      setProblem(generateMathProblem());
      setInputValue('');
      setErrorMessage('');
    }
  }, [open]);

  if (!open) return null;

  const isEmergency = purpose === 'emergency_unlock';
  const title = isEmergency ? 'فك القفل الطارئ' : 'إلغاء صلاحية مدير الجهاز';
  const subtitle = isEmergency
    ? 'حل المسألة الرياضية التالية لفتح القفل وإيقاف الجلسة:'
    : 'حل المسألة الرياضية التالية لتأكيد إلغاء صلاحية Device Owner:';

  function handleSubmit(e: FormEvent) {
    e.preventDefault();
    const trimmed = inputValue.trim();
    if (!trimmed) {
      setErrorMessage('يرجى كتابة الناتج الرقمي.');
      setShakeKey((k) => k + 1);
      return;
    }

    const parsed = Number.parseInt(trimmed, 10);
    if (!Number.isNaN(parsed) && parsed === problem.answer) {
      onSolved();
      return;
    }

    // إجابة خاطئة -> توليد مسألة جديدة فوراً مختلفة عن السابقة
    const nextProblem = generateMathProblem(problem.answer);
    setProblem(nextProblem);
    setInputValue('');
    setErrorMessage('إجابة خاطئة! تم توليد مسألة جديدة.');
    setShakeKey((k) => k + 1);
  }

  return (
    <div
      className="fixed inset-0 z-50 flex items-center justify-center bg-black/75 p-4 backdrop-blur-xs"
      role="dialog"
      aria-modal="true"
      aria-labelledby="math-modal-title"
    >
      <form
        onSubmit={handleSubmit}
        className="animate-fade-in w-full max-w-md rounded-2xl border border-[#232B3B] bg-[#121721] p-6"
      >
        <h2
          id="math-modal-title"
          className="text-lg font-bold text-[#E6EAF2]"
        >
          {title}
        </h2>
        <p className="mt-1.5 text-sm leading-relaxed text-[#9AA5B8]">
          {subtitle}
        </p>

        <div
          key={shakeKey}
          dir="ltr"
          className={`mt-5 rounded-xl border border-[#232B3B] bg-[#0B0E14] py-5 text-center font-mono text-2xl font-bold tracking-wide text-[#F59E0B] tabular-nums ${
            shakeKey > 0 ? 'animate-shake' : ''
          }`}
        >
          {problem.expression}
        </div>

        <input
          type="text"
          inputMode="numeric"
          dir="ltr"
          value={inputValue}
          onChange={(e) => {
            setInputValue(e.target.value.replace(/[^\d-]/g, ''));
            if (errorMessage) setErrorMessage('');
          }}
          placeholder="أدخل الناتج الصحيح"
          autoFocus
          className="mt-4 h-12 w-full rounded-xl border border-[#232B3B] bg-[#0B0E14] px-4 text-center font-mono text-lg text-[#E6EAF2] placeholder:font-sans placeholder:text-sm placeholder:text-[#667288] focus:border-[#10B981] focus:outline-none tabular-nums"
        />

        {errorMessage && (
          <p className="mt-2.5 text-sm text-[#EF4444]" role="alert">
            {errorMessage}
          </p>
        )}

        <div className="mt-5 flex items-center gap-3">
          <button
            type="button"
            onClick={onCancel}
            className="h-11 flex-1 rounded-xl border border-[#232B3B] bg-transparent px-4 text-sm font-medium text-[#9AA5B8] transition-colors hover:bg-[#181F2D] hover:text-[#E6EAF2] whitespace-nowrap"
          >
            إلغاء
          </button>
          <button
            type="submit"
            className="h-11 flex-1 rounded-xl bg-[#EF4444] px-4 text-sm font-semibold text-white transition-colors hover:bg-[#DC2626] whitespace-nowrap"
          >
            تأكيد الحل
          </button>
        </div>
      </form>
    </div>
  );
}
