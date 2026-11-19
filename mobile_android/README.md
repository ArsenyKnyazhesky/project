# TaskPlanner Mobile (Android)

Мобильный клиент информационной системы **TaskPlanner** для Android. Приложение предназначено для работы с задачами и проектами через REST API сервера TaskPlanner, с локальным кэшированием данных и поддержкой синхронизации.

## Назначение и возможности

- **Аутентификация:** вход/регистрация через API, хранение токенов, автоматическая проверка сессии, выход из аккаунта.
- **Задачи:** просмотр списка задач по выбранному проекту, поиск и фильтрация по статусу, создание/редактирование/просмотр деталей, смена статуса, удаление, работа с комментариями (в деталях задачи), выбор параметров (срок, приоритет, статус, категория/исполнитель/теги — в редакторе).
- **Проекты:** список проектов (активные/все), создание/редактирование, архивирование, обновление данных.
- **Поиск:** поиск задач (в рамках проекта/глобально — по режиму интерфейса), быстрые действия из результатов.
- **Сводка:** агрегированные показатели по задачам (todo/in progress/done/archived, просроченные, на неделю) и отображение аналитики с сервера.
- **Профиль:** просмотр данных текущего пользователя, выход.
- **Offline-first / синхронизация:** локальная БД Room (SQLite), очередь/флаги изменений, попытка отправки при наличии сети, периодическая фоновая синхронизация (WorkManager), обновление access-токена при 401.

## Технологический стек

- **Язык:** Kotlin (JVM target 17)
- **Минимальная версия Android:** minSdk 24 (Android 7.0), target/compileSdk 34
- **UI:** XML-разметка, ViewBinding/DataBinding, Material Components, Navigation Component, RecyclerView
- **Архитектура:** MVVM-подход (ViewModel + Repository), DI — Koin, асинхронность — Coroutines/Flow
- **Локальные данные:** Room (`taskplanner.db`), DataStore Preferences (токены/сессия)
- **Сеть:** Retrofit + OkHttp + Moshi (JSON), перехватчик авторизации/обновления токена
- **Фоновые задачи:** WorkManager (периодическая синхронизация)

Ключевые зависимости и версии — в `app/build.gradle.kts` и `gradle/libs.versions.toml`.

## Структура проекта (основное)

```text
mobile_android/
├── app/
│   ├── build.gradle.kts
│   └── src/main/
│       ├── AndroidManifest.xml
│       ├── java/com/taskplanner/mobile/
│       │   ├── TaskPlannerApplication.kt      # Инициализация DI, планировщик синхронизации
│       │   ├── di/AppModule.kt                # Koin-модули
│       │   ├── data/
│       │   │   ├── local/                     # Room: entities, DAO, AppDatabase
│       │   │   ├── remote/                    # Retrofit API, AuthInterceptor, TokenStorage
│       │   │   ├── repository/                # Репозитории (tasks/projects/categories/user)
│       │   │   └── sync/SyncWorker.kt         # Фоновая синхронизация
│       │   └── ui/
│       │       ├── MainActivity.kt            # Контейнер навигации, BottomNavigation
│       │       ├── auth/                      # LoginActivity/LoginViewModel
│       │       ├── tasks/                     # Лента, детали, редактор, адаптеры
│       │       ├── projects/                  # Список/редактор проектов
│       │       ├── search/                    # Поиск задач
│       │       ├── summary/                   # Сводка/аналитика
│       │       └── profile/                   # Профиль пользователя
│       └── res/                               # layouts, navigation, menu, strings, themes
├── gradle/
├── gradlew / gradlew.bat
└── settings.gradle.kts
```

## Требования для сборки и запуска

- JDK 17
- Android SDK (API 34 platform/build tools)
- Android Studio (рекомендуется) или Gradle CLI
- Устройство/эмулятор Android 7.0+ с доступом к серверу TaskPlanner

## Настройка подключения к серверу

Базовый URL API задаётся в коде:
- `app/src/main/java/com/taskplanner/mobile/data/remote/NetworkModule.kt`
- Константа `BASE_URL` (пример: `http://192.168.36.163:8000/`)

Перед сборкой укажите адрес, доступный с вашего устройства/эмулятора (IP хоста в локальной сети, домен или адрес эмулятора). После изменения пересоберите приложение.

> В манифесте включён `android:usesCleartextTraffic="true"` для разработки по HTTP. Для production-среды рекомендуется HTTPS и обновление сетевой конфигурации безопасности.

## Сборка и запуск

### Android Studio
1. Откройте папку `mobile_android/` как проект.
2. Дождитесь Gradle Sync.
3. Выберите устройство/эмулятор и запустите конфигурацию `app`.

### Gradle (CLI)
```bash
# Windows
gradlew.bat :app:assembleDebug
gradlew.bat :app:installDebug

# Linux/macOS
./gradlew :app:assembleDebug
./gradlew :app:installDebug
```

- Debug APK: `app/build/outputs/apk/debug/`
- Unit-тесты: `gradlew.bat :app:testDebugUnitTest`
- Инструментальные тесты (требуют устройство/эмулятор): `gradlew.bat :app:connectedDebugAndroidTest`

## Разрешения и хранение данных

- Разрешения: `INTERNET`, `ACCESS_NETWORK_STATE` (и служебные разрешения для фоновой/foreground-синхронизации при необходимости).
- Локальная БД: `taskplanner.db` (Room).
- Сессия/токены: DataStore (`token_prefs`) в песочнице приложения.

## Примечания

- Точка входа: `MainActivity` (launcher). При отсутствии валидной сессии пользователь перенаправляется на экран авторизации.
- Набор экранов и доступных действий соответствует текущей реализации навигационного графа и API-клиента.
