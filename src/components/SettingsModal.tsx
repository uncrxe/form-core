import React, { useState, useEffect } from 'react';
import {
  Palette,
  Bell,
  Dumbbell,
  Shield,
  Moon,
  Sparkles,
  Volume2,
  Vibrate,
  Search,
  Sliders,
  Database,
  Trash2,
  AlertTriangle,
  CheckCircle2,
  RefreshCw,
  Settings,
} from 'lucide-react';
import { motion, AnimatePresence } from 'motion/react';
import { StorageService } from '../services/storage';
import { SafeWriteResult } from '../services/migrations';
import { AppSettings, StorageHealthReport } from '../types/workout';
import { useAppAnimations } from '../context/AnimationContext';
import { FormSelect } from './common/FormSelect';
import { Modal, ConfirmModal } from './common/Modal';
import { AnimatedNumber, MotionSwitch } from './common/MotionPrimitives';
import { expandCollapseVariants, toastVariants } from '../utils/animations';
import { DS_BUTTON } from '../styles/designSystem';

interface SettingsModalProps {
  onClose: () => void;
  onResetData?: () => void | SafeWriteResult;
  onDataChanged?: () => void;
}

const SECTION_LABEL = 'text-[11px] font-bold text-[#869194] uppercase tracking-wider px-1 block';
const GROUP_CARD = 'bg-[#161F23] border border-[#243136] rounded-2xl overflow-hidden divide-y divide-[#1E282B]';
const ROW_ICON_BOX = 'w-9 h-9 rounded-xl bg-[#11181B] border border-[#243136] text-[#58C995] flex items-center justify-center shrink-0';

