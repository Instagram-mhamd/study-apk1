import { useState } from 'react';
import { Check, Copy, Download, FileCode2 } from 'lucide-react';
import {
  ADB_LIST_OWNERS_COMMAND,
  ADB_REMOVE_OWNER_NOTE,
  ADB_SET_OWNER_COMMAND,
  downloadProjectAsZip,
  PROJECT_FILES,
} from '../lib/projectFiles';

function CommandBlock({
  label,
  command,
}: {
  label: string;
  command: string;
}) {
  const [copied, setCopied] = useState(false);

  async function handleCopy() {
    try {
      await navigator.clipboard.writeText(command);
      setCopied(true);
      window.setTimeout(() => setCopied(false), 1800);
    } catch {
      // ignore
    }
  }

  return (
    <div className="mt-3 rounded-xl border border-[#232B3B] bg-[#0B0E14] p-3.5">
      <div className="flex items-center justify-between gap-2">
        <span className="text-[11px] text-[#9AA5B8]">{label}</span>
        <button
          type="button"
          onClick={handleCopy}
          className="inline-flex h-7 items-center gap-1.5 rounded-md bg-[#181F2D] px-2.5 text-[11px] font-medium text-[#E6EAF2] transition-colors hover:bg-[#232B3B] whitespace-nowrap"
        >
          {copied ? (
            <>
              <Check className="h-3 w-3 text-[#10B981]" />
              تم النسخ
            </>
          ) : (
            <>
              <Copy className="h-3 w-3" />
              نسخ
            </>
          )}
        </button>
      </div>
      <code
        dir="ltr"
        className="mt-2.5 block overflow-x-auto font-mono text-[13px] text-[#10B981]"
      >
        {command}
      </code>
    </div>
  );
}

