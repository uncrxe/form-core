import React, { useState, useEffect, useMemo } from 'react';
import {
  ExerciseLibraryItem,
  MuscleGroup,
  EquipmentCategory,
  MUSCLE_DEFINITIONS,
} from '../types/workout';
import {
  FullExerciseItem,
  ExerciseCategoryKey,
  ExerciseLocation,
  ExerciseMovementType,
  EXERCISE_CATEGORIES_CONFIG,
  EQUIPMENT_OPTIONS_CONFIG,
} from '../data/exerciseTypes';
import { StorageService } from '../services/storage';
import { checkAddExerciseSafety } from '../services/safetyContext';
import { isFullExerciseCatalogLoaded } from '../training-core/catalog';
import {
  Search,
  Star,
  ChevronDown,
  ChevronUp,
  Filter,
  Check,
  Dumbbell,
  BookOpen,
  ArrowRightLeft,
  X,
  Plus,
  Trash2,
  Edit3,
  Home,
  Building2,
  Sparkles,
  SlidersHorizontal,
  TrendingUp,
  ShieldAlert,
  Loader2,
} from 'lucide-react';
import { motion, AnimatePresence } from 'motion/react';
import {
  IOS_EASE,
  expandCollapseVariants,
  toastVariants,
} from '../utils/animations';
import { useAppAnimations } from '../context/AnimationContext';
import { Modal, ConfirmModal } from './common/Modal';
import { ExerciseProgressModal } from './ExerciseProgressModal';

interface ExerciseLibraryViewProps {
  onSelectExercise?: (exercise: FullExerciseItem | ExerciseLibraryItem) => void;
  selectionMode?: boolean;
  filterTargetMuscle?: MuscleGroup;
  filterRequiredEquipment?: EquipmentCategory;
  onClose?: () => void;
}

