import JSZip from 'jszip';

import workflowYml from '../../.github/workflows/build_android.yml?raw';
import gitignoreContent from '../../android_project/.gitignore?raw';
import readmeAr from '../../android_project/README_AR.md?raw';
import settingsGradle from '../../android_project/settings.gradle.kts?raw';
import rootBuildGradle from '../../android_project/build.gradle.kts?raw';
import gradleProps from '../../android_project/gradle.properties?raw';
import appBuildGradle from '../../android_project/app/build.gradle.kts?raw';
import proguardRules from '../../android_project/app/proguard-rules.pro?raw';

import androidManifest from '../../android_project/app/src/main/AndroidManifest.xml?raw';
import accessibilityServiceConfig from '../../android_project/app/src/main/res/xml/accessibility_service_config.xml?raw';

import studyLockAppKt from '../../android_project/app/src/main/java/com/studylock/kiosk/StudyLockApp.kt?raw';
import sessionModelKt from '../../android_project/app/src/main/java/com/studylock/kiosk/SessionModel.kt?raw';
import sessionStorageKt from '../../android_project/app/src/main/java/com/studylock/kiosk/SessionStorage.kt?raw';
import kioskPermissionsKt from '../../android_project/app/src/main/java/com/studylock/kiosk/KioskPermissions.kt?raw';
import kioskAccessibilityServiceKt from '../../android_project/app/src/main/java/com/studylock/kiosk/KioskAccessibilityService.kt?raw';
import bootReceiverKt from '../../android_project/app/src/main/java/com/studylock/kiosk/BootReceiver.kt?raw';
import mathChallengeDialogKt from '../../android_project/app/src/main/java/com/studylock/kiosk/MathChallengeDialog.kt?raw';
import sessionAdapterKt from '../../android_project/app/src/main/java/com/studylock/kiosk/SessionAdapter.kt?raw';
import mainActivityKt from '../../android_project/app/src/main/java/com/studylock/kiosk/MainActivity.kt?raw';
import lockActivityKt from '../../android_project/app/src/main/java/com/studylock/kiosk/LockActivity.kt?raw';

import layoutMain from '../../android_project/app/src/main/res/layout/activity_main.xml?raw';
import layoutLock from '../../android_project/app/src/main/res/layout/activity_lock.xml?raw';
import layoutItemSession from '../../android_project/app/src/main/res/layout/item_session.xml?raw';
import layoutMathDialog from '../../android_project/app/src/main/res/layout/dialog_math_challenge.xml?raw';

import valuesColors from '../../android_project/app/src/main/res/values/colors.xml?raw';
import valuesStrings from '../../android_project/app/src/main/res/values/strings.xml?raw';
import valuesThemes from '../../android_project/app/src/main/res/values/themes.xml?raw';

import bgCardDark from '../../android_project/app/src/main/res/drawable/bg_card_dark.xml?raw';
import bgInputDark from '../../android_project/app/src/main/res/drawable/bg_input_dark.xml?raw';
import bgChipDuration from '../../android_project/app/src/main/res/drawable/bg_chip_duration.xml?raw';
import icLauncherBg from '../../android_project/app/src/main/res/drawable/ic_launcher_background.xml?raw';
import icLauncherFg from '../../android_project/app/src/main/res/drawable/ic_launcher_foreground.xml?raw';
import icLockShield from '../../android_project/app/src/main/res/drawable/ic_lock_shield.xml?raw';
import mipmapLauncher from '../../android_project/app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml?raw';

export type FileCategory = 'build' | 'manifest' | 'kotlin' | 'layout' | 'resources';

export interface ProjectFileEntry {
  path: string;
  name: string;
  category: FileCategory;
  language: 'kotlin' | 'xml' | 'yaml' | 'gradle' | 'markdown' | 'text';
  summary: string;
  content: string;
}

