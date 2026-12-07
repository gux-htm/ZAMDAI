// The app language: the person's pick, else the phone's language, else English (shared resolveLocale).
// Catalogs are bundled and read only for the language in use.
import { useMemo } from 'react';
import { resolveLocale, setCatalog, type Locale, type Strings } from '@Zamdai/i18n';
import { useLocaleStore } from '../stores/localeStore';

const CATALOGS: Record<string, () => Strings> = {
  de: () => require('@Zamdai/i18n/catalogs/de/mobile.json'),
  es: () => require('@Zamdai/i18n/catalogs/es/mobile.json'),
  fr: () => require('@Zamdai/i18n/catalogs/fr/mobile.json'),
  it: () => require('@Zamdai/i18n/catalogs/it/mobile.json'),
  nl: () => require('@Zamdai/i18n/catalogs/nl/mobile.json'),
  pl: () => require('@Zamdai/i18n/catalogs/pl/mobile.json'),
  pt: () => require('@Zamdai/i18n/catalogs/pt/mobile.json'),
  tr: () => require('@Zamdai/i18n/catalogs/tr/mobile.json'),
  id: () => require('@Zamdai/i18n/catalogs/id/mobile.json'),
  ru: () => require('@Zamdai/i18n/catalogs/ru/mobile.json'),
  ja: () => require('@Zamdai/i18n/catalogs/ja/mobile.json'),
  zh: () => require('@Zamdai/i18n/catalogs/zh/mobile.json'),
  hi: () => require('@Zamdai/i18n/catalogs/hi/mobile.json'),
  mr: () => require('@Zamdai/i18n/catalogs/mr/mobile.json'),
  gu: () => require('@Zamdai/i18n/catalogs/gu/mobile.json'),
  te: () => require('@Zamdai/i18n/catalogs/te/mobile.json'),
  ta: () => require('@Zamdai/i18n/catalogs/ta/mobile.json'),
  kn: () => require('@Zamdai/i18n/catalogs/kn/mobile.json'),
  ml: () => require('@Zamdai/i18n/catalogs/ml/mobile.json'),
  bn: () => require('@Zamdai/i18n/catalogs/bn/mobile.json'),
  pa: () => require('@Zamdai/i18n/catalogs/pa/mobile.json'),
  or: () => require('@Zamdai/i18n/catalogs/or/mobile.json'),
  as: () => require('@Zamdai/i18n/catalogs/as/mobile.json'),
};

/** The phone's language as a BCP 47 tag (Hermes Intl follows the system locale on iOS and Android). */
export function systemLanguages(): string[] {
  try {
    const tag = Intl.DateTimeFormat().resolvedOptions().locale;
    return tag ? [tag] : [];
  } catch {
    return [];
  }
}

/** Resolves the app language and makes it the active catalog. Returns the locale now in use. */
export function applyAppLanguage(picked: string | null, system: readonly string[] = systemLanguages()): Locale {
  const locale = resolveLocale(system, picked);
  const load = CATALOGS[locale.code];
  setCatalog(locale.code, load ? load() : null);
  return locale;
}

/** The app language, applied before the caller's children render. Key the app root on its code. */
export function useAppLanguage(): Locale {
  const picked = useLocaleStore(s => s.picked);
  return useMemo(() => applyAppLanguage(picked), [picked]);
}
