# TaskPlanner Desktop (C# / WPF)

Десктоп-клиент информационной системы **TaskPlanner** для Windows. Приложение подключается к серверу TaskPlanner по REST API и предоставляет интерфейс для управления задачами, категориями, проектами, просмотра истории изменений и формирования аналитических отчётов.

## Назначение и возможности

- Авторизация и регистрация пользователей, работа с JWT (access/refresh), хранение токенов в `%APPDATA%\TaskPlanner\tokens.json` (шифрование DPAPI, текущий пользователь).
- Многовкладочный интерфейс (TabControl):
  - **Задачи** — список/поиск/фильтрация (статус, приоритет, срок, просроченные, сортировка), сводные показатели, создание/редактирование/удаление, смена статуса, экспорт в Excel.
  - **Категории** — просмотр, создание, редактирование (в т.ч. inline), удаление, поиск.
  - **Проекты** — просмотр, создание, редактирование, архивирование/восстановление, фильтр архивных, удаление.
  - **История** — просмотр журнала изменений (read-only) с фильтрами по действию/датам/задаче/пользователю/поиску.
  - **Отчёты** — аналитика, графики (LiveCharts), таблица по проектам, выбор периода, экспорт отчёта в Excel.
- Асинхронное взаимодействие с API (`HttpClient`, `async/await`), автоматическое обновление токена при 401 (при включённой настройке).

## Технологический стек

- **Платформа:** .NET 8 (`net8.0-windows`), WPF
- **Язык:** C# (nullable/implicit usings включены)
- **Архитектура:** MVVM (`CommunityToolkit.Mvvm`), DI/Hosting (`Microsoft.Extensions.*`)
- **Сеть/данные:** `HttpClient`, `System.Text.Json`
- **Отчёты/визуализация:** `EPPlus` (Excel), `LiveChartsCore.SkiaSharpView.WPF`
- **Логирование:** Serilog (файл/консоль/debug)
- **Безопасность:** `System.Security.Cryptography.ProtectedData` (DPAPI)

Подробный список зависимостей — в `TaskPlanner.Desktop/TaskPlanner.Desktop.csproj`.

## Структура проекта

```text
desktop_csharp/
├── TaskPlanner.Desktop.sln
└── TaskPlanner.Desktop/
    ├── App.xaml(.cs)            # Точка входа, DI, конфигурация, Serilog
    ├── appsettings.json         # Настройки API/аутентификации/логов/экспорта
    ├── Models/                  # DTO/API-модели, перечисления, модели представления
    ├── Services/                # ApiClient, AuthService, ReportService, HistoryLogger
    ├── ViewModels/              # Main/Login/Tasks/Categories/Projects/History/Reports
    ├── Views/                   # XAML-окна/представления, стили, конвертеры, диалоги
    └── TaskPlanner.Desktop.csproj
```

## Требования

- Windows 10/11
- .NET 8 SDK (для сборки) и/или .NET 8 Desktop Runtime (для запуска)
- Запущенный и доступный backend TaskPlanner (Django REST API)

## Конфигурация

Файл: `TaskPlanner.Desktop/appsettings.json` (копируется в output при сборке).

Основные параметры:
- `ApiSettings:BaseUrl` — базовый URL API (по умолчанию `http://127.0.0.1:8000/`)
- `ApiSettings:TimeoutSeconds` — таймаут HTTP-запросов
- `AuthSettings:TokenStoragePath` — путь к файлу токенов (`%APPDATA%\TaskPlanner\tokens.json`)
- `AuthSettings:AutoRefreshToken`, `AuthSettings:RefreshThresholdMinutes`
- `ExportSettings:DefaultExportPath` — каталог экспорта по умолчанию
- `Logging` — уровни и путь к файлам логов

## Сборка и запуск

### Visual Studio
1. Откройте `TaskPlanner.Desktop.sln`.
2. Выберите конфигурацию (например, Debug) и проект запуска `TaskPlanner.Desktop`.
3. Выполните сборку и запуск.

### .NET CLI
```bash
dotnet build TaskPlanner.Desktop.sln
dotnet run --project TaskPlanner.Desktop/TaskPlanner.Desktop.csproj
```

Собранное приложение (Debug): `TaskPlanner.Desktop/bin/Debug/net8.0-windows/TaskPlanner.Desktop.exe`.

## Примечания

- Для корректной работы необходим доступ к серверу API и валидная учётная запись.
- При недоступности сервера или ошибках сети приложение отображает сообщения об ошибке; сетевые операции выполняются асинхронно.
- История изменений в UI является read-only представлением серверных данных (`/api/history/`), создание записей истории выполняется на стороне backend.
