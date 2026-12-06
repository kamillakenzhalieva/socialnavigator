-- Демо-данные дайджеста (необязательно). Идемпотентно: повторный запуск не дублирует записи.
-- Запуск:
--   psql -U postgres -d social_navigator -f src/main/resources/db/demo/demo-data.sql
-- Удаление:
--   DELETE FROM digest.ticket_type WHERE event_id IN (SELECT id FROM digest.event WHERE title LIKE 'Демо-%');
--   DELETE FROM digest.event WHERE title LIKE 'Демо-%';

INSERT INTO digest.event (organizer_user_id, provider_profile_id, organizer_name, title, description,
                          category, starts_at, ends_at, marker_id, venue_name, venue_address,
                          status, cover_url, created_at, updated_at)
SELECT 12, NULL, 'Тестовая организация', 'Демо-событие: открытый урок',
       E'Пример мероприятия для проверки витрины дайджеста.\nПриходите с детьми, вход по билетам.',
       'EDUCATION', NOW() + INTERVAL '10 days', NOW() + INTERVAL '10 days 2 hours',
       NULL, 'Дом культуры', 'г. Астрахань, ул. Ленина, 1',
       'PUBLISHED', NULL, NOW(), NOW()
WHERE NOT EXISTS (SELECT 1 FROM digest.event WHERE title = 'Демо-событие: открытый урок');

INSERT INTO digest.ticket_type (event_id, name, price, capacity, sold, max_per_order, version)
SELECT e.id, 'Входной билет', 500.00, 50, 0, 5, 0
FROM digest.event e
WHERE e.title = 'Демо-событие: открытый урок'
  AND NOT EXISTS (SELECT 1 FROM digest.ticket_type t WHERE t.event_id = e.id AND t.name = 'Входной билет');

INSERT INTO digest.ticket_type (event_id, name, price, capacity, sold, max_per_order, version)
SELECT e.id, 'Детский (до 6 лет)', 0.00, 20, 0, 3, 0
FROM digest.event e
WHERE e.title = 'Демо-событие: открытый урок'
  AND NOT EXISTS (SELECT 1 FROM digest.ticket_type t WHERE t.event_id = e.id AND t.name = 'Детский (до 6 лет)');
