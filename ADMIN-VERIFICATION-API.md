# REST API верификации поставщиков

Основной сервис: `http://localhost:8086`. Базовый путь: `/api/admin/verifications`.
Все маршруты требуют входа через существующий `/login` и роль `ADMIN`.
Cookie общей сессии: `SESSION`. Пароли и внутренние пути файлов API не возвращает.

## Авторизация и CSRF

Размещайте админку за тем же origin (через reverse proxy). CORS для другого origin
не включён; другой порт также является другим origin. Не отключайте CSRF.
После входа вызовите `GET /api/admin/verifications/csrf` с cookie сессии:

```json
{"headerName":"X-XSRF-TOKEN","token":"<значение>"}
```

Для каждого POST передавайте `Content-Type: application/json`, cookie `SESSION`
и cookie `XSRF-TOKEN`, полученную браузером, а в заголовок из `headerName` помещайте
именно `token` из JSON (не содержимое cookie: Spring использует маскированный токен).
В fetch используйте `credentials: 'same-origin'`. После повторного входа получите токен заново.

## Маршруты

| Метод | URL относительно базового пути | Ответ |
|---|---|---|
| GET | `?status=PENDING` | список; status необязателен |
| GET | `/{profileId}` | полная карточка |
| GET | `/documents/{docId}/file` | файл как attachment, application/octet-stream |
| POST | `/{profileId}/approve` | полная карточка после одобрения, тело не нужно |
| POST | `/{profileId}/reject` | полная карточка после отклонения |
| GET | `/csrf` | заголовок и токен |

Допустимые status: `PENDING`, `VERIFIED`, `REJECTED` (регистр значим).
Для всех заявок опустите status. Пагинации пока нет. ID — целые числа (Long).
Список по статусу сортируется по submittedAt по возрастанию; порядок без фильтра не гарантирован.
Профили PENDING с submittedAt=null также входят в список: профиль создаётся до явной подачи.

Пример списка (все перечисленные поля присутствуют):

```json
{"items":[{"profileId":15,"userId":12,"userName":"Иван","userEmail":"user@example.org","type":"SPECIALIST","verificationStatus":"PENDING","displayName":"Специалист","submittedAt":null,"verifiedAt":null,"verifiedBy":null,"rejectReason":null,"updatedAt":"2026-12-03T11:30:00","documentCount":1}],"total":1}
```

Карточка содержит все поля элемента списка плюс:

```json
{
  "contactPhone":null,"contactEmail":null,"website":null,"description":null,
  "legalName":null,"inn":null,"ogrn":null,"legalAddress":null,"contactPerson":null,
  "fullName":null,"profession":null,"specialization":null,"experienceYears":null,
  "education":null,"createdAt":"2026-12-03T10:00:00",
  "marker":{"id":42,"name":"Центр","address":null,"latitude":46.35,"longitude":48.05,
    "diagnosis":null,"age":null,"phone":null,"email":null,"imageUrl":null,
    "views":0,"published":false,"createdByProvider":true},
  "documents":[{"id":31,"profileId":15,"docType":"DIPLOMA","title":"Диплом",
    "originalFilename":"diploma.pdf","contentType":"application/pdf","sizeBytes":12345,
    "uploadedAt":"2026-12-03T10:30:00",
    "downloadUrl":"/api/admin/verifications/documents/31/file"}]
}
```

type: ORGANIZATION/SPECIALIST; docType: DIPLOMA/CERTIFICATE/LICENSE/OTHER.
marker может быть null; documents — массив, включая пустой.
verifiedBy — ID пользователя администратора или null. Даты — ISO LocalDateTime без зоны
(текущее поведение основного сервиса). Не интерпретировать автоматически как UTC.

Отклонение:

```json
{"reason":"Приложите читаемую копию диплома"}
```

Причина обязательна, не состоит из пробелов, максимум 1000 символов.
Approve выставляет VERIFIED, verifiedAt, verifiedBy, очищает rejectReason,
публикует связанный маркер. Reject выставляет REJECTED, verifiedAt (время решения,
включая отклонение), verifiedBy и reason. Маркер поставщика скрывается; свободная
административная точка публикуется и отвязывается (marker=null в ответе).
Значимые правки, загрузка/удаление документов в VERIFIED переводят профиль в PENDING,
сбрасывают verifiedAt/verifiedBy и скрывают маркер. Контактные правки статус не сбрасывают.
Сохранена совместимость текущих действий: решения не ограничены исходным статусом;
повторный вызов обновляет время решения. Версионирования решений пока нет.

## Ошибки

Ответ: `{"code":"INVALID_REQUEST","message":"..."}`.

| HTTP | code | Причина |
|---|---|---|
| 400 | INVALID_REQUEST | некорректный status/ID/JSON или reason |
| 401 | UNAUTHORIZED | нет сессии на защищённом GET |
| 403 | FORBIDDEN | нет ADMIN |
| 403 | CSRF_INVALID | POST без корректного токена, в том числе без сессии |
| 404 | NOT_FOUND | профиль, документ или файл не найден |

POST без сессии может получить 403 до проверки авторизации из-за порядка CSRF-фильтра.
Непредвиденные серверные ошибки возвращают 500 стандартным механизмом Spring Boot.
Серверные страницы `/admin/verification/**` продолжают использовать ту же бизнес-логику.

## Проверка в браузере администратора

После входа на основном сайте выполните в консоли браузера:

```js
const base = '/api/admin/verifications';
const token = await fetch(base + '/csrf').then(r => r.json());
const list = await fetch(base + '?status=PENDING').then(r => r.json());
console.log(list);
// Для тестового профиля: решение изменяет реальные данные и видимость маркера.
const profileId = 15;
const result = await fetch(`${base}/${profileId}/reject`, {
  method: 'POST', credentials: 'same-origin',
  headers: {'Content-Type':'application/json', [token.headerName]:token.token},
  body: JSON.stringify({reason:'Тестовая причина'})
});
console.log(result.status, await result.json());
```
