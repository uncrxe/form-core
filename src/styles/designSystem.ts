/**
 * ============================================================================
 * FORM Core — Unified Design System (Graphite-Emerald & Mint)
 * ============================================================================
 */

export const DS = {
  colors: {
    bgPrimary: '#080D0E',        // Canvas background
    bgSecondary: '#0D1417',      // Input / inner well background
    cardSurface: '#11181B',      // Primary card & modal surface
    cardElevated: '#161F23',     // Inner card / row surface
    cardInset: '#0D1417',        // Input well
    cardAccentTint: '#142921',   // Selected chip / pill tint

    borderDefault: '#1E282B',
    borderSubtle: '#243136',
    borderActive: '#58C995',

    mintPrimary: '#58C995',
    mintSoft: '#68D7A4',
    mintDeep: '#142921',
    mintGlow: 'rgba(88, 201, 149, 0.16)',

    textPrimary: '#E8E9E7',
    textSecondary: '#B6BFC1',
    textSubCaption: '#869194',
    textMuted: '#6E7A7D',

    danger: '#E05353',
    dangerBg: '#2B1414',
    dangerBorder: '#5C2626',

    warning: '#E5A83B',
    warningBg: '#271F11',
  },

  geometry: {
    radiusSm: 'rounded-xl',
    radiusMd: 'rounded-2xl',
    radiusLg: 'rounded-2xl',
    radiusXl: 'rounded-3xl',
    radiusFull: 'rounded-full',
  },
} as const;

export const DS_CARD = {
  base: 'w-full bg-[#11181B] border border-[#1E282B] rounded-3xl p-4 sm:p-5 shadow-[0_4px_20px_rgba(0,0,0,0.35)]',
  elevated: 'w-full bg-[#161F23] border border-[#243136] rounded-3xl p-4 sm:p-5 shadow-[0_6px_24px_rgba(0,0,0,0.4)]',
  interactive: 'w-full bg-[#11181B] border border-[#1E282B] hover:border-[#58C995]/40 active:scale-[0.99] rounded-3xl p-4 sm:p-5 shadow-[0_4px_20px_rgba(0,0,0,0.35)] transition-colors cursor-pointer',
  iconBox: 'w-10 h-10 rounded-2xl bg-[#161F23] border border-[#243136] text-[#58C995] flex items-center justify-center shrink-0',
  secondaryBar: 'rounded-2xl bg-[#161F23] border border-[#243136] hover:border-[#58C995]/40 py-3 px-4 flex items-center justify-between text-xs sm:text-sm font-semibold text-[#E8E9E7] transition-colors cursor-pointer active:scale-[0.99]',
  insetRow: 'bg-[#161F23] border border-[#243136] rounded-2xl p-3.5',
  compact: 'bg-[#11181B] border border-[#1E282B] rounded-2xl p-4',
};

export const DS_BUTTON = {
  primary: 'w-full h-11 px-4 rounded-2xl bg-[#58C995] hover:bg-[#68D7A4] text-[#080D0E] font-bold text-xs sm:text-sm active:scale-[0.98] transition-colors flex items-center justify-center gap-2 cursor-pointer select-none',
  secondary: 'h-11 px-4 bg-[#161F23] hover:bg-[#1C272C] border border-[#243136] text-[#B6BFC1] hover:text-[#E8E9E7] font-semibold text-xs sm:text-sm rounded-2xl active:scale-[0.98] transition-colors flex items-center justify-center gap-2 cursor-pointer select-none',
  accentSoft: 'h-11 px-4 bg-[#142921] border border-[#58C995]/35 hover:border-[#58C995] text-[#58C995] font-semibold text-xs sm:text-sm rounded-2xl active:scale-[0.98] transition-colors flex items-center justify-center gap-2 cursor-pointer select-none',
  whitePill: 'rounded-full bg-[#E8E9E7] hover:bg-white text-[#080D0E] px-5 py-2.5 font-bold text-xs active:scale-95 transition-colors flex items-center justify-center gap-1.5 cursor-pointer select-none',
  whiteCircle: 'w-10 h-10 rounded-full bg-[#161F23] border border-[#243136] text-[#E8E9E7] flex items-center justify-center active:scale-95 transition-colors cursor-pointer select-none',
  darkCircle: 'w-9 h-9 rounded-full bg-[#161F23] border border-[#243136] text-[#869194] hover:text-[#E8E9E7] flex items-center justify-center active:scale-95 transition-colors cursor-pointer select-none',
  danger: 'h-11 px-4 bg-[#2B1414] border border-[#5C2626] text-[#F87171] font-bold text-xs sm:text-sm rounded-2xl hover:border-[#E05353] active:scale-[0.98] transition-colors flex items-center justify-center gap-2 cursor-pointer select-none',
  checkActive: 'w-9 h-9 rounded-full bg-[#58C995] text-[#080D0E] flex items-center justify-center cursor-pointer active:scale-95 transition-colors shrink-0',
  checkInactive: 'w-9 h-9 rounded-full border-2 border-[#243136] bg-transparent hover:border-[#58C995] flex items-center justify-center cursor-pointer active:scale-95 transition-colors shrink-0',
};