export function DeployGuide({
  onInspectFile,
}: {
  onInspectFile: (path: string) => void;
}) {
  const [downloading, setDownloading] = useState(false);
  const [copiedWorkflow, setCopiedWorkflow] = useState(false);

  const workflowContent =
    PROJECT_FILES.find((f) => f.path === '.github/workflows/build_android.yml')?.content ?? '';

  async function handleDownloadZip() {
    setDownloading(true);
    try {
      await downloadProjectAsZip();
    } finally {
      setDownloading(false);
    }
  }

  async function handleCopyWorkflow() {
    try {
      await navigator.clipboard.writeText(workflowContent);
      setCopiedWorkflow(true);
      window.setTimeout(() => setCopiedWorkflow(false), 1800);
    } catch {
      // ignore
    }
  }

  return (
    <div className="mx-auto w-full max-w-[960px] space-y-10 px-6 py-8">
      <div>
        <h1 className="text-3xl font-bold tracking-tight text-[#E6EAF2] [text-wrap:balance]">
          بناء ملف APK وتفعيل صلاحية Device Owner
        </h1>
        <p className="mt-2.5 max-w-2xl text-[15px] leading-relaxed text-[#9AA5B8]">
          اتبع الخطوات التالية للحصول على ملف <span className="font-mono text-xs text-[#E6EAF2]">app-debug.apk</span> جاهز للتثبيت عبر GitHub Actions وتفعيله بأقصى صلاحية قفل ممكنة على نظام أندرويد.
        </p>
      </div>

      {/* Step 1 */}
      <section className="border-t border-[#232B3B] pt-7">
        <h2 className="text-lg font-bold text-[#E6EAF2]">
          01. تحميل المشروع الكامل ورفعه إلى GitHub
        </h2>
        <p className="mt-2 text-sm leading-relaxed text-[#9AA5B8]">
          يحتوي المستودع الآن على ملف البناء مباشرة في الجذر الرئيسي{' '}
          <span className="font-mono text-xs text-[#E6EAF2]">.github/workflows/build_android.yml</span>{' '}
          ويتعرف تلقائياً على مجلد <span className="font-mono text-xs text-[#E6EAF2]">android_project/</span> أو الجذر الرئيسي بعد فك الضغط. إذا لم يظهر مجلد <span className="font-mono text-xs text-[#E6EAF2]">.github</span> عند الرفع اليدوي من المتصفح، أنشئ الملف من تبويب <strong>Actions ← New workflow</strong> والصق الكود مباشرة.
        </p>
        <div className="mt-4 flex flex-wrap gap-3">
          <button
            type="button"
            onClick={handleDownloadZip}
            disabled={downloading}
            className="inline-flex h-11 items-center gap-2 rounded-xl bg-[#10B981] px-5 text-sm font-bold text-[#06130E] transition-colors hover:bg-[#059669] disabled:opacity-60 whitespace-nowrap"
          >
            <Download className="h-4 w-4" />
            {downloading ? 'جاري تجهيز الملف…' : 'تحميل المشروع الكامل (ZIP)'}
          </button>

          <button
            type="button"
            onClick={handleCopyWorkflow}
            className="inline-flex h-11 items-center gap-2 rounded-xl border border-[#232B3B] bg-[#121721] px-4 text-sm font-medium text-[#E6EAF2] transition-colors hover:bg-[#181F2D] whitespace-nowrap"
          >
            {copiedWorkflow ? (
              <>
                <Check className="h-4 w-4 text-[#10B981]" />
                تم نسخ build_android.yml
              </>
            ) : (
              <>
                <Copy className="h-4 w-4 text-[#10B981]" />
                نسخ كود build_android.yml
              </>
            )}
          </button>

          <button
            type="button"
            onClick={() => onInspectFile('.github/workflows/build_android.yml')}
            className="inline-flex h-11 items-center gap-2 rounded-xl border border-[#232B3B] bg-transparent px-4 text-sm font-medium text-[#9AA5B8] transition-colors hover:bg-[#181F2D] hover:text-[#E6EAF2] whitespace-nowrap"
          >
            <FileCode2 className="h-4 w-4" />
            معاينة الملف
          </button>
        </div>
      </section>

      {/* Step 2 */}
      <section className="border-t border-[#232B3B] pt-7">
        <h2 className="text-lg font-bold text-[#E6EAF2]">
          02. تحميل ملف APK من قسم Artifacts في GitHub Actions
        </h2>
        <div className="mt-3 space-y-2.5 text-sm leading-relaxed text-[#9AA5B8]">
          <p>
            بمجرد رفع الملفات إلى الفرع <span className="font-mono text-xs text-[#E6EAF2]">main</span> أو{' '}
            <span className="font-mono text-xs text-[#E6EAF2]">master</span>، سيبدأ سير العمل{' '}
            <span className="font-mono text-xs text-[#E6EAF2]">Build StudyLock Kiosk Debug APK</span> تلقائياً.
          </p>
          <p>
            يستخدم السير العمل JDK 17 و Gradle 8.7 وأدوات Android SDK 34، وينتج ملف APK داخل قسم{' '}
            <strong className="text-[#E6EAF2]">Artifacts</strong> باسم{' '}
            <span className="font-mono text-xs text-[#10B981]">StudyLock-Kiosk-Debug-APK</span>.
          </p>
        </div>
      </section>

      {/* Step 3 */}
      <section className="border-t border-[#232B3B] pt-7">
        <h2 className="text-lg font-bold text-[#E6EAF2]">
          03. تفعيل صلاحية Device Owner لمرة واحدة عبر ADB
        </h2>
        <p className="mt-2 text-sm leading-relaxed text-[#9AA5B8]">
          بعد تثبيت ملف <span className="font-mono text-xs text-[#E6EAF2]">app-debug.apk</span>، أزل جميع حسابات Google/Samsung مؤقتاً من إعدادات الهاتف، وفعّل تصحيح أخطاء USB، ثم نفّذ الأمر التالي من الكمبيوتر (يمكنك إعادة حساباتك فور نجاح الأمر):
        </p>

        <CommandBlock
          label="أمر التفعيل الأساسي (Device Owner)"
          command={ADB_SET_OWNER_COMMAND}
        />

        <CommandBlock
          label="أمر التحقق من نجاح التفعيل"
          command={ADB_LIST_OWNERS_COMMAND}
        />
      </section>

      {/* Step 4 */}
      <section className="border-t border-[#232B3B] pt-7">
        <h2 className="text-lg font-bold text-[#E6EAF2]">
          04. إلغاء الصلاحية وحذف التطبيق مستقبلاً
        </h2>
        <p className="mt-2 text-sm leading-relaxed text-[#9AA5B8]">
          يمكنك إلغاء صلاحية <span className="font-mono text-xs text-[#E6EAF2]">Device Owner</span> من داخل التطبيق نفسه بالضغط على زر «إلغاء صلاحية Device Owner» وحل مسألة رياضية عشوائية، وبعدها يُسمح بحذف التطبيق بشكل طبيعي من الهاتف.
        </p>
        <p className="mt-2 text-xs text-[#667288]">
          أمر احتياطي للمطورين (يعمل فقط في حال كانت نسخة التطبيق Debuggable):
        </p>
        <CommandBlock
          label="إزالة الصلاحية عبر ADB (احتياطي)"
          command={ADB_REMOVE_OWNER_NOTE}
        />
      </section>
    </div>
  );
}
