# Микросервис «Дайджест мероприятий» (events-digest)

Отдельный микросервис для основной платформы «Социальный навигатор»: афиша событий,
продажа билетов, комиссия сайта 3%, электронные билеты с QR и кабинет организатора.

## Стек

- Java 25, Spring Boot 3.5.7
- Thymeleaf + чистый CSS (без CSS-фреймворков)
- Spring Data JPA + Flyway
- Spring Security (общая сессия с основным сервисом)
- PostgreSQL — **одна общая БД** `social_navigator`, свои таблицы в схеме `digest`
- Google ZXing — генерация QR на сервере

## Как это связано с основным сервисом

| Что | Как связано |
|---|---|
| Пользователи и роли | `users.account_type`, `users.is_admin`, `provider_profiles.verification_status` (чтение через `JdbcTemplate`) |
| Вход / сессия | Spring Session JDBC: читаем cookie `SESSION` → `spring_session.session_id` → `PRINCIPAL_NAME` (email) → пользователь |
| Точки на карте | Таблица `markers` (read-only): площадка копируется в событие снимком |
| БД | Общая `social_navigator`; таблицы дайджеста — в схеме `digest` |

Своей формы логина у дайджеста нет: выход из основного сервиса сразу закрывает доступ.
Собственных HTTP-сессий дайджест не создаёт (`SessionCreationPolicy.STATELESS`).

## Клиентские интерфейсы (маршруты)

| Маршрут | Назначение |
|---|---|
| `GET /digest` | Витрина: фильтры (поиск, категория, даты, «только бесплатные») и сетка карточек |
| `GET /digest/events/{id}` | Карточка события и покупка билета с расчётом суммы и демо-оплатой |
| `GET /digest/my-tickets` | «Мои билеты»: электронные билеты с QR, датой, адресом и статусом |
| `GET /digest/organizer` | Кабинет организатора: создание событий, статистика с комиссией 3%, участники, отметка прихода |
| `GET /digest/organizer?embed=true` | Тот же кабинет для вставки во вкладку «Мои мероприятия» основного ЛК |
| `GET /digest/t/{code}` | Проверка билета по QR-коду (организатор) |
| `GET /digest/login-required` | Подсказка анонимному пользователю со ссылкой на вход основного сервиса |

## JSON API (префикс `/api/digest`)

| Метод | Путь | Доступ |
|---|---|---|
| GET | `/events?category=&from=&to=&free=&q=&page=&size=` | публично |
| GET | `/events/{id}` | публично |
| GET | `/categories` | публично |
| POST | `/orders` | пользователь |
| POST | `/orders/{id}/pay` | пользователь (демо-оплата) |
| GET | `/orders/{id}` | владелец заказа |
| GET | `/me/tickets` | пользователь |
| GET | `/tickets/{code}/qr.png` | владелец билета или организатор |
| GET | `/markers?q=` | пользователь |
| GET/POST/PUT | `/organizer/events`, `/organizer/events/{id}` | верифицированный поставщик |
| POST | `/organizer/events/{id}/publish`, `/cancel`, `/ticket-types` | верифицированный поставщик |
| GET | `/organizer/events/{id}/stats`, `/participants` | верифицированный поставщик |
| POST | `/organizer/tickets/{code}/check-in` | верифицированный поставщик |

Правила доступа:
- `ROLE_USER` — базовый, выдаётся любому авторизованному;
- `ROLE_PROVIDER` — только для `account_type IN (ORGANIZATION, SPECIALIST)` и `verification_status = 'VERIFIED'`;
- `ROLE_ADMIN` — при `users.is_admin = true`.

## Комиссия 3%

`CommissionCalculator` считает разбивку через `BigDecimal` с округлением `HALF_UP` до копеек:

```
итого       = цена × количество        (scale 2)
комиссия    = итого × 0.03             (scale 2, HALF_UP)
организатор = итого − комиссия
```

Инвариант `итого = комиссия + организатор` проверяется тестами. Ставка хранится в каждом
заказе (`event_order.commission_rate`), поэтому её изменение не пересчитывает старые заказы.
Разбивка копируется в каждый билет; остаток копеек уходит последнему билету.

## Жизненный цикл заказа

1. `POST /orders`: проверка события и лимита на заказ, затем **атомарное** списание мест
   (`UPDATE ticket_type SET sold = sold + q WHERE id = ? AND sold + q <= capacity AND продажа открыта`).
   Если обновлено 0 строк — мест нет.
2. Бесплатный билет: заказ сразу в статусе `FREE`, билеты выдаются немедленно.
3. Платный билет: заказ `PENDING_PAYMENT`, бронь на `digest.order.hold-minutes` (15 мин).
4. `POST /orders/{id}/pay`: `PaymentProvider` списывает сумму, заказ → `PAID`, выдаются билеты с кодами.
5. Планировщик раз в минуту возвращает места по истёкшим броням (`EXPIRED`).

Повторный `POST /orders` с тем же `idempotencyKey` вернёт тот же заказ.

### Подключение реального платёжного шлюза

Интерфейс `PaymentProvider` (`name()`, `charge(order)`). Сейчас активна реализация
`DemoPaymentProvider` (`digest.payment.provider=demo`). Для боевой кассы достаточно добавить
новый `@Component` с `@ConditionalOnProperty(name = "digest.payment.provider", havingValue = "yookassa")`
и вызывать тот же `OrderService.payOrder(...)` из обработчика вебхука.

## Схема БД (схема `digest`)

Миграции Flyway: `src/main/resources/db/migration/V1__digest_schema.sql`.
`ddl-auto=validate` — Hibernate только проверяет соответствие, схему создаёт Flyway.

