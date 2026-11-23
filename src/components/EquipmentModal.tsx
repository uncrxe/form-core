import React, { useState } from 'react';
import { motion, AnimatePresence } from 'motion/react';
import { EquipmentItem, EquipmentCategory } from '../types/workout';
import { StorageService } from '../services/storage';
import { Modal } from './common/Modal';
import { checkmarkPopVariants, expandCollapseVariants, IOS_EASE } from '../utils/animations';
import {
  X,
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
  Sliders,
  CheckCircle2,
} from 'lucide-react';

interface EquipmentModalProps {
  onClose: () => void;
  onSaved: () => void;
}

export const EquipmentModal: React.FC<EquipmentModalProps> = ({ onClose, onSaved }) => {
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
    }, 800);
  };

  return (
    <Modal
      isOpen={true}
      onClose={onClose}
      title="Мой инвентарь"
      icon={<Dumbbell className="w-4 h-4" />}
      maxWidth="max-w-md"
      footer={
        <AnimatePresence mode="wait" initial={false}>
          {successToast ? (
            <motion.div
              key="toast"
              initial={{ opacity: 0, scale: 0.96 }}
              animate={{ opacity: 1, scale: 1 }}
              exit={{ opacity: 0, scale: 0.96 }}
              transition={{ duration: 0.18, ease: IOS_EASE }}
              className="w-full py-2.5 bg-[#315D4B]/40 text-[#58C995] text-xs font-bold rounded-xl flex items-center justify-center gap-2"
            >
              <CheckCircle2 className="w-4 h-4" />
              <span>Инвентарь сохранен!</span>
            </motion.div>
          ) : (
            <motion.div
              key="actions"
              initial={{ opacity: 0 }}
              animate={{ opacity: 1 }}
              exit={{ opacity: 0 }}
              transition={{ duration: 0.14 }}
              className="flex items-center gap-2 w-full"
            >
              <motion.button
                type="button"
                whileTap={{ scale: 0.97 }}
                onClick={onClose}
                className="flex-1 py-2.5 bg-[#182327] hover:bg-[#202E34] text-[#92999A] text-xs font-semibold rounded-xl hover:text-[#E8E9E7] cursor-pointer"
              >
                Отмена
              </motion.button>
              <motion.button
                type="button"
                whileTap={{ scale: 0.97 }}
                onClick={handleSave}
                className="flex-1 py-2.5 bg-[#58C995] text-[#080D0E] text-xs font-bold rounded-xl hover:bg-[#48b885] transition-colors cursor-pointer shadow-md"
              >
                Сохранить инвентарь
              </motion.button>
            </motion.div>
          )}
        </AnimatePresence>
      }
    >
      <div className="space-y-4">
          {/* Quick Presets */}
          <div>
            <span className="text-[11px] font-semibold text-[#92999A] uppercase tracking-wider block mb-2">
              Быстрые пресеты
            </span>
            <div className="grid grid-cols-2 gap-1.5">
              <motion.button
                type="button"
                whileTap={{ scale: 0.97 }}
                onClick={() => handlePreset('bodyweight_only')}
                className={`py-2 px-2.5 rounded-xl border text-[11px] font-medium text-left transition-colors cursor-pointer ${
                  activePreset === 'bodyweight_only'
                    ? 'border-[#58C995] bg-[#315D4B]/30 text-[#58C995]'
                    : 'border-[#252D2F] bg-[#171D1F] text-[#92999A] hover:text-[#E8E9E7]'
                }`}
              >
                Только свой вес
              </motion.button>
              <motion.button
                type="button"
                whileTap={{ scale: 0.97 }}
                onClick={() => handlePreset('home_minimal')}
                className={`py-2 px-2.5 rounded-xl border text-[11px] font-medium text-left transition-colors cursor-pointer ${
                  activePreset === 'home_minimal'
                    ? 'border-[#58C995] bg-[#315D4B]/30 text-[#58C995]'
                    : 'border-[#252D2F] bg-[#171D1F] text-[#92999A] hover:text-[#E8E9E7]'
                }`}
              >
                Домашний минимум
              </motion.button>
              <motion.button
                type="button"
                whileTap={{ scale: 0.97 }}
                onClick={() => handlePreset('home_dumbbells')}
                className={`py-2 px-2.5 rounded-xl border text-[11px] font-medium text-left transition-colors cursor-pointer ${
                  activePreset === 'home_dumbbells'
                    ? 'border-[#58C995] bg-[#315D4B]/30 text-[#58C995]'
                    : 'border-[#252D2F] bg-[#171D1F] text-[#92999A] hover:text-[#E8E9E7]'
                }`}
              >
                Гантели + турник
              </motion.button>
              <motion.button
                type="button"
                whileTap={{ scale: 0.97 }}
                onClick={() => handlePreset('full_gym')}
                className={`py-2 px-2.5 rounded-xl border text-[11px] font-medium text-left transition-colors cursor-pointer ${
                  activePreset === 'full_gym'
                    ? 'border-[#58C995] bg-[#315D4B]/30 text-[#58C995]'
                    : 'border-[#252D2F] bg-[#171D1F] text-[#92999A] hover:text-[#E8E9E7]'
                }`}
              >
                Полный тренажерный зал
              </motion.button>
            </div>
          </div>

          {/* Equipment Cards List */}
          <div className="space-y-2">
            <span className="text-[11px] font-semibold text-[#92999A] uppercase tracking-wider block">
              Доступное оборудование ({equipmentList.filter((e) => e.selected).length} выбрано)
            </span>

            {equipmentList.map((item) => (
              <div
                key={item.id}
                className={`p-3 rounded-xl border transition-all ${
                  item.selected
                    ? 'bg-[#17231d]/60 border-[#315D4B]'
                    : 'bg-[#171D1F] border-[#252D2F]'
                }`}
              >
                <div className="flex items-center justify-between">
                  <div
                    onClick={() => handleToggle(item.id)}
                    className="flex items-center gap-2.5 cursor-pointer flex-1"
                  >
                    <div className="w-7 h-7 rounded-lg bg-[#101719] border border-[#252D2F] flex items-center justify-center">
                      {getIcon(item.id)}
                    </div>
                    <div>
                      <span className="text-xs font-bold text-[#E8E9E7] block">
                        {item.name}
                      </span>
                      <span className="text-[10px] text-[#92999A]">
                        {item.categoryName}
                      </span>
                    </div>
                  </div>

                  {/* Toggle checkbox */}
                  <motion.button
                    type="button"
                    whileTap={{ scale: 0.88 }}
                    onClick={() => handleToggle(item.id)}
                    className={`w-5 h-5 rounded-md flex items-center justify-center border transition-colors cursor-pointer ${
                      item.selected
                        ? 'bg-[#58C995] border-[#58C995] text-[#080D0E]'
                        : 'border-[#252D2F] bg-[#101719]'
                    }`}
                  >
                    <AnimatePresence initial={false}>
                      {item.selected && (
                        <motion.span
                          variants={checkmarkPopVariants}
                          initial="initial"
                          animate="animate"
                          exit="exit"
                          className="flex items-center justify-center"
                        >
                          <Check className="w-3.5 h-3.5 stroke-[3]" />
                        </motion.span>
                      )}
                    </AnimatePresence>
                  </motion.button>
                </div>

                {/* Sub-parameters for adjustable items */}
                <AnimatePresence initial={false}>
                  {item.selected && item.id === 'dumbbells_adjustable' && (
                    <motion.div
                      variants={expandCollapseVariants}
                      initial="initial"
                      animate="animate"
                      exit="exit"
                      className="overflow-hidden"
                    >
                      <div className="mt-2.5 pt-2 border-t border-[#252D2F] grid grid-cols-3 gap-2 text-[10px] text-[#92999A]">
                        <div>
                          <span>Мин вес (кг)</span>
                          <input
                            type="number"
                            value={item.minWeightKg || 2}
                            onChange={(e) =>
                              handleParamChange(item.id, 'minWeightKg', Number(e.target.value))
                            }
                            className="w-full bg-[#101719] border border-[#252D2F] rounded p-1 text-[#E8E9E7] text-center font-bold"
                          />
                        </div>
                        <div>
                          <span>Макс вес (кг)</span>
                          <input
                            type="number"
                            value={item.maxWeightKg || 32}
                            onChange={(e) =>
                              handleParamChange(item.id, 'maxWeightKg', Number(e.target.value))
                            }
                            className="w-full bg-[#101719] border border-[#252D2F] rounded p-1 text-[#E8E9E7] text-center font-bold"
                          />
                        </div>
                        <div>
                          <span>Шаг (кг)</span>
                          <input
                            type="number"
                            value={item.weightStepKg || 2}
                            onChange={(e) =>
                              handleParamChange(item.id, 'weightStepKg', Number(e.target.value))
                            }
                            className="w-full bg-[#101719] border border-[#252D2F] rounded p-1 text-[#E8E9E7] text-center font-bold"
                          />
                        </div>
                      </div>
                    </motion.div>
                  )}
                </AnimatePresence>

                <AnimatePresence initial={false}>
                  {item.selected && item.id === 'barbell' && (
                    <motion.div
                      variants={expandCollapseVariants}
                      initial="initial"
                      animate="animate"
                      exit="exit"
                      className="overflow-hidden"
                    >
                      <div className="mt-2.5 pt-2 border-t border-[#252D2F] flex items-center justify-between text-[10px] text-[#92999A]">
                        <span>Максимальный доступный вес штанги с блинами:</span>
                        <div className="flex items-center gap-1">
                          <input
                            type="number"
                            value={item.maxWeightKg || 120}
                            onChange={(e) =>
                              handleParamChange(item.id, 'maxWeightKg', Number(e.target.value))
                            }
                            className="w-16 bg-[#101719] border border-[#252D2F] rounded p-1 text-[#E8E9E7] text-center font-bold"
                          />
                          <span>кг</span>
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
