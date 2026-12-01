import React, { useState } from 'react';
import { motion, AnimatePresence } from 'motion/react';
import { EquipmentItem, EquipmentCategory } from '../types/workout';
import { StorageService } from '../services/storage';
import { Modal } from './common/Modal';
import { expandCollapseVariants, IOS_EASE } from '../utils/animations';
import { useAppAnimations } from '../context/AnimationContext';
import { DS_BUTTON } from '../styles/designSystem';
import {
  Check,
  Dumbbell,
  Shield,
  Circle,
  Activity,
  Zap,
  Cpu,
  User,
  Minus,
  Equal,
  Square,
  Plus,
  CheckCircle2,
} from 'lucide-react';

interface EquipmentModalProps {
  onClose: () => void;
  onSaved: () => void;
}

export const EquipmentModal: React.FC<EquipmentModalProps> = ({ onClose, onSaved }) => {
  const { isMotionReduced } = useAppAnimations();
  const [equipmentList, setEquipmentList] = useState<EquipmentItem[]>(
    StorageService.getEquipmentList()
  );
  const [activePreset, setActivePreset] = useState<string>('custom');
  const [successToast, setSuccessToast] = useState(false);

  const getIcon = (id: EquipmentCategory) => {
    switch (id) {
      case 'bodyweight':
        return <User className="w-4 h-4 text-[#58C995]" />;
      case 'pullup_bar':
        return <Minus className="w-4 h-4 text-[#58C995]" />;
      case 'dip_bars':
        return <Equal className="w-4 h-4 text-[#58C995]" />;
      case 'dumbbells_adjustable':
      case 'dumbbells_fixed':
        return <Dumbbell className="w-4 h-4 text-[#58C995]" />;
      case 'barbell':
        return <Shield className="w-4 h-4 text-[#58C995]" />;
      case 'bench':
        return <Square className="w-4 h-4 text-[#58C995]" />;
      case 'resistance_bands':
        return <Activity className="w-4 h-4 text-[#58C995]" />;
      case 'kettlebells':
        return <Circle className="w-4 h-4 text-[#58C995]" />;
      case 'jump_rope':
        return <Zap className="w-4 h-4 text-[#58C995]" />;
      case 'gym_machines':
        return <Cpu className="w-4 h-4 text-[#58C995]" />;
      default:
        return <Plus className="w-4 h-4 text-[#58C995]" />;
    }
  };

  const handleToggle = (id: EquipmentCategory) => {
    setActivePreset('custom');
    setEquipmentList((prev) =>
      prev.map((item) => (item.id === id ? { ...item, selected: !item.selected } : item))
    );
  };

  const handleParamChange = (id: EquipmentCategory, field: keyof EquipmentItem, val: any) => {
    setEquipmentList((prev) =>
      prev.map((item) => (item.id === id ? { ...item, [field]: val } : item))
    );
  };

  const handlePreset = (preset: 'bodyweight_only' | 'home_minimal' | 'home_dumbbells' | 'full_gym') => {
    setActivePreset(preset);
    const updated = StorageService.applyEquipmentPreset(preset);
    setEquipmentList(updated);
  };

  const handleSave = () => {
    StorageService.saveEquipmentList(equipmentList);
    setSuccessToast(true);
    setTimeout(() => {
      setSuccessToast(false);
      onSaved();
      onClose();
    }, 650);
  };

  const presets: { key: 'bodyweight_only' | 'home_minimal' | 'home_dumbbells' | 'full_gym'; label: string }[] = [
    { key: 'bodyweight_only', label: 'Только свой вес' },
    { key: 'home_minimal', label: 'Домашний минимум' },
    { key: 'home_dumbbells', label: 'Гантели + турник' },
    { key: 'full_gym', label: 'Полный зал' },
  ];

  return (
    <Modal
      isOpen={true}
      onClose={onClose}
      title="Мой инвентарь"
      subtitle="Доступное оборудование"
      icon={<Dumbbell className="w-5 h-5" />}
      maxWidth="max-w-md"
      footer={
        <AnimatePresence mode="wait" initial={false}>
          {successToast ? (
            <motion.div
              key="toast"
              initial={{ opacity: 0, scale: 0.98 }}
              animate={{ opacity: 1, scale: 1 }}
              exit={{ opacity: 0, scale: 0.98 }}
              transition={{ duration: 0.16, ease: IOS_EASE }}
              className="w-full h-11 bg-[#142921] border border-[#58C995]/40 text-[#58C995] text-xs sm:text-sm font-bold rounded-2xl flex items-center justify-center gap-2"
            >
              <CheckCircle2 className="w-4 h-4" />
              <span>Инвентарь сохранён</span>
            </motion.div>
          ) : (
            <motion.div
              key="actions"
              initial={{ opacity: 0 }}
              animate={{ opacity: 1 }}
              exit={{ opacity: 0 }}
              transition={{ duration: 0.12 }}
              className="grid grid-cols-2 gap-2.5 w-full"
            >
              <button
                type="button"
                onClick={onClose}
                className={DS_BUTTON.secondary + ' w-full'}
              >
                Отмена
              </button>
              <button
                type="button"
                onClick={handleSave}
                className={DS_BUTTON.primary + ' w-full'}
              >
                Сохранить
              </button>
            </motion.div>
          )}
        </AnimatePresence>
      }
    >
      <div className="space-y-4">
        {/* Quick Presets */}
        <div>
          <span className="text-[11px] font-bold text-[#869194] uppercase tracking-wider block mb-2">
            Быстрые пресеты
          </span>
          <div className="grid grid-cols-2 gap-2">
            {presets.map((p) => {
              const isSelected = activePreset === p.key;
              return (
                <button
                  key={p.key}
                  type="button"
                  onClick={() => handlePreset(p.key)}
                  className={`min-h-[42px] px-3 py-2 rounded-2xl border text-xs font-semibold text-left transition-colors cursor-pointer active:scale-[0.98] ${
                    isSelected
                      ? 'border-[#58C995]/55 bg-[#142921] text-[#58C995]'
                      : 'border-[#243136] bg-[#161F23] text-[#B6BFC1] hover:text-[#E8E9E7]'
                  }`}
                >
                  {p.label}
                </button>
              );
            })}
          </div>
        </div>

        {/* Equipment Cards List */}
        <div className="space-y-2">
          <span className="text-[11px] font-bold text-[#869194] uppercase tracking-wider block">
            Доступное оборудование ({equipmentList.filter((e) => e.selected).length} выбрано)
          </span>

          {equipmentList.map((item) => (
            <div
              key={item.id}
              className={`p-3 rounded-2xl border transition-colors ${
                item.selected
                  ? 'bg-[#142921]/65 border-[#58C995]/45'
                  : 'bg-[#161F23] border-[#243136]'
              }`}
            >
              <div className="flex items-center justify-between gap-2.5">
                <div
                  onClick={() => handleToggle(item.id)}
                  className="flex items-center gap-3 cursor-pointer flex-1 min-w-0 min-h-[36px]"
                >
                  <div className="w-9 h-9 rounded-xl bg-[#11181B] border border-[#243136] flex items-center justify-center shrink-0">
                    {getIcon(item.id)}
                  </div>
                  <div className="min-w-0">
                    <span className="text-xs sm:text-sm font-bold text-[#E8E9E7] block truncate">
                      {item.name}
                    </span>
                    <span className="text-[11px] text-[#869194] block truncate">
                      {item.categoryName}
                    </span>
                  </div>
                </div>

                {/* Toggle checkbox */}
                <button
                  type="button"
                  role="checkbox"
                  aria-checked={Boolean(item.selected)}
                  aria-label={item.name}
                  onClick={() => handleToggle(item.id)}
                  className={`w-6 h-6 rounded-lg flex items-center justify-center border transition-colors cursor-pointer active:scale-90 shrink-0 ${
                    item.selected
                      ? 'bg-[#58C995] border-[#58C995] text-[#080D0E]'
                      : 'border-[#243136] bg-[#0D1417]'
                  }`}
                >
                  {item.selected && <Check className="w-3.5 h-3.5 stroke-[3]" />}
                </button>
              </div>

              {/* Sub-parameters for adjustable dumbbells */}
              <AnimatePresence initial={false}>
                {item.selected && item.id === 'dumbbells_adjustable' && (
                  <motion.div
                    variants={isMotionReduced ? undefined : expandCollapseVariants}
                    initial={isMotionReduced ? false : 'initial'}
                    animate="animate"
                    exit={isMotionReduced ? undefined : 'exit'}
                  >
                    <div className="mt-3 pt-2.5 border-t border-[#243136] grid grid-cols-3 gap-2 text-[11px] text-[#869194]">
                      <div>
                        <span className="block mb-1">Мин (кг)</span>
                        <input
                          type="number"
                          value={item.minWeightKg || 2}
                          onChange={(e) =>
                            handleParamChange(item.id, 'minWeightKg', Number(e.target.value))
                          }
                          className="w-full h-9 bg-[#0D1417] border border-[#243136] focus:border-[#58C995] rounded-xl px-2 text-[#E8E9E7] text-center font-mono font-bold outline-none transition-colors"
                        />
                      </div>
                      <div>
                        <span className="block mb-1">Макс (кг)</span>
                        <input
                          type="number"
                          value={item.maxWeightKg || 32}
                          onChange={(e) =>
                            handleParamChange(item.id, 'maxWeightKg', Number(e.target.value))
                          }
                          className="w-full h-9 bg-[#0D1417] border border-[#243136] focus:border-[#58C995] rounded-xl px-2 text-[#E8E9E7] text-center font-mono font-bold outline-none transition-colors"
                        />
                      </div>
                      <div>
                        <span className="block mb-1">Шаг (кг)</span>
                        <input
                          type="number"
                          value={item.weightStepKg || 2}
                          onChange={(e) =>
                            handleParamChange(item.id, 'weightStepKg', Number(e.target.value))
                          }
                          className="w-full h-9 bg-[#0D1417] border border-[#243136] focus:border-[#58C995] rounded-xl px-2 text-[#E8E9E7] text-center font-mono font-bold outline-none transition-colors"
                        />
                      </div>
                    </div>
                  </motion.div>
                )}
              </AnimatePresence>

              <AnimatePresence initial={false}>
                {item.selected && item.id === 'barbell' && (
                  <motion.div
                    variants={isMotionReduced ? undefined : expandCollapseVariants}
                    initial={isMotionReduced ? false : 'initial'}
                    animate="animate"
                    exit={isMotionReduced ? undefined : 'exit'}
                  >
                    <div className="mt-3 pt-2.5 border-t border-[#243136] flex items-center justify-between gap-3 text-[11px] text-[#869194]">
                      <span>Макс. вес штанги с блинами:</span>
                      <div className="flex items-center gap-1.5 shrink-0">
                        <input
                          type="number"
                          value={item.maxWeightKg || 120}
                          onChange={(e) =>
                            handleParamChange(item.id, 'maxWeightKg', Number(e.target.value))
                          }
                          className="w-16 h-9 bg-[#0D1417] border border-[#243136] focus:border-[#58C995] rounded-xl px-2 text-[#E8E9E7] text-center font-mono font-bold outline-none transition-colors"
                        />
                        <span className="font-semibold text-[#B6BFC1]">кг</span>
                      </div>
                    </div>
                  </motion.div>
                )}
              </AnimatePresence>
            </div>
          ))}
        </div>
      </div>
    </Modal>
  );
};
