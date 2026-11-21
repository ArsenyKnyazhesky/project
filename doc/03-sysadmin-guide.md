# Раздел 3. Руководство системного администратора (SysAdmin Guide)

## 3.1. Минимальные системные требования

> Значения ниже объединяют требования методических материалов и фактические параметры проектов в репозитории. При необходимости ориентируйтесь на фактические версии зависимостей.

### 3.1.1. Серверная часть (Django, `web_django`)
- **ОС:** Windows 10/11, Windows Server, Linux (рекомендуется) — среда с поддержкой Python.
- **Python:** 3.9+ (рекомендуется актуальная совместимая с Django 4.2 версия).
- **СУБД:** SQLite 3 (по умолчанию, файл БД) или PostgreSQL (при настройке `DATABASE_ENGINE`).
- **ПО/зависимости:** пакеты из `web_django/requirements.txt` (Django 4.2.7, DRF, SimpleJWT, CORS headers, drf-spectacular и др.).
- **Диск:** от ~500 МБ (код, зависимости, БД, медиа/статика; фактически зависит от объёма данных).
- **Сеть:** открытый порт приложения (по умолчанию 8000 для dev-сервера), доступ клиентов по HTTP/HTTPS.

### 3.1.2. Мобильный клиент (Android, `mobile_android`)
- **ОС:** Android 7.0 (API 24) и выше (`minSdk = 24`).
- **Целевая/сборочная платформа:** Android 14 / API 34 (`targetSdk/compileSdk = 34`).
- **Память:** от 2 ГБ RAM (рекомендуется).
- **Хранилище:** от ~50–100 МБ свободного места (приложение + локальная БД/кэш).
- **Сеть:** доступ к серверу TaskPlanner по сети (Wi‑Fi/мобильная сеть). Для разработки допускается HTTP (cleartext включён в манифесте).

### 3.1.3. Десктопное приложение (C#, `desktop_csharp`)
- **ОС:** Windows 10/11 (WPF, `net8.0-windows`).
- **Среда выполнения/SDK:** .NET 8 SDK (для сборки) и/или .NET 8 Desktop Runtime (для запуска собранного приложения).
- **Память:** от 4 ГБ RAM (рекомендуется).
- **Хранилище:** от ~100 МБ (приложение, логи, экспортируемые отчёты).
- **Сеть:** доступ к REST API сервера по адресу из `appsettings.json`.

### 3.1.4. Рабочее место разработчика/сборки
- **Android:** JDK 17, Android SDK (Platform 34, build tools), Android Studio (рекомендуется) или Gradle CLI (`gradlew`).
- **Desktop:** Visual Studio 2022+ с поддержкой .NET/WPF или .NET 8 SDK + CLI.
- **Web:** Python + pip, виртуальное окружение, инструменты для PostgreSQL (при использовании).

## 3.2. Развёртывание серверной части (Django)

### 3.2.1. Получение исходного кода
```bash
git clone <URL_репозитория>
cd <папка_проекта>/web_django
```
(Если работа ведётся в уже подготовленном каталоге, перейдите в папку `web_django`.)

### 3.2.2. Виртуальное окружение и зависимости
```bash
python -m venv venv
# Windows (PowerShell/cmd):
venv\Scripts\activate
# Linux/macOS:
# source venv/bin/activate

pip install --upgrade pip
pip install -r requirements.txt
```

### 3.2.3. Конфигурация окружения (`.env`)
1. Скопируйте файл примера и отредактируйте значения:
   - `copy .env.example .env` (Windows) / `cp .env.example .env` (Linux/macOS)
2. Обязательно задайте:
   - `SECRET_KEY` — секретный ключ Django (уникальный, не публикуемый).
   - `DEBUG` — `True` для разработки, `False` для production.
   - `ALLOWED_HOSTS` — разрешённые хосты (через запятую).
3. При необходимости настройте:
   - **PostgreSQL:** `DATABASE_ENGINE=django.db.backends.postgresql`, `DATABASE_NAME`, `DATABASE_USER`, `DATABASE_PASSWORD`, `DATABASE_HOST`, `DATABASE_PORT`.
   - **CORS/CSRF:** `CORS_ALLOWED_ORIGINS`, `CSRF_TRUSTED_ORIGINS` (особенно при работе мобильного/десктопного клиентов и отдельных фронтендов).
   - **JWT:** сроки жизни и параметры ротации/blacklist (`JWT_ACCESS_TOKEN_LIFETIME_*`, `JWT_REFRESH_TOKEN_LIFETIME_*` и др.).

> В репозитории может присутствовать локальный `.env`; перед публикацией убедитесь, что секреты не попадают в систему контроля версий.

### 3.2.4. Инициализация базы данных
```bash
python manage.py makemigrations   # при необходимости (миграции уже присутствуют)
python manage.py migrate
python manage.py createsuperuser
```

### 3.2.5. Статические файлы (при развёртывании)
```bash
python manage.py collectstatic
```
(Каталог сбора: `staticfiles/` согласно настройкам проекта.)

### 3.2.6. Запуск
- **Разработка:** `python manage.py runserver` (по умолчанию `127.0.0.1:8000`).
- **Production (пример):** использование WSGI/ASGI-сервера (например, `gunicorn taskplanner.wsgi:application`) за reverse-proxy; для статики подключены зависимости (`whitenoise` в requirements), однако конфигурация middleware/прокси должна быть проверена под целевое окружение.

