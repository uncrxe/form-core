import React, { useState } from 'react';
import { UserFitnessParameters, MuscleGroup, MUSCLE_DEFINITIONS } from '../types/workout';
import { StorageService } from '../services/storage';
import { FormSelect } from './common/FormSelect';
import { Modal } from './common/Modal';
import { Check, Sliders, CheckCircle2, ShieldCheck, Plus, X } from 'lucide-react';
import { motion, AnimatePresence } from 'motion/react';
import { IOS_EASE } from '../utils/animations';
import { DS_BUTTON } from '../styles/designSystem';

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
    }, 650);
  };

  return (
    <Modal
      isOpen={true}
      onClose={onClose}
      title="Мои параметры"
      subtitle="Цели, график и ограничения"
      icon={<Sliders className="w-5 h-5" />}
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
              <span>Параметры успешно обновлены</span>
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
        <div className="grid grid-cols-2 gap-2.5">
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
        <div className="grid grid-cols-2 gap-2.5">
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
          <label className="block text-[11px] font-bold text-[#869194] mb-1.5 uppercase tracking-wider">
            Доступные дни недели
          </label>
          <div className="grid grid-cols-7 gap-1.5">
            {DAYS_LIST.map((d) => {
              const active = params.availableDays?.includes(d);
              return (
                <button
                  key={d}
                  type="button"
                  onClick={() => toggleDay(d)}
                  className={`min-h-[38px] rounded-xl border text-xs font-bold transition-colors cursor-pointer active:scale-95 ${
                    active
                      ? 'border-[#58C995]/55 bg-[#142921] text-[#58C995]'
                      : 'border-[#243136] bg-[#161F23] text-[#869194] hover:text-[#E8E9E7]'
                  }`}
                >
                  {d}
                </button>
              );
            })}
          </div>
        </div>

        {/* Preferred Muscle Groups */}
        <div>
          <label className="block text-[11px] font-bold text-[#869194] mb-1.5 uppercase tracking-wider">
            Предпочитаемые мышечные группы
          </label>
          <div className="flex flex-wrap gap-1.5">
            {(Object.keys(MUSCLE_DEFINITIONS) as MuscleGroup[]).map((m) => {
              const isSelected = params.preferredMuscles?.includes(m);
              return (
                <button
                  key={m}
                  type="button"
                  onClick={() => toggleMuscle(m)}
                  className={`px-3 py-1.5 rounded-xl border text-xs transition-colors cursor-pointer active:scale-95 ${
                    isSelected
                      ? 'border-[#58C995]/55 bg-[#142921] text-[#58C995] font-semibold'
                      : 'border-[#243136] bg-[#161F23] text-[#869194] hover:text-[#E8E9E7]'
                  }`}
                >
                  {MUSCLE_DEFINITIONS[m].nameRu}
                </button>
              );
            })}
          </div>
        </div>

        {/* Health Restrictions & Avoiding Painful Movements */}
        <div className="bg-[#161F23] border border-[#243136] rounded-2xl p-3.5 space-y-2.5">
          <div className="flex items-center gap-2 text-xs sm:text-sm font-bold text-[#E8E9E7]">
            <ShieldCheck className="w-4 h-4 text-[#58C995] shrink-0" />
            <span>Ограничения по движениям и здоровью</span>
          </div>
          <p className="text-[11px] text-[#869194] leading-relaxed">
            Генератор исключит травмоопасные упражнения и подберёт мягкие анатомические альтернативы.
          </p>

          <div className="space-y-1 pt-0.5">
            {HEALTH_RESTRICTIONS_PRESETS.map((item) => {
              const isChecked = Boolean(params.healthRestrictions?.includes(item));
              return (
                <button
                  key={item}
                  type="button"
                  role="checkbox"
                  aria-checked={isChecked}
                  onClick={() => toggleHealthRestriction(item)}
                  className={`w-full min-h-[42px] px-3 py-2 rounded-xl border flex items-center gap-2.5 text-left text-xs transition-colors cursor-pointer ${
                    isChecked
                      ? 'bg-[#142921]/75 border-[#58C995]/45 text-[#E8E9E7] font-semibold'
                      : 'bg-[#11181B] border-[#1E282B] text-[#B6BFC1] hover:border-[#243136]'
                  }`}
                >
                  <span
                    className={`w-5 h-5 rounded-md border flex items-center justify-center shrink-0 transition-colors ${
                      isChecked
                        ? 'bg-[#58C995] border-[#58C995] text-[#080D0E]'
                        : 'bg-[#0D1417] border-[#243136]'
                    }`}
                  >
                    {isChecked && <Check className="w-3.5 h-3.5 stroke-[3]" />}
                  </span>
                  <span className="leading-snug">{item}</span>
                </button>
              );
            })}
          </div>
        </div>

        {/* Excluded Exercises (Blacklist) */}
        <div className="bg-[#161F23] border border-[#243136] rounded-2xl p-3.5 space-y-2.5">
          <span className="text-xs sm:text-sm font-bold text-[#E8E9E7] block">
            Исключённые упражнения ({params.excludedExercises?.length || 0})
          </span>

          {params.excludedExercises && params.excludedExercises.length > 0 && (
            <div className="flex flex-wrap gap-1.5">
              {params.excludedExercises.map((ex) => (
                <span
                  key={ex}
                  className="inline-flex items-center gap-1.5 pl-2.5 pr-1.5 py-1 bg-[#11181B] border border-[#243136] text-[#E8E9E7] rounded-xl text-xs"
                >
                  <span>{ex}</span>
                  <button
                    type="button"
                    onClick={() => handleRemoveExcluded(ex)}
                    aria-label={`Удалить ${ex}`}
                    className="w-5 h-5 rounded-lg flex items-center justify-center text-[#869194] hover:text-[#F87171] hover:bg-[#2B1414] cursor-pointer transition-colors"
                  >
                    <X className="w-3 h-3" />
                  </button>
                </span>
              ))}
            </div>
          )}

          <div className="flex gap-2 pt-0.5">
            <input
              type="text"
              placeholder="Название упражнения для исключения"
              value={newExcludedInput}
              onChange={(e) => setNewExcludedInput(e.target.value)}
              onKeyDown={(e) => {
                if (e.key === 'Enter') {
                  e.preventDefault();
                  handleAddExcluded(newExcludedInput);
                }
              }}
              className="flex-1 h-10 bg-[#0D1417] border border-[#243136] focus:border-[#58C995] rounded-xl px-3 text-xs text-[#E8E9E7] placeholder-[#6E7A7D] focus:outline-none transition-colors"
            />
            <button
              type="button"
              onClick={() => handleAddExcluded(newExcludedInput)}
              aria-label="Добавить исключение"
              className="w-10 h-10 bg-[#142921] hover:bg-[#1A352A] border border-[#58C995]/40 text-[#58C995] font-bold rounded-xl flex items-center justify-center cursor-pointer transition-colors active:scale-95 shrink-0"
            >
              <Plus className="w-4 h-4" />
            </button>
          </div>
        </div>
      </div>
    </Modal>
  );
};
