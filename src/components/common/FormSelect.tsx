import React, { useState, useRef, useEffect } from 'react';
import { ChevronDown, Check } from 'lucide-react';
import { motion, AnimatePresence } from 'motion/react';
import { useAppAnimations } from '../../context/AnimationContext';
import { IOS_EASE } from '../../utils/animations';

export interface FormSelectOption<T extends string | number = string> {
  value: T;
  label: string;
  sublabel?: string;
  icon?: React.ReactNode;
}

interface FormSelectProps<T extends string | number = string> {
  value: T;
  onChange: (value: T) => void;
  options: FormSelectOption<T>[];
  label?: string;
  placeholder?: string;
  disabled?: boolean;
  className?: string;
  menuClassName?: string;
  size?: 'sm' | 'md';
}

export function FormSelect<T extends string | number = string>({
  value,
  onChange,
  options,
  label,
  placeholder = 'Выберите...',
  disabled = false,
  className = '',
  menuClassName = '',
  size = 'md',
}: FormSelectProps<T>) {
  const [isOpen, setIsOpen] = useState(false);
  const containerRef = useRef<HTMLDivElement>(null);
  const { isMotionReduced } = useAppAnimations();

  const selectedOption = options.find((opt) => opt.value === value);

  useEffect(() => {
    function handleClickOutside(event: MouseEvent) {
      if (containerRef.current && !containerRef.current.contains(event.target as Node)) {
        setIsOpen(false);
      }
    }
    if (isOpen) {
      document.addEventListener('mousedown', handleClickOutside);
    }
    return () => {
      document.removeEventListener('mousedown', handleClickOutside);
    };
  }, [isOpen]);

  useEffect(() => {
    function handleKeyDown(e: KeyboardEvent) {
      if (e.key === 'Escape' && isOpen) {
        setIsOpen(false);
      }
    }
    window.addEventListener('keydown', handleKeyDown);
    return () => window.removeEventListener('keydown', handleKeyDown);
  }, [isOpen]);

  const handleSelect = (val: T) => {
    onChange(val);
    setIsOpen(false);
  };

  const isSmall = size === 'sm';

  return (
    <div className={`relative w-full text-left ${className}`} ref={containerRef}>
      {label && (
        <label className="block text-[11px] font-bold text-[#869194] mb-1.5 uppercase tracking-wider">
          {label}
        </label>
      )}

      {/* Trigger Button */}
      <button
        type="button"
        disabled={disabled}
        onClick={() => setIsOpen((prev) => !prev)}
        className={`w-full flex items-center justify-between gap-2 bg-[#161F23] border ${
          isOpen ? 'border-[#58C995] ring-1 ring-[#58C995]/25' : 'border-[#243136] hover:border-[#34444A]'
        } rounded-xl ${
          isSmall ? 'h-9 px-3 text-xs' : 'h-11 px-3.5 text-xs sm:text-sm'
        } text-[#E8E9E7] transition-colors cursor-pointer disabled:opacity-50 disabled:cursor-not-allowed active:scale-[0.99]`}
      >
        <div className="flex items-center gap-2 truncate min-w-0">
          {selectedOption?.icon && <span className="shrink-0">{selectedOption.icon}</span>}
          <span className="truncate font-medium">
            {selectedOption ? selectedOption.label : placeholder}
          </span>
        </div>

        <ChevronDown
          className={`w-4 h-4 text-[#869194] shrink-0 transition-transform duration-150 ${
            isOpen ? 'rotate-180 text-[#58C995]' : ''
          }`}
        />
      </button>

      {/* Dropdown Menu */}
      <AnimatePresence>
        {isOpen && (
          <motion.div
            initial={isMotionReduced ? false : { opacity: 0, y: -4, scale: 0.98 }}
            animate={{ opacity: 1, y: 0, scale: 1 }}
            exit={isMotionReduced ? undefined : { opacity: 0, y: -3, scale: 0.98 }}
            transition={{ duration: isMotionReduced ? 0 : 0.14, ease: IOS_EASE }}
            className={`absolute left-0 right-0 mt-1.5 z-50 bg-[#11181B] border border-[#243136] rounded-2xl shadow-[0_12px_32px_rgba(0,0,0,0.72)] overflow-hidden max-h-60 overflow-y-auto overscroll-contain ${menuClassName}`}
          >
            <div className="p-1.5 space-y-0.5">
              {options.map((option) => {
                const isSelected = option.value === value;
                return (
                  <button
                    key={String(option.value)}
                    type="button"
                    onClick={() => handleSelect(option.value)}
                    className={`w-full flex items-center justify-between gap-2 px-3 py-2 rounded-xl text-left text-xs transition-colors cursor-pointer ${
                      isSelected
                        ? 'bg-[#142921] text-[#58C995] font-semibold'
                        : 'text-[#B6BFC1] hover:bg-[#161F23] hover:text-[#E8E9E7]'
                    }`}
                  >
                    <div className="flex items-center gap-2 truncate min-w-0">
                      {option.icon && (
                        <span className={`shrink-0 ${isSelected ? 'text-[#58C995]' : 'text-[#869194]'}`}>
                          {option.icon}
                        </span>
                      )}
                      <div className="min-w-0">
                        <div className="truncate">{option.label}</div>
                        {option.sublabel && (
                          <div className="text-[10px] text-[#869194] truncate">{option.sublabel}</div>
                        )}
                      </div>
                    </div>

                    {isSelected && (
                      <Check className="w-3.5 h-3.5 text-[#58C995] shrink-0" />
                    )}
                  </button>
                );
              })}
            </div>
          </motion.div>
        )}
      </AnimatePresence>
    </div>
  );
}
