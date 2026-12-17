# Payment Platform — Лабораторна робота № 1

Дисципліна: «Архітектури та шаблони проєктування розподілених програмних систем» (F2 «Інженерія програмного забезпечення»).

## Структура
- `01-monolith/` — Етап 0 та Частина A (`package-by-layer`, єдина схема `public`).
- `02-modular-monolith/` — Частина B та C (`package-by-module`, Spring Modulith + ArchUnit, окремі схеми БД).
- `REPORT.md` — шаблон звіту (замініть placeholders `<...>` на ваші фактичні заміри, скріншоти та логи після запуску).

## Запуск тестів (потрібні JDK 21, Maven 3.9+ або `./mvnw`, та запущений Docker)
```bash
cd 01-monolith && mvn test
cd ../02-modular-monolith && mvn test
```
