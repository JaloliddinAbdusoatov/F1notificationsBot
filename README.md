# F1 Notification Bot

Telegram bot for Formula 1 schedules, race results, and circuit information. Built with Spring Boot and the [OpenF1](https://openf1.org/) API.

## Features

- **Schedule** — current season Grand Prix list; pick a weekend for Practice / Qualifying / Race times (UTC)
- **Results** — finished races with classified positions and times
- **Circuits** — season circuits plus length, year built, and F1 race lap record (static catalog where OpenF1 has no data)
- **User registration** — `/start` stores the Telegram chat in PostgreSQL (for future reminders)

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

This starts Postgres on host port **5434** (database `f1bot`, user/password `postgres`). Port 5434 avoids clashes with a local Postgres on 5432.

### 2. Configure environment

Copy the example values into a `.env` file in the project root (the file is gitignored):

```env
BOT_TOKEN=your_bot_token_from_botfather
BOT_USERNAME=your_bot_username

DB_URL=jdbc:postgresql://localhost:5434/f1bot
DB_USERNAME=postgres
DB_PASSWORD=postgres

SERVER_PORT=8081
REMINDER_MINUTES_BEFORE=60
JPA_DDL_AUTO=update
```

### 3. Run the app

```bash
./mvnw spring-boot:run
```

Or build and run the JAR:

```bash
./mvnw -DskipTests package
java -jar target/f1-telegram-bot-0.0.1-SNAPSHOT.jar
```

Open the bot in Telegram and send `/start`.

## Bot commands & menu

| Action | What it does |
|--------|----------------|
| `/start` | Register the user and show the main menu |
| **Schedule** | Season race weekends → session timetable or results |
| **Results** | Finished races only → classification |
| **Circuits** | Circuit list → details (length, lap record, etc.) |
| **⬅️ Back** | Return to the main menu |

## Configuration

| Variable | Default | Description |
|----------|---------|-------------|
| `BOT_TOKEN` | *(required)* | Telegram bot token |
| `BOT_USERNAME` | *(required)* | Bot username without `@` |
| `DB_URL` | `jdbc:postgresql://localhost:5434/f1bot` | JDBC URL |
| `DB_USERNAME` / `DB_PASSWORD` | `postgres` | Database credentials |
| `SERVER_PORT` | `8081` | HTTP port (health / actuators if added) |
| `OPENF1_BASE_URL` | `https://api.openf1.org/v1` | OpenF1 API base |
| `REMINDER_MINUTES_BEFORE` | `60` | Minutes before race for reminders (when enabled) |
| `JPA_DDL_AUTO` | `update` | Hibernate schema mode (`validate` recommended in production) |

See `src/main/resources/application.yml` for the full property map.

## Project layout

```
src/main/java/testTgbot/F1notification/
├── bot/           # Telegram bot handler & keyboards
├── circuit/       # Circuit catalog & detail messages
├── config/        # Bot properties
├── openf1/        # OpenF1 WebClient, client, DTOs, race messages
└── user/          # JPA user registration
```

## Notes

- Session times from OpenF1 are shown in **UTC**.
- Circuit length / year built / lap record come from a local catalog keyed by OpenF1 `circuit_key`, because those fields are not in the API.
- Keep `BOT_TOKEN` only in `.env` — never commit it.

## License

Private / educational project — adjust as needed.