- `event` — событие + снимок площадки (`venue_name`, `venue_address`, `venue_lat`, `venue_lon`, `marker_id`);
- `ticket_type` — цена, вместимость, `sold`, период продаж, `version`;
- `event_order` — количество, разбивка (итог/комиссия 3%/организатору), статус, `idempotency_key`, `expires_at`;
- `payment` — попытки оплаты (провайдер, внешний id, статус, сырой ответ);
- `ticket` — билеты с уникальным `code` и отметкой прихода.

Ссылки на основной сервис (`organizer_user_id`, `provider_profile_id`, `marker_id`) хранятся
как значения без внешних ключей — таблицы основного сервиса не блокируются.

## Запуск

Нужен запущенный PostgreSQL 17 с базой `social_navigator` (данные подключения — в
`application.properties`). Порт 8086 — основной сервис, 8087 — дайджест.

### 1. Первый запуск

```powershell
# 1.1 Основной сервис: создаёт таблицы общей сессии SPRING_SESSION в схеме public.
#     provider_profiles.verification_status должно быть 'VERIFIED', иначе вкладка
#     «Мои мероприятия» будет недоступна.
.\mvnw.cmd spring-boot:run

# 1.2 Микросервис дайджеста: Flyway создаёт схему digest и таблицы event / ticket_*.
.\mvnw.cmd -f events-digest/pom.xml spring-boot:run

# 1.3 (необязательно) Демо-данные, чтобы витрина была не пустой.
#     Пароль postgres подставьте свой.
$env:PGPASSWORD='********'
& 'C:\Program Files\PostgreSQL\17\bin\psql.exe' -U postgres -d social_navigator `
    -f .\events-digest\src\main\resources\db\demo\demo-data.sql
```

### 2. Где открывать

| Что открыть | Адрес |
|---|---|
| Главный экран основного сервиса | http://localhost:8086/ |
| **Витрина дайджеста** | http://localhost:8087/digest |
| Вход (форма основного сервиса) | http://localhost:8086/login |

Пути в интерфейсе:
- кнопка **«Дайджест мероприятий»** — в сайдбаре на главном экране основного сервиса;
- **«Мои билеты»** и **«Мои мероприятия»** — в верхнем меню дайджеста;
- вкладка **«Мои мероприятия»** — в личном кабинете организации (ЛК → «Точка на карте» → следующая вкладка).

Проверка сценария целиком:
1. Войти в основном сервисе пользователем с `account_type = ORGANIZATION/SPECIALIST` и
   `verification_status = 'VERIFIED'` (иначе шаг 2 недоступен).
2. `/digest/organizer` → «Создать мероприятие» → указать площадку/цену/места → «Опубликовать».
3. Открыть витрину `/digest`, найти событие, оформить билет, оплатить (демо).
4. «Мои билеты» — билет с QR; `/digest/t/{код}` или поле в кабинете — отметить приход.
5. Кабинет организатора покажет продажи и комиссию сайта 3 %.

Если организатор ещё не верифицирован, можно включить это вручную:

```sql
UPDATE provider_profiles SET verification_status = 'VERIFIED' WHERE user_id = <id>;
```

### 3. Остановка фоновых сервисов

```powershell
foreach ($port in 8086,8087) {
    Get-NetTCPConnection -State Listen -LocalPort $port -ErrorAction SilentlyContinue |
        Select-Object -ExpandProperty OwningProcess -Unique |
        ForEach-Object { Stop-Process -Id $_ -Force }
}
```

## Ручная проверка API (если нужно)

```powershell
# Витрина без входа
curl.exe -s "http://localhost:8087/api/digest/events"
curl.exe -s "http://localhost:8087/api/digest/events?category=EDUCATION&free=true&q=урок"
```

Тесты: `.\mvnw.cmd -f events-digest/pom.xml test` — 20 тестов (комиссия, жизненный цикл
заказа, доступ к заказам, доступность record-полей в SpEL).

## Настройки (`application.properties`)

| Свойство | По умолчанию | Значение |
|---|---|---|
| `server.port` | `8087` | порт микросервиса |
| `digest.commission.rate` | `0.03` | ставка комиссии сайта |
| `digest.order.hold-minutes` | `15` | время брони платного заказа |
| `digest.payment.provider` | `demo` | активный платёжный провайдер |
| `digest.session.cookie-name` | `SESSION` | имя cookie общей сессии |
| `digest.main.base-url` | `http://localhost:8086` | адрес основного сервиса для ссылок |

## Что изменено в основном проекте

1. `pom.xml` — добавлена зависимость `spring-session-jdbc`.
2. `src/main/resources/application.properties` — `store-type=jdbc`, `initialize-schema=always`,
   своя идемпотентная схема сессий `spring.session.jdbc.schema=classpath:db/session-schema.sql`.
3. `src/main/resources/db/session-schema.sql` — новая идемпотентная DDL таблиц сессий.
4. `templates/index.html` — кнопка «Дайджест мероприятий» в сайдбаре + её стили.
5. `templates/cabinet-provider.html` — вкладка «Мои мероприятия» и iframe дайджеста.

## Ограничения первого этапа

- Демо-оплата без реального шлюза; возвраты только меняют статус.
- Одна площадка/точка на карте у организатора (как в основном сервисе).
- Локально сервис на отдельном порту, поэтому вкладка «Мои мероприятия» подключается
  через `iframe` по адресу `http://localhost:8087`. В продакшене с одним доменом и reverse
  proxy (`/digest/*` → 8087) достаточно относительного адреса.
- Организатор пока может купить билет на своё же событие.
- Порт дайджеста (8087) в основном сервисе не «проксируется»: ссылки ведут напрямую,
  cookie `SESSION` общая, так как привязана к хосту, а не к порту.

