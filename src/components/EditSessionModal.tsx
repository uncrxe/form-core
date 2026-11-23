import React, { useState } from 'react';
import {
  WorkoutSession,
  WorkoutExercise,
  ExerciseSet,
  MuscleGroup,
} from '../types/workout';
import { StorageService, resolveSessionBodyWeightKg } from '../services/storage';
import { isBodyweightOnlyExercise } from '../training-core/catalog';
import { calculateWorkoutMetrics } from '../training-core/coreMath';
import { Modal, ConfirmModal } from './common/Modal';

const LazyExerciseLibraryView = React.lazy(() =>
  import('./ExerciseLibraryView').then((m) => ({ default: m.ExerciseLibraryView }))
);
import {
  X,
  Plus,
  Trash2,
  Check,
  Calendar,
  Clock,
  Dumbbell,
  ArrowUp,
  ArrowDown,
  BookOpen,
} from 'lucide-react';
import { motion, AnimatePresence } from 'motion/react';
import {
  IOS_EASE,
  IOS_SPRING_SNAPPY,
  modalBackdropVariants,
  modalDialogVariants,
} from '../utils/animations';

interface EditSessionModalProps {
  session: WorkoutSession;
  onSave: (updatedSession: WorkoutSession) => void;
  onClose: () => void;
}

