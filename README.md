# TaskPlanner — информационная система планирования задач

> **Студенты-разработчики:** _[укажите ФИО, группу]_  
> **Дисциплина/проект:** _[укажите при необходимости]_  
> **Дата:** _[укажите]_

Комплексная информационная система **TaskPlanner** предназначена для автоматизации управления задачами, проектами и рабочими процессами. Система состоит из трёх компонентов, интегрированных по REST API:

- **Web (Django)** — серверное ядро, центральная БД, веб-интерфейс и REST API (`web_django/`);
- **Mobile (Android)** — пользовательский клиент с локальным кэшем и синхронизацией (`mobile_android/`);
- **Desktop (C# / WPF)** — приложение для администрирования, контроля и аналитики (`desktop_csharp/`).

> Примечание: фактическая реализация в репозитории ориентирована на предметную область «планировщик задач» (задачи, проекты, категории, теги, комментарии, история изменений, аналитика). Разделы ниже описывают реализованный функционал.

## Архитектура взаимодействия (REST API)

```mermaid
flowchart LR
    subgraph Clients [Клиенты]
        M["Mobile (Android)\nKotlin, XML/ViewBinding\nRoom (SQLite cache)\nRetrofit/OkHttp/Moshi"]
        D["Desktop (C# / WPF)\n.NET 8, MVVM\nHttpClient + System.Text.Json\nLiveCharts, EPPlus"]
    end

    subgraph Server [Серверная часть]
        W["Web (Django 4.2)\nDjango Templates + Bootstrap\nDjango REST Framework\nSimpleJWT (JWT)"]
        DB[("Центральная БД\nSQLite / PostgreSQL\nDjango ORM + миграции")]
    end

    M <-->|"HTTPS/HTTP REST API\nJSON, JWT Bearer"| W
    D <-->|"HTTPS/HTTP REST API\nJSON, JWT Bearer"| W
    W <--> DB
    M <-.->|"Локальный offline-кэш\nRoom/SQLite"| M
```

## Структура репозитория

```text
.
├── web_django/          # Django: веб-сайт, REST API, модели и миграции БД
├── mobile_android/      # Android-клиент (Android Studio / Gradle)
├── desktop_csharp/      # Десктоп-клиент/админка (Visual Studio / .NET 8, WPF)
├── doc/                 # Сквозная документация проекта
│   ├── 01-functional-requirements.md
│   ├── 02-user-guide.md
│   └── 03-sysadmin-guide.md
├── .gitignore           # Комбинированные исключения (Python, Gradle, .NET)
└── README.md
```

Дополнительно: в `web_django/doc/openapi.yaml` находится OpenAPI 3.0.3-спецификация REST API.

## Быстрый запуск компонентов

Подробные инструкции по развёртыванию и эксплуатации — в [`doc/03-sysadmin-guide.md`](doc/03-sysadmin-guide.md).

### 1) Web / Backend (Django)

```bash
cd web_django
python -m venv venv
# Windows: venv\Scripts\activate
# Linux/macOS: source venv/bin/activate
pip install -r requirements.txt

# Настроить .env (см. .env.example), затем:
python manage.py migrate
python manage.py createsuperuser
python manage.py runserver
```

По умолчанию: `http://127.0.0.1:8000/` (веб-интерфейс), `http://127.0.0.1:8000/admin/` (админка), `http://127.0.0.1:8000/api/docs/` (Swagger UI), `http://127.0.0.1:8000/api/schema/`.

### 2) Desktop (C# / WPF)

- **Требования:** Windows, .NET 8 SDK/Runtime, доступный backend (адрес задаётся в `appsettings.json`).
- **Сборка:** открыть `desktop_csharp/TaskPlanner.Desktop.sln` в Visual Studio 2022+ и собрать/запустить проект `TaskPlanner.Desktop`, либо из CLI:

```bash
cd desktop_csharp
dotnet build TaskPlanner.Desktop.sln
dotnet run --project TaskPlanner.Desktop/TaskPlanner.Desktop.csproj
```

- **Конфигурация API:** `desktop_csharp/TaskPlanner.Desktop/appsettings.json` → `ApiSettings.BaseUrl` (по умолчанию `http://127.0.0.1:8000/`).
- **Исполняемый файл (Debug):** `desktop_csharp/TaskPlanner.Desktop/bin/Debug/net8.0-windows/TaskPlanner.Desktop.exe` (после сборки).

### 3) Mobile (Android)

- **Требования:** Android Studio (или JDK 17 + Android SDK API 34), устройство/эмулятор Android 7.0+ (minSdk 24).
- **Открыть проект:** папка `mobile_android/` в Android Studio, выполнить Gradle Sync.
- **Сборка APK (debug):**

```bash
cd mobile_android
# Windows:
gradlew.bat :app:assembleDebug
# Linux/macOS:
./gradlew :app:assembleDebug
```

- **Установка на устройство:** `gradlew.bat :app:installDebug` (при подключённом устройстве/эмуляторе).
- **Важно (адрес API):** базовый URL backend задан в `mobile_android/app/src/main/java/com/taskplanner/mobile/data/remote/NetworkModule.kt` (`BASE_URL`). Для работы с локальным сервером укажите доступный с устройства адрес (например, IP хоста в сети для реального устройства; для эмулятора — адрес хоста, доступный из эмулятора) и пересоберите приложение. В манифесте разрешён cleartext-трафик для разработки.

## Галерея скриншотов

> Добавьте скриншоты в папку `doc/screenshots/` и обновите ссылки ниже.

### Веб-портал (адаптивный интерфейс)
| Главная / дашборд | Список/детали задач | Мобильная ширина (адаптив) |
|---|---|---|
| ![Web Dashboard](doc/screenshots/web-dashboard.png) | ![Web Tasks](doc/screenshots/web-tasks.png) | ![Web Responsive](doc/screenshots/web-responsive.png) |

### Мобильное приложение (светлая и тёмная темы)
| Экран (светлая) | Экран (тёмная) | Список/детали задач |
|---|---|---|
| ![Mobile Light](doc/screenshots/mobile-light.png) | ![Mobile Dark](doc/screenshots/mobile-dark.png) | ![Mobile Tasks](doc/screenshots/mobile-tasks.png) |

### Десктопное приложение (таблицы и аналитика)
| Задачи (DataGrid) | Отчёты / аналитика | Категории/проекты/история |
|---|---|---|
| ![Desktop Tasks](doc/screenshots/desktop-tasks.png) | ![Desktop Reports](doc/screenshots/desktop-reports.png) | ![Desktop Admin](doc/screenshots/desktop-admin.png) |

## Документация

- [Раздел 1. Функциональные требования](doc/01-functional-requirements.md)
- [Раздел 2. Руководство пользователя](doc/02-user-guide.md)
- [Раздел 3. Руководство системного администратора](doc/03-sysadmin-guide.md)
- [OpenAPI-спецификация (Django API)](web_django/doc/openapi.yaml)

## Лицензии и сторонние компоненты

Используемые библиотеки и фреймворки указаны в файлах зависимостей: `web_django/requirements.txt`, `desktop_csharp/TaskPlanner.Desktop/TaskPlanner.Desktop.csproj`, `mobile_android/app/build.gradle.kts`. Условия их лицензирования определяются соответствующими правообладателями.
