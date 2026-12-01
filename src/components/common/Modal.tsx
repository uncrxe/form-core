import React, { useEffect } from 'react';
import { createPortal } from 'react-dom';
import { motion, AnimatePresence } from 'motion/react';
import { X, AlertTriangle, Info, HelpCircle } from 'lucide-react';
import { modalBackdropVariants, modalDialogVariants } from '../../utils/animations';
import { useAppAnimations } from '../../context/AnimationContext';

// Reference-counted body scroll lock so stacked modals never prematurely unlock background scroll
let activeScrollLockCount = 0;
let savedBodyOverflow = '';

function acquireBodyScrollLock(): () => void {
  if (typeof document === 'undefined') return () => {};
  if (activeScrollLockCount === 0) {
    savedBodyOverflow = document.body.style.overflow;
    document.body.style.overflow = 'hidden';
  }
  activeScrollLockCount += 1;

  let released = false;
  return () => {
    if (released) return;
    released = true;
    activeScrollLockCount = Math.max(0, activeScrollLockCount - 1);
    if (activeScrollLockCount === 0) {
      document.body.style.overflow = savedBodyOverflow;
    }
  };
}

export interface ModalProps {
  isOpen: boolean;
  onClose: () => void;
  title?: React.ReactNode;
  subtitle?: string;
  icon?: React.ReactNode;
  children: React.ReactNode;
  footer?: React.ReactNode;
  headerActions?: React.ReactNode;
  maxWidth?: string;
  maxHeight?: string;
  showCloseButton?: boolean;
  preventBackdropClose?: boolean;
  zIndex?: string;
  className?: string;
  bodyClassName?: string;
  disableBodyScroll?: boolean;
  surfaceVariant?: 'default' | 'graphite';
}

