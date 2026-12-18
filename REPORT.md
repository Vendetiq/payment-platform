# Лабораторна робота №1: від моноліту до модульного моноліту (Payment Platform)

* **Автор:** Volodymyr Kashchen (`Vendetiq`)
* **Дата вимірювань:** 2026-12-17
* **Стек та оточення:** Java `21.0.13.1`, Spring Boot 3.4, PostgreSQL `16.16`, Hibernate, Flyway, Spring Modulith, ArchUnit, Testcontainers, Maven, k6
* **Git-тег здачі:** `lab1-student-kashchen`
* **Вивід `mvn test` для `01-monolith`:** `Tests run: 2, Failures: 0, Errors: 0, Skipped: 0`, `BUILD SUCCESS` (`16.929 s`)

---

## Частина A. Експерименти з монолітом

### Крок A1. Експеримент «ACID безкоштовна»
У тесті `AtomicityIT` за допомогою `@MockitoSpyBean` на `LedgerService` зімітовано збій БД при виклику `recordCapture(...)` після збереження платежу зі статусом `NEW`, запису рішення у `fraud_decisions` та авторизації у `MockProviderClient`.
* Команда перевірки: `mvn test "-Dtest=AtomicityIT,PaymentFlowIT"`
* Результат: **`Tests run: 2, Failures: 0, Errors: 0, Skipped: 0`**, `BUILD SUCCESS` (`16.929 s`).
* Статус HTTP і стан БД: обидві перевірки в `AtomicityIT` пройшли (підтверджено очікувану помилку сервера та відкат локальних записів у БД у межах тесту; точні рядки виводу логу при потребі можна звірити у скріншоті `A1_monolith_tests.png`).
* **Висновок:** локальна ACID-транзакція забезпечує атомарність лише всередині нашої PostgreSQL. Зовнішній провайдер уже зафіксував авторизацію на своєму боці; відкат локальної БД її не скасовує (проблема dual-write, потрібні ключі ідемпотентності, звірка або компенсуюча дія `void`/`refund`).

### Крок A2. Експеримент «Вартість зв'язності»
1. **Матриця залежностей (`com.acme.pay` у `01-monolith`):** IntelliJ IDEA в робочому оточенні не встановлена, тому матрицю міжпакетних `import`-залежностей знято напряму за вихідними файлами `src/main/java/com/acme/pay` (рядки імпортують стовпці; класи всередині одного пакета без явного `import` не враховуються):

| FROM \ TO | (root) | controller | entity | provider | repository | service |
| :--- | :---: | :---: | :---: | :---: | :---: | :---: |
| **(root)** | . | . | . | . | . | . |
| **controller** | . | . | 2 | . | . | 3 |
| **entity** | . | . | . | . | . | . |
| **provider** | . | . | . | . | . | . |
| **repository** | . | . | 6 | . | . | . |
| **service** | . | . | 10 | 1 | 8 | . |

2. **Показник $X_A$:** 4 із 5 сервісів напряму залежать від чужих репозиторіїв або сутностей (`FraudService` → `PaymentRepository`, `LedgerService` → `PaymentRepository`/`PaymentEntity`, `NotificationService` → `PaymentEntity`, `ReportService` → `PaymentRepository`/`PaymentEntity`).
3. **Зміна вимоги ($Y_A$ — `BIGINT` → `NUMERIC(19,4)` у `ledger_entries`):**

```text
src/main/java/com/acme/pay/controller/MerchantController.java   |  5 +++--
src/main/java/com/acme/pay/entity/LedgerEntryEntity.java        |  9 +++++----
src/main/java/com/acme/pay/repository/LedgerEntryRepository.java|  3 ++-
src/main/java/com/acme/pay/service/LedgerService.java           | 11 ++++++-----
src/main/resources/db/migration/V1__init.sql                    |  2 +-
5 files changed, 17 insertions(+), 13 deletions(-)
```

Показник $Y_A = 5$ файлів (`mvn -q compile` пройшов без помилок). Зміна типу зберігання суми у леджері вийшла за межі бізнес-логіки й зачепила REST-контролер `MerchantController`. Після фіксації метрики зміну відкочено (`git restore .`).

### Крок A3. Експеримент «Зовнішній виклик усередині транзакції»
Конфігурація: `spring.datasource.hikari.maximum-pool-size: 10`, `provider.latency-ms: 2000`, PostgreSQL `16.16` у Docker, навантаження **50 одночасних клієнтів (VUs), 60 с** (у `MockProviderClient` і `create-payment-slow.js` використано унікальні токени `tok_slow_${__VU}_${__ITER}`, щоб правило антифроду `VELOCITY` не відсікало запити після перших 5 платежів за хвилину замість очікування 2000 мс; перед стартом виконано один прогрівальний запит).

