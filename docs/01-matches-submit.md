# Activity Diagram: `POST /api/v1/matches/submit`

**Автор:** Роман Потайчук
**Область:** match-analytics-service, roster-service, rank-calculator-service, frontend

![Діаграма діяльності з доріжками відповідальності](01-matches-submit.png)

Склад архівується до запису матчу. Якщо запис не вдався, `match-analytics-service` викликає `unarchive`, і склад
повертається у статус `DRAFT`. Перед повторним поданням капітан має знову виконати Lock In.

| Умова | Відповідь | Де перевіряється |
|---|---|---|
| Немає заголовка `Authorization: Bearer` | 401 | `MatchController` |
| Недійсний токен | 400 | `roster-service` відповідає 401, `match-analytics-service` повідомляє про недоступність складу |
| Некоректні дані матчу | 400 | доменна модель `Match` |
| Склад не знайдено або `roster-service` недоступний | 400 | `MatchApplicationService` |
| Склад `ARCHIVED` | 409 | `Match.ensureRosterAcceptsSubmission()` |
| Склад `DRAFT` | 400 | `Match.ensureRosterAcceptsSubmission()` |
| `rank-calculator-service` недоступний | 500 | склад ще не змінено, компенсація не потрібна |
| Збій запису в `analytics_db` | 500 | `MatchApplicationService`, з компенсацією |

Відповіді 403 у цьому сценарії немає: сервіс не перевіряє, чи є автор запиту капітаном складу.

## Код діаграми (PlantUML)

```plantuml
@startuml
title POST /api/v1/matches/submit
skinparam defaultFontName Arial
skinparam ConditionEndStyle hline

|Frontend SPA|
start
:Заповнити результат матчу;
:POST /api/v1/matches/submit
Authorization: Bearer;

|match-analytics-service|
if (Є Bearer-токен?) then ([ні])
  :401 Unauthorized;
  stop
else ([так])
endif
if (Дані матчу коректні?) then ([ні])
  :400 Bad Request;
  stop
else ([так])
endif
:GET /api/v1/rosters/{id}
до 3 повторів;

|roster-service|
:Перевірити токен
і знайти склад;

|match-analytics-service|
if (Склад отримано?) then ([401, 404,\nтаймаут])
  :400 Bad Request;
  stop
else ([200])
endif
if (Статус складу?) then ([ARCHIVED])
  :409 Conflict;
  stop
else ([інший])
endif
if (Склад зафіксовано?) then ([DRAFT])
  :400 Bad Request;
  stop
else ([LOCKED])
endif
:POST /internal/v1/calculate-rating
до 3 повторів;

|rank-calculator-service|
:Обчислити deltaRR і tierStatus;

|match-analytics-service|
if (Рейтинг обчислено?) then ([ні])
  :500 Internal Server Error
  склад лишається LOCKED;
  stop
else ([200])
endif
:POST /api/v1/rosters/{id}/archive;

|roster-service|
:LOCKED → ARCHIVED;

|match-analytics-service|
if (Склад архівовано?) then ([409])
  :409 Conflict;
  stop
else ([інша])
endif
if (Відповідь 204?) then ([ні])
  :400 Bad Request;
  stop
else ([204])
endif

|analytics_db|
:Одна транзакція:
INSERT matches
INSERT match_players;

|match-analytics-service|
if (Матч записано?) then ([збій])
  :POST /api/v1/rosters/{id}/unarchive
  компенсація; <<#FFE3E0>>
  |roster-service|
  :ARCHIVED → DRAFT; <<#FFE3E0>>
  |match-analytics-service|
  :500 Internal Server Error;
  stop
else ([COMMIT])
endif
:200 OK
matchId, deltaRR, tierStatus;

|Frontend SPA|
:Показати зміну рейтингу;
:GET /api/v1/rosters/{id}
оновити склад;
stop
@enduml
```
