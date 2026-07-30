# F1 Notification Bot

Telegram bot for Formula 1 schedules, race results, standings, circuits, and session reminders. Built with Spring Boot and the [OpenF1](https://openf1.org/) API.

## Features

- **Next Race** — upcoming GP with countdown and full weekend timetable
- **Live Weekend** — today’s sessions and status during a race weekend
- **Schedule** — season calendar (inline buttons); session times in your timezone
- **Results** — finished race classifications; Qualifying via inline action
- **Standings** — drivers’ and constructors’ championship (OpenF1 beta)
- **Circuits** — season circuits + length, year built, F1 race lap record
- **Reminders** — push alerts before Race / Qualifying / Sprint (configurable)
- **Auto results** — broadcast when session results appear
- **Settings** — timezone, notification toggles, favorite driver/team (highlighted with ⭐)

## Stack

| Component | Technology |
|-----------|------------|
| Runtime | Java 17, Spring Boot 3.3 |
| Bot | Telegram Bots 10.x (long polling) |
| Data | OpenF1 HTTP API (WebClient) |
| DB | PostgreSQL 16 + Spring Data JPA |
| Config | `application.yml` + `.env` (`springboot3-dotenv`) |

## Prerequisites

- Java 17+
- Maven Wrapper (`./mvnw`) or Maven 3.9+
- Docker (for PostgreSQL), or your own Postgres instance
- A Telegram bot token from [@BotFather](https://t.me/BotFather)

## Quick start

### 1. Start PostgreSQL

```bash
docker compose up -d
```

Postgres is mapped to host port **5434** (database `f1bot`, user/password `postgres`).

### 2. Configure environment

Create a `.env` file in the project root (gitignored):

```env
BOT_TOKEN=your_bot_token_from_botfather
BOT_USERNAME=your_bot_username

DB_URL=jdbc:postgresql://localhost:5434/f1bot
DB_USERNAME=postgres
DB_PASSWORD=postgres

SERVER_PORT=8081
REMINDER_MINUTES_BEFORE=15
JPA_DDL_AUTO=update
```

### 3. Run the app

```bash
./mvnw spring-boot:run
```

Or:

```bash
./mvnw -DskipTests package
java -jar target/f1-telegram-bot-0.0.1-SNAPSHOT.jar
```

Open the bot in Telegram and send `/start`.

## Bot menu

| Button | What it does |
|--------|----------------|
| `/start` | Register and show the main menu |
| **Next Race** | Next GP + countdown |
| **Live Weekend** | Current weekend session status |
| **Schedule** | Season list → weekend timetable / results |
| **Results** | Finished races → classification (+ Qualifying) |
| **Standings** | Drivers & constructors championship |
| **Circuits** | Circuit details |
| **Settings** | Timezone, reminders, favorites |

Race/circuit lists use **inline buttons** under the message so the reply keyboard stays compact and hideable.

## Configuration

| Variable | Default | Description |
|----------|---------|-------------|
| `BOT_TOKEN` | *(required)* | Telegram bot token |
| `BOT_USERNAME` | *(required)* | Bot username without `@` |
| `DB_URL` | `jdbc:postgresql://localhost:5434/f1bot` | JDBC URL |
| `DB_USERNAME` / `DB_PASSWORD` | `postgres` | Database credentials |
| `SERVER_PORT` | `8081` | HTTP port |
| `OPENF1_BASE_URL` | `https://api.openf1.org/v1` | OpenF1 API base |
| `REMINDER_MINUTES_BEFORE` | `15` | Minutes before session start for reminders |
| `JPA_DDL_AUTO` | `update` | Hibernate schema mode |

## Project layout

```
src/main/java/testTgbot/F1notification/
├── bot/           # Telegram handlers & keyboards
├── circuit/       # Circuit catalog & messages
├── config/        # Bot properties
├── notify/        # Reminder / results schedulers & sender
├── openf1/        # OpenF1 client, DTOs, race messages
└── user/          # Users, preferences, timezones
```

## Notes

- Times are shown in the user’s chosen timezone (default UTC).
- Circuit length / year built / lap record come from a local catalog keyed by OpenF1 `circuit_key`.
- Keep `BOT_TOKEN` only in `.env` — never commit it.

## License

Private / educational project — adjust as needed.
