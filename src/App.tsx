import { useState } from 'react';
import { Download } from 'lucide-react';
import { AndroidSimulator } from './components/AndroidSimulator';
import { CodeExplorer } from './components/CodeExplorer';
import { DeployGuide } from './components/DeployGuide';
import { downloadProjectAsZip } from './lib/projectFiles';

type ViewTab = 'simulator' | 'explorer' | 'guide';

const NAV_ITEMS: { id: ViewTab; label: string }[] = [
  { id: 'simulator', label: 'المحاكي التفاعلي' },
  { id: 'explorer', label: 'مستكشف الملفات' },
  { id: 'guide', label: 'بناء APK والتفعيل' },
];

export default function App() {
  const [activeTab, setActiveTab] = useState<ViewTab>('simulator');
  const [explorerFilePath, setExplorerFilePath] = useState<string | undefined>(undefined);
  const [downloadingZip, setDownloadingZip] = useState(false);

  function openInExplorer(filePath: string) {
    setExplorerFilePath(filePath);
    setActiveTab('explorer');
  }

  async function handleDownloadZip() {
    setDownloadingZip(true);
    try {
      await downloadProjectAsZip();
    } finally {
      setDownloadingZip(false);
    }
  }

  return (
    <div className="min-h-screen bg-[#0B0E14] text-[#E6EAF2]">
      {/* Strict 3-zone top bar */}
      <header className="sticky top-0 z-40 border-b border-[#232B3B] bg-[#0B0E14]/95 backdrop-blur-xs">
        <div className="mx-auto flex h-16 max-w-[1360px] items-center justify-between gap-8 px-6">
          {/* Zone 1: Single text element wordmark */}
          <button
            type="button"
            onClick={() => setActiveTab('simulator')}
            dir="ltr"
            className="text-base font-bold tracking-tight text-[#E6EAF2] whitespace-nowrap shrink-0"
          >
            StudyLock Kiosk
          </button>

          {/* Zone 2: Clean single-line text navigation links */}
          <nav className="hidden items-center gap-7 sm:flex" aria-label="التنقل الرئيسي">
            {NAV_ITEMS.map((item) => {
              const active = activeTab === item.id;
              return (
                <button
                  key={item.id}
                  type="button"
                  onClick={() => setActiveTab(item.id)}
                  className={`relative py-2 text-sm font-medium transition-colors whitespace-nowrap shrink-0 ${
                    active ? 'text-[#E6EAF2]' : 'text-[#9AA5B8] hover:text-[#E6EAF2]'
                  }`}
                >
                  {item.label}
                  {active && (
                    <span className="absolute right-0 bottom-0 left-0 h-[2px] rounded-full bg-[#10B981]" />
                  )}
                </button>
              );
            })}
          </nav>

          {/* Zone 3: 1 primary action */}
          <div className="flex shrink-0 items-center">
            <button
              type="button"
              onClick={handleDownloadZip}
              disabled={downloadingZip}
              className="inline-flex h-10 items-center gap-2 rounded-lg bg-[#10B981] px-4 text-xs font-bold text-[#06130E] transition-colors hover:bg-[#059669] disabled:opacity-60 whitespace-nowrap shrink-0"
            >
              <Download className="h-3.5 w-3.5" />
              {downloadingZip ? 'جاري التجهيز…' : 'تحميل المشروع ZIP'}
            </button>
          </div>
        </div>

        {/* Mobile navigation row */}
        <div className="flex items-center gap-4 overflow-x-auto border-t border-[#1A202D] px-6 py-2 sm:hidden">
          {NAV_ITEMS.map((item) => {
            const active = activeTab === item.id;
            return (
              <button
                key={item.id}
                type="button"
                onClick={() => setActiveTab(item.id)}
                className={`py-1 text-xs font-medium whitespace-nowrap shrink-0 ${
                  active ? 'text-[#10B981]' : 'text-[#9AA5B8]'
                }`}
              >
                {item.label}
              </button>
            );
          })}
        </div>
      </header>

      <main>
        {activeTab === 'simulator' && (
          <AndroidSimulator
            onOpenWorkflow={() => openInExplorer('.github/workflows/build_android.yml')}
          />
        )}
        {activeTab === 'explorer' && (
          <CodeExplorer key={explorerFilePath || 'default'} initialFilePath={explorerFilePath} />
        )}
        {activeTab === 'guide' && (
          <DeployGuide onInspectFile={openInExplorer} />
        )}
      </main>
    </div>
  );
}
