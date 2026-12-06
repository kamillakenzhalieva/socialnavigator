-- Перенос данных старой админки (таблицы схемы public) в схему admin.
-- Раньше таблицы администрирования (уведомления, импорт/парсер, ИИ-проверка отзывов) лежали в public;
-- теперь у админ-сервиса своя схема admin, поэтому старые данные (кандидаты парсера и т. д.) нужно перенести.
-- Миграция безопасна: если старых таблиц нет, ничего не делает; копируются только общие колонки;
-- ошибка по одной таблице не останавливает запуск сервиса.

DO $$
DECLARE
    t        text;
    cols     text;
    cols_noid text;
    vac_empty boolean;
BEGIN
    -- 1) Таблицы без связей по id: копируем без id (новые id выдаст база), чтобы не конфликтовать с уже созданными строками
    FOREACH t IN ARRAY ARRAY['admin_notifications', 'import_runs'] LOOP
        BEGIN
            IF to_regclass('public.' || t) IS NOT NULL THEN
                SELECT string_agg(quote_ident(a.column_name), ', ' ORDER BY a.ordinal_position) INTO cols_noid
                  FROM information_schema.columns a
                  JOIN information_schema.columns b
                    ON b.table_schema = 'public' AND b.table_name = t AND b.column_name = a.column_name
                 WHERE a.table_schema = 'admin' AND a.table_name = t AND a.column_name <> 'id';
                IF cols_noid IS NOT NULL THEN
                    EXECUTE format('INSERT INTO admin.%I (%s) SELECT %s FROM public.%I ORDER BY id', t, cols_noid, cols_noid, t);
                END IF;
            END IF;
        EXCEPTION WHEN OTHERS THEN
            RAISE WARNING 'Не удалось перенести public.% : %', t, SQLERRM;
        END;
    END LOOP;

    -- 2) Кандидаты парсера и скрытые админами: id должны сохраниться (import_hidden ссылается на vacancy_id)
    BEGIN
        IF to_regclass('public.imported_vacancies') IS NOT NULL THEN
            SELECT NOT EXISTS (SELECT 1 FROM admin.imported_vacancies) INTO vac_empty;
            SELECT string_agg(quote_ident(a.column_name), ', ' ORDER BY a.ordinal_position) INTO cols
              FROM information_schema.columns a
              JOIN information_schema.columns b
                ON b.table_schema = 'public' AND b.table_name = 'imported_vacancies' AND b.column_name = a.column_name
             WHERE a.table_schema = 'admin' AND a.table_name = 'imported_vacancies';
            IF cols IS NOT NULL AND vac_empty THEN
                EXECUTE format('INSERT INTO admin.imported_vacancies (%s) SELECT %s FROM public.imported_vacancies ON CONFLICT DO NOTHING', cols, cols);
                PERFORM setval(pg_get_serial_sequence('admin.imported_vacancies', 'id'),
                               COALESCE((SELECT max(id) FROM admin.imported_vacancies), 0) + 1, false);
                IF to_regclass('public.import_hidden') IS NOT NULL THEN
                    SELECT string_agg(quote_ident(a.column_name), ', ' ORDER BY a.ordinal_position) INTO cols
                      FROM information_schema.columns a
                      JOIN information_schema.columns b
                        ON b.table_schema = 'public' AND b.table_name = 'import_hidden' AND b.column_name = a.column_name
                     WHERE a.table_schema = 'admin' AND a.table_name = 'import_hidden';
                    IF cols IS NOT NULL THEN
                        EXECUTE format('INSERT INTO admin.import_hidden (%s) SELECT %s FROM public.import_hidden ON CONFLICT DO NOTHING', cols, cols);
                        PERFORM setval(pg_get_serial_sequence('admin.import_hidden', 'id'),
                                       COALESCE((SELECT max(id) FROM admin.import_hidden), 0) + 1, false);
                    END IF;
                END IF;
            END IF;
        END IF;
    EXCEPTION WHEN OTHERS THEN
        RAISE WARNING 'Не удалось перенести кандидатов парсера: %', SQLERRM;
    END;

    -- 3) Результаты ИИ-проверки отзывов (ключ — review_id, он не меняется)
    BEGIN
        IF to_regclass('public.review_ai_check') IS NOT NULL THEN
            SELECT string_agg(quote_ident(a.column_name), ', ' ORDER BY a.ordinal_position) INTO cols
              FROM information_schema.columns a
              JOIN information_schema.columns b
                ON b.table_schema = 'public' AND b.table_name = 'review_ai_check' AND b.column_name = a.column_name
             WHERE a.table_schema = 'admin' AND a.table_name = 'review_ai_check';
            IF cols IS NOT NULL THEN
                EXECUTE format('INSERT INTO admin.review_ai_check (%s) SELECT %s FROM public.review_ai_check ON CONFLICT DO NOTHING', cols, cols);
            END IF;
        END IF;
    EXCEPTION WHEN OTHERS THEN
        RAISE WARNING 'Не удалось перенести review_ai_check: %', SQLERRM;
    END;
END $$;
