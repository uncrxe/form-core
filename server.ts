import express from 'express';
import fs from 'fs';
import path from 'path';

const app = express();
const PORT = 3000;
const RELEASE_APK_PATH = path.resolve(process.cwd(), 'app/build/outputs/apk/release/app-release.apk');

app.use(express.json());

app.get('/download/form-core-release.apk', (_req, res) => {
  if (!fs.existsSync(RELEASE_APK_PATH)) {
    res.status(404).send('Release APK not found. Run ./gradlew :app:assembleRelease first.');
    return;
  }
  res.download(RELEASE_APK_PATH, 'form-core-release.apk');
});

// Serve static landing page for FORM Core Android
app.get('/', (req, res) => {
  res.send(`
<!DOCTYPE html>
<html lang="ru" class="dark">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>FORM Core — Нативное фитнес-приложение на Kotlin & Jetpack Compose</title>
    <script src="https://cdn.tailwindcss.com"></script>
    <link href="https://fonts.googleapis.com/css2?family=Inter:wght@400;500;600;700;800;900&display=swap" rel="stylesheet">
    <script>
        tailwind.config = {
            darkMode: 'class',
            theme: {
                extend: {
                    colors: {
                        canvas: '#070D0E',
                        card: '#0D1517',
                        elevated: '#141F22',
                        mint: {
                            DEFAULT: '#58C995',
                            dark: '#34D399',
                            light: '#00FFA3'
                        }
                    },
                    fontFamily: {
                        sans: ['Inter', 'sans-serif']
                    }
                }
            }
        }
    </script>
</head>
<body class="bg-canvas text-gray-100 font-sans min-h-screen selection:bg-mint/30 selection:text-mint">
    <div class="max-w-6xl mx-auto px-4 py-12">
        <!-- Header -->
        <header class="flex items-center justify-between border-b border-gray-800/60 pb-6 mb-12">
            <div class="flex items-center space-x-3">
                <div class="w-10 h-10 rounded-xl bg-gradient-to-br from-mint to-mint-dark flex items-center justify-center font-black text-canvas text-xl shadow-lg shadow-mint/20">
                    F
                </div>
                <div>
                    <h1 class="text-xl font-black tracking-tight text-white">FORM Core</h1>
                    <p class="text-xs text-mint font-semibold uppercase tracking-wider">Native Android Architecture</p>
                </div>
            </div>
            <div class="flex items-center space-x-3">
                <span class="inline-flex items-center px-3 py-1 rounded-full text-xs font-medium bg-mint/10 text-mint border border-mint/20">
                    Kotlin 2.1 & Jetpack Compose
                </span>
                <a href="https://github.com" target="_blank" class="hidden sm:inline-flex items-center px-4 py-2 rounded-xl bg-elevated hover:bg-card text-gray-200 text-xs font-bold border border-gray-800 transition">
                    GitHub Repository
                </a>
            </div>
        </header>

        <!-- Hero Section -->
        <main class="grid grid-cols-1 lg:grid-cols-12 gap-12 items-center mb-16">
            <div class="lg:col-span-7 space-y-6">
                <div class="inline-flex items-center space-x-2 px-3 py-1.5 rounded-lg bg-mint/10 border border-mint/20 text-mint text-xs font-bold">
                    <svg class="w-4 h-4" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M5 13l4 4L19 7"></path></svg>
                    <span>100% Нативный Android-проект</span>
                </div>
                <h2 class="text-4xl sm:text-5xl font-black tracking-tight text-white leading-tight">
                    Персональный трекинг и <span class="text-transparent bg-clip-text bg-gradient-to-r from-mint to-mint-light">анатомический анализ</span>
                </h2>
                <p class="text-gray-400 text-base leading-relaxed">
                    Репозиторий FORM Core полностью переведен на нативную архитектуру Android. Приложение разработано с использованием Clean Architecture (Multi-module), MVVM, Jetpack Compose, Hilt, Room и Kotlin Flow.
                </p>
                <div class="flex flex-wrap gap-4 pt-2">
                    <a href="/download/form-core-release.apk" class="inline-flex items-center space-x-2 px-5 py-3 rounded-xl bg-mint text-canvas font-bold text-sm hover:bg-mint-dark transition shadow-lg shadow-mint/20">
                        <svg class="w-4 h-4" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M4 16v1a3 3 0 003 3h10a3 3 0 003-3v-1m-4-4l-4 4m0 0l-4-4m4 4V4"></path></svg>
                        <span>Скачать Release APK</span>
                    </a>
                    <div class="px-5 py-3 rounded-xl bg-card border border-gray-800/80 shadow-sm">
                        <div class="text-xs text-gray-400 font-medium">Архитектура</div>
                        <div class="text-sm font-bold text-white mt-0.5">Multi-Module UDF</div>
                    </div>
                    <div class="px-5 py-3 rounded-xl bg-card border border-gray-800/80 shadow-sm">
                        <div class="text-xs text-gray-400 font-medium">Хранилище</div>
                        <div class="text-sm font-bold text-white mt-0.5">Room & DataStore</div>
                    </div>
                    <div class="px-5 py-3 rounded-xl bg-card border border-gray-800/80 shadow-sm">
                        <div class="text-xs text-gray-400 font-medium">CI / CD</div>
                        <div class="text-sm font-bold text-white mt-0.5">GitHub Actions</div>
                    </div>
                </div>
            </div>

            <!-- Terminal / Code Card -->
            <div class="lg:col-span-5">
                <div class="rounded-2xl bg-card border border-gray-800/90 shadow-2xl overflow-hidden">
                    <div class="flex items-center justify-between px-4 py-3 bg-elevated/80 border-b border-gray-800">
                        <div class="flex space-x-2">
                            <div class="w-3 h-3 rounded-full bg-red-500/80"></div>
                            <div class="w-3 h-3 rounded-full bg-yellow-500/80"></div>
                            <div class="w-3 h-3 rounded-full bg-mint/80"></div>
                        </div>
                        <span class="text-xs font-mono text-gray-400">gradlew build</span>
                    </div>
                    <div class="p-5 font-mono text-xs text-gray-300 space-y-2 overflow-x-auto">
                        <p class="text-mint">$ ./gradlew test --no-daemon</p>
                        <p class="text-gray-400">> Task :core:domain:test</p>
                        <p class="text-gray-400">> Task :feature:programs:test</p>
                        <p class="text-mint font-semibold">BUILD SUCCESSFUL</p>
                        <p class="text-mint mt-4">$ ./gradlew :app:assembleRelease --no-daemon</p>
                        <p class="text-gray-400">> Task :app:compileReleaseKotlin</p>
                        <p class="text-gray-400">> Task :app:minifyReleaseWithR8</p>
                        <p class="text-mint font-bold">APK: app/build/outputs/apk/release/app-release.apk</p>
                    </div>
                </div>
            </div>
        </main>

        <!-- Modules Grid -->
        <section class="mb-16">
            <h3 class="text-lg font-bold text-white mb-6 flex items-center space-x-2">
                <span class="w-2 h-2 rounded-full bg-mint"></span>
                <span>Модульная структура проекта</span>
            </h3>
            <div class="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-4">
                <div class="p-5 rounded-2xl bg-card border border-gray-800/80 hover:border-mint/30 transition group">
                    <div class="text-mint font-bold text-sm mb-1">:app</div>
                    <div class="text-white font-semibold text-base mb-2">Главный модуль</div>
                    <p class="text-xs text-gray-400 leading-relaxed">Точка входа (FormApplication, MainActivity), навигация (FormAppRoot), WorkManager фоновые задачи и уведомления.</p>
                </div>
                <div class="p-5 rounded-2xl bg-card border border-gray-800/80 hover:border-mint/30 transition group">
                    <div class="text-mint font-bold text-sm mb-1">:feature:workouts</div>
                    <div class="text-white font-semibold text-base mb-2">Тренировки и плеер</div>
                    <p class="text-xs text-gray-400 leading-relaxed">Конструктор программ, активный плеер тренировки, каталог упражнений и звуковой таймер отдыха.</p>
                </div>
                <div class="p-5 rounded-2xl bg-card border border-gray-800/80 hover:border-mint/30 transition group">
                    <div class="text-mint font-bold text-sm mb-1">:feature:anatomy</div>
                    <div class="text-white font-semibold text-base mb-2">Анатомический атлас</div>
                    <p class="text-xs text-gray-400 leading-relaxed">Интерактивная карта нагрузок мышц в реальном времени, карточки мышц и периоды аналитики.</p>
                </div>
                <div class="p-5 rounded-2xl bg-card border border-gray-800/80 hover:border-mint/30 transition group">
                    <div class="text-mint font-bold text-sm mb-1">:feature:programs</div>
                    <div class="text-white font-semibold text-base mb-2">Периодизация</div>
                    <p class="text-xs text-gray-400 leading-relaxed">Волнообразная недельная периодизация, прогрессия весов и генератор индивидуальных программ.</p>
                </div>
                <div class="p-5 rounded-2xl bg-card border border-gray-800/80 hover:border-mint/30 transition group">
                    <div class="text-mint font-bold text-sm mb-1">:feature:statistics</div>
                    <div class="text-white font-semibold text-base mb-2">Статистика и PR</div>
                    <p class="text-xs text-gray-400 leading-relaxed">Графики прогресса силовых показателей, тоннаж, история тренировок и личные рекорды.</p>
                </div>
                <div class="p-5 rounded-2xl bg-card border border-gray-800/80 hover:border-mint/30 transition group">
                    <div class="text-mint font-bold text-sm mb-1">:feature:profile</div>
                    <div class="text-white font-semibold text-base mb-2">Профиль и инвентарь</div>
                    <p class="text-xs text-gray-400 leading-relaxed">Антропометрия, замеры тела, чек-ины самочувствия, настройки оборудования и темы интерфейса.</p>
                </div>
            </div>
        </section>

        <!-- Footer -->
        <footer class="border-t border-gray-800/60 pt-8 text-center text-xs text-gray-500">
            FORM Core Native Android Architecture &bull; Kotlin & Jetpack Compose &bull; Clean Architecture
        </footer>
    </div>
</body>
</html>
  `);
});

app.listen(Number(PORT), '0.0.0.0', () => {
  console.log(`FORM Core server running on port ${PORT}`);
});