export const Modal: React.FC<ModalProps> = ({
  isOpen,
  onClose,
  title,
  subtitle,
  icon,
  children,
  footer,
  headerActions,
  maxWidth = 'max-w-md',
  maxHeight = 'max-h-[86dvh]',
  showCloseButton = true,
  preventBackdropClose = false,
  zIndex = 'z-[100]',
  className = '',
  bodyClassName = '',
  disableBodyScroll = false,
}) => {
  const { isMotionReduced } = useAppAnimations();

  useEffect(() => {
    if (!isOpen) return;
    return acquireBodyScrollLock();
  }, [isOpen]);

  useEffect(() => {
    if (!isOpen || typeof window === 'undefined') return;
    const handleKeyDown = (e: KeyboardEvent) => {
      if (e.key === 'Escape' && !preventBackdropClose) {
        onClose();
      }
    };
    window.addEventListener('keydown', handleKeyDown);
    return () => window.removeEventListener('keydown', handleKeyDown);
  }, [isOpen, onClose, preventBackdropClose]);

  const content = (
    <AnimatePresence>
      {isOpen && (
        <div
          className={`fixed inset-0 ${zIndex} flex items-center justify-center p-3 sm:p-4 select-none font-sans overflow-hidden pointer-events-auto`}
          role="dialog"
          aria-modal="true"
        >
          {/* Scrim overlay: translucent dark graphite without expensive backdrop-blur */}
          <motion.div
            variants={isMotionReduced ? undefined : modalBackdropVariants}
            initial={isMotionReduced ? false : 'initial'}
            animate="animate"
            exit={isMotionReduced ? undefined : 'exit'}
            onClick={() => {
              if (!preventBackdropClose) onClose();
            }}
            className="fixed inset-0 bg-black/70 cursor-pointer"
            aria-hidden="true"
          />

          {/* Modal Dialog Container */}
          <motion.div
            variants={isMotionReduced ? undefined : modalDialogVariants}
            initial={isMotionReduced ? false : 'initial'}
            animate="animate"
            exit={isMotionReduced ? undefined : 'exit'}
            className={`relative w-full ${maxWidth} ${maxHeight} bg-[#11181B] border border-[#1E282B] rounded-3xl text-[#E8E9E7] shadow-[0_16px_44px_rgba(0,0,0,0.75)] flex flex-col overflow-hidden z-10 ${className}`}
            onClick={(e) => e.stopPropagation()}
          >
            {/* Fixed Header */}
            {(title || showCloseButton || headerActions) && (
              <div className="flex items-center justify-between gap-3 px-5 py-4 border-b border-[#1E282B] bg-[#11181B] shrink-0">
                <div className="flex items-center gap-3 min-w-0 flex-1">
                  {icon && (
                    <div className="w-10 h-10 rounded-2xl bg-[#161F23] border border-[#243136] text-[#58C995] flex items-center justify-center shrink-0">
                      {icon}
                    </div>
                  )}
                  <div className="min-w-0 flex-1">
                    {typeof title === 'string' ? (
                      <h2 className="text-base sm:text-lg font-extrabold tracking-tight text-[#E8E9E7] truncate leading-tight">
                        {title}
                      </h2>
                    ) : (
                      title
                    )}
                    {subtitle && (
                      <p className="text-xs mt-0.5 truncate leading-tight font-medium text-[#869194]">
                        {subtitle}
                      </p>
                    )}
                  </div>
                </div>

                <div className="flex items-center gap-2 shrink-0">
                  {headerActions}
                  {showCloseButton && (
                    <button
                      type="button"
                      onClick={onClose}
                      className="w-9 h-9 rounded-full bg-[#161F23] border border-[#243136] text-[#869194] hover:text-[#E8E9E7] hover:border-[#58C995]/50 flex items-center justify-center transition-colors cursor-pointer active:scale-95"
                      title="Закрыть"
                      aria-label="Закрыть"
                    >
                      <X className="w-4 h-4 stroke-[2.2]" />
                    </button>
                  )}
                </div>
              </div>
            )}

            {/* Content Area */}
            <div
              className={
                disableBodyScroll
                  ? `flex-1 min-h-0 flex flex-col overflow-hidden ${bodyClassName}`
                  : `flex-1 min-h-0 overflow-y-auto px-5 py-4 space-y-3.5 no-scrollbar text-xs sm:text-sm leading-relaxed touch-pan-y [overscroll-behavior-y:contain] ${bodyClassName}`
              }
              style={disableBodyScroll ? undefined : { WebkitOverflowScrolling: 'touch' }}
            >
              {children}
            </div>

            {/* Fixed Sticky Footer */}
            {footer && (
              <div className="px-5 py-3.5 border-t border-[#1E282B] bg-[#11181B] shrink-0 mt-auto">
                {footer}
              </div>
            )}
          </motion.div>
        </div>
      )}
    </AnimatePresence>
  );

  if (typeof document === 'undefined') return null;
  return createPortal(content, document.body);
};

// ============================================================================
// Unified Confirm Modal (Replaces window.confirm)
// ============================================================================
export interface ConfirmModalProps {
  isOpen: boolean;
  onClose: () => void;
  onConfirm: () => void;
  title: string;
  description: string;
  confirmText?: string;
  cancelText?: string;
  variant?: 'danger' | 'warning' | 'mint' | 'info';
  icon?: React.ReactNode;
}

