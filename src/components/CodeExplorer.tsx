import { useMemo, useState } from 'react';
import { Check, Copy, Download, FileCode2, FolderOpen, Search } from 'lucide-react';
import {
  CATEGORY_LABELS,
  downloadSingleFile,
  FileCategory,
  PROJECT_FILES,
} from '../lib/projectFiles';

const CATEGORY_ORDER: FileCategory[] = ['build', 'manifest', 'kotlin', 'layout', 'resources'];

export function CodeExplorer({ initialFilePath }: { initialFilePath?: string }) {
  const [selectedPath, setSelectedPath] = useState<string>(
    initialFilePath || 'app/src/main/java/com/studylock/kiosk/LockActivity.kt'
  );
  const [searchQuery, setSearchQuery] = useState('');
  const [copied, setCopied] = useState(false);

  const filteredFiles = useMemo(() => {
    const q = searchQuery.trim().toLowerCase();
    if (!q) return PROJECT_FILES;
    return PROJECT_FILES.filter(
      (f) =>
        f.path.toLowerCase().includes(q) ||
        f.name.toLowerCase().includes(q) ||
        f.summary.toLowerCase().includes(q)
    );
  }, [searchQuery]);

  const activeFile = useMemo(
    () => PROJECT_FILES.find((f) => f.path === selectedPath) ?? PROJECT_FILES[0],
    [selectedPath]
  );

  const lines = useMemo(() => activeFile.content.split('\n'), [activeFile]);

  async function handleCopy() {
    try {
      await navigator.clipboard.writeText(activeFile.content);
      setCopied(true);
      window.setTimeout(() => setCopied(false), 1800);
    } catch {
      // ignore
    }
  }

  return (
    <div className="mx-auto flex w-full max-w-[1360px] flex-col gap-6 px-6 py-8 lg:flex-row lg:items-start">
      {/* Sidebar File Tree */}
      <aside className="w-full shrink-0 rounded-2xl border border-[#232B3B] bg-[#121721] lg:sticky lg:top-20 lg:w-[310px]">
        <div className="border-b border-[#232B3B] p-3.5">
          <div className="relative">
            <Search className="pointer-events-none absolute top-1/2 right-3 h-4 w-4 -translate-y-1/2 text-[#667288]" />
            <input
              type="text"
              value={searchQuery}
              onChange={(e) => setSearchQuery(e.target.value)}
              placeholder="بحث في ملفات المشروع…"
              className="h-9 w-full rounded-lg border border-[#232B3B] bg-[#0B0E14] pr-9 pl-3 text-xs text-[#E6EAF2] placeholder:text-[#667288] focus:border-[#10B981] focus:outline-none"
            />
          </div>
          <div className="mt-2.5 flex items-center justify-between text-[11px] text-[#667288] tabular-nums">
            <span>{filteredFiles.length} من {PROJECT_FILES.length} ملف</span>
            <span className="font-mono">com.studylock.kiosk</span>
          </div>
        </div>

        <div className="max-h-[62vh] overflow-y-auto p-2.5">
          {filteredFiles.length === 0 ? (
            <p className="px-3 py-6 text-center text-xs text-[#667288]">
              لا توجد ملفات مطابقة للبحث.
            </p>
          ) : (
            CATEGORY_ORDER.map((category) => {
              const items = filteredFiles.filter((f) => f.category === category);
              if (items.length === 0) return null;
              return (
                <div key={category} className="mb-3 last:mb-0">
                  <div className="mb-1 flex items-center gap-1.5 px-2.5 py-1 text-[11px] font-semibold text-[#9AA5B8]">
                    <FolderOpen className="h-3.5 w-3.5 text-[#667288]" />
                    <span>{CATEGORY_LABELS[category]}</span>
                    <span className="mr-auto font-mono text-[10px] text-[#667288] tabular-nums">
                      {items.length}
                    </span>
                  </div>
                  <div className="space-y-0.5">
                    {items.map((file) => {
                      const isActive = file.path === activeFile.path;
                      return (
                        <button
                          key={file.path}
                          type="button"
                          onClick={() => setSelectedPath(file.path)}
                          className={`flex w-full items-center gap-2 rounded-lg px-2.5 py-2 text-right text-xs transition-colors ${
                            isActive
                              ? 'bg-[#181F2D] font-semibold text-[#10B981]'
                              : 'text-[#9AA5B8] hover:bg-[#161C28] hover:text-[#E6EAF2]'
                          }`}
                        >
                          <FileCode2
                            className={`h-3.5 w-3.5 shrink-0 ${
                              isActive ? 'text-[#10B981]' : 'text-[#667288]'
                            }`}
                          />
                          <span dir="ltr" className="truncate font-mono text-[11.5px]">
                            {file.name}
                          </span>
                        </button>
                      );
                    })}
                  </div>
                </div>
              );
            })
          )}
        </div>
      </aside>

      {/* Main Code Viewer */}
      <section className="min-w-0 flex-1 overflow-hidden rounded-2xl border border-[#232B3B] bg-[#0F141D]">
        <div className="flex flex-wrap items-center justify-between gap-4 border-b border-[#232B3B] bg-[#121721] px-5 py-3.5">
          <div className="min-w-0">
            <div dir="ltr" className="truncate text-right font-mono text-sm font-semibold text-[#E6EAF2]">
              {activeFile.path}
            </div>
            <p className="mt-1 text-xs text-[#9AA5B8]">{activeFile.summary}</p>
          </div>

          <div className="flex shrink-0 items-center gap-2">
            <button
              type="button"
              onClick={handleCopy}
              className="inline-flex h-9 items-center gap-1.5 rounded-lg border border-[#232B3B] bg-[#181F2D] px-3 text-xs font-medium text-[#E6EAF2] transition-colors hover:bg-[#232B3B] whitespace-nowrap"
            >
              {copied ? (
                <>
                  <Check className="h-3.5 w-3.5 text-[#10B981]" />
                  تم النسخ
                </>
              ) : (
                <>
                  <Copy className="h-3.5 w-3.5" />
                  نسخ الكود
                </>
              )}
            </button>
            <button
              type="button"
              onClick={() => downloadSingleFile(activeFile)}
              className="inline-flex h-9 items-center gap-1.5 rounded-lg border border-[#232B3B] bg-transparent px-3 text-xs font-medium text-[#9AA5B8] transition-colors hover:bg-[#181F2D] hover:text-[#E6EAF2] whitespace-nowrap"
            >
              <Download className="h-3.5 w-3.5" />
              حفظ الملف
            </button>
          </div>
        </div>

        <div className="flex items-center justify-between border-b border-[#1A2130] bg-[#0D1119] px-5 py-2 text-[11px] text-[#667288] tabular-nums">
          <span>
            {CATEGORY_LABELS[activeFile.category]} · {lines.length} سطر
          </span>
          <span className="font-mono uppercase">{activeFile.language}</span>
        </div>

        <div className="max-h-[70vh] overflow-auto bg-[#0B0E14] py-4" dir="ltr">
          <table className="w-full border-collapse font-mono text-[12.5px] leading-6">
            <tbody>
              {lines.map((line, idx) => (
                <tr key={idx} className="hover:bg-[#121721]">
                  <td className="w-12 select-none pr-4 pl-3 text-right align-top text-[#4B5568] tabular-nums">
                    {idx + 1}
                  </td>
                  <td className="whitespace-pre pr-6 text-[#D8DEE9]">
                    {line || ' '}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </section>
    </div>
  );
}