export const ExerciseLibraryView: React.FC<ExerciseLibraryViewProps> = ({
  onSelectExercise,
  selectionMode = false,
  filterTargetMuscle,
  filterRequiredEquipment,
  onClose,
}) => {
  // State for all exercises (cached full built-in catalog + user-created custom)
  const [allExercises, setAllExercises] = useState<FullExerciseItem[]>(() =>
    StorageService.getAllExercises()
  );
  const [isCatalogLoading, setIsCatalogLoading] = useState<boolean>(
    () => !isFullExerciseCatalogLoaded()
  );
  const [catalogLoadError, setCatalogLoadError] = useState<string | null>(null);

  // Search input: matches both Russian & English names, plus subcategory & technique
  const [search, setSearch] = useState('');

  // Primary muscle category filter ('all' | ExerciseCategoryKey)
  const [selectedCategory, setSelectedCategory] = useState<string>('all');

  // Subcategory filter ('all' | specific subcategory string)
  const [selectedSubCategory, setSelectedSubCategory] = useState<string>('all');

  // Location filter: 'all' | 'home' | 'gym' | 'both'
  const [selectedLocation, setSelectedLocation] = useState<string>('all');

  // Equipment filter: 'all' | string
  const [selectedEquipment, setSelectedEquipment] = useState<string>(
    filterRequiredEquipment || 'all'
  );

  // Movement type filter: 'all' | ExerciseMovementType
  const [selectedMovementType, setSelectedMovementType] = useState<string>('all');

  // Favorites filter toggle
  const [onlyFavorites, setOnlyFavorites] = useState(false);

  // Favorites state synced with StorageService
  const [favorites, setFavorites] = useState<string[]>(() =>
    StorageService.getFavoriteExerciseIds()
  );

  // Expanded card ID for viewing full details / technique / alternatives
  const [expandedId, setExpandedId] = useState<string | null>(null);

  // Custom exercise modal state (create / edit)
  const [showCustomModal, setShowCustomModal] = useState(false);
  const [editingCustomExercise, setEditingCustomExercise] = useState<FullExerciseItem | null>(null);

  // Delete confirmation modal state
  const [exerciseToDelete, setExerciseToDelete] = useState<FullExerciseItem | null>(null);

  // Selected exercise for viewing progress chart modal
  const [selectedProgressExercise, setSelectedProgressExercise] = useState<FullExerciseItem | null>(null);

  // Show secondary filters bar toggle
  const [showAdvancedFilters, setShowAdvancedFilters] = useState(false);

  const { isMotionReduced } = useAppAnimations();

  // Safety Guard feedback banner if blocked exercise selection is attempted
  const [selectionBlockNotice, setSelectionBlockNotice] = useState<string | null>(null);
  const [catalogVersion, setCatalogVersion] = useState(0);

  const mountedRef = React.useRef(true);
  useEffect(() => {
    mountedRef.current = true;
    return () => {
      mountedRef.current = false;
    };
  }, []);

  const loadFullCatalog = React.useCallback(async () => {
    if (isFullExerciseCatalogLoaded()) {
      if (mountedRef.current) {
        setAllExercises(StorageService.getAllExercises());
        setCatalogLoadError(null);
        setIsCatalogLoading(false);
      }
      return;
    }

    if (mountedRef.current) {
      setIsCatalogLoading(true);
      setCatalogLoadError(null);
    }

    try {
      const items = await StorageService.loadAllExercises();
      if (mountedRef.current) {
        setAllExercises(items);
        setCatalogLoadError(null);
      }
    } catch (err) {
      if (mountedRef.current) {
        setCatalogLoadError(
          err instanceof Error && err.message
            ? err.message
            : 'Не удалось загрузить полный каталог упражнений. Попробуйте ещё раз.'
        );
      }
    } finally {
      if (mountedRef.current) {
        setIsCatalogLoading(false);
      }
    }
  }, []);

  useEffect(() => {
    if (!isFullExerciseCatalogLoaded()) {
      void loadFullCatalog();
    }
  }, [loadFullCatalog]);

  // Listen to StorageService updates
  useEffect(() => {
    const unsub = StorageService.subscribe(() => {
      setFavorites(StorageService.getFavoriteExerciseIds());
      setAllExercises(StorageService.getAllExercises());
      setCatalogVersion((v) => v + 1);
    });
    return () => unsub();
  }, []);

  const safetyById = useMemo(() => {
    if (!selectionMode) return new Map<string, ReturnType<typeof checkAddExerciseSafety>>();
    const map = new Map<string, ReturnType<typeof checkAddExerciseSafety>>();
    for (const item of allExercises) {
      map.set(
        item.id,
        checkAddExerciseSafety({
          exerciseId: item.id,
          name: item.name,
          targetMuscle: item.primaryMuscle,
          secondaryMuscles: item.secondaryMuscles,
          requiredEquipment: item.requiredEquipment,
          isBodyweight: Boolean(item.isBodyweight),
        })
      );
    }
    return map;
  }, [selectionMode, allExercises, catalogVersion]);

  // When initial filterTargetMuscle is provided, map to category if possible
  useEffect(() => {
    if (filterTargetMuscle) {
      const match = EXERCISE_CATEGORIES_CONFIG.find(
        (c) => c.primaryMuscle === filterTargetMuscle
      );
      if (match) {
        setSelectedCategory(match.key);
      }
    }
  }, [filterTargetMuscle]);

  // Handle favorite toggle
  const handleToggleFavorite = (e: React.MouseEvent, id: string) => {
    e.stopPropagation();
    StorageService.toggleFavoriteExercise(id);
    setFavorites(StorageService.getFavoriteExerciseIds());
  };

  // Unified guarded selection handler for all selection buttons ("Выбрать" and "Использовать это упражнение")
  const handleSelectExerciseSafely = (
    e: React.MouseEvent,
    item: FullExerciseItem
  ) => {
    e.stopPropagation();
    if (!selectionMode || !onSelectExercise) return;

    const freshDecision = checkAddExerciseSafety({
      exerciseId: item.id,
      name: item.name,
      targetMuscle: item.primaryMuscle,
      secondaryMuscles: item.secondaryMuscles,
      requiredEquipment: item.requiredEquipment,
      isBodyweight: Boolean(item.isBodyweight),
    });

    if (!freshDecision.allowed) {
      setSelectionBlockNotice(
        freshDecision.vetoReasons[0] ||
          `Упражнение «${item.name}» заблокировано Safety Guard.`
      );
      return;
    }

    setSelectionBlockNotice(null);
    onSelectExercise(item);
  };

  // Derive unique subcategories for the currently selected category
  const availableSubCategories = useMemo(() => {
    const pool = selectedCategory === 'all'
      ? allExercises
      : allExercises.filter((e) => e.categoryKey === selectedCategory);
    
    const set = new Set<string>();
    pool.forEach((e) => {
      if (e.subCategory) {
        set.add(e.subCategory);
      }
    });
    return Array.from(set);
  }, [allExercises, selectedCategory]);

  // Reset subcategory when category changes
  const handleCategorySelect = (catKey: string) => {
    setSelectedCategory(catKey);
    setSelectedSubCategory('all');
  };

  // Multi-field search and filter logic
  const filteredExercises = useMemo(() => {
    const q = search.trim().toLowerCase();

    return allExercises.filter((item) => {
      // 1. Search text across Russian name, English name, technique, subcategory
      if (q) {
        const matchNameRu = item.name.toLowerCase().includes(q);
        const matchNameEn = item.nameEn?.toLowerCase().includes(q);
        const matchTechnique = item.technique?.toLowerCase().includes(q);
        const matchSub = item.subCategory?.toLowerCase().includes(q);
        const matchCat = item.categoryNameRu?.toLowerCase().includes(q);
        if (!matchNameRu && !matchNameEn && !matchTechnique && !matchSub && !matchCat) {
          return false;
        }
      }

      // 2. Favorites only filter
      if (onlyFavorites && !favorites.includes(item.id)) {
        return false;
      }

      // 3. Category filter
      if (selectedCategory !== 'all') {
        if (item.categoryKey !== selectedCategory) {
          return false;
        }
      }

      // 4. Subcategory filter
      if (selectedSubCategory !== 'all') {
        if (item.subCategory !== selectedSubCategory) {
          return false;
        }
      }

      // 5. Location filter (home, gym, both)
      if (selectedLocation !== 'all') {
        if (selectedLocation === 'home') {
          if (item.location !== 'home' && item.location !== 'both' && !item.homeFriendly) {
            return false;
          }
        } else if (selectedLocation === 'gym') {
          if (item.location !== 'gym' && item.location !== 'both') {
            return false;
          }
        }
      }

      // 6. Equipment filter
      if (selectedEquipment !== 'all') {
        const eqMatch =
          item.requiredEquipment === selectedEquipment ||
          (selectedEquipment === 'bodyweight' && item.isBodyweight) ||
          (selectedEquipment === 'dumbbells' && (item.requiredEquipment === 'dumbbells_adjustable' || item.requiredEquipment === 'dumbbells_fixed')) ||
          (selectedEquipment === 'barbell' && item.requiredEquipment === 'barbell');
        if (!eqMatch) {
          return false;
        }
      }

      // 7. Movement type filter
      if (selectedMovementType !== 'all') {
        if (item.type !== selectedMovementType) {
          return false;
        }
      }

      return true;
    });
  }, [
    allExercises,
    search,
    onlyFavorites,
    favorites,
    selectedCategory,
    selectedSubCategory,
    selectedLocation,
    selectedEquipment,
    selectedMovementType,
  ]);

  // Quick reset for all filters
  const hasActiveFilters =
    search !== '' ||
    selectedCategory !== 'all' ||
    selectedSubCategory !== 'all' ||
    selectedLocation !== 'all' ||
    selectedEquipment !== 'all' ||
    selectedMovementType !== 'all' ||
    onlyFavorites;

  const handleResetFilters = () => {
    setSearch('');
    setSelectedCategory('all');
    setSelectedSubCategory('all');
    setSelectedLocation('all');
    setSelectedEquipment('all');
    setSelectedMovementType('all');
    setOnlyFavorites(false);
  };

  // Custom Exercise Creation & Save
  const handleOpenCreateModal = () => {
    setEditingCustomExercise(null);
    setShowCustomModal(true);
  };

  const handleOpenEditModal = (e: React.MouseEvent, exercise: FullExerciseItem) => {
    e.stopPropagation();
    setEditingCustomExercise(exercise);
    setShowCustomModal(true);
  };

  const handleDeleteCustomExercise = (e: React.MouseEvent, exercise: FullExerciseItem) => {
    e.stopPropagation();
    setExerciseToDelete(exercise);
  };

  const confirmDeleteExercise = () => {
    if (exerciseToDelete) {
      StorageService.deleteCustomExercise(exerciseToDelete.id);
      setAllExercises(StorageService.getAllExercises());
      setExerciseToDelete(null);
    }
  };

  return (
    <div
      className={
        selectionMode
          ? 'w-full flex-1 min-h-0 flex flex-col overflow-hidden'
          : 'w-full flex flex-col space-y-3 pb-16'
      }
    >
      {/* Fixed Header + Search + Filters (stays pinned in modal selectionMode) */}
      <div
        className={
          selectionMode
            ? 'shrink-0 space-y-2.5 pb-2.5 border-b border-[#1E282B]'
            : 'space-y-3'
        }
      >
        {/* Top Header */}
        <div className="flex items-center justify-between pt-0.5 px-0.5 gap-2">
          <div className="min-w-0">
            <div className="flex items-center gap-2">
              <h1 className="text-base sm:text-xl font-extrabold tracking-tight text-[#E8E9E7] truncate">
                {selectionMode ? 'Упражнения' : 'База упражнений'}
              </h1>
              <span className="text-[11px] font-semibold tabular-nums px-2 py-0.5 rounded-full bg-[#161F23] border border-[#243136] text-[#58C995] shrink-0">
                {allExercises.length}
              </span>
            </div>
            {!selectionMode && (
              <p className="text-xs text-[#869194] mt-0.5">
                Анатомия, техника, инвентарь и альтернативы
              </p>
            )}
          </div>

          <div className="flex items-center gap-1.5 shrink-0">
            {/* Custom Exercise Button */}
            <button
              type="button"
              onClick={handleOpenCreateModal}
              className="flex items-center gap-1.5 px-3 py-2 bg-[#161F23] hover:bg-[#1C272C] border border-[#243136] hover:border-[#58C995]/50 text-[#E8E9E7] text-xs font-semibold rounded-xl transition-colors cursor-pointer"
              title="Создать собственное упражнение"
            >
              <Plus className="w-3.5 h-3.5 text-[#58C995]" />
              <span className="hidden sm:inline">Своё упражнение</span>
              <span className="sm:hidden">Создать</span>
            </button>

            {onClose && (
              <button
                type="button"
                onClick={onClose}
                aria-label="Закрыть"
                className="w-9 h-9 flex items-center justify-center text-[#869194] hover:text-[#E8E9E7] bg-[#161F23] border border-[#243136] hover:border-[#58C995]/50 rounded-full cursor-pointer transition-colors"
              >
                <X className="w-4 h-4" />
              </button>
            )}
          </div>
        </div>

        <AnimatePresence>
          {selectionMode && selectionBlockNotice && (
            <motion.div
              variants={isMotionReduced ? undefined : toastVariants}
              initial={isMotionReduced ? false : 'initial'}
              animate="animate"
              exit={isMotionReduced ? undefined : 'exit'}
              role="alert"
              className="px-3.5 py-2.5 rounded-2xl bg-[#2B1414] border border-[#5C2626] text-xs text-[#FCA5A5] flex items-center justify-between gap-2"
            >
              <div className="flex items-center gap-2 min-w-0 flex-1">
                <ShieldAlert className="w-4 h-4 text-[#F87171] shrink-0" />
                <span>{selectionBlockNotice}</span>
              </div>
              <button
                type="button"
                onClick={() => setSelectionBlockNotice(null)}
                className="text-[#FCA5A5] hover:text-white p-0.5 cursor-pointer shrink-0"
                aria-label="Закрыть предупреждение Safety Guard"
              >
                <X className="w-3.5 h-3.5" />
              </button>
            </motion.div>
          )}
        </AnimatePresence>

        {/* Search Input Bar */}
        <div className="relative">
          <Search className="w-4 h-4 text-[#869194] absolute left-3.5 top-1/2 -translate-y-1/2 pointer-events-none" />
          <input
            type="text"
            placeholder="Поиск по названию (рус/англ), мышце или технике..."
            value={search}
            onChange={(e) => setSearch(e.target.value)}
            className="w-full h-10 bg-[#161F23] border border-[#243136] rounded-2xl pl-10 pr-10 text-xs text-[#E8E9E7] placeholder-[#6E7A7D] focus:outline-none focus:border-[#58C995] transition-colors"
          />
          {search && (
            <button
              type="button"
              onClick={() => setSearch('')}
              aria-label="Очистить поиск"
              className="absolute right-3 top-1/2 -translate-y-1/2 p-1 text-[#869194] hover:text-[#E8E9E7] cursor-pointer"
            >
              <X className="w-4 h-4" />
            </button>
          )}
        </div>

        {/* Filter Row 1: Muscle Categories Tabs (Horizontal Scrollable) */}
        <div className="space-y-2">
          <div className="flex items-center gap-1.5 overflow-x-auto pb-0.5 no-scrollbar text-xs touch-pan-x overscroll-x-contain">
            <button
              type="button"
              onClick={() => handleCategorySelect('all')}
              className={`px-3 py-1.5 rounded-xl font-semibold whitespace-nowrap border transition-colors cursor-pointer shrink-0 ${
                selectedCategory === 'all'
                  ? 'border-[#58C995]/55 bg-[#142921] text-[#58C995]'
                  : 'border-[#243136] bg-[#161F23] text-[#869194] hover:text-[#E8E9E7]'
              }`}
            >
              Все мышцы
            </button>

            {EXERCISE_CATEGORIES_CONFIG.map((cat) => {
              const isSelected = selectedCategory === cat.key;
              return (
                <button
                  type="button"
                  key={cat.key}
                  onClick={() => handleCategorySelect(cat.key)}
                  className={`px-3 py-1.5 rounded-xl font-semibold whitespace-nowrap border transition-colors cursor-pointer shrink-0 ${
                    isSelected
                      ? 'border-[#58C995]/55 bg-[#142921] text-[#58C995]'
                      : 'border-[#243136] bg-[#161F23] text-[#869194] hover:text-[#E8E9E7]'
                  }`}
                >
                  {cat.nameRu}
                </button>
              );
            })}
          </div>

          {/* Filter Row 2: Subcategories */}
          <AnimatePresence initial={false}>
            {availableSubCategories.length > 0 && selectedCategory !== 'all' && (
              <motion.div
                variants={isMotionReduced ? undefined : expandCollapseVariants}
                initial={isMotionReduced ? false : 'initial'}
                animate="animate"
                exit={isMotionReduced ? undefined : 'exit'}
              >
                <div className="flex items-center gap-1.5 overflow-x-auto pb-0.5 no-scrollbar text-[11px] touch-pan-x overscroll-x-contain">
                  <span className="text-[11px] font-semibold text-[#869194] shrink-0 mr-0.5">
                    Фокус:
                  </span>
                <button
                  onClick={() => setSelectedSubCategory('all')}
                  className={`px-2.5 py-1 rounded-xl whitespace-nowrap border transition-colors cursor-pointer shrink-0 ${
                    selectedSubCategory === 'all'
                      ? 'border-[#58C995] bg-[#161F23] text-[#58C995] font-semibold'
                      : 'border-[#1E282B] bg-[#11181B] text-[#869194] hover:text-[#E8E9E7]'
                  }`}
                >
                  Все зоны
                </button>
                {availableSubCategories.map((sub) => {
                  const isSubSelected = selectedSubCategory === sub;
                  return (
                    <button
                      key={sub}
                      onClick={() => setSelectedSubCategory(sub)}
                      className={`px-2.5 py-1 rounded-xl whitespace-nowrap border transition-colors cursor-pointer shrink-0 ${
                        isSubSelected
                          ? 'border-[#58C995] bg-[#161F23] text-[#58C995] font-semibold'
                          : 'border-[#1E282B] bg-[#11181B] text-[#869194] hover:text-[#E8E9E7]'
                      }`}
                    >
                      {sub}
                    </button>
                  );
                })}
              </div>
            </motion.div>
          )}
        </AnimatePresence>

        {/* Filter Row 3: Quick Filter Badges (Favorites, Location, Advanced Filters Toggle) */}
        <div className="flex flex-wrap items-center justify-between gap-2 pt-0.5 text-xs">
          <div className="flex flex-wrap items-center gap-1.5">
            {/* Favorites Filter */}
            <button
              onClick={() => setOnlyFavorites(!onlyFavorites)}
              className={`px-3 py-1.5 rounded-xl border flex items-center gap-1.5 transition-colors cursor-pointer ${
                onlyFavorites
                  ? 'border-[#58C995] bg-[#161F23] text-[#58C995] font-semibold'
                  : 'border-[#1E282B] bg-[#11181B] text-[#869194] hover:text-[#E8E9E7]'
              }`}
            >
              <Star
                className={`w-3.5 h-3.5 ${
                  onlyFavorites ? 'fill-[#58C995] text-[#58C995]' : ''
                }`}
              />
              <span>Избранное</span>
              {favorites.length > 0 && (
                <span
                  className={`ml-0.5 px-1.5 py-0.2 rounded-full text-[10px] font-bold tabular-nums ${
                    onlyFavorites ? 'bg-[#58C995] text-[#080D0E]' : 'bg-[#161F23] text-[#58C995]'
                  }`}
                >
                  {favorites.length}
                </span>
              )}
            </button>

            {/* Location Selector (Все / Дом / Зал) */}
            <div className="inline-flex rounded-xl border border-[#1E282B] bg-[#11181B] p-0.5">
              <button
                onClick={() => setSelectedLocation('all')}
                className={`px-2.5 py-1 rounded-lg text-[11px] font-semibold transition-colors cursor-pointer ${
                  selectedLocation === 'all'
                    ? 'bg-[#161F23] text-[#E8E9E7]'
                    : 'text-[#869194] hover:text-[#E8E9E7]'
                }`}
              >
                Все места
              </button>
              <button
                onClick={() => setSelectedLocation('home')}
                className={`px-2.5 py-1 rounded-lg text-[11px] font-semibold flex items-center gap-1 transition-colors cursor-pointer ${
                  selectedLocation === 'home'
                    ? 'bg-[#161F23] text-[#58C995]'
                    : 'text-[#869194] hover:text-[#E8E9E7]'
                }`}
              >
                <Home className="w-3 h-3" />
                <span>Дом</span>
              </button>
              <button
                onClick={() => setSelectedLocation('gym')}
                className={`px-2.5 py-1 rounded-lg text-[11px] font-semibold flex items-center gap-1 transition-colors cursor-pointer ${
                  selectedLocation === 'gym'
                    ? 'bg-[#161F23] text-[#58C995]'
                    : 'text-[#869194] hover:text-[#E8E9E7]'
                }`}
              >
                <Building2 className="w-3 h-3" />
                <span>Зал</span>
              </button>
            </div>

            {/* Advanced Filters Toggle */}
            <button
              onClick={() => setShowAdvancedFilters(!showAdvancedFilters)}
              className={`px-2.5 py-1.5 rounded-xl border flex items-center gap-1.5 transition-colors cursor-pointer ${
                showAdvancedFilters || selectedEquipment !== 'all' || selectedMovementType !== 'all'
                  ? 'border-[#58C995] bg-[#161F23] text-[#58C995]'
                  : 'border-[#1E282B] bg-[#11181B] text-[#869194] hover:text-[#E8E9E7]'
              }`}
            >
              <SlidersHorizontal className="w-3.5 h-3.5" />
              <span className="text-[11px]">Инвентарь и тип</span>
              {(selectedEquipment !== 'all' || selectedMovementType !== 'all') && (
                <span className="w-1.5 h-1.5 rounded-full bg-[#58C995]" />
              )}
            </button>
          </div>

          {/* Reset Filters if any active */}
          {hasActiveFilters && (
            <button
              onClick={handleResetFilters}
              className="text-[11px] text-[#869194] hover:text-[#58C995] underline cursor-pointer"
            >
              Сбросить фильтры
            </button>
          )}
        </div>

        {/* Advanced Filters Expandable Drawer */}
        <AnimatePresence initial={false}>
          {showAdvancedFilters && (
            <motion.div
              variants={isMotionReduced ? undefined : expandCollapseVariants}
              initial={isMotionReduced ? false : 'initial'}
              animate="animate"
              exit={isMotionReduced ? undefined : 'exit'}
            >
              <div
                className={`bg-[#161F23] border border-[#243136] rounded-2xl p-3.5 space-y-3 ${
                  selectionMode ? 'max-h-36 overflow-y-auto overscroll-y-contain' : ''
                }`}
              >
                {/* Equipment Filter */}
                <div>
                  <label className="text-xs font-semibold text-[#869194] block mb-1.5">
                    Оборудование / Инвентарь
                  </label>
                  <div className="flex flex-wrap gap-1.5">
                    {EQUIPMENT_OPTIONS_CONFIG.map((opt) => (
                      <button
                        type="button"
                        key={opt.key}
                        onClick={() => setSelectedEquipment(opt.key)}
                        className={`px-2.5 py-1 rounded-xl text-[11px] border transition-colors cursor-pointer ${
                          selectedEquipment === opt.key
                            ? 'border-[#58C995]/55 bg-[#142921] text-[#58C995] font-semibold'
                            : 'border-[#243136] bg-[#11181B] text-[#869194] hover:text-[#E8E9E7]'
                        }`}
                      >
                        {opt.labelRu}
                      </button>
                    ))}
                  </div>
                </div>

                {/* Movement Type Filter */}
                <div>
                  <label className="text-xs font-semibold text-[#869194] block mb-1.5">
                    Тип движения
                  </label>
                  <div className="flex flex-wrap gap-1.5">
                    {[
                      { key: 'all', label: 'Все типы' },
                      { key: 'Силовое', label: 'Силовое' },
                      { key: 'Базовое (многосуставное)', label: 'Базовое' },
                      { key: 'Изоляционное', label: 'Изоляционное' },
                      { key: 'С собственным весом', label: 'С весом тела' },
                      { key: 'Функциональное', label: 'Функциональное' },
                    ].map((t) => (
                      <button
                        type="button"
                        key={t.key}
                        onClick={() => setSelectedMovementType(t.key)}
                        className={`px-2.5 py-1 rounded-xl text-[11px] border transition-colors cursor-pointer ${
                          selectedMovementType === t.key
                            ? 'border-[#58C995]/55 bg-[#142921] text-[#58C995] font-semibold'
                            : 'border-[#243136] bg-[#11181B] text-[#869194] hover:text-[#E8E9E7]'
                        }`}
                      >
                        {t.label}
                      </button>
                    ))}
                  </div>
                </div>
              </div>
            </motion.div>
          )}
        </AnimatePresence>
      </div>

      {/* Result Counter & Active Filters Summary */}
      <div className="flex items-center justify-between px-1 text-[11px] text-[#869194] pt-0.5">
        <span>
          Найдено: <strong className="text-[#E8E9E7] tabular-nums">{filteredExercises.length}</strong> упражнений
        </span>
        {hasActiveFilters && (
          <span className="text-[#58C995]">Фильтры активны</span>
        )}
      </div>
      </div>

      {/* Scrollable Exercise Cards Feed (owns touch scrolling in selectionMode) */}
      <div
        className={
          selectionMode
            ? 'flex-1 min-h-0 overflow-y-auto overscroll-y-contain touch-pan-y space-y-2.5 py-2.5 pr-0.5 no-scrollbar'
            : 'space-y-3 pt-0.5'
        }
        style={selectionMode ? { WebkitOverflowScrolling: 'touch' } : undefined}
      >
      {catalogLoadError && (
        <div
          role="alert"
          className="px-3.5 py-3 rounded-2xl bg-[#11181B] border border-[#5C2626] text-xs text-[#FCA5A5] flex items-center justify-between gap-3"
        >
          <span className="min-w-0 flex-1">{catalogLoadError}</span>
          <button
            type="button"
            onClick={() => void loadFullCatalog()}
            className="px-3 py-1.5 rounded-xl bg-[#161F23] hover:bg-[#1C272C] border border-[#5C2626] text-white text-xs font-semibold shrink-0 cursor-pointer transition-colors"
          >
            Повторить
          </button>
        </div>
      )}

        {isCatalogLoading && filteredExercises.length === 0 ? (
          <div className="p-8 text-center bg-[#161F23] rounded-3xl border border-[#243136] flex flex-col items-center justify-center gap-2">
            <Loader2 className="w-5 h-5 text-[#58C995] animate-spin" />
            <p className="text-xs text-[#869194]">Загрузка полного каталога упражнений...</p>
          </div>
        ) : filteredExercises.length === 0 && !catalogLoadError ? (
          <div className="p-8 text-center bg-[#161F23] rounded-3xl border border-[#243136] space-y-2.5">
            <p className="text-xs text-[#869194]">
              По заданным параметрам ничего не найдено.
            </p>
            <button
              type="button"
              onClick={handleResetFilters}
              className="px-3.5 py-2 bg-[#11181B] border border-[#243136] hover:border-[#58C995]/50 text-[#58C995] text-xs font-semibold rounded-xl cursor-pointer transition-colors"
            >
              Сбросить все фильтры
            </button>
          </div>
        ) : (
          filteredExercises.map((item) => {
            const isFav = favorites.includes(item.id);
            const isExpanded = expandedId === item.id;
            const primaryMuscleRu = MUSCLE_DEFINITIONS[item.primaryMuscle]?.nameRu || item.primaryMuscle;
            const safetyDecision = selectionMode ? safetyById.get(item.id) || null : null;
            const isSafetyBlocked = Boolean(safetyDecision && !safetyDecision.allowed);

            return (
              <div
                key={item.id}
                onClick={() => setExpandedId(isExpanded ? null : item.id)}
                className={`rounded-2xl bg-[#161F23] border p-3.5 sm:p-4 space-y-2.5 transition-colors cursor-pointer [content-visibility:auto] [contain-intrinsic-size:auto_136px] ${
                  isSafetyBlocked
                    ? 'border-[#5C2626] opacity-85'
                    : isExpanded
                    ? 'border-[#58C995]/60'
                    : 'border-[#243136] hover:border-[#34444A]'
                }`}
              >
                {/* Header Row: Badges, Titles, Actions */}
                <div className="flex items-start justify-between gap-2">
                  <div className="flex-1 min-w-0">
                    {/* Badges line */}
                    <div className="flex flex-wrap items-center gap-1.5 mb-1.5">
                      {/* Muscle category */}
                      <span className="text-[11px] text-[#58C995] bg-[#161F23] border border-[#243136] px-2 py-0.5 rounded-lg font-semibold">
                        {item.categoryNameRu || primaryMuscleRu}
                      </span>

                      {/* Subcategory */}
                      {item.subCategory && (
                        <span className="text-[11px] text-[#869194] bg-[#161F23] border border-[#243136] px-2 py-0.5 rounded-lg">
                          {item.subCategory}
                        </span>
                      )}

                      {/* Location Badge */}
                      <span className="text-[11px] text-[#869194] bg-[#161F23] border border-[#243136] px-2 py-0.5 rounded-lg flex items-center gap-1">
                        {item.location === 'home' ? (
                          <>
                            <Home className="w-2.5 h-2.5 text-[#58C995]" />
                            <span>Дом</span>
                          </>
                        ) : item.location === 'gym' ? (
                          <>
                            <Building2 className="w-2.5 h-2.5 text-[#869194]" />
                            <span>Зал</span>
                          </>
                        ) : (
                          <>
                            <Home className="w-2.5 h-2.5 text-[#58C995]" />
                            <span>Дом/Зал</span>
                          </>
                        )}
                      </span>

                      {/* Type badge */}
                      <span className="text-[11px] text-[#869194] bg-[#161F23] border border-[#243136] px-2 py-0.5 rounded-lg">
                        {item.type}
                      </span>

                      {/* Custom badge */}
                      {item.isCustom && (
                        <span className="text-[11px] text-[#E5A83B] bg-[#161F23] border border-[#E5A83B]/30 px-2 py-0.5 rounded-lg font-semibold">
                          Своё
                        </span>
                      )}

                      {/* Safety Guard blocked badge */}
                      {isSafetyBlocked && safetyDecision && (
                        <span
                          title={safetyDecision.vetoReasons.join(' ')}
                          className="text-[11px] text-[#FCA5A5] bg-[#161F23] border border-[#5C2626] px-2 py-0.5 rounded-lg font-semibold flex items-center gap-1"
                        >
                          <ShieldAlert className="w-2.5 h-2.5 text-[#F87171]" />
                          <span>Safety Guard</span>
                        </span>
                      )}
                    </div>

                    {/* Exercise Names: Russian (Main) & English (Sub) */}
                    <h3 className="text-sm font-bold text-[#E8E9E7] leading-snug break-words">
                      {item.name}
                    </h3>
                    {item.nameEn && (
                      <p className="text-[11px] text-[#869194] font-medium tracking-tight">
                        {item.nameEn}
                      </p>
                    )}

                    {/* Compact Equipment & Defaults Line */}
                    <div className="flex items-center gap-3 mt-1.5 text-[11px] text-[#869194]">
                      <span className="flex items-center gap-1 text-[#E8E9E7]/85">
                        <Dumbbell className="w-3 h-3 text-[#58C995]" />
                        <span>{item.equipmentNameRu}</span>
                      </span>
                      <span>·</span>
                      <span className="tabular-nums">
                        {item.defaultSets} × {item.defaultReps} повт
                      </span>
                    </div>
                  </div>

                  {/* Actions column: Star, Edit/Delete if custom, Select button */}
                  <div className="flex flex-col items-end gap-2 shrink-0">
                    <div className="flex items-center gap-1.5">
                      {/* Progress Chart Button */}
                      <button
                        type="button"
                        onClick={(e) => {
                          e.preventDefault();
                          e.stopPropagation();
                          setSelectedProgressExercise(item);
                        }}
                        className="flex items-center gap-1.5 px-2.5 py-1.5 text-[#58C995] bg-[#161F23] hover:bg-[#1C272C] rounded-xl border border-[#243136] hover:border-[#58C995]/50 transition-colors text-xs font-semibold cursor-pointer active:scale-95"
                        title="Посмотреть график прогресса"
                      >
                        <TrendingUp className="w-3.5 h-3.5 text-[#58C995]" />
                        <span>Прогресс</span>
                      </button>

                      {/* Custom Exercise Actions */}
                      {item.isCustom && (
                        <>
                          <button
                            type="button"
                            onClick={(e) => handleOpenEditModal(e, item)}
                            className="p-1.5 text-[#869194] hover:text-[#58C995] rounded-xl hover:bg-[#161F23] transition-colors"
                            title="Редактировать"
                          >
                            <Edit3 className="w-3.5 h-3.5" />
                          </button>
                          <button
                            type="button"
                            onClick={(e) => handleDeleteCustomExercise(e, item)}
                            className="p-1.5 text-[#869194] hover:text-[#E05353] rounded-xl hover:bg-[#161F23] transition-colors"
                            title="Удалить"
                          >
                            <Trash2 className="w-3.5 h-3.5" />
                          </button>
                        </>
                      )}

                      {/* Favorite Button */}
                      <button
                        type="button"
                        onClick={(e) => handleToggleFavorite(e, item.id)}
                        className="p-1.5 text-[#869194] hover:text-[#58C995] rounded-xl hover:bg-[#161F23] transition-colors"
                        title={isFav ? 'Убрать из избранного' : 'Добавить в избранное'}
                      >
                        <Star
                          className={`w-4 h-4 ${
                            isFav ? 'fill-[#58C995] text-[#58C995]' : ''
                          }`}
                        />
                      </button>
                    </div>

                    {/* Direct Select Button in Selection Mode */}
                    {selectionMode && onSelectExercise && (
                      <button
                        type="button"
                        disabled={isSafetyBlocked}
                        aria-disabled={isSafetyBlocked}
                        onClick={(e) => handleSelectExerciseSafely(e, item)}
                        title={
                          isSafetyBlocked && safetyDecision
                            ? safetyDecision.vetoReasons.join(' ')
                            : 'Выбрать упражнение'
                        }
                        className={`px-3 py-1.5 font-bold text-xs rounded-xl transition-colors ${
                          isSafetyBlocked
                            ? 'bg-[#161F23] border border-[#5C2626] text-[#FCA5A5] cursor-not-allowed opacity-75'
                            : 'bg-[#58C995] hover:bg-[#68D7A4] text-[#080D0E] cursor-pointer'
                        }`}
                      >
                        {isSafetyBlocked ? 'Ограничено' : 'Выбрать'}
                      </button>
                    )}
                  </div>
                </div>

                {/* Expanded Details: Technique, Muscles, Alternatives, Difficulty */}
                <AnimatePresence initial={false}>
                  {isExpanded && (
                    <motion.div
                      variants={isMotionReduced ? undefined : expandCollapseVariants}
                      initial={isMotionReduced ? false : 'initial'}
                      animate="animate"
                      exit={isMotionReduced ? undefined : 'exit'}
                    >
                      <div className="mt-3 pt-3 border-t border-[#243136] space-y-3 text-xs">
                    {/* Technique */}
                    <div>
                      <span className="text-[11px] font-semibold text-[#869194] block mb-1">
                        Техника выполнения
                      </span>
                      <p className="text-[#E8E9E7] text-xs leading-relaxed bg-[#11181B] p-3 rounded-2xl border border-[#1E282B]">
                        {item.technique}
                      </p>
                    </div>

                    {/* Muscles Info */}
                    <div className="grid grid-cols-1 sm:grid-cols-2 gap-2">
                      <div className="bg-[#11181B] p-2.5 rounded-2xl border border-[#1E282B]">
                        <span className="text-[11px] font-semibold text-[#869194] block mb-1">
                          Основная мышца
                        </span>
                        <span className="text-xs font-semibold text-[#58C995]">
                          {primaryMuscleRu}
                        </span>
                      </div>

                      <div className="bg-[#11181B] p-2.5 rounded-2xl border border-[#1E282B]">
                        <span className="text-[11px] font-semibold text-[#869194] block mb-1">
                          Вторичные мышцы
                        </span>
                        <span className="text-xs text-[#E8E9E7]">
                          {item.secondaryMuscles && item.secondaryMuscles.length > 0
                            ? item.secondaryMuscles
                                .map((m) => MUSCLE_DEFINITIONS[m as MuscleGroup]?.nameRu || m)
                                .join(', ')
                            : 'Изолированное воздействие'}
                        </span>
                      </div>
                    </div>

                    {/* Alternatives */}
                    {item.alternatives && item.alternatives.length > 0 && (
                      <div>
                        <span className="text-[11px] font-semibold text-[#869194] block mb-1.5">
                          Варианты замены (альтернативы)
                        </span>
                        <div className="flex flex-wrap gap-1.5">
                          {item.alternatives.map((alt) => (
                            <span
                              key={alt}
                              className="px-2.5 py-1 bg-[#11181B] text-[#E8E9E7] rounded-xl text-[11px] border border-[#1E282B]"
                            >
                              {alt}
                            </span>
                          ))}
                        </div>
                      </div>
                    )}

                    {/* Metadata summary (Difficulty, Rest, Unique ID) */}
                    <div className="flex items-center justify-between text-[11px] text-[#869194] pt-2 border-t border-[#243136]">
                      <span>Сложность: <strong className="text-[#E8E9E7]">{item.difficulty}</strong></span>
                      <span>Отдых: <strong className="text-[#E8E9E7] tabular-nums">{item.defaultRestSeconds} сек</strong></span>
                      <span className="text-[10px] text-[#869194]/70">ID: {item.id}</span>
                    </div>

                    {/* Button: Open Progress Chart Panel */}
                    <button
                      type="button"
                      onClick={(e) => {
                        e.preventDefault();
                        e.stopPropagation();
                        setSelectedProgressExercise(item);
                      }}
                      className="w-full py-2.5 bg-[#11181B] hover:bg-[#1C272C] border border-[#243136] hover:border-[#58C995]/50 text-[#58C995] font-bold text-xs rounded-2xl flex items-center justify-center gap-2 transition-colors cursor-pointer"
                    >
                      <TrendingUp className="w-4 h-4 text-[#58C995]" />
                      <span>Открыть график прогресса и историю</span>
                    </button>

                    {/* Safety Guard Notice inside expanded card */}
                    {isSafetyBlocked && safetyDecision && (
                      <div
                        role="alert"
                        className="p-3 rounded-2xl bg-[#2B1414] border border-[#5C2626] text-[11px] text-[#FCA5A5] space-y-1"
                      >
                        <div className="flex items-center gap-1.5 font-bold text-[#F87171]">
                          <ShieldAlert className="w-3.5 h-3.5 shrink-0" />
                          <span>Упражнение недоступно по ограничениям Safety Guard:</span>
                        </div>
                        {safetyDecision.vetoReasons.map((reason, rIdx) => (
                          <div key={rIdx}>• {reason}</div>
                        ))}
                      </div>
                    )}

                    {/* Big Select Button inside expanded view for convenience */}
                    {selectionMode && onSelectExercise && (
                      <button
                        type="button"
                        disabled={isSafetyBlocked}
                        aria-disabled={isSafetyBlocked}
                        onClick={(e) => handleSelectExerciseSafely(e, item)}
                        title={
                          isSafetyBlocked && safetyDecision
                            ? safetyDecision.vetoReasons.join(' ')
                            : 'Использовать это упражнение'
                        }
                        className={`w-full py-2.5 font-bold text-xs rounded-2xl mt-2 transition-colors ${
                          isSafetyBlocked
                            ? 'bg-[#11181B] border border-[#5C2626] text-[#FCA5A5] cursor-not-allowed opacity-75'
                            : 'bg-[#58C995] hover:bg-[#68D7A4] text-[#080D0E] cursor-pointer'
                        }`}
                      >
                        {isSafetyBlocked
                          ? 'Ограничено Safety Guard'
                          : 'Использовать это упражнение'}
                      </button>
                    )}
                      </div>
                    </motion.div>
                  )}
                </AnimatePresence>
              </div>
            );
          })
        )}
      </div>

      {/* Fixed Bottom Footer inside selection modal */}
      {selectionMode && onClose && (
        <div className="shrink-0 pt-2.5 border-t border-[#1E282B]">
          <button
            type="button"
            onClick={onClose}
            className="w-full h-11 rounded-2xl bg-[#161F23] hover:bg-[#1C272C] border border-[#243136] text-[#B6BFC1] hover:text-[#E8E9E7] text-xs sm:text-sm font-semibold transition-colors cursor-pointer active:scale-[0.99]"
          >
            Закрыть
          </button>
        </div>
      )}

      {/* MODAL: Create / Edit Custom Exercise */}
      <AnimatePresence>
        {showCustomModal && (
          <CustomExerciseModal
            initialExercise={editingCustomExercise}
            onClose={() => {
              setShowCustomModal(false);
              setEditingCustomExercise(null);
            }}
            onSave={(exercise) => {
              StorageService.saveCustomExercise(exercise);
              setAllExercises(StorageService.getAllExercises());
              setShowCustomModal(false);
              setEditingCustomExercise(null);
            }}
          />
        )}
      </AnimatePresence>

      {/* MODAL: Confirm Delete Custom Exercise */}
      <ConfirmModal
        isOpen={Boolean(exerciseToDelete)}
        onClose={() => setExerciseToDelete(null)}
        onConfirm={confirmDeleteExercise}
        title="Удалить упражнение?"
        description={
          exerciseToDelete
            ? `Вы уверены, что хотите удалить упражнение «${exerciseToDelete.name}»? Это действие нельзя отменить.`
            : ''
        }
        confirmText="Удалить"
        cancelText="Отмена"
        variant="danger"
      />

      {/* MODAL: Exercise Progress Chart */}
      <AnimatePresence>
        {selectedProgressExercise && (
          <ExerciseProgressModal
            exercise={selectedProgressExercise}
            onClose={() => setSelectedProgressExercise(null)}
          />
        )}
      </AnimatePresence>
    </div>
  );
};