export const ConfirmModal: React.FC<ConfirmModalProps> = ({
  isOpen,
  onClose,
  onConfirm,
  title,
  description,
  confirmText = 'Подтвердить',
  cancelText = 'Отмена',
  variant = 'mint',
  icon,
}) => {
  const { isMotionReduced } = useAppAnimations();

  useEffect(() => {
    if (!isOpen) return;
    return acquireBodyScrollLock();
  }, [isOpen]);

  useEffect(() => {
    if (!isOpen || typeof window === 'undefined') return;
    const handleKeyDown = (e: KeyboardEvent) => {
      if (e.key === 'Escape') onClose();
    };
    window.addEventListener('keydown', handleKeyDown);
    return () => window.removeEventListener('keydown', handleKeyDown);
  }, [isOpen, onClose]);

  const getVariantStyles = () => {
    switch (variant) {
      case 'danger':
        return {
          iconBg: 'bg-[#2B1414] border-[#5C2626]',
          defaultIcon: <AlertTriangle className="w-5 h-5 text-[#F87171]" />,
          btnClass: 'bg-[#E05353] hover:bg-[#eb6767] text-white',
        };
      case 'warning':
        return {
          iconBg: 'bg-[#271F11] border-[#543E19]',
          defaultIcon: <AlertTriangle className="w-5 h-5 text-[#E5A83B]" />,
          btnClass: 'bg-[#E5A83B] hover:bg-[#eab657] text-[#080D0E]',
        };
      case 'info':
        return {
          iconBg: 'bg-[#161F23] border-[#243136]',
          defaultIcon: <Info className="w-5 h-5 text-[#58C995]" />,
          btnClass: 'bg-[#58C995] hover:bg-[#68D7A4] text-[#080D0E]',
        };
      case 'mint':
      default:
        return {
          iconBg: 'bg-[#142921] border-[#2D5E48]',
          defaultIcon: <HelpCircle className="w-5 h-5 text-[#58C995]" />,
          btnClass: 'bg-[#58C995] hover:bg-[#68D7A4] text-[#080D0E]',
        };
    }
  };

  const v = getVariantStyles();

  const content = (
    <AnimatePresence>
      {isOpen && (
        <div
          className="fixed inset-0 z-[110] flex items-center justify-center p-3 sm:p-4 select-none font-sans overflow-hidden pointer-events-auto"
          role="dialog"
          aria-modal="true"
        >
          <motion.div
            variants={isMotionReduced ? undefined : modalBackdropVariants}
            initial={isMotionReduced ? false : 'initial'}
            animate="animate"
            exit={isMotionReduced ? undefined : 'exit'}
            onClick={onClose}
            className="fixed inset-0 bg-black/72 cursor-pointer"
            aria-hidden="true"
          />

          <motion.div
            variants={isMotionReduced ? undefined : modalDialogVariants}
            initial={isMotionReduced ? false : 'initial'}
            animate="animate"
            exit={isMotionReduced ? undefined : 'exit'}
            className="relative w-full max-w-sm max-h-[82dvh] bg-[#11181B] border border-[#1E282B] rounded-3xl p-5 text-[#E8E9E7] shadow-[0_16px_44px_rgba(0,0,0,0.75)] flex flex-col z-10"
            onClick={(e) => e.stopPropagation()}
          >
            <div className="flex items-center gap-3 pb-3.5 border-b border-[#1E282B] shrink-0">
              <div
                className={`w-10 h-10 rounded-2xl border flex items-center justify-center shrink-0 ${v.iconBg}`}
              >
                {icon || v.defaultIcon}
              </div>
              <div className="min-w-0 flex-1">
                <h3 className="text-base font-extrabold text-[#E8E9E7] tracking-tight leading-tight">
                  {title}
                </h3>
              </div>
            </div>

            <p className="py-4 text-xs sm:text-sm text-[#B6BFC1] leading-relaxed">
              {description}
            </p>

            <div className="grid grid-cols-2 gap-2.5 pt-3 border-t border-[#1E282B] shrink-0">
              <button
                type="button"
                onClick={onClose}
                className="w-full h-11 bg-[#161F23] hover:bg-[#1C272C] border border-[#243136] text-[#B6BFC1] hover:text-[#E8E9E7] font-semibold text-xs sm:text-sm rounded-2xl cursor-pointer active:scale-95 transition-colors text-center"
              >
                {cancelText}
              </button>

              <button
                type="button"
                onClick={() => {
                  onConfirm();
                  onClose();
                }}
                className={`w-full h-11 font-bold text-xs sm:text-sm rounded-2xl cursor-pointer active:scale-95 transition-colors text-center ${v.btnClass}`}
              >
                {confirmText}
              </button>
            </div>
          </motion.div>
        </div>
      )}
    </AnimatePresence>
  );

  if (typeof document === 'undefined') return null;
  return createPortal(content, document.body);
};

// ============================================================================
// Unified Prompt Modal (Replaces window.prompt)
// ============================================================================
export interface PromptModalProps {
  isOpen: boolean;
  onClose: () => void;
  onSubmit: (value: string) => void;
  title: string;
  description?: string;
  defaultValue?: string;
  initialValue?: string;
  placeholder?: string;
  confirmText?: string;
  cancelText?: string;
}