export const EditSessionModal: React.FC<EditSessionModalProps> = ({
  session,
  onSave,
  onClose,
}) => {
  const [name, setName] = useState(session.name);
  const [date, setDate] = useState(session.date);
  const [durationMinutes, setDurationMinutes] = useState(session.durationMinutes || 60);
  const [notes, setNotes] = useState(session.notes || '');
  const [exercises, setExercises] = useState<WorkoutExercise[]>(
    session.exercises ? JSON.parse(JSON.stringify(session.exercises)) : []
  );

  const [showAddPicker, setShowAddPicker] = useState(false);
  const [deleteExIdx, setDeleteExIdx] = useState<number | null>(null);
  const [nameError, setNameError] = useState<string>('');

  const handleAddSet = (exIdx: number) => {
    const next = [...exercises];
    const curSets = next[exIdx].sets || [];
    const lastSet = curSets[curSets.length - 1];
    const newSet: ExerciseSet = {
      setNumber: curSets.length + 1,
      weightKg: lastSet ? (lastSet.weightKg ?? 0) : 0,
      reps: lastSet ? lastSet.reps : 10,
      completed: true,
    };
    curSets.push(newSet);
    next[exIdx].sets = curSets;
    setExercises(next);
  };

  const handleDeleteSet = (exIdx: number, setIdx: number) => {
    const next = [...exercises];
    next[exIdx].sets.splice(setIdx, 1);
    next[exIdx].sets.forEach((s, i) => {
      s.setNumber = i + 1;
    });
    setExercises(next);
  };

  const handleSetChange = (
    exIdx: number,
    setIdx: number,
    field: 'weightKg' | 'reps' | 'completed' | 'note',
    val: any
  ) => {
    const next = [...exercises];
    const setObj = next[exIdx].sets[setIdx];
    if (field === 'weightKg') {
      if (isBodyweightOnlyExercise(next[exIdx], StorageService.getCustomExercises())) {
        return;
      }
      const trimmed = String(val ?? '').trim();
      if (trimmed === '') {
        setObj.weightKg = null;
      } else {
        const parsed = parseFloat(trimmed);
        setObj.weightKg = Number.isFinite(parsed) && parsed >= 0 ? parsed : null;
      }
    } else if (field === 'reps') {
      setObj.reps = parseInt(val, 10) || 0;
    } else if (field === 'completed') {
      setObj.completed = Boolean(val);
    } else if (field === 'note') {
      setObj.note = val;
    }
    setExercises(next);
  };

  const handleMoveExercise = (exIdx: number, dir: 'up' | 'down') => {
    const next = [...exercises];
    const targetIdx = dir === 'up' ? exIdx - 1 : exIdx + 1;
    if (targetIdx < 0 || targetIdx >= next.length) return;
    const temp = next[exIdx];
    next[exIdx] = next[targetIdx];
    next[targetIdx] = temp;
    setExercises(next);
  };

  const handleDeleteExercise = (exIdx: number) => {
    setDeleteExIdx(exIdx);
  };

  const handleAddExerciseFromCatalog = (catalogItem: any) => {
    const defaultSetsCount = catalogItem.defaultSets || 3;
    const defaultRepsCount = catalogItem.defaultReps || 10;
    const customExercises = StorageService.getCustomExercises();
    const bwOnly = isBodyweightOnlyExercise(
      {
        exerciseId: catalogItem.id,
        name: catalogItem.name,
        targetMuscle: catalogItem.primaryMuscle,
        isBodyweight: Boolean(catalogItem.isBodyweight),
        requiredEquipment: catalogItem.requiredEquipment,
      },
      customExercises
    );
    const prev = StorageService.getPreviousExerciseResults(catalogItem.name, {
      exerciseId: catalogItem.id,
      targetMuscle: catalogItem.primaryMuscle,
    });
    const restSec = catalogItem.defaultRestSeconds || 75;

    const newEx: WorkoutExercise = {
      id: `ex_${Date.now()}_${Math.random().toString(36).substr(2, 4)}`,
      exerciseId: catalogItem.id,
      name: catalogItem.name,
      targetMuscle: catalogItem.primaryMuscle || 'chest',
      secondaryMuscles: catalogItem.secondaryMuscles || [],
      isBodyweight: Boolean(catalogItem.isBodyweight),
      requiredEquipment: catalogItem.requiredEquipment,
      restSeconds: restSec,
      sets: Array.from({ length: defaultSetsCount }).map((_, i) => ({
        setNumber: i + 1,
        weightKg: bwOnly
          ? 0
          : prev && prev.sets.length > 0
          ? (prev.sets[i]?.weightKg ?? prev.lastWeightKg ?? null)
          : null,
        reps: defaultRepsCount,
        completed: true,
      })),
    };
    setExercises([...exercises, newEx]);
    setShowAddPicker(false);
  };

  const handleSave = () => {
    if (!name.trim()) {
      setNameError('Введите название тренировки');
      return;
    }

    // Recalculate metrics via unified load mechanism respecting historical session body weight
    const resolvedBodyWeight = resolveSessionBodyWeightKg(
      session,
      StorageService.getProfile().weightKg
    );
    const metrics = calculateWorkoutMetrics(exercises, resolvedBodyWeight);

    const nextDurationMinutes = Number(durationMinutes) || 45;
    const durationEdited = nextDurationMinutes !== (session.durationMinutes || 60);

    const updated: WorkoutSession = {
      ...session,
      name: name.trim(),
      date,
      durationMinutes: nextDurationMinutes,
      ...(durationEdited ? { durationSeconds: Math.max(0, Math.round(nextDurationMinutes * 60)) } : {}),
      notes: notes.trim(),
      exercises,
      totalVolumeKg: metrics.totalVolumeKg,
      completedSets: metrics.completedSets,
      totalReps: metrics.totalReps,
      status: 'completed',
    };

    onSave(updated);
  };

  return (
    <Modal
      isOpen={true}
      onClose={onClose}
      title={name || 'Тренировка'}
      subtitle="Редактирование записи"
      icon={<Dumbbell className="w-4 h-4 text-[#58C995]" />}
      maxWidth="max-w-md"
      footer={
        <div className="flex gap-2 w-full">
          <motion.button
            whileTap={{ scale: 0.96 }}
            type="button"
            onClick={onClose}
            className="flex-1 py-2.5 bg-[#080D0E] border border-[#252D2F] hover:border-[#384346] text-[#92999A] font-semibold text-xs rounded-xl transition-colors cursor-pointer"
          >
            Отмена
          </motion.button>
          <motion.button
            whileTap={{ scale: 0.96 }}
            type="button"
            onClick={handleSave}
            className="flex-1 py-2.5 bg-[#58C995] hover:bg-[#68d7a4] text-black font-bold text-xs rounded-xl flex items-center justify-center gap-1.5 shadow-md transition-colors cursor-pointer"
          >
            <Check className="w-4 h-4 stroke-[2.5]" />
            <span>Сохранить</span>
          </motion.button>
        </div>
      }
    >
      <div className="space-y-4">
          {/* Workout Name */}
          <div>
            <label className="block text-xs font-semibold text-[#92999A] mb-1">
              Название тренировки
            </label>
            <input
              type="text"
              value={name}
              onChange={(e) => {
                setName(e.target.value);
                if (nameError) setNameError('');
              }}
              className={`w-full bg-[#080D0E] border rounded-xl px-3 py-2 text-xs text-[#E8E9E7] focus:outline-none transition-colors ${
                nameError ? 'border-[#E05353] focus:border-[#E05353]' : 'border-[#252D2F] focus:border-[#58C995]'
              }`}
              placeholder="Название тренировки"
              required
            />
            {nameError && (
              <span className="text-[11px] text-[#E05353] block mt-1 font-medium">
                {nameError}
              </span>
            )}
          </div>

          {/* Date & Duration Grid */}
          <div className="grid grid-cols-2 gap-3">
            <div>
              <label className="block text-xs font-semibold text-[#92999A] mb-1 flex items-center gap-1">
                <Calendar className="w-3.5 h-3.5 text-[#58C995]" />
                <span>Дата</span>
              </label>
              <input
                type="date"
                value={date}
                onChange={(e) => setDate(e.target.value)}
                className="w-full bg-[#080D0E] border border-[#252D2F] rounded-xl px-3 py-2 text-xs text-[#E8E9E7] focus:outline-none focus:border-[#58C995]"
              />
            </div>
            <div>
              <label className="block text-xs font-semibold text-[#92999A] mb-1 flex items-center gap-1">
                <Clock className="w-3.5 h-3.5 text-[#58C995]" />
                <span>Длительность (мин)</span>
              </label>
              <input
                type="number"
                value={durationMinutes}
                onChange={(e) => setDurationMinutes(Number(e.target.value))}
                min={1}
                className="w-full bg-[#080D0E] border border-[#252D2F] rounded-xl px-3 py-2 text-xs text-[#E8E9E7] focus:outline-none focus:border-[#58C995]"
              />
            </div>
          </div>

          {/* Exercises Header */}
          <div className="flex items-center justify-between pt-1">
            <span className="text-xs font-bold text-[#92999A] uppercase tracking-wider">
              Упражнения ({exercises.length})
            </span>
            <button
              type="button"
              onClick={() => setShowAddPicker(true)}
              className="py-1 px-2.5 bg-[#14231b] border border-[#2f553f] hover:border-[#58C995] text-[#58C995] font-bold text-xs rounded-lg flex items-center gap-1 transition-colors"
            >
              <Plus className="w-3.5 h-3.5" />
              <span>Добавить</span>
            </button>
          </div>

          {/* Exercise list */}
          <div className="space-y-3">
            <AnimatePresence initial={false}>
              {exercises.map((ex, exIdx) => (
                <motion.div
                  key={ex.id || exIdx}
                  layout
                  initial={{ opacity: 0, y: 10, scale: 0.985 }}
                  animate={{ opacity: 1, y: 0, scale: 1 }}
                  exit={{ opacity: 0, scale: 0.96, transition: { duration: 0.14 } }}
                  transition={{ duration: 0.2, ease: IOS_EASE }}
                  className="bg-[#080D0E] border border-[#202729] rounded-xl p-3 space-y-2.5"
                >
                <div className="flex items-center justify-between">
                  <div className="flex items-center gap-1.5">
                    <span className="w-5 h-5 rounded-full bg-[#101719] border border-[#252D2F] text-[10px] text-[#92999A] flex items-center justify-center font-bold">
                      {exIdx + 1}
                    </span>
                    <input
                      type="text"
                      value={ex.name}
                      onChange={(e) => {
                        const next = [...exercises];
                        next[exIdx].name = e.target.value;
                        setExercises(next);
                      }}
                      className="bg-transparent font-bold text-xs text-[#E8E9E7] focus:outline-none focus:border-b border-[#58C995]"
                    />
                  </div>

                  <div className="flex items-center gap-1">
                    <button
                      type="button"
                      disabled={exIdx === 0}
                      onClick={() => handleMoveExercise(exIdx, 'up')}
                      className="p-1 text-[#92999A] hover:text-[#E8E9E7] disabled:opacity-30"
                      title="Поднять выше"
                    >
                      <ArrowUp className="w-3.5 h-3.5" />
                    </button>
                    <button
                      type="button"
                      disabled={exIdx === exercises.length - 1}
                      onClick={() => handleMoveExercise(exIdx, 'down')}
                      className="p-1 text-[#92999A] hover:text-[#E8E9E7] disabled:opacity-30"
                      title="Опустить ниже"
                    >
                      <ArrowDown className="w-3.5 h-3.5" />
                    </button>
                    <button
                      type="button"
                      onClick={() => handleDeleteExercise(exIdx)}
                      className="p-1 text-[#92999A] hover:text-[#C83232] transition-colors"
                      title="Удалить упражнение"
                    >
                      <Trash2 className="w-3.5 h-3.5" />
                    </button>
                  </div>
                </div>

                {/* Sets table */}
                <div className="space-y-1.5">
                  <div className="grid grid-cols-12 gap-1.5 text-[10px] text-[#92999A] font-semibold px-1 text-center">
                    <span className="col-span-2">Сет</span>
                    <span className="col-span-4">Вес (кг)</span>
                    <span className="col-span-3">Повт</span>
                    <span className="col-span-2">Факт</span>
                    <span className="col-span-1"></span>
                  </div>

                  {ex.sets.map((set, setIdx) => (
                    <motion.div
                      key={setIdx}
                      initial={{ opacity: 0, y: 4 }}
                      animate={{ opacity: 1, y: 0 }}
                      transition={{ duration: 0.16, ease: IOS_EASE }}
                      className="grid grid-cols-12 gap-1.5 items-center bg-[#101719] p-1.5 rounded-lg border border-[#1e2628]"
                    >
                      <span className="col-span-2 text-center text-xs font-bold text-[#92999A]">
                        {set.setNumber}
                      </span>

                      <div className="col-span-4">
                        {(() => {
                          const bwOnly = isBodyweightOnlyExercise(
                            ex,
                            StorageService.getCustomExercises()
                          );
                          return (
                            <input
                              type="number"
                              step="0.5"
                              min={0}
                              value={bwOnly ? '' : (set.weightKg ?? '')}
                              onChange={(e) =>
                                handleSetChange(exIdx, setIdx, 'weightKg', e.target.value)
                              }
                              disabled={bwOnly}
                              className="w-full bg-[#080D0E] border border-[#252D2F] rounded px-1.5 py-1 text-xs text-center text-[#E8E9E7] focus:outline-none focus:border-[#58C995]"
                              placeholder={bwOnly ? 'Свой' : ex.isBodyweight ? 'Доп. кг' : 'Подберите вес'}
                            />
                          );
                        })()}
                      </div>

                      <div className="col-span-3">
                        <input
                          type="number"
                          min={0}
                          value={set.reps}
                          onChange={(e) =>
                            handleSetChange(exIdx, setIdx, 'reps', e.target.value)
                          }
                          className="w-full bg-[#080D0E] border border-[#252D2F] rounded px-1.5 py-1 text-xs text-center text-[#E8E9E7] focus:outline-none focus:border-[#58C995]"
                        />
                      </div>

                      <div className="col-span-2 flex justify-center">
                        <motion.button
                          whileTap={{ scale: 0.88 }}
                          type="button"
                          onClick={() =>
                            handleSetChange(exIdx, setIdx, 'completed', !set.completed)
                          }
                          className={`w-6 h-6 rounded flex items-center justify-center border transition-colors cursor-pointer ${
                            set.completed
                              ? 'bg-[#58C995] border-[#58C995] text-black font-bold'
                              : 'bg-[#080D0E] border-[#252D2F] text-[#92999A]'
                          }`}
                        >
                          {set.completed && (
                            <motion.span
                              initial={{ scale: 0.6 }}
                              animate={{ scale: 1 }}
                              transition={IOS_SPRING_SNAPPY}
                            >
                              <Check className="w-3.5 h-3.5 stroke-[3]" />
                            </motion.span>
                          )}
                        </motion.button>
                      </div>

                      <div className="col-span-1 flex justify-center">
                        {ex.sets.length > 1 && (
                          <button
                            type="button"
                            onClick={() => handleDeleteSet(exIdx, setIdx)}
                            className="text-[#92999A] hover:text-[#C83232]"
                          >
                            <X className="w-3 h-3" />
                          </button>
                        )}
                      </div>
                    </motion.div>
                  ))}
                </div>

                {/* Add set button */}
                <motion.button
                  whileTap={{ scale: 0.98 }}
                  type="button"
                  onClick={() => handleAddSet(exIdx)}
                  className="w-full py-1 text-[11px] font-semibold text-[#58C995] hover:bg-[#14231b] rounded-lg border border-dashed border-[#2f553f] transition-colors cursor-pointer"
                >
                  + Добавить подход
                </motion.button>
              </motion.div>
            ))}
            </AnimatePresence>
          </div>

          {/* Overall Notes */}
          <div>
            <label className="block text-xs font-semibold text-[#92999A] mb-1">
              Заметки к тренировке
            </label>
            <textarea
              value={notes}
              onChange={(e) => setNotes(e.target.value)}
              placeholder="Как прошла тренировка, самочувствие, нюансы..."
              rows={2}
              className="w-full bg-[#080D0E] border border-[#252D2F] rounded-xl p-2.5 text-xs text-[#E8E9E7] focus:outline-none focus:border-[#58C995] resize-none"
            />
          </div>
      </div>

      {/* Add Exercise Modal */}
      <AnimatePresence>
        {showAddPicker && (
          <motion.div
            variants={modalBackdropVariants}
            initial="initial"
            animate="animate"
            exit="exit"
            className="fixed inset-0 z-60 bg-black/90 backdrop-blur-sm flex items-center justify-center p-3"
          >
            <motion.div
              variants={modalDialogVariants}
              initial="initial"
              animate="animate"
              exit="exit"
              className="w-full max-w-lg bg-[#080D0E] border border-[#252D2F] rounded-2xl max-h-[85vh] flex flex-col overflow-y-auto p-3 shadow-2xl"
            >
              <React.Suspense fallback={<div className="py-10 text-center text-xs text-[#92999A]">Загрузка каталога упражнений...</div>}>
                <LazyExerciseLibraryView
                  selectionMode={true}
                  onSelectExercise={(item) => handleAddExerciseFromCatalog(item)}
                  onClose={() => setShowAddPicker(false)}
                />
              </React.Suspense>
            </motion.div>
          </motion.div>
        )}
      </AnimatePresence>

      {/* Confirmation Modal for Exercise Deletion */}
      <ConfirmModal
        isOpen={deleteExIdx !== null}
        onClose={() => setDeleteExIdx(null)}
        onConfirm={() => {
          if (deleteExIdx !== null) {
            setExercises((prev) => prev.filter((_, i) => i !== deleteExIdx));
            setDeleteExIdx(null);
          }
        }}
        title="Удалить упражнение?"
        description={
          deleteExIdx !== null && exercises[deleteExIdx]
            ? `Упражнение «${exercises[deleteExIdx].name}» будет удалено из записи тренировки.`
            : 'Упражнение будет удалено из записи.'
        }
        confirmText="Удалить"
        cancelText="Отмена"
        variant="danger"
      />
    </Modal>
  );
};
