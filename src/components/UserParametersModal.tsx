import React, { useState } from 'react';
import { UserFitnessParameters, MuscleGroup, MUSCLE_DEFINITIONS } from '../types/workout';
import { StorageService } from '../services/storage';
import { FormSelect } from './common/FormSelect';
import { Modal } from './common/Modal';
import { X, Check, Sliders, CheckCircle2, AlertTriangle, ShieldCheck } from 'lucide-react';
import { motion, AnimatePresence } from 'motion/react';
import { IOS_EASE } from '../utils/animations';

interface UserParametersModalProps {
  onClose: () => void;
  onSaved: () => void;
}

export const UserParametersModal: React.FC<UserParametersModalProps> = ({
  onClose,
  onSaved,
}) => {
  const [params, setParams] = useState<UserFitnessParameters>(
    StorageService.getUserParameters()
  );
  const [successToast, setSuccessToast] = useState(false);
  const [newExcludedInput, setNewExcludedInput] = useState('');

  const GOALS = [
    'Развитие мышц',
    'Сила',
    'Выносливость',
    'Общая физическая подготовка',
    'Улучшение физической формы',
  ] as const;

  const LEVELS = ['Начинающий', 'Средний', 'Продвинутый'] as const;
  const LOCATIONS = ['В зале', 'Дома', 'На улице'] as const;
  const DAYS_LIST = ['Пн', 'Вт', 'Ср', 'Чт', 'Пт', 'Сб', 'Вс'];

  const HEALTH_RESTRICTIONS_PRESETS = [
    'Без осевой нагрузки на позвоночник',
    'Беречь коленные суставы',
    'Беречь плечевые суставы',
    'Без глубоких наклонов и прогибов',
    'Избегать резких прыжков',
  ];

  const toggleDay = (day: string) => {
    const list = params.availableDays || [];
    if (list.includes(day)) {
      if (list.length > 1) {
        setParams({ ...params, availableDays: list.filter((d) => d !== day) });
      }
    } else {
      setParams({ ...params, availableDays: [...list, day] });
    }
  };

  const toggleMuscle = (muscle: MuscleGroup) => {
    const list = params.preferredMuscles || [];
    if (list.includes(muscle)) {
      if (list.length > 1) {
        setParams({ ...params, preferredMuscles: list.filter((m) => m !== muscle) });
      }
    } else {
      setParams({ ...params, preferredMuscles: [...list, muscle] });
    }
  };

  const toggleHealthRestriction = (item: string) => {
    const list = params.healthRestrictions || [];
    if (list.includes(item)) {
      setParams({ ...params, healthRestrictions: list.filter((r) => r !== item) });
    } else {
      setParams({ ...params, healthRestrictions: [...list, item] });
    }
  };

  const handleAddExcluded = (name: string) => {
    if (!name.trim()) return;
    const list = params.excludedExercises || [];
    if (!list.includes(name.trim())) {
      setParams({ ...params, excludedExercises: [...list, name.trim()] });
    }
    setNewExcludedInput('');
  };

  const handleRemoveExcluded = (name: string) => {
    setParams({
      ...params,
      excludedExercises: (params.excludedExercises || []).filter((e) => e !== name),
    });
  };

  const handleSave = () => {
    StorageService.saveUserParameters(params);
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
      title="Мои параметры"
      icon={<Sliders className="w-4 h-4" />}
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
              <span>Параметры успешно обновлены!</span>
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
                Сохранить параметры
              </motion.button>
            </motion.div>
          )}
        </AnimatePresence>
      }
    >
      <div className="space-y-3.5">
          {/* Goal */}
          <div>
            <FormSelect
              label="Главная цель"
              value={params.goal || ''}
              onChange={(val) => setParams({ ...params, goal: val as any })}
              placeholder="Не выбрано"
              options={[
                { value: '' as any, label: 'Не выбрано' },
                ...GOALS.map((g) => ({ value: g, label: g })),
              ]}
            />
          </div>

          {/* Level & Location */}
          <div className="grid grid-cols-2 gap-2">
            <div>
              <FormSelect
                label="Уровень"
                value={params.level || ''}
                onChange={(val) => setParams({ ...params, level: val as any })}
                placeholder="Не указан"
                options={[
                  { value: '' as any, label: 'Не указан' },
                  ...LEVELS.map((l) => ({ value: l, label: l })),
                ]}
              />
            </div>

            <div>
              <FormSelect
                label="Место тренировок"
                value={params.location || ''}
                onChange={(val) => setParams({ ...params, location: val as any })}
                placeholder="Не выбрано"
                options={[
                  { value: '' as any, label: 'Не выбрано' },
                  ...LOCATIONS.map((loc) => ({ value: loc, label: loc })),
                ]}
              />
            </div>
          </div>

          {/* Frequency & Duration */}
          <div className="grid grid-cols-2 gap-2">
            <div>
              <FormSelect
                label="Дней в неделю"
                value={params.daysPerWeek || 0}
                onChange={(val) => setParams({ ...params, daysPerWeek: Number(val) })}
                placeholder="Не выбрано"
                options={[
                  { value: 0, label: 'Не выбрано' },
                  { value: 2, label: '2 тренировки' },
                  { value: 3, label: '3 тренировки' },
                  { value: 4, label: '4 тренировки' },
                  { value: 5, label: '5 тренировок' },
                  { value: 6, label: '6 тренировок' },
                ]}
              />
            </div>

            <div>
              <FormSelect
                label="Длительность"
                value={params.durationMinutes || 0}
                onChange={(val) => setParams({ ...params, durationMinutes: Number(val) })}
                placeholder="Не указана"
                options={[
                  { value: 0, label: 'Не указана' },
                  { value: 30, label: '30 минут' },
                  { value: 45, label: '45 минут' },
                  { value: 60, label: '60 минут' },
                  { value: 75, label: '75 минут' },
                  { value: 90, label: '90 минут' },
                ]}
              />
            </div>
          </div>

          {/* Available Days */}
          <div>
            <label className="block text-[11px] font-semibold text-[#92999A] mb-1.5 uppercase tracking-wider">
              Доступные дни недели
            </label>
            <div className="flex gap-1">
              {DAYS_LIST.map((d) => (
                <motion.button
                  key={d}
                  type="button"
                  whileTap={{ scale: 0.92 }}
                  onClick={() => toggleDay(d)}
                  className={`flex-1 py-1.5 rounded-lg border text-xs font-bold transition-colors cursor-pointer ${
                    params.availableDays?.includes(d)
                      ? 'border-[#58C995] bg-[#315D4B]/40 text-[#58C995]'
                      : 'border-[#252D2F] bg-[#171D1F] text-[#92999A]'
                  }`}
                >
                  {d}
                </motion.button>
              ))}
            </div>
          </div>

          {/* Preferred Muscle Groups */}
          <div>
            <label className="block text-[11px] font-semibold text-[#92999A] mb-1.5 uppercase tracking-wider">
              Предпочитаемые мышечные группы
            </label>
            <div className="flex flex-wrap gap-1.5">
              {(Object.keys(MUSCLE_DEFINITIONS) as MuscleGroup[]).map((m) => {
                const isSelected = params.preferredMuscles?.includes(m);
                return (
                  <motion.button
                    key={m}
                    type="button"
                    whileTap={{ scale: 0.94 }}
                    onClick={() => toggleMuscle(m)}
                    className={`px-2.5 py-1 rounded-lg border text-xs transition-colors cursor-pointer ${
                      isSelected
                        ? 'border-[#58C995] bg-[#315D4B]/30 text-[#58C995] font-semibold'
                        : 'border-[#252D2F] bg-[#171D1F] text-[#92999A]'
                    }`}
                  >
                    {MUSCLE_DEFINITIONS[m].nameRu}
                  </motion.button>
                );
              })}
            </div>
          </div>

          {/* Health Restrictions & Avoiding Painful Movements */}
          <div className="bg-[#171D1F] border border-[#252D2F] rounded-xl p-3 space-y-2">
            <div className="flex items-center gap-1.5 text-xs font-bold text-[#E8E9E7]">
              <ShieldCheck className="w-4 h-4 text-[#58C995]" />
              <span>Ограничения по движениям и здоровью</span>
            </div>
            <p className="text-[10px] text-[#92999A]">
              Генератор исключит травмоопасные упражнения и подберет мягкие анатомические альтернативы.
            </p>

            <div className="space-y-1.5 pt-1">
              {HEALTH_RESTRICTIONS_PRESETS.map((item) => {
                const isChecked = params.healthRestrictions?.includes(item);
                return (
                  <label
                    key={item}
                    onClick={() => toggleHealthRestriction(item)}
                    className="flex items-center gap-2 cursor-pointer text-[11px] text-[#E8E9E7]"
                  >
                    <input
                      type="checkbox"
                      checked={isChecked}
                      readOnly
                      className="rounded bg-[#101719] border-[#252D2F] text-[#58C995] focus:ring-0"
                    />
                    <span>{item}</span>
                  </label>
                );
              })}
            </div>
          </div>

          {/* Excluded Exercises (Blacklist) */}
          <div className="bg-[#171D1F] border border-[#252D2F] rounded-xl p-3 space-y-2">
            <span className="text-xs font-bold text-[#E8E9E7] block">
              Исключенные упражнения ({params.excludedExercises?.length || 0})
            </span>

            {/* Existing excluded pills */}
            {params.excludedExercises && params.excludedExercises.length > 0 && (
              <div className="flex flex-wrap gap-1.5">
                <AnimatePresence initial={false}>
                  {params.excludedExercises.map((ex) => (
                    <motion.span
                      key={ex}
                      initial={{ opacity: 0, scale: 0.88 }}
                      animate={{ opacity: 1, scale: 1 }}
                      exit={{ opacity: 0, scale: 0.85 }}
                      transition={{ duration: 0.16, ease: IOS_EASE }}
                      className="inline-flex items-center gap-1 px-2 py-0.5 bg-[#252D2F] text-[#E8E9E7] rounded-md text-[11px]"
                    >
                      <span>{ex}</span>
                      <button
                        type="button"
                        onClick={() => handleRemoveExcluded(ex)}
                        className="text-[#92999A] hover:text-[#C83232] cursor-pointer"
                      >
                        ×
                      </button>
                    </motion.span>
                  ))}
                </AnimatePresence>
              </div>
            )}

            <div className="flex gap-1.5 pt-1">
              <input
                type="text"
                placeholder="Название упражнения для исключения"
                value={newExcludedInput}
                onChange={(e) => setNewExcludedInput(e.target.value)}
                className="flex-1 bg-[#101719] border border-[#252D2F] rounded-lg px-2.5 py-1 text-xs text-[#E8E9E7] focus:outline-none"
              />
              <motion.button
                type="button"
                whileTap={{ scale: 0.92 }}
                onClick={() => handleAddExcluded(newExcludedInput)}
                className="px-3 py-1 bg-[#252D2F] hover:bg-[#315D4B] text-[#E8E9E7] font-semibold rounded-lg text-xs cursor-pointer transition-colors"
              >
                +
              </motion.button>
            </div>
          </div>
      </div>
    </Modal>
  );
};