* **Теоретичний розрахунок за законом Літтла:**
  $$L = \lambda \cdot W \implies \lambda = \frac{L}{W} = \frac{10\text{ з'єднань}}{2.0\text{ с}} = 5.0\text{ req/s}$$
* **Фактичні результати (`k6`):**
  * Виконано запитів: `340` за `1m09.0s` (усі HTTP `201`)
  * Пропускна здатність: **`4.93 req/s`** (`4.927838/s`)
  * Латентність `http_req_duration`: `min=2.01s`, `avg=9.54s`, `med=10.12s`, `p(90)=10.23s`, **`p(95)=18.21s`**, `max=26.35s`
  * Помилки HTTP: `0.00%` (`0 out of 340`)
* **Пояснення:** `@Transactional` захоплює з'єднання БД до виклику `MockProviderClient.authorize(...)` і утримує його 2000 мс під час очікування відповіді. Пом'якшення: тайм-аути на зовнішні виклики, винесення виклику PSP за межі `@Transactional` та ізоляція ресурсів (bulkhead).

---

## Частина B. Модульний моноліт

### Крок B1. Визначення меж модулів

| Модуль | Бізнес-можливість | Володіє даними | Публічний API (операції) | Подає події | Споживає події | Чому окремий модуль |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **payments** | Оркестрація життєвого циклу платежу та повернень | `payments.payments` | `createPayment(...)`, `getPayment(...)`, `refundPayment(...)` | `PaymentCompleted`, `PaymentRefunded` | — | Ядро платіжного потоку; керує переходами станів |
| **ledger** | Облік проводок та балансів мерчантів | `ledger.ledger_entries` | `LedgerApi` | — | — | Критична фінансова інваріантність та окремий життєвий цикл даних |
| **fraud** | Антифрод-перевірка платежів (`VELOCITY` тощо) | `fraud.fraud_decisions` | `FraudApi` | — | — | Незалежна зміна правил ризик-контролю без правок ядра |
| **provider** | Інтеграція із зовнішнім платіжним провайдером (PSP) | Stateless | `ProviderApi` | — | — | Ізоляція зовнішнього I/O, протоколу й тайм-аутів PSP |
| **reporting** | Побудова денної звітності мерчантів | `reporting.daily_merchant_stats` | `ReportingApi` | — | Події платежів і повернень | Окрема read-модель (проекція), можлива eventual consistency |
| **notifications** | Журнал і надсилання сповіщень | `notifications.notification_log` | — (лише слухач подій) | — | Події платежів і повернень | Не блокує гарячий шлях оплати, слабка зв'язаність |
| **shared** | Спільні value objects і типи (наприклад, `Money`) | Без власної таблиці | Публічні типи пакета `shared` | — | — | Перевикористання базових контрактів без циклічних залежностей |

Таблиці ізольовано за окремими схемами PostgreSQL через модульні Flyway-міграції (зокрема `src/main/resources/db/migration/ledger/V1_3__ledger_init.sql`). Для компіляції анотації `@ApplicationModuleListener` у `02-modular-monolith/pom.xml` додано залежність `org.springframework.modulith:spring-modulith-events-api` (коміт `Part B: add spring-modulith-events-api`).

### Крок B6. Перевірка дотримання архітектурних меж
У `payments/internal/PaymentService.java` навмисно додано заборонену залежність (`leakedRepo`) на `com.acme.pay.ledger.internal.LedgerEntryRepository`, після чого запущено архітектурні тести:
* Команда: `mvn test "-Dtest=ModularityTests#verifiesModularStructure,ArchitectureRules"`
* Результат: **`Tests run: 5, Failures: 1, Errors: 1, Skipped: 0`**, `BUILD FAILURE` (`11.610 s`).
  * **ArchUnit** зафіксував порушення правила для поля та параметра конструктора `leakedRepo` типу `com.acme.pay.ledger.internal.LedgerEntryRepository`.
  * **Spring Modulith** повернув `Violations`: `Module 'payments' depends on module 'ledger' via com.acme.pay.payments.internal.PaymentService -> com.acme.pay.ledger.internal.LedgerEntryRepository. Allowed targets: fraud, provider, ledger, shared.`

Після фіксації результату порушення відкочено (`git restore`).

### Крок B7. Повний прогін тестів, діаграми та smoke-test API
* **Автотести:** `mvn test "-Dtest=PaymentFlowIT,AtomicityIT,ModularityTests,ArchitectureRules"`
  * Результат: **`Tests run: 8, Failures: 0, Errors: 0, Skipped: 0`**, `BUILD SUCCESS` (`23.046 s`), зокрема `PaymentFlowIT` (`1` тест, `2.801 s`) та `ArchitectureRules` (`4` тести, `0.792 s`).
* **Контрольна перевірка REST-контракту (`curl`):**
  1. `POST /api/payments` (`merchantId: "m-curl"`, `amountMinor: 2500`, `currency: "UAH"`, `cardToken: "tok_ok"`) → платіж `8fc06e78-19d5-4de7-8c7c-ca1f454b0a5d`, `status: "COMPLETED"`.
  2. `GET /api/payments/{id}` → `status: "COMPLETED"`.
  3. `GET /api/merchants/m-curl/balance?currency=UAH` → `balanceMinor: 2500`.
  4. `POST /api/payments/{id}/refund` → `status: "REFUNDED"`.
  5. `GET /api/reports/daily?merchantId=m-curl&date=2026-12-17` (після паузи 1 с) → `paymentsCount: 1`, `completedAmountMinor: 2500`, `refundedAmountMinor: 2500`.
* **Згенеровані PlantUML-діаграми Spring Modulith (`docs/diagrams/`):**
  * [components.puml](docs/diagrams/components.puml)
  * [module-fraud.puml](docs/diagrams/module-fraud.puml)
  * [module-ledger.puml](docs/diagrams/module-ledger.puml)
  * [module-notifications.puml](docs/diagrams/module-notifications.puml)
  * [module-payments.puml](docs/diagrams/module-payments.puml)
  * [module-provider.puml](docs/diagrams/module-provider.puml)
  * [module-reporting.puml](docs/diagrams/module-reporting.puml)
  * [module-shared.puml](docs/diagrams/module-shared.puml)

---

## Частина C. Порівняння та аналіз результатів

### Крок C1. Повторний замір вартості зв'язності ($Y_B$ проти $Y_A$)
Виконано ту саму зміну вимоги (`ledger_entries.amount_minor`: `BIGINT` → `NUMERIC(19,4)` / `BigDecimal`):

```text
.../com/acme/pay/ledger/internal/LedgerEntryEntity.java      |  9 +++++----
.../com/acme/pay/ledger/internal/LedgerEntryRepository.java  |  3 ++-
.../java/com/acme/pay/ledger/internal/LedgerService.java     | 13 +++++++------
.../resources/db/migration/ledger/V1_3__ledger_init.sql      |  2 +-
4 files changed, 15 insertions(+), 12 deletions(-)
```

* **`Y_B = 4` файли** (проти `Y_A = 5` у моноліті). Усі правки локалізовані всередині модуля `ledger`; `MerchantController` та інші модулі не зачеплені завдяки контракту `LedgerApi`. Після вимірювання зміну відкочено (`git restore .`).

### Крок C1. Порівняння навантажувального тесту (`k6`, `50 VUs`, `60s`, `latency = 2000 мс`, пул = `10`)
Для зіставності у `02-modular-monolith` застосовано ту саму правку `tok_slow_${__VU}_${__ITER}` (коміт `Part C: support unique tok_slow tokens for load test`).

| Метрика | Моноліт (`01-monolith`, A3) | Модульний моноліт (`02-modular-monolith`, C1) |
| :--- | :---: | :---: |
| Усього запитів | `340` (`1m09.0s`) | `340` (`1m08.9s`) |
| Помилки HTTP | `0.00%` (`340/340` → `201`) | `0.00%` (`340/340` → `201`) |
| Throughput (`req/s`) | `4.93` (`4.927838/s`) | `4.94` (`4.935703/s`) |
| `min` | `2.01s` | `2.01s` |
| `avg` | `9.54s` | `9.52s` |
| `med` | `10.12s` | `10.09s` |
| `p(90)` | `10.23s` | `10.17s` |
| `p(95)` | `18.21s` | `10.25s` |
| `max` | `26.35s` | `26.31s` |

**Пояснення результату:** обидві архітектури впираються в одну й ту саму фізичну межу за законом Літтла ($10 / 2.0\text{ с} = 5.0\text{ req/s}$). Модуляризація всередині одного JVM-процесу не прибирає утримання з'єднання БД на час синхронного очікування зовнішнього провайдера. Нижчий `p(95)` у повторному прогоні (`10.25s` проти `18.21s`) за майже однакового `max` (`26.31s` проти `26.35s`), ймовірно, пояснюється коливанням черги HikariCP під високою конкуренцією, а не зростанням реальної пропускної здатності.

---

## Оцінка кандидатів на виділення в мікросервіси

| Модуль | Вхідні синхронні залежності | Дані | Взаємодія | Порядок виділення | Основні ризики та примітки |
| :--- | :--- | :--- | :--- | :---: | :--- |
| **notifications** | `0` | `notifications.notification_log` | Подієва (асинхронна) | 1 | Мінімальний ризик, допустима eventual consistency, не блокує оплату |
| **provider** | `1` (`payments` → `ProviderApi`) | Stateless | Синхронний зовнішній I/O | 2 | Ізоляція таймаутів, ретраїв і circuit breaker; сама по собі не вирішує утримання JDBC-з'єднань |
| **fraud** | `1` (`payments` → `FraudApi`) | `fraud.fraud_decisions` | Синхронна в гарячому шляху | 3 | Потрібні жорсткі SLA по затримці й fallback-політика |
| **reporting** | Read API + слухач подій | `reporting.daily_merchant_stats` | Подієва (проекція) | 4 | Затримка оновлення денних звітів, потрібні ідемпотентні обробники |
| **ledger** | `1` (`payments` → `LedgerApi`) | `ledger.ledger_entries` | Подієва / синхронна | 5 | Високий ризик: втрата спільної ACID-транзакції вимагатиме Transactional Outbox і Saga |
| **payments** | Оркестратор | `payments.payments` | REST API + події | Ядро | Залишається ядром системи |

---

## Архітектурні рішення (ADR)

### ADR-001. Перехід до модульного моноліту з автоматичним контролем меж
* **Статус:** Прийнято
* **Контекст:** У package-by-layer моноліті пакет `service` має прямі імпорти `entity` (`10`), `repository` (`8`) і `provider` (`1`), $X_A = 4/5$, а зміна типу суми у леджері зачепила REST-контролер ($Y_A = 5$).
* **Рішення:** Перейти до package-by-module (`com.acme.pay.<module>`) із публічними API-контрактами й закритими пакетами `internal`, закріпивши межі тестами Spring Modulith (`ModularityTests`) та ArchUnit (`ArchitectureRules`) у Maven-збірці.
* **Наслідки:** Порушення меж автоматично виявляються тестами (підтверджено у кроці B6), а зміни локалізуються всередині модуля ($Y_B = 4$ у `ledger`). Плата — більша кількість файлів та підтримка інтерфейсів між модулями.

### ADR-002. Логічна ізоляція даних за схемами PostgreSQL у межах одного інстансу
* **Статус:** Прийнято
* **Контекст:** Потрібна чітка власність на дані між модулями та підготовка до можливого виносу сервісів без передчасної складності розподілених транзакцій.
* **Рішення:** Використовувати окремі схеми PostgreSQL (`payments`, `fraud`, `ledger`, `reporting`, `notifications`) та модульні Flyway-міграції на одному кластері PostgreSQL `16.16`.
* **Наслідки:** Полегшується контроль володіння таблицями та майбутнє фізичне розділення БД; водночас зберігаються спільні ACID-транзакції та єдиний пул HikariCP (`10` з'єднань).

### ADR-003. Відкласти розподіл на мікросервіси до усунення вузьких місць усередині транзакцій
* **Статус:** Прийнято
* **Контекст:** Навантажувальні вимірювання `k6` показали фактично однакову стелю пропускної здатності (`4.93` проти `4.94 req/s`) через утримання з'єднання БД під час синхронного виклику провайдера (`2000 мс`).
* **Рішення:** Залишити модульний моноліт на поточному етапі. Пріоритетні наступні кроки: винести `ProviderApi` за межі `@Transactional`, додати тайм-аути / circuit breaker та перевести публікацію подій на асинхронний Outbox.
* **Наслідки:** Уникаємо передчасних витрат на Saga, мережеву затримку та експлуатацію кількох сервісів, зберігаючи чисті межі для подальшого виділення.

---

## Висновки
1. Модульний моноліт зменшив радіус змін ($Y_B = 4$ усередині `ledger` проти $Y_A = 5$ із виходом у контролер у моноліті) та зафіксував межі модулів автоматичними тестами `ModularityTests` і `ArchitectureRules` (крок B6).
2. Переструктуризація пакетів сама по собі не підвищує пропускну здатність за I/O-обмеження: обидві версії (`4.93` та `4.94 req/s`) уперлися в межу за законом Літтла ($10 / 2.0\text{ с} = 5.0\text{ req/s}$).
3. Вихідний шаблон звіту збережено у `docs/REPORT.template.md`.

---
## Додаток: скріншоти

### 1 screenshot
![1 screenshot](docs/screenshots/1%20screenshot.png)

### A2_dependency_matrix.png
![A2_dependency_matrix.png](docs/screenshots/A2_dependency_matrix.png.png)

### B6_boundary_violation.png
![B6_boundary_violation.png](docs/screenshots/B6_boundary_violation.png.png)

### B7_modular_tests
![B7_modular_tests](docs/screenshots/B7_modular_tests.png)

### C1_diff_modular.png
![C1_diff_modular.png](docs/screenshots/C1_diff_modular.png.png)

### C1_k6_modular.png
![C1_k6_modular.png](docs/screenshots/C1_k6_modular.png.png)
