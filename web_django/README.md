# TaskPlanner Web (Django)

Серверная часть и веб-интерфейс информационной системы **TaskPlanner**. Проект реализован на **Django 4.2** с использованием **Django REST Framework** и предоставляет веб-сайт, REST API (JWT/Session auth), административную панель и документацию API.

## Назначение и возможности

- **Веб-интерфейс (Django templates):** регистрация/вход/выход, дашборд, управление категориями/проектами/задачами (CRUD), просмотр деталей задачи, комментарии, профиль пользователя, фильтрация/поиск, быстрое изменение статуса задачи (AJAX), импорт CSV.
- **REST API (DRF):** регистрация и профиль пользователя, JWT-аутентификация (SimpleJWT), CRUD для категорий/проектов/задач/комментариев, read-only для тегов и истории, смена статуса и массовое обновление задач, аналитическая сводка, импорт CSV.
- **Модель данных:** пользователи, проекты и участники с ролями, категории (в т.ч. иерархия), теги, задачи (статус/приоритет/срок/исполнитель и др.), комментарии, журнал истории изменений.
- **Документация API:** OpenAPI-схема и Swagger UI (`drf-spectacular`), а также статическая спецификация `doc/openapi.yaml`.

## Технологический стек

- **Python / Django:** Django 4.2.7
- **API:** Django REST Framework 3.14.0, SimpleJWT 5.3.1, django-filter, drf-spectacular
- **Прочее:** django-cors-headers, python-dotenv, Pillow, psycopg2-binary (PostgreSQL), gunicorn, whitenoise
- **БД:** SQLite (по умолчанию) или PostgreSQL (через переменные окружения)
- **Локализация:** `ru-ru`, часовой пояс `Europe/Moscow`

Полный список зависимостей — в `requirements.txt`.

## Структура проекта

```text
web_django/
├── manage.py
├── requirements.txt
├── .env.example / .env
├── db.sqlite3                 # SQLite БД (если используется)
├── taskplanner/               # Настройки проекта, корневые URL, ASGI/WSGI
├── core/                      # Домен: модели, веб-представления, формы, шаблоны, статика, admin
│   ├── migrations/
│   ├── templates/
│   ├── static/
│   └── templatetags/
├── api/                       # REST API: viewsets/views, serializers, urls, filters, permissions, pagination
├── users/                     # Вспомогательные JWT/пользовательские компоненты
├── doc/
│   └── openapi.yaml           # OpenAPI 3.0.3 спецификация
└── venv/                      # Локальное виртуальное окружение (если создано; в VCS обычно не хранится)
```

## Требования

- Python 3.9+ (рекомендуется совместимая с Django 4.2 версия)
- pip, виртуальное окружение (`venv`)
- SQLite (встроен) или PostgreSQL (для production/по настройке)

## Настройка и запуск (локально)

```bash
cd web_django
python -m venv venv
# Windows:
venv\Scripts\activate
# Linux/macOS:
# source venv/bin/activate

pip install -r requirements.txt

# Конфигурация окружения
copy .env.example .env   # Windows
# cp .env.example .env   # Linux/macOS
# Отредактируйте .env: SECRET_KEY, DEBUG, ALLOWED_HOSTS, CORS/CSRF, БД, JWT

python manage.py migrate
python manage.py createsuperuser
python manage.py runserver
```

После запуска:
- Веб-интерфейс: `http://127.0.0.1:8000/`
- Админ-панель: `http://127.0.0.1:8000/admin/`
- API: `http://127.0.0.1:8000/api/`
- Swagger UI: `http://127.0.0.1:8000/api/docs/`
- OpenAPI schema: `http://127.0.0.1:8000/api/schema/`

## Конфигурация (`.env`)

См. `.env.example`. Основные параметры:
- `SECRET_KEY`, `DEBUG`, `ALLOWED_HOSTS`
- `DATABASE_ENGINE`, `DATABASE_NAME`, `DATABASE_USER`, `DATABASE_PASSWORD`, `DATABASE_HOST`, `DATABASE_PORT` (для PostgreSQL)
- `CORS_ALLOWED_ORIGINS`, `CSRF_TRUSTED_ORIGINS`
- Параметры JWT (`JWT_ACCESS_TOKEN_LIFETIME_*`, `JWT_REFRESH_TOKEN_LIFETIME_*`, ротация/blacklist)

## Основные API-маршруты (кратко)

- **Auth/Users:** `/api/users/register/`, `/api/users/`, `/api/users/me/`, `/api/token/`, `/api/token/refresh/`, `/api/token/verify/`
- **Ресурсы:** `/api/categories/`, `/api/tags/`, `/api/projects/`, `/api/tasks/`, `/api/comments/`, `/api/history/`
- **Действия/утилиты:** `/api/tasks/{id}/change_status/`, `/api/tasks/bulk/`, `/api/analytics/summary/`, `/api/import/csv/`

Актуальные детали запросов/ответов и схем — в `doc/openapi.yaml` и `/api/docs/`.

## Примечания

- Веб-маршруты приложения определены в `core/urls.py` и подключены в корневом `taskplanner/urls.py`.
- Для production-развёртывания используйте сервер приложений (например, gunicorn) и корректную настройку статики/медиа, HTTPS, ограничений хостов и секретов.
- В каталоге может находиться локальный `venv/` и файл БД `db.sqlite3`; не публикуйте секреты и чувствительные данные.