export const DS_CHIP = 'inline-flex items-center px-3 py-1.5 bg-[#161F23] border border-[#243136] rounded-full text-xs font-medium text-[#E8E9E7] whitespace-nowrap';

export const DS_BADGE = {
  pill: 'inline-flex items-center px-3 py-1 bg-[#142921] border border-[#58C995]/30 rounded-full text-xs font-bold text-[#58C995]',
  category: 'inline-flex items-center gap-1.5 px-3 py-1 rounded-full bg-[#161F23] border border-[#243136] text-xs font-semibold text-[#B6BFC1]',
  amber: 'inline-flex items-center gap-1.5 px-3 py-1 bg-[#271F11] border border-[#543E19] rounded-full text-xs font-bold text-[#E5A83B]',
  danger: 'inline-flex items-center gap-1.5 px-3 py-1 bg-[#2B1414] border border-[#5C2626] rounded-full text-xs font-bold text-[#F87171]',
};

export const DS_INPUT = {
  text: 'h-11 px-3.5 bg-[#0D1417] border border-[#243136] focus:border-[#58C995] focus:ring-1 focus:ring-[#58C995]/25 text-[#E8E9E7] placeholder-[#6E7A7D] text-xs sm:text-sm font-medium rounded-2xl outline-none transition-colors',
  numeric: 'h-11 px-3 bg-[#0D1417] border border-[#243136] focus:border-[#58C995] focus:ring-1 focus:ring-[#58C995]/25 text-center font-mono text-sm sm:text-base font-bold text-[#E8E9E7] placeholder-[#6E7A7D] rounded-2xl outline-none transition-colors tabular-nums',
  textarea: 'p-3.5 bg-[#0D1417] border border-[#243136] focus:border-[#58C995] focus:ring-1 focus:ring-[#58C995]/25 text-[#E8E9E7] placeholder-[#6E7A7D] text-xs sm:text-sm font-medium rounded-2xl outline-none transition-colors resize-none',
};

export const DS_MODAL = {
  backdrop: 'fixed inset-0 z-50 bg-black/72 flex items-center justify-center p-3.5 sm:p-5 select-none font-sans',
  dialog: 'w-full max-w-md bg-[#11181B] border border-[#1E282B] rounded-3xl max-h-[88dvh] flex flex-col overflow-hidden shadow-[0_16px_40px_rgba(0,0,0,0.7)] text-[#E8E9E7]',
  header: 'px-5 py-4 border-b border-[#1E282B] flex items-center justify-between bg-[#11181B]',
  title: 'text-base sm:text-lg font-extrabold text-[#E8E9E7] flex items-center gap-2 truncate tracking-tight',
  body: 'flex-1 min-h-0 overflow-y-auto px-5 py-4 space-y-3.5 no-scrollbar [overscroll-behavior:contain]',
  footer: 'px-5 py-3.5 border-t border-[#1E282B] bg-[#11181B] flex items-center gap-2.5 shrink-0',
};

export const DS_TYPO = {
  subCaption: 'uppercase tracking-wider text-[11px] font-bold text-[#869194]',
  cardTitle: 'font-extrabold text-[#E8E9E7] text-xl sm:text-2xl leading-tight tracking-tight',
  h1: 'text-2xl sm:text-3xl font-extrabold tracking-tight text-[#E8E9E7] leading-tight',
  h2: 'text-lg sm:text-xl font-extrabold tracking-tight text-[#E8E9E7] leading-snug',
  h3: 'text-base font-bold text-[#E8E9E7]',
  description: 'text-xs sm:text-sm text-[#B6BFC1] leading-relaxed font-normal',
  body: 'text-xs sm:text-sm text-[#B6BFC1] leading-relaxed',
  caption: 'text-[11px] font-medium text-[#869194]',
  metric: 'font-mono tabular-nums font-bold tracking-tight text-[#E8E9E7]',
  sectionLabel: 'text-[11px] font-bold uppercase tracking-wider text-[#869194] px-1',
};
