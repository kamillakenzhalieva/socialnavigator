# Конструктор страниц организаций

Отдельный Spring Boot сервис на порту 8088. Сервис читает общую сессию,
проверяет владельца, хранит черновик в `landings.landing_draft.document` (JSONB)
и изображения в локальном каталоге. React-редактор включён в приложение через
локальные WebJar-ресурсы, поэтому для запуска не нужны Node и npm.

## Запуск

Сначала запустите основной сервис, чтобы существовали таблицы `public.users`,
`public.provider_profiles` и `public.spring_session`. Затем из каталога
`organization-landings`:

```powershell
.\mvnw.cmd spring-boot:run
```

База по умолчанию — `social_navigator` на `localhost:5432`; параметры
переопределяются через `LANDINGS_DATASOURCE_URL`,
`LANDINGS_DATASOURCE_USERNAME`, `LANDINGS_DATASOURCE_PASSWORD`.
Flyway создаёт схему при обычном старте. На текущем локальном экземпляре
схема уже создана через `psql`: при первом успешном запуске Flyway
зарегистрирует базовую версию 0 и выполнит идемпотентную миграцию V1.

После входа через основной сервис откройте
`http://localhost:8088/landings/editor` или кнопку «Конструктор страницы»
в кабинете организации/специалиста на `http://localhost:8086`.
Черновик доступен и профилю со статусом `PENDING`. Для проверки сохранения:
измените заголовок, нажмите «Сохранить черновик» и обновите страницу —
заголовок и номер версии останутся. Предпросмотр меняется сразу при вводе.
Публикация и публичный маршрут `/pages/{slug}` относятся к следующему этапу.

## Текущие JSON-маршруты

- `GET /landings/api/me` — текущий пользователь и профиль.
- `GET /landings/api/csrf` — имя заголовка и CSRF-токен.
- `GET /landings/api/my/landing` — метаданные своего лендинга, 404 до создания.
- `GET /landings/api/landings/{id}` — те же метаданные с проверкой владельца.
- `GET /landings/api/my/landing/draft` — текущий черновик или 404.
- `POST /landings/api/my/landing` — создать черновик для своего профиля (повторный вызов безопасен).
- `PUT /landings/api/my/landing/draft` — сохранить `{ "version": 0, "document": { ... } }`;
  при устаревшей версии возвращает 409.
- `GET /landings/api/my/media` — изображения владельца.
- `POST /landings/api/my/media` — загрузка `multipart/form-data`, поле `file`.
- `GET /landings/api/my/media/{id}/file` — изображение владельца.

Cookie `SESSION` берётся из основного сервиса. Лендинги других профилей
не раскрываются, а публикация в следующих этапах должна вызывать
`OwnerAccessService.requireVerifiedProvider`. Запросы на изменение должны
передавать заголовок `X-LANDINGS-XSRF-TOKEN` с токеном из
`/landings/api/csrf`.
Изображения: PNG/JPEG, до 5 МБ, до 30 файлов на профиль. Каталог по умолчанию
`./data/landings-media`, можно переопределить через `LANDINGS_MEDIA_ROOT`.
