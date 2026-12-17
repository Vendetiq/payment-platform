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