### 3.2.7. Полезные URL
- Веб-интерфейс: `/`
- Админ-панель Django: `/admin/`
- REST API: `/api/...`
- JWT: `/api/token/`, `/api/token/refresh/`, `/api/token/verify/`
- OpenAPI/Swagger: `/api/schema/`, `/api/docs/`

## 3.3. Развёртывание и настройка клиентов

### 3.3.1. Десктопное приложение (C# / WPF)
1. Откройте решение `desktop_csharp/TaskPlanner.Desktop.sln` в Visual Studio или используйте CLI:
   - `dotnet build TaskPlanner.Desktop.sln`
   - `dotnet run --project TaskPlanner.Desktop/TaskPlanner.Desktop.csproj`
2. Настройте подключение к API в `desktop_csharp/TaskPlanner.Desktop/appsettings.json`:
   - `ApiSettings:BaseUrl` — адрес сервера (например, `http://127.0.0.1:8000/` или сетевой URL).
   - `ApiSettings:TimeoutSeconds` — таймаут запросов.
3. Параметры аутентификации и хранения токенов (`AuthSettings`): путь хранения, автообновление, порог обновления.
4. Параметры экспорта (`ExportSettings`): каталог сохранения отчётов.
5. Логи приложения сохраняются в пользовательский профиль (см. `Logging`/Serilog в конфигурации и коде), токены — в `%APPDATA%\TaskPlanner\tokens.json` (защищены DPAPI, текущий пользователь Windows).

### 3.3.2. Мобильное приложение (Android)
1. Откройте каталог `mobile_android/` в Android Studio и выполните синхронизацию Gradle.
2. Проверьте/задайте адрес backend API:
   - Файл: `mobile_android/app/src/main/java/com/taskplanner/mobile/data/remote/NetworkModule.kt`
   - Константа: `BASE_URL` (по умолчанию пример сетевого адреса; для вашего окружения укажите фактический URL сервера).
3. Сборка и установка:
   - Debug APK: `gradlew.bat :app:assembleDebug`
   - Установка: `gradlew.bat :app:installDebug`
4. Сетевые требования: устройство должно иметь маршрут до сервера; для HTTP используется `usesCleartextTraffic=true` в манифесте (для production рекомендуется HTTPS и соответствующая конфигурация безопасности).

## 3.4. Пути хранения данных и файлов

| Компонент | Данные | Расположение |
|---|---|---|
| **Django (SQLite, по умолчанию)** | Центральная БД | `web_django/db.sqlite3` |
| **Django (PostgreSQL)** | Центральная БД | Внешняя СУБД (хост/БД задаются в `.env`) |
| **Django** | Загружаемые файлы (media) | `web_django/media/` (настраивается `MEDIA_ROOT`) |
| **Django** | Собранная статика | `web_django/staticfiles/` (после `collectstatic`) |
| **Android** | Локальная БД Room | `/data/data/com.taskplanner.mobile/databases/taskplanner.db` (на устройстве; имя БД — `taskplanner.db`) |
| **Android** | Токены/настройки сессии | DataStore/хранилище приложения (в песочнице приложения) |
| **Desktop (C#)** | Токены | `%APPDATA%\TaskPlanner\tokens.json` (DPAPI) |
| **Desktop (C#)** | Логи | `%APPDATA%\TaskPlanner\logs\taskplanner-*.log` (по конфигурации) |
| **Desktop (C#)** | Экспорт отчётов | `%USERPROFILE%\Documents\TaskPlanner Exports` (по умолчанию) |

> Примечание: фактическое имя пакета Android в проекте — `com.taskplanner.mobile`; путь к БД на устройстве соответствует `/data/data/<package>/databases/`.

## 3.5. Резервное копирование и обслуживание

- **БД сервера:** регулярно выполняйте резервное копирование `db.sqlite3` (при SQLite) или снимки/дампы PostgreSQL (`pg_dump`). Проводите бэкапы при остановленных или согласованных операциях записи.
- **Медиа-файлы:** включайте `media/` в план резервного копирования при их использовании.
- **Миграции:** перед обновлением версии приложения применяйте `python manage.py migrate` и проверяйте совместимость схемы.
- **Журналы:** анализируйте логи Django (консоль/сервер приложений) и логи десктоп-клиента для диагностики ошибок интеграции и API.
- **Безопасность:** используйте HTTPS в production, ограничивайте `ALLOWED_HOSTS`/CORS/CSRF доверенными источниками, храните `SECRET_KEY` и пароли БД вне репозитория, периодически обновляйте зависимости.

## 3.6. Типовые проблемы

- **Клиент не подключается к API:** проверьте `BaseUrl`/`BASE_URL`, доступность порта, настройки firewall, соответствие `ALLOWED_HOSTS` и CORS/CSRF, использование корректного IP (особенно для мобильного устройства в локальной сети).
- **Ошибки 401/авторизации:** проверьте корректность учётных данных, время/срок действия токенов, настройки JWT и системное время на устройствах.
- **Ошибки миграций/БД:** убедитесь в наличии прав доступа к файлу БД/СУБД, примените миграции, проверьте переменные окружения.
- **CORS/CSRF при веб-запросах:** добавьте доверенные origin в `.env` и перезапустите сервер.