export const SettingsModal: React.FC<SettingsModalProps> = ({
  onClose,
  onResetData,
  onDataChanged,
}) => {
  const { setReducedMotion, isMotionReduced } = useAppAnimations();
  const [settings, setSettings] = useState<AppSettings>(() => StorageService.getSettings());
  const [searchQuery, setSearchQuery] = useState('');
  const [health, setHealth] = useState<StorageHealthReport>(() =>
    StorageService.getStorageHealth()
  );
  const [corruptedKeys, setCorruptedKeys] = useState<string[]>(() =>
    StorageService.getCorruptedKeys()
  );
  const [lastWriteError, setLastWriteError] = useState<string | null>(() =>
    StorageService.getLastWriteError()
  );
  const [statusNotice, setStatusNotice] = useState<{
    type: 'success' | 'error';
    message: string;
  } | null>(null);
  const [showResetConfirm, setShowResetConfirm] = useState(false);

  const refreshDiagnostics = () => {
    setHealth(StorageService.getStorageHealth());
    setCorruptedKeys(StorageService.getCorruptedKeys());
    setLastWriteError(StorageService.getLastWriteError());
    setSettings(StorageService.getSettings());
  };

  useEffect(() => {
    const unsub = StorageService.subscribe(() => {
      refreshDiagnostics();
    });
    return () => unsub();
  }, []);

  const handleUpdate = (partial: Partial<AppSettings>) => {
    const updated = StorageService.updateSettings(partial);
    const err = StorageService.getLastWriteError();
    if (err) {
      setStatusNotice({ type: 'error', message: err });
      setLastWriteError(err);
      return;
    }
    setSettings(updated);
    onDataChanged?.();
  };

  const handleConfirmReset = () => {
    setStatusNotice(null);
    let ok = true;
    let errorMsg: string | null = null;

    if (onResetData) {
      const res = onResetData();
      if (res && typeof res === 'object' && 'ok' in res) {
        ok = res.ok;
        errorMsg = res.error;
      }
    } else {
      const res = StorageService.resetAllData();
      ok = res.ok;
      errorMsg = res.error;
    }

    refreshDiagnostics();

    if (ok) {
      setStatusNotice({
        type: 'success',
        message: 'Все локальные данные и блокировки карантина полностью очищены.',
      });
      onDataChanged?.();
    } else {
      setStatusNotice({
        type: 'error',
        message: errorMsg || 'Не удалось полностью сбросить данные.',
      });
    }
  };

  const q = searchQuery.trim().toLowerCase();
  const matchSection = (...keywords: string[]) =>
    !q || keywords.some((kw) => kw.toLowerCase().includes(q));

  return (
    <>
      <Modal
        isOpen={true}
        onClose={onClose}
        title="Настройки"
        subtitle="Интерфейс, таймер и хранилище"
        icon={<Settings className="w-5 h-5" />}
        maxWidth="max-w-lg"
      >
        <div className="space-y-4">
          {/* Search Bar */}
          <div className="relative">
            <Search className="absolute left-3.5 top-1/2 -translate-y-1/2 w-4 h-4 text-[#869194] pointer-events-none" />
            <input
              type="text"
              placeholder="Поиск в настройках..."
              value={searchQuery}
              onChange={(e) => setSearchQuery(e.target.value)}
              className="w-full h-11 bg-[#161F23] border border-[#243136] rounded-2xl pl-10 pr-4 text-xs sm:text-sm text-[#E8E9E7] placeholder-[#6E7A7D] focus:outline-none focus:border-[#58C995] transition-colors"
            />
          </div>

          {/* SECTION 1: ВНЕШНИЙ ВИД */}
          {matchSection('интерфейс', 'оформление', 'тема', 'шрифт', 'акцентный цвет', 'движение') && (
            <div className="space-y-2">
              <span className={SECTION_LABEL}>
                Интерфейс и оформление
              </span>

              <div className={GROUP_CARD}>
                {/* Theme */}
                <div className="p-3.5 flex flex-col gap-2.5 sm:flex-row sm:items-center sm:justify-between sm:gap-3">
                  <div className="flex items-center gap-3 min-w-0 flex-1">
                    <div className={ROW_ICON_BOX}>
                      <Palette className="w-4 h-4" />
                    </div>
                    <div className="min-w-0">
                      <div className="text-xs sm:text-sm font-semibold text-[#E8E9E7]">
                        Тема интерфейса
                      </div>
                      <div className="text-[11px] text-[#869194]">
                        Тёмная графитовая
                      </div>
                    </div>
                  </div>
                  <div className="w-full sm:w-[152px] shrink-0">
                    <FormSelect
                      size="sm"
                      value={settings.theme}
                      onChange={(val) => handleUpdate({ theme: val as any })}
                      options={[
                        { value: 'dark', label: 'Тёмная' },
                        { value: 'light', label: 'Светлая' },
                        { value: 'system', label: 'Системная' },
                      ]}
                    />
                  </div>
                </div>

                {/* Text Size */}
                <div className="p-3.5 flex flex-col gap-2.5 sm:flex-row sm:items-center sm:justify-between sm:gap-3">
                  <div className="flex items-center gap-3 min-w-0 flex-1">
                    <div className={ROW_ICON_BOX}>
                      <Sliders className="w-4 h-4" />
                    </div>
                    <div className="min-w-0">
                      <div className="text-xs sm:text-sm font-semibold text-[#E8E9E7]">
                        Размер шрифта
                      </div>
                      <div className="text-[11px] text-[#869194]">
                        Масштаб текста
                      </div>
                    </div>
                  </div>
                  <div className="w-full sm:w-[152px] shrink-0">
                    <FormSelect
                      size="sm"
                      value={settings.textSize}
                      onChange={(val) => handleUpdate({ textSize: val as any })}
                      options={[
                        { value: 'compact', label: 'Компактный' },
                        { value: 'normal', label: 'Стандартный' },
                        { value: 'large', label: 'Крупный' },
                      ]}
                    />
                  </div>
                </div>

                {/* Accent Color */}
                <div className="p-3.5 flex flex-col gap-2.5 sm:flex-row sm:items-center sm:justify-between sm:gap-3">
                  <div className="flex items-center gap-3 min-w-0 flex-1">
                    <div className={ROW_ICON_BOX}>
                      <Sparkles className="w-4 h-4" />
                    </div>
                    <div className="min-w-0">
                      <div className="text-xs sm:text-sm font-semibold text-[#E8E9E7]">
                        Акцентный цвет
                      </div>
                      <div className="text-[11px] text-[#869194]">
                        Палитра FORM Core
                      </div>
                    </div>
                  </div>
                  <div className="w-full sm:w-[152px] shrink-0">
                    <FormSelect
                      size="sm"
                      value={settings.accentColor}
                      onChange={(val) => handleUpdate({ accentColor: val as any })}
                      options={[
                        { value: 'emerald', label: 'Изумрудный' },
                        { value: 'mint', label: 'Мятный' },
                        { value: 'amber', label: 'Янтарный' },
                      ]}
                    />
                  </div>
                </div>

                {/* Reduced Motion Toggle */}
                <div className="p-3.5 flex items-center justify-between gap-3">
                  <div className="flex items-center gap-3 min-w-0 flex-1">
                    <div className={ROW_ICON_BOX}>
                      <Moon className="w-4 h-4" />
                    </div>
                    <div className="min-w-0">
                      <div className="text-xs sm:text-sm font-semibold text-[#E8E9E7] truncate">
                        Уменьшение движения
                      </div>
                      <div className="text-[11px] text-[#869194] truncate">
                        Отключить переходы и пружины
                      </div>
                    </div>
                  </div>

                  <MotionSwitch
                    checked={Boolean(settings.reducedMotion)}
                    onChange={(next) => {
                      handleUpdate({ reducedMotion: next });
                      setReducedMotion(next);
                    }}
                    ariaLabel="Уменьшение движения"
                  />
                </div>
              </div>
            </div>
          )}

          {/* SECTION 2: ТРЕНИРОВКИ */}
          {matchSection('тренировки', 'параметры', 'вес', 'отдых', 'таймер', 'подход', 'вибрация') && (
            <div className="space-y-2">
              <span className={SECTION_LABEL}>
                Параметры тренировок
              </span>

              <div className={GROUP_CARD}>
                {/* Weight Unit */}
                <div className="p-3.5 flex flex-col gap-2.5 sm:flex-row sm:items-center sm:justify-between sm:gap-3">
                  <div className="flex items-center gap-3 min-w-0 flex-1">
                    <div className={ROW_ICON_BOX}>
                      <Dumbbell className="w-4 h-4" />
                    </div>
                    <div className="min-w-0">
                      <div className="text-xs sm:text-sm font-semibold text-[#E8E9E7]">
                        Единица веса
                      </div>
                      <div className="text-[11px] text-[#869194]">
                        Килограммы / Фунты
                      </div>
                    </div>
                  </div>
                  <div className="w-full sm:w-[156px] shrink-0">
                    <FormSelect
                      size="sm"
                      value={settings.weightUnit}
                      onChange={(val) => handleUpdate({ weightUnit: val as any })}
                      options={[
                        { value: 'kg', label: 'Килограммы (кг)' },
                        { value: 'lbs', label: 'Фунты (lbs)' },
                      ]}
                    />
                  </div>
                </div>

                {/* Default Rest Time */}
                <div className="p-3.5 flex flex-col gap-2.5 sm:flex-row sm:items-center sm:justify-between sm:gap-3">
                  <div className="flex items-center gap-3 min-w-0 flex-1">
                    <div className={ROW_ICON_BOX}>
                      <Volume2 className="w-4 h-4" />
                    </div>
                    <div className="min-w-0">
                      <div className="text-xs sm:text-sm font-semibold text-[#E8E9E7]">
                        Отдых по умолчанию
                      </div>
                      <div className="text-[11px] text-[#869194]">
                        Таймер между подходами
                      </div>
                    </div>
                  </div>
                  <div className="w-full sm:w-[156px] shrink-0">
                    <FormSelect
                      size="sm"
                      value={String(settings.defaultRestSeconds)}
                      onChange={(val) => handleUpdate({ defaultRestSeconds: Number(val) })}
                      options={[
                        { value: '45', label: '45 секунд' },
                        { value: '60', label: '60 секунд' },
                        { value: '90', label: '90 секунд' },
                        { value: '120', label: '120 секунд' },
                      ]}
                    />
                  </div>
                </div>

                {/* Auto Advance Set */}
                <div className="p-3.5 flex items-center justify-between gap-3">
                  <div className="flex items-center gap-3 min-w-0 flex-1">
                    <div className={ROW_ICON_BOX}>
                      <Sparkles className="w-4 h-4" />
                    </div>
                    <div className="min-w-0">
                      <div className="text-xs sm:text-sm font-semibold text-[#E8E9E7] truncate">
                        Автопереход к подходу
                      </div>
                      <div className="text-[11px] text-[#869194] truncate">
                        Фокус на следующем подходе
                      </div>
                    </div>
                  </div>

                  <MotionSwitch
                    checked={Boolean(settings.autoAdvanceSet)}
                    onChange={(next) => handleUpdate({ autoAdvanceSet: next })}
                    ariaLabel="Автопереход к подходу"
                  />
                </div>

                {/* Vibrate */}
                <div className="p-3.5 flex items-center justify-between gap-3">
                  <div className="flex items-center gap-3 min-w-0 flex-1">
                    <div className={ROW_ICON_BOX}>
                      <Vibrate className="w-4 h-4" />
                    </div>
                    <div className="min-w-0">
                      <div className="text-xs sm:text-sm font-semibold text-[#E8E9E7] truncate">
                        Вибрация таймера
                      </div>
                      <div className="text-[11px] text-[#869194] truncate">
                        Сигнал окончания отдыха
                      </div>
                    </div>
                  </div>

                  <MotionSwitch
                    checked={Boolean(settings.vibrateOnTimerEnd)}
                    onChange={(next) => handleUpdate({ vibrateOnTimerEnd: next })}
                    ariaLabel="Вибрация таймера"
                  />
                </div>
              </div>
            </div>
          )}

          {/* SECTION 3: УВЕДОМЛЕНИЯ */}
          {matchSection('уведомления', 'напоминания', 'время') && (
            <div className="space-y-2">
              <span className={SECTION_LABEL}>
                Уведомления
              </span>

              <div className={GROUP_CARD}>
                <div className="p-3.5 flex items-center justify-between gap-3">
                  <div className="flex items-center gap-3 min-w-0 flex-1">
                    <div className={ROW_ICON_BOX}>
                      <Bell className="w-4 h-4" />
                    </div>
                    <div className="min-w-0">
                      <div className="text-xs sm:text-sm font-semibold text-[#E8E9E7] truncate">
                        Напоминания о тренировках
                      </div>
                      <div className="text-[11px] text-[#869194] truncate">
                        Локальные оповещения
                      </div>
                    </div>
                  </div>

                  <MotionSwitch
                    checked={Boolean(settings.notificationsEnabled)}
                    onChange={(next) => handleUpdate({ notificationsEnabled: next })}
                    ariaLabel="Напоминания о тренировках"
                  />
                </div>

                <AnimatePresence initial={false}>
                  {settings.notificationsEnabled && (
                    <motion.div
                      variants={isMotionReduced ? undefined : expandCollapseVariants}
                      initial={isMotionReduced ? false : 'initial'}
                      animate="animate"
                      exit={isMotionReduced ? undefined : 'exit'}
                    >
                      <div className="p-3.5 flex items-center justify-between gap-3 bg-[#11181B]">
                        <span className="text-xs text-[#B6BFC1]">Время вечернего напоминания</span>
                        <input
                          type="time"
                          value={settings.reminderTime}
                          onChange={(e) => handleUpdate({ reminderTime: e.target.value })}
                          className="h-9 bg-[#0D1417] border border-[#243136] text-[#E8E9E7] text-xs font-mono font-semibold px-2.5 rounded-xl focus:border-[#58C995] outline-none transition-colors"
                        />
                      </div>
                    </motion.div>
                  )}
                </AnimatePresence>
              </div>
            </div>
          )}

          {/* SECTION 4: УПРАВЛЕНИЕ ДАННЫМИ И ДИАГНОСТИКА */}
          {matchSection(
            'данные',
            'безопасность',
            'сброс',
            'диагностика',
            'карантин',
            'память'
          ) && (
            <div className="space-y-2">
              <span className={SECTION_LABEL}>
                Управление данными и диагностика
              </span>

              <div className="bg-[#161F23] border border-[#243136] rounded-2xl p-4 space-y-3">
                {/* Privacy Info */}
                <div className="flex items-center justify-between gap-3">
                  <div className="flex items-center gap-3 min-w-0 flex-1">
                    <div className={ROW_ICON_BOX}>
                      <Shield className="w-4 h-4" />
                    </div>
                    <div className="min-w-0">
                      <div className="text-xs sm:text-sm font-semibold text-[#E8E9E7] truncate">
                        Локальное хранилище (v{health.schemaVersion})
                      </div>
                      <div className="text-[11px] text-[#869194] truncate">
                        Данные хранятся только на устройстве
                      </div>
                    </div>
                  </div>
                  <button
                    type="button"
                    onClick={refreshDiagnostics}
                    className="w-9 h-9 rounded-xl bg-[#11181B] border border-[#243136] text-[#869194] hover:text-[#58C995] hover:border-[#58C995]/50 flex items-center justify-center cursor-pointer transition-colors active:scale-95 shrink-0"
                    title="Обновить диагностику"
                    aria-label="Обновить диагностику хранилища"
                  >
                    <RefreshCw className="w-3.5 h-3.5" />
                  </button>
                </div>

                {/* Storage Health Metrics */}
                <div className="grid grid-cols-3 gap-2 bg-[#0D1417] border border-[#1E282B] rounded-xl p-3 text-center">
                  <div>
                    <span className="text-[11px] text-[#869194] block">Тренировок</span>
                    <span className="text-sm font-bold text-[#E8E9E7] font-mono tabular-nums">
                      <AnimatedNumber value={health.sessionsCount} />
                    </span>
                  </div>
                  <div>
                    <span className="text-[11px] text-[#869194] block">Программ</span>
                    <span className="text-sm font-bold text-[#E8E9E7] font-mono tabular-nums">
                      <AnimatedNumber value={health.programsCount} />
                    </span>
                  </div>
                  <div>
                    <span className="text-[11px] text-[#869194] block">Спорт</span>
                    <span className="text-sm font-bold text-[#E8E9E7] font-mono tabular-nums">
                      <AnimatedNumber value={health.sportSessionsCount} />
                    </span>
                  </div>
                </div>

                {/* Active Health / Corruption / Write Error Warnings */}
                {corruptedKeys.length > 0 && (
                  <div className="p-3 rounded-xl bg-[#271F11] border border-[#543E19] text-xs text-[#FCD34D] space-y-1">
                    <div className="flex items-center gap-1.5 font-bold text-[#E5A83B]">
                      <AlertTriangle className="w-4 h-4 shrink-0" />
                      <span>Обнаружены повреждённые разделы (карантин)</span>
                    </div>
                    <p className="text-[11px] leading-relaxed text-[#FDE68A]">
                      Запись заблокирована для защиты исходных данных: {corruptedKeys.join(', ')}.
                      Выполните сброс данных или перезапустите приложение.
                    </p>
                  </div>
                )}

                <AnimatePresence initial={false}>
                  {lastWriteError && (
                    <motion.div
                      variants={isMotionReduced ? undefined : toastVariants}
                      initial={isMotionReduced ? false : 'initial'}
                      animate="animate"
                      exit={isMotionReduced ? undefined : 'exit'}
                      className="p-3 rounded-xl bg-[#2B1414] border border-[#5C2626] text-xs text-[#FCA5A5] space-y-1.5"
                    >
                      <div className="flex items-center gap-1.5 font-bold text-[#F87171]">
                        <AlertTriangle className="w-4 h-4 shrink-0" />
                        <span>Последняя ошибка сохранения</span>
                      </div>
                      <p className="text-[11px] leading-relaxed">{lastWriteError}</p>
                      <button
                        type="button"
                        onClick={() => {
                          StorageService.clearLastWriteError();
                          refreshDiagnostics();
                        }}
                        className="text-[11px] font-bold text-[#F87171] underline cursor-pointer"
                      >
                        Скрыть предупреждение
                      </button>
                    </motion.div>
                  )}
                </AnimatePresence>

                {!lastWriteError && corruptedKeys.length === 0 && (
                  <div className="flex items-center gap-2 text-xs text-[#58C995] px-0.5">
                    <Database className="w-3.5 h-3.5 shrink-0" />
                    <span>
                      Состояние памяти: норма
                      {health.hasPreMigrationBackup ? ' • есть автоснимок до v11' : ''}
                    </span>
                  </div>
                )}

                {/* Status feedback */}
                <AnimatePresence initial={false}>
                  {statusNotice && (
                    <motion.div
                      variants={isMotionReduced ? undefined : toastVariants}
                      initial={isMotionReduced ? false : 'initial'}
                      animate="animate"
                      exit={isMotionReduced ? undefined : 'exit'}
                      className={`p-3 rounded-xl border text-xs flex items-start gap-2 ${
                        statusNotice.type === 'success'
                          ? 'bg-[#142921] border-[#58C995]/40 text-[#7BE3B0]'
                          : 'bg-[#2B1414] border-[#5C2626] text-[#FCA5A5]'
                      }`}
                    >
                      {statusNotice.type === 'success' ? (
                        <CheckCircle2 className="w-4 h-4 shrink-0 mt-0.5 text-[#58C995]" />
                      ) : (
                        <AlertTriangle className="w-4 h-4 shrink-0 mt-0.5 text-[#F87171]" />
                      )}
                      <span className="leading-relaxed">{statusNotice.message}</span>
                    </motion.div>
                  )}
                </AnimatePresence>

                {/* Reset All Data with mandatory confirmation */}
                <div className="pt-2 border-t border-[#1E282B]">
                  <button
                    type="button"
                    onClick={() => setShowResetConfirm(true)}
                    className={DS_BUTTON.danger + ' w-full'}
                  >
                    <Trash2 className="w-4 h-4" />
                    <span>Сбросить все данные</span>
                  </button>
                </div>
              </div>
            </div>
          )}
        </div>
      </Modal>

      <ConfirmModal
        isOpen={showResetConfirm}
        onClose={() => setShowResetConfirm(false)}
        onConfirm={handleConfirmReset}
        title="Сбросить все данные?"
        description="Все ваши тренировки, программы, настройки, пользовательские упражнения и карантинные копии будут безвозвратно удалены."
        confirmText="Удалить всё"
        cancelText="Отмена"
        variant="danger"
      />
    </>
  );
};
