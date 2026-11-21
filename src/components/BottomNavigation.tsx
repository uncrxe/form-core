import React from 'react';
import { CalendarDays, Dumbbell, User, Activity } from 'lucide-react';

export type TabType = 'overview' | 'workouts' | 'anatomy' | 'profile';

interface BottomNavigationProps {
  activeTab: TabType;
  onChangeTab: (tab: TabType) => void;
}

export const BottomNavigation: React.FC<BottomNavigationProps> = ({
  activeTab,
  onChangeTab,
}) => {
  const tabs: { id: TabType; label: string; icon: typeof CalendarDays }[] = [
    { id: 'overview', label: 'Обзор', icon: CalendarDays },
    { id: 'workouts', label: 'Тренировки', icon: Dumbbell },
    { id: 'anatomy', label: 'Анатомия', icon: Activity },
    { id: 'profile', label: 'Профиль', icon: User },
  ];

  return (
    <nav
      aria-label="Основная навигация"
      className="fixed bottom-3 left-3 right-3 z-40 max-w-md mx-auto pointer-events-auto"
      style={{ bottom: 'max(env(safe-area-inset-bottom, 0px), 12px)' }}
    >
      <div className="bg-[#11181B]/95 backdrop-blur-xl border border-[#1E282B] rounded-full p-1 shadow-[0_12px_32px_rgba(0,0,0,0.65)] grid grid-cols-4 items-center gap-1">
        {tabs.map((tab) => {
          const isActive = activeTab === tab.id;
          const Icon = tab.icon;

          return (
            <button
              key={tab.id}
              type="button"
              onClick={() => onChangeTab(tab.id)}
              className={`min-h-[44px] min-w-0 flex flex-col sm:flex-row items-center justify-center gap-0.5 sm:gap-1.5 px-1.5 sm:px-2.5 py-1.5 rounded-full transition-colors cursor-pointer select-none ${
                isActive
                  ? 'bg-[#162225] border border-[#58C995]/30 text-[#58C995]'
                  : 'text-[#869194] hover:text-[#E8E9E7] border border-transparent'
              }`}
              aria-label={tab.label}
              aria-current={isActive ? 'page' : undefined}
            >
              <Icon
                className={`w-4 h-4 shrink-0 ${
                  isActive ? 'stroke-[2.2]' : 'stroke-[1.8]'
                }`}
              />
              <span
                className={`text-[10px] sm:text-xs truncate max-w-full ${
                  isActive ? 'font-bold text-[#58C995]' : 'font-medium'
                }`}
              >
                {tab.label}
              </span>
            </button>
          );
        })}
      </div>
    </nav>
  );
};