export const PromptModal: React.FC<PromptModalProps> = ({
  isOpen,
  onClose,
  onSubmit,
  title,
  description,
  defaultValue = '',
  initialValue,
  placeholder = 'Введите текст...',
  confirmText = 'Сохранить',
  cancelText = 'Отмена',
}) => {
  const { isMotionReduced } = useAppAnimations();
  const initialText = initialValue !== undefined ? initialValue : defaultValue;
  const [value, setValue] = React.useState(initialText);

  useEffect(() => {
    if (!isOpen) return;
    return acquireBodyScrollLock();
  }, [isOpen]);

  useEffect(() => {
    if (!isOpen || typeof window === 'undefined') return;
    const handleKeyDown = (e: KeyboardEvent) => {
      if (e.key === 'Escape') onClose();
    };
    window.addEventListener('keydown', handleKeyDown);
    return () => window.removeEventListener('keydown', handleKeyDown);
  }, [isOpen, onClose]);

  useEffect(() => {
    if (isOpen) {
      setValue(initialValue !== undefined ? initialValue : defaultValue);
    }
  }, [isOpen, defaultValue, initialValue]);

  const handleSubmit = (e?: React.FormEvent) => {
    if (e) e.preventDefault();
    onSubmit(value);
    onClose();
  };

  const content = (
    <AnimatePresence>
      {isOpen && (
        <div
          className="fixed inset-0 z-[110] flex items-center justify-center p-3 sm:p-4 select-none font-sans overflow-hidden pointer-events-auto"
          role="dialog"
          aria-modal="true"
        >
          <motion.div
            variants={isMotionReduced ? undefined : modalBackdropVariants}
            initial={isMotionReduced ? false : 'initial'}
            animate="animate"
            exit={isMotionReduced ? undefined : 'exit'}
            onClick={onClose}
            className="fixed inset-0 bg-black/72 cursor-pointer"
            aria-hidden="true"
          />

          <motion.div
            variants={isMotionReduced ? undefined : modalDialogVariants}
            initial={isMotionReduced ? false : 'initial'}
            animate="animate"
            exit={isMotionReduced ? undefined : 'exit'}
            className="relative w-full max-w-sm max-h-[82dvh] bg-[#11181B] border border-[#1E282B] rounded-3xl p-5 text-[#E8E9E7] shadow-[0_16px_44px_rgba(0,0,0,0.75)] flex flex-col z-10"
            onClick={(e) => e.stopPropagation()}
          >
            <div className="flex items-center justify-between pb-3 border-b border-[#1E282B] shrink-0">
              <h3 className="text-base font-extrabold text-[#E8E9E7] tracking-tight">
                {title}
              </h3>
              <button
                type="button"
                onClick={onClose}
                className="w-9 h-9 rounded-full bg-[#161F23] border border-[#243136] text-[#869194] hover:text-[#E8E9E7] flex items-center justify-center cursor-pointer transition-colors"
                aria-label="Закрыть"
              >
                <X className="w-4 h-4" />
              </button>
            </div>

            {description && (
              <p className="pt-3 text-xs text-[#869194] leading-relaxed">
                {description}
              </p>
            )}

            <form onSubmit={handleSubmit} className="pt-3 space-y-3.5">
              <input
                type="text"
                autoFocus
                value={value}
                onChange={(e) => setValue(e.target.value)}
                placeholder={placeholder}
                className="w-full h-11 bg-[#0D1417] border border-[#243136] focus:border-[#58C995] rounded-2xl px-3.5 text-xs sm:text-sm text-[#E8E9E7] placeholder-[#6E7A7D] outline-none transition-colors"
              />

              <div className="grid grid-cols-2 gap-2.5 pt-1">
                <button
                  type="button"
                  onClick={onClose}
                  className="w-full h-11 bg-[#161F23] hover:bg-[#1C272C] border border-[#243136] text-[#B6BFC1] font-semibold text-xs sm:text-sm rounded-2xl cursor-pointer active:scale-95 transition-colors text-center"
                >
                  {cancelText}
                </button>

                <button
                  type="submit"
                  className="w-full h-11 bg-[#58C995] hover:bg-[#68D7A4] text-[#080D0E] font-bold text-xs sm:text-sm rounded-2xl cursor-pointer active:scale-95 transition-colors text-center"
                >
                  {confirmText}
                </button>
              </div>
            </form>
          </motion.div>
        </div>
      )}
    </AnimatePresence>
  );

  if (typeof document === 'undefined') return null;
  return createPortal(content, document.body);
};
