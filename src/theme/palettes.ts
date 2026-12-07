// Colours come from @Zamdai/design, the one token source desktop also reads; shadows are
// React Native's form of the same look and stay here.
import { COLORS_LIGHT, COLORS_DARK, type ThemeColors } from '@Zamdai/design';

export { COLORS_LIGHT, COLORS_DARK };
export type { ThemeColors };

interface ShadowStyle {
  boxShadow: string;
}

export type ThemeShadows = {
  small: ShadowStyle;
  medium: ShadowStyle;
  large: ShadowStyle;
  glow: ShadowStyle;
  /** A shadow along the bottom edge only: a fixed bar that content scrolls under. */
  edge: ShadowStyle;
};



// ── Light shadows (soft, friendly, with warm tints) ─────────────────
// Uses CSS boxShadow (RN 0.76+ with New Architecture) for cross-platform
// shadow rendering. Cartoonish style with softer, more playful shadows.
export const SHADOWS_LIGHT: ThemeShadows = {
  small: {
    boxShadow: '0px 2px 12px 0px rgba(100,80,220,0.12)',
  },
  medium: {
    boxShadow: '0px 4px 16px 0px rgba(100,80,220,0.15)',
  },
  large: {
    boxShadow: '0px 8px 24px 0px rgba(100,80,220,0.20)',
  },
  glow: {
    boxShadow: '0px 0px 20px 2px rgba(255,180,50,0.40)',
  },
  edge: {
    boxShadow: '0px 8px 8px -6px rgba(100,80,220,0.18)',
  },
};

// ── Dark shadows (soft warm glow, friendly depth) ───────────────────
export const SHADOWS_DARK: ThemeShadows = {
  small: {
    boxShadow: '0px 2px 10px 0px rgba(180,160,255,0.22)',
  },
  medium: {
    boxShadow: '0px 4px 14px 0px rgba(180,160,255,0.25)',
  },
  large: {
    boxShadow: '0px 6px 20px 0px rgba(180,160,255,0.30)',
  },
  glow: {
    boxShadow: '0px 0px 18px 2px rgba(255,200,100,0.45)',
  },
  edge: {
    boxShadow: '0px 8px 8px -6px rgba(0,0,0,0.5)',
  },
};

// ── Elevation factory (friendly, rounded surfaces) ─────────────────
export function createElevation(colors: ThemeColors) {
  return {
    level0: {
      backgroundColor: colors.background,
      borderWidth: 0,
      borderColor: 'transparent',
    },
    level1: {
      backgroundColor: colors.surface,
      borderWidth: 1,
      borderColor: colors.border,
    },
    level2: {
      backgroundColor: colors.surfaceLight,
      borderWidth: 1,
      borderColor: colors.borderLight,
    },
    // Sheets are solid: a see-through sheet let the page behind read through its rows.
    // Increased border radius for friendly, cartoonish feel.
    level3: {
      backgroundColor: colors.surface,
      borderTopWidth: 1,
      borderColor: colors.borderLight,
      borderRadius: 24,
      blur: {
        ios: { blurAmount: 10, blurType: colors.background === '#0A0A0A' ? 'dark' : 'light' },
        android: { overlayColor: colors.overlay },
      },
    },
    level4: {
      backgroundColor: colors.surface,
      borderTopWidth: 1,
      borderColor: colors.borderLight,
      borderRadius: 24,
      blur: {
        ios: { blurAmount: 15, blurType: colors.background === '#0A0A0A' ? 'dark' : 'light' },
        android: { overlayColor: colors.overlay },
      },
    },
    handle: {
      width: 40,
      height: 4,
      backgroundColor: colors.textMuted,
      borderRadius: 4,
      alignSelf: 'center' as const,
    },
  } as const;
}