export const CATEGORY_LABELS: Record<FileCategory, string> = {
  kotlin: 'كود Kotlin',
  layout: 'واجهات XML',
  manifest: 'الصلاحيات والمانيفست',
  build: 'إعدادات البناء و CI/CD',
  resources: 'الألوان والنصوص والأيقونات',
};

export const PROJECT_FILES: ProjectFileEntry[] = [
  // Build & CI/CD
  {
    path: '.github/workflows/build_android.yml',
    name: 'build_android.yml',
    category: 'build',
    language: 'yaml',
    summary: 'سير عمل GitHub Actions لبناء Debug APK تلقائياً من الجذر أو من android_project/.',
    content: workflowYml,
  },
  {
    path: 'settings.gradle.kts',
    name: 'settings.gradle.kts',
    category: 'build',
    language: 'gradle',
    summary: 'إعداد مستودعات Gradle وتعريف وحدة :app.',
    content: settingsGradle,
  },
  {
    path: 'build.gradle.kts',
    name: 'build.gradle.kts (Project)',
    category: 'build',
    language: 'gradle',
    summary: 'تعريف إضافات Android Gradle Plugin و Kotlin للمشروع.',
    content: rootBuildGradle,
  },
  {
    path: 'app/build.gradle.kts',
    name: 'build.gradle.kts (App)',
    category: 'build',
    language: 'gradle',
    summary: 'إعدادات الحزمة com.studylock.kiosk و SDK 26–34 ومكتبات AndroidX.',
    content: appBuildGradle,
  },
  {
    path: 'gradle.properties',
    name: 'gradle.properties',
    category: 'build',
    language: 'text',
    summary: 'تهيئة ذاكرة البناء وتفعيل AndroidX.',
    content: gradleProps,
  },
  {
    path: 'app/proguard-rules.pro',
    name: 'proguard-rules.pro',
    category: 'build',
    language: 'text',
    summary: 'حماية KioskAccessibilityService و BootReceiver عند التصغير.',
    content: proguardRules,
  },
  {
    path: 'README_AR.md',
    name: 'README_AR.md',
    category: 'build',
    language: 'markdown',
    summary: 'دليل تفعيل الأذونات الثلاثة بدون Device Owner وبناء APK عبر GitHub Actions.',
    content: readmeAr,
  },
  {
    path: '.gitignore',
    name: '.gitignore',
    category: 'build',
    language: 'text',
    summary: 'تجاهل ملفات البناء المؤقتة والمفاتيح المحلية.',
    content: gitignoreContent,
  },

  // Manifest & Accessibility Config
  {
    path: 'app/src/main/AndroidManifest.xml',
    name: 'AndroidManifest.xml',
    category: 'manifest',
    language: 'xml',
    summary: 'تعريف HOME Launcher على LockActivity، و KioskAccessibilityService، و SYSTEM_ALERT_WINDOW، و BootReceiver.',
    content: androidManifest,
  },
  {
    path: 'app/src/main/res/xml/accessibility_service_config.xml',
    name: 'accessibility_service_config.xml',
    category: 'manifest',
    language: 'xml',
    summary: 'إعدادات خدمة إمكانية الوصول لمراقبة أحداث TYPE_WINDOW_STATE_CHANGED فقط.',
    content: accessibilityServiceConfig,
  },

  // Kotlin Source Files
  {
    path: 'app/src/main/java/com/studylock/kiosk/MainActivity.kt',
    name: 'MainActivity.kt',
    category: 'kotlin',
    language: 'kotlin',
    summary: 'الشاشة الرئيسية: التحقق من إذني Accessibility و Overlay وفتح إعداداتهما مباشرة، وسجل RecyclerView.',
    content: mainActivityKt,
  },
  {
    path: 'app/src/main/java/com/studylock/kiosk/LockActivity.kt',
    name: 'LockActivity.kt',
    category: 'kotlin',
    language: 'kotlin',
    summary: 'شاشة القفل الصارم: طبقة Overlay أعلى الشاشة، startLockTask()، العداد، التمديد أو الحفظ، وفك القفل الطارئ.',
    content: lockActivityKt,
  },
  {
    path: 'app/src/main/java/com/studylock/kiosk/KioskAccessibilityService.kt',
    name: 'KioskAccessibilityService.kt',
    category: 'kotlin',
    language: 'kotlin',
    summary: 'حارس الخلفية: ينفّذ GLOBAL_ACTION_BACK ويغلق شريط الإشعارات ويعيد LockActivity للمقدمة فوراً.',
    content: kioskAccessibilityServiceKt,
  },
  {
    path: 'app/src/main/java/com/studylock/kiosk/KioskPermissions.kt',
    name: 'KioskPermissions.kt',
    category: 'kotlin',
    language: 'kotlin',
    summary: 'فحص وفتح صفحات إعدادات Accessibility و Overlay و Default Home Launcher مباشرة.',
    content: kioskPermissionsKt,
  },
  {
    path: 'app/src/main/java/com/studylock/kiosk/MathChallengeDialog.kt',
    name: 'MathChallengeDialog.kt',
    category: 'kotlin',
    language: 'kotlin',
    summary: 'نافذة توليد مسائل رياضية عشوائية تتغير فوراً عند أي إجابة خاطئة.',
    content: mathChallengeDialogKt,
  },
  {
    path: 'app/src/main/java/com/studylock/kiosk/BootReceiver.kt',
    name: 'BootReceiver.kt',
    category: 'kotlin',
    language: 'kotlin',
    summary: 'إعادة فتح LockActivity فوراً بعد إعادة تشغيل الهاتف واستكمال العداد.',
    content: bootReceiverKt,
  },
  {
    path: 'app/src/main/java/com/studylock/kiosk/SessionStorage.kt',
    name: 'SessionStorage.kt',
    category: 'kotlin',
    language: 'kotlin',
    summary: 'تخزين دائم للسجل والجلسة النشطة عبر DeviceProtectedStorage + SharedPreferences JSON.',
    content: sessionStorageKt,
  },
  {
    path: 'app/src/main/java/com/studylock/kiosk/SessionAdapter.kt',
    name: 'SessionAdapter.kt',
    category: 'kotlin',
    language: 'kotlin',
    summary: 'محوّل RecyclerView لعرض سجل الجلسات الدراسية.',
    content: sessionAdapterKt,
  },
  {
    path: 'app/src/main/java/com/studylock/kiosk/SessionModel.kt',
    name: 'SessionModel.kt',
    category: 'kotlin',
    language: 'kotlin',
    summary: 'نماذج البيانات StudySession و ActiveSessionState.',
    content: sessionModelKt,
  },
  {
    path: 'app/src/main/java/com/studylock/kiosk/StudyLockApp.kt',
    name: 'StudyLockApp.kt',
    category: 'kotlin',
    language: 'kotlin',
    summary: 'كلاس Application لفرض الوضع الداكن في كامل التطبيق.',
    content: studyLockAppKt,
  },

  // XML Layouts
  {
    path: 'app/src/main/res/layout/activity_main.xml',
    name: 'activity_main.xml',
    category: 'layout',
    language: 'xml',
    summary: 'تصميم الواجهة الرئيسية الداكنة مع بطاقة الأذونات الثلاثة وإدخال الجلسة والسجل.',
    content: layoutMain,
  },
  {
    path: 'app/src/main/res/layout/activity_lock.xml',
    name: 'activity_lock.xml',
    category: 'layout',
    language: 'xml',
    summary: 'تصميم شاشة القفل الصارم وخيارات نهاية الوقت.',
    content: layoutLock,
  },
  {
    path: 'app/src/main/res/layout/item_session.xml',
    name: 'item_session.xml',
    category: 'layout',
    language: 'xml',
    summary: 'تصميم صف الجلسة الواحدة داخل RecyclerView.',
    content: layoutItemSession,
  },
  {
    path: 'app/src/main/res/layout/dialog_math_challenge.xml',
    name: 'dialog_math_challenge.xml',
    category: 'layout',
    language: 'xml',
    summary: 'تصميم نافذة التحدي الرياضي العشوائي.',
    content: layoutMathDialog,
  },

  // Values & Drawables
  {
    path: 'app/src/main/res/values/colors.xml',
    name: 'colors.xml',
    category: 'resources',
    language: 'xml',
    summary: 'لوحة الألوان الداكنة الموحدة للتطبيق.',
    content: valuesColors,
  },
  {
    path: 'app/src/main/res/values/strings.xml',
    name: 'strings.xml',
    category: 'resources',
    language: 'xml',
    summary: 'جميع النصوص العربية للتطبيق ورسائل الأذونات والتنبيه.',
    content: valuesStrings,
  },
  {
    path: 'app/src/main/res/values/themes.xml',
    name: 'themes.xml',
    category: 'resources',
    language: 'xml',
    summary: 'ثيم Material3 الداكن بدون شريط إجراءات.',
    content: valuesThemes,
  },
  {
    path: 'app/src/main/res/drawable/bg_card_dark.xml',
    name: 'bg_card_dark.xml',
    category: 'resources',
    language: 'xml',
    summary: 'خلفية البطاقات الداكنة بحواف رفيعة.',
    content: bgCardDark,
  },
  {
    path: 'app/src/main/res/drawable/bg_input_dark.xml',
    name: 'bg_input_dark.xml',
    category: 'resources',
    language: 'xml',
    summary: 'خلفية حقول الإدخال مع إطار تركيز أخضر.',
    content: bgInputDark,
  },
  {
    path: 'app/src/main/res/drawable/bg_chip_duration.xml',
    name: 'bg_chip_duration.xml',
    category: 'resources',
    language: 'xml',
    summary: 'خلفية أزرار الاختصار السريع للمدة.',
    content: bgChipDuration,
  },
  {
    path: 'app/src/main/res/drawable/ic_lock_shield.xml',
    name: 'ic_lock_shield.xml',
    category: 'resources',
    language: 'xml',
    summary: 'أيقونة درع القفل في ترويسة التطبيق.',
    content: icLockShield,
  },
  {
    path: 'app/src/main/res/drawable/ic_launcher_foreground.xml',
    name: 'ic_launcher_foreground.xml',
    category: 'resources',
    language: 'xml',
    summary: 'المقدمة الرسومية لأيقونة التطبيق المتكيفة.',
    content: icLauncherFg,
  },
  {
    path: 'app/src/main/res/drawable/ic_launcher_background.xml',
    name: 'ic_launcher_background.xml',
    category: 'resources',
    language: 'xml',
    summary: 'خلفية أيقونة التطبيق المتكيفة.',
    content: icLauncherBg,
  },
  {
    path: 'app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml',
    name: 'ic_launcher.xml',
    category: 'resources',
    language: 'xml',
    summary: 'تعريف أيقونة التطبيق التكيفية (Adaptive Icon).',
    content: mipmapLauncher,
  },
];

export async function downloadProjectAsZip(): Promise<void> {
  const zip = new JSZip();
  for (const file of PROJECT_FILES) {
    zip.file(file.path, file.content);
  }
  const blob = await zip.generateAsync({ type: 'blob' });
  const url = URL.createObjectURL(blob);
  const link = document.createElement('a');
  link.href = url;
  link.download = 'StudyLock-Kiosk-Android.zip';
  document.body.appendChild(link);
  link.click();
  document.body.removeChild(link);
  setTimeout(() => URL.revokeObjectURL(url), 1500);
}

export function downloadSingleFile(file: ProjectFileEntry): void {
  const blob = new Blob([file.content], { type: 'text/plain;charset=utf-8' });
  const url = URL.createObjectURL(blob);
  const link = document.createElement('a');
  link.href = url;
  link.download = file.name.replace(/\s*\([^)]*\)/g, '');
  document.body.appendChild(link);
  link.click();
  document.body.removeChild(link);
  setTimeout(() => URL.revokeObjectURL(url), 1500);
}