// ==========================================
// SUBCOMPONENT: Custom Exercise Modal Form
// ==========================================
interface CustomExerciseModalProps {
  initialExercise?: FullExerciseItem | null;
  onClose: () => void;
  onSave: (exercise: FullExerciseItem) => void;
}

const CustomExerciseModal: React.FC<CustomExerciseModalProps> = ({
  initialExercise,
  onClose,
  onSave,
}) => {
  const [name, setName] = useState(initialExercise?.name || '');
  const [nameEn, setNameEn] = useState(initialExercise?.nameEn || '');
  const [categoryKey, setCategoryKey] = useState<ExerciseCategoryKey>(
    initialExercise?.categoryKey || 'chest'
  );
  const [subCategory, setSubCategory] = useState(initialExercise?.subCategory || '');
  const [primaryMuscle, setPrimaryMuscle] = useState<MuscleGroup>(
    initialExercise?.primaryMuscle || 'chest'
  );
  const [equipmentNameRu, setEquipmentNameRu] = useState(
    initialExercise?.equipmentNameRu || 'Гантели'
  );
  const [requiredEquipment, setRequiredEquipment] = useState<EquipmentCategory>(
    initialExercise?.requiredEquipment || 'dumbbells_adjustable'
  );
  const [location, setLocation] = useState<ExerciseLocation>(
    initialExercise?.location || 'both'
  );
  const [movementType, setMovementType] = useState<ExerciseMovementType>(
    initialExercise?.type || 'Силовое'
  );
  const [difficulty, setDifficulty] = useState<'Начинающий' | 'Средний' | 'Сложный'>(
    initialExercise?.difficulty || 'Средний'
  );
  const [technique, setTechnique] = useState(initialExercise?.technique || '');
  const [defaultSets, setDefaultSets] = useState(initialExercise?.defaultSets || 3);
  const [defaultReps, setDefaultReps] = useState(initialExercise?.defaultReps || 10);
  const [alternativesText, setAlternativesText] = useState(
    initialExercise?.alternatives?.join(', ') || ''
  );
  const [error, setError] = useState('');

  // When category changes, auto-update primaryMuscle defaults
  const handleCategoryChange = (key: ExerciseCategoryKey) => {
    setCategoryKey(key);
    const cat = EXERCISE_CATEGORIES_CONFIG.find((c) => c.key === key);
    if (cat) {
      setPrimaryMuscle(cat.primaryMuscle);
    }
  };

  const handleEquipmentChange = (optKey: string) => {
    const opt = EQUIPMENT_OPTIONS_CONFIG.find((o) => o.key === optKey);
    if (opt) {
      setEquipmentNameRu(opt.labelRu);
      setRequiredEquipment(opt.category);
    }
  };

  const handleSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    if (!name.trim()) {
      setError('Пожалуйста, введите название упражнения на русском.');
      return;
    }

    const catConfig = EXERCISE_CATEGORIES_CONFIG.find((c) => c.key === categoryKey);
    const catNameRu = catConfig?.nameRu || 'Другое';

    const alts = alternativesText
      .split(',')
      .map((s) => s.trim())
      .filter((s) => s.length > 0);

    const isBodyweight =
      movementType === 'С собственным весом' ||
      requiredEquipment === 'bodyweight' ||
      equipmentNameRu.toLowerCase().includes('собственн') ||
      equipmentNameRu.toLowerCase().includes('без инвентаря');

    const exercise: FullExerciseItem = {
      id: initialExercise?.id || `custom_${Date.now()}_${Math.random().toString(36).substring(2, 7)}`,
      name: name.trim(),
      nameEn: nameEn.trim() || name.trim(),
      categoryKey,
      categoryNameRu: catNameRu,
      subCategory: subCategory.trim() || undefined,
      primaryMuscle,
      secondaryMuscles: [],
      isBodyweight,
      requiredEquipment,
      equipmentNameRu,
      location,
      type: movementType,
      difficulty,
      homeFriendly: location === 'home' || location === 'both',
      defaultSets: Number(defaultSets) || 3,
      defaultReps: Number(defaultReps) || 10,
      defaultWeight: 0,
      defaultRestSeconds: 75,
      technique:
        technique.trim() ||
        'Держите корпус стабилизированным, контролируйте темп движения и амплитуду.',
      alternatives: alts,
      isCustom: true,
    };

    onSave(exercise);
  };

  return (
    <Modal
      isOpen={true}
      onClose={onClose}
      zIndex="z-[130]"
      title={initialExercise ? 'Редактировать упражнение' : 'Новое упражнение'}
      subtitle="Сохраняется в вашей персональной библиотеке"
      maxWidth="max-w-md"
    >
        {/* Form Body */}
        <form onSubmit={handleSubmit} className="space-y-3.5">
          {error && (
            <div className="p-2.5 bg-[#161F23] border border-[#5C2626] rounded-2xl text-[#FCA5A5] text-xs">
              {error}
            </div>
          )}

          {/* Names */}
          <div className="space-y-2.5">
            <div>
              <label className="text-xs font-semibold text-[#E8E9E7] block mb-1">
                Название на русском *
              </label>
              <input
                type="text"
                placeholder="Например: Жим гантелей сидя"
                value={name}
                onChange={(e) => {
                  setName(e.target.value);
                  setError('');
                }}
                className="w-full bg-[#161F23] border border-[#243136] rounded-xl px-3 py-2 text-xs text-[#E8E9E7] placeholder-[#869194]/60 focus:outline-none focus:border-[#58C995]"
              />
            </div>

            <div>
              <label className="text-xs font-semibold text-[#869194] block mb-1">
                Название на английском (опционально)
              </label>
              <input
                type="text"
                placeholder="Например: Seated Dumbbell Press"
                value={nameEn}
                onChange={(e) => setNameEn(e.target.value)}
                className="w-full bg-[#161F23] border border-[#243136] rounded-xl px-3 py-2 text-xs text-[#E8E9E7] placeholder-[#869194]/60 focus:outline-none focus:border-[#58C995]"
              />
            </div>
          </div>

          {/* Muscle Category & Subcategory */}
          <div className="grid grid-cols-2 gap-2.5">
            <div>
              <label className="text-xs font-semibold text-[#E8E9E7] block mb-1">
                Мышечная группа
              </label>
              <select
                value={categoryKey}
                onChange={(e) => handleCategoryChange(e.target.value as ExerciseCategoryKey)}
                className="w-full bg-[#161F23] border border-[#243136] rounded-xl px-2.5 py-2 text-xs text-[#E8E9E7] focus:outline-none focus:border-[#58C995]"
              >
                {EXERCISE_CATEGORIES_CONFIG.map((c) => (
                  <option key={c.key} value={c.key}>
                    {c.nameRu}
                  </option>
                ))}
              </select>
            </div>

            <div>
              <label className="text-xs font-semibold text-[#E8E9E7] block mb-1">
                Подкатегория / Фокус
              </label>
              <input
                type="text"
                placeholder="Верх, пик, ширина..."
                value={subCategory}
                onChange={(e) => setSubCategory(e.target.value)}
                className="w-full bg-[#161F23] border border-[#243136] rounded-xl px-3 py-2 text-xs text-[#E8E9E7] placeholder-[#869194]/60 focus:outline-none focus:border-[#58C995]"
              />
            </div>
          </div>

          {/* Equipment & Location */}
          <div className="grid grid-cols-2 gap-2.5">
            <div>
              <label className="text-xs font-semibold text-[#E8E9E7] block mb-1">
                Оборудование
              </label>
              <select
                value={
                  EQUIPMENT_OPTIONS_CONFIG.find((o) => o.labelRu === equipmentNameRu)?.key ||
                  'dumbbells'
                }
                onChange={(e) => handleEquipmentChange(e.target.value)}
                className="w-full bg-[#161F23] border border-[#243136] rounded-xl px-2.5 py-2 text-xs text-[#E8E9E7] focus:outline-none focus:border-[#58C995]"
              >
                {EQUIPMENT_OPTIONS_CONFIG.filter((o) => o.key !== 'all').map((o) => (
                  <option key={o.key} value={o.key}>
                    {o.labelRu}
                  </option>
                ))}
              </select>
            </div>

            <div>
              <label className="text-xs font-semibold text-[#E8E9E7] block mb-1">
                Место выполнения
              </label>
              <select
                value={location}
                onChange={(e) => setLocation(e.target.value as ExerciseLocation)}
                className="w-full bg-[#161F23] border border-[#243136] rounded-xl px-2.5 py-2 text-xs text-[#E8E9E7] focus:outline-none focus:border-[#58C995]"
              >
                <option value="both">Дом и Зал</option>
                <option value="home">Только дома</option>
                <option value="gym">Только в зале</option>
              </select>
            </div>
          </div>

          {/* Movement Type & Difficulty */}
          <div className="grid grid-cols-2 gap-2.5">
            <div>
              <label className="text-xs font-semibold text-[#E8E9E7] block mb-1">
                Тип упражнения
              </label>
              <select
                value={movementType}
                onChange={(e) => setMovementType(e.target.value as ExerciseMovementType)}
                className="w-full bg-[#161F23] border border-[#243136] rounded-xl px-2.5 py-2 text-xs text-[#E8E9E7] focus:outline-none focus:border-[#58C995]"
              >
                <option value="Силовое">Силовое</option>
                <option value="Базовое (многосуставное)">Базовое</option>
                <option value="Изоляционное">Изоляционное</option>
                <option value="С собственным весом">С собственным весом</option>
                <option value="Функциональное">Функциональное</option>
              </select>
            </div>

            <div>
              <label className="text-xs font-semibold text-[#E8E9E7] block mb-1">
                Сложность
              </label>
              <select
                value={difficulty}
                onChange={(e) =>
                  setDifficulty(e.target.value as 'Начинающий' | 'Средний' | 'Сложный')
                }
                className="w-full bg-[#161F23] border border-[#243136] rounded-xl px-2.5 py-2 text-xs text-[#E8E9E7] focus:outline-none focus:border-[#58C995]"
              >
                <option value="Начинающий">Начинающий</option>
                <option value="Средний">Средний</option>
                <option value="Сложный">Сложный</option>
              </select>
            </div>
          </div>

          {/* Default sets & reps */}
          <div className="grid grid-cols-2 gap-2.5">
            <div>
              <label className="text-xs font-semibold text-[#E8E9E7] block mb-1">
                Подходы по умолч.
              </label>
              <input
                type="number"
                min="1"
                max="10"
                value={defaultSets}
                onChange={(e) => setDefaultSets(Number(e.target.value))}
                className="w-full bg-[#161F23] border border-[#243136] rounded-xl px-3 py-2 text-xs text-[#E8E9E7] tabular-nums focus:outline-none focus:border-[#58C995]"
              />
            </div>

            <div>
              <label className="text-xs font-semibold text-[#E8E9E7] block mb-1">
                Повторы по умолч.
              </label>
              <input
                type="number"
                min="1"
                max="100"
                value={defaultReps}
                onChange={(e) => setDefaultReps(Number(e.target.value))}
                className="w-full bg-[#161F23] border border-[#243136] rounded-xl px-3 py-2 text-xs text-[#E8E9E7] tabular-nums focus:outline-none focus:border-[#58C995]"
              />
            </div>
          </div>

          {/* Technique Description */}
          <div>
            <label className="text-xs font-semibold text-[#E8E9E7] block mb-1">
              Техника выполнения
            </label>
            <textarea
              rows={3}
              placeholder="Опишите ключевые акценты техники, дыхание и положение тела..."
              value={technique}
              onChange={(e) => setTechnique(e.target.value)}
              className="w-full bg-[#161F23] border border-[#243136] rounded-xl p-2.5 text-xs text-[#E8E9E7] placeholder-[#869194]/60 focus:outline-none focus:border-[#58C995] resize-none"
            />
          </div>

          {/* Alternatives */}
          <div>
            <label className="text-xs font-semibold text-[#869194] block mb-1">
              Альтернативы (через запятую)
            </label>
            <input
              type="text"
              placeholder="Например: Жим гантелей стоя, Армейский жим"
              value={alternativesText}
              onChange={(e) => setAlternativesText(e.target.value)}
              className="w-full bg-[#161F23] border border-[#243136] rounded-xl px-3 py-2 text-xs text-[#E8E9E7] placeholder-[#869194]/60 focus:outline-none focus:border-[#58C995]"
            />
          </div>

          {/* Action buttons */}
          <div className="grid grid-cols-2 gap-2.5 pt-3 border-t border-[#1E282B]">
            <button
              type="button"
              onClick={onClose}
              className="w-full h-11 bg-[#161F23] hover:bg-[#1C272C] border border-[#243136] text-[#B6BFC1] hover:text-[#E8E9E7] text-xs font-semibold rounded-2xl cursor-pointer transition-colors"
            >
              Отмена
            </button>
            <button
              type="submit"
              className="w-full h-11 bg-[#58C995] hover:bg-[#68D7A4] text-[#080D0E] text-xs font-bold rounded-2xl cursor-pointer transition-colors"
            >
              Сохранить
            </button>
          </div>
        </form>
    </Modal>
  );
};
