# Formula 1 Telegram Notification & Schedule Bot

> A robust, real-time Telegram Bot built with **Java 17**, **Spring Boot 3.3**, **Spring RestClient**, and **PostgreSQL 16**. It tracks Formula 1 race calendars, live weekend sessions, driver/constructor standings, and delivers automated push alerts and session results using the [OpenF1 API](https://openf1.org/).

---

## Overview

**F1 Notification Bot** is an automated assistant designed for Formula 1 fans. It eliminates timezone confusion by converting race schedules into each user's local timezone, sends automated pre-session push reminders, and broadcasts session classifications as soon as official results become available.

---

## Features

- ** Next Race**: Displays the upcoming Grand Prix details, weekend timetable, and a dynamic countdown.
- ** Live Weekend**: Tracks session status (Practice, Qualifying, Sprint, Race) in real time during a race weekend.
- ** Season Schedule**: Interactive season calendar powered by Telegram inline keyboards. All session times automatically adapt to the user's configured timezone.
- ** Results & Standings**: Instant access to finished Grand Prix classifications, qualifying results, and real-time Drivers' and Constructors' championship standings.
- ** Circuit Catalog**: Detailed metadata for season circuits including circuit length, construction year, and official F1 race lap records.
- ** Automated Push Reminders**: Background scheduler triggers push notifications before Qualifying, Sprint, and Race sessions (e.g., 15 minutes prior).
- ** Auto Results Broadcast**: Automatically detects and broadcasts official session results to registered subscribers upon release.
- ** Custom User Settings**: Personalize timezones (e.g., `Asia/Tashkent`, `UTC`, `Europe/London`), toggle push notifications, and highlight favorite drivers or teams with a badge.

---

##  Architecture & Tech Stack

| Layer / Component | Technology | Description |
| :--- | :--- | :--- |
| **Language & Runtime** | **Java 17** | Modern Java features (Records, Pattern Matching, Text Blocks) |
| **Framework** | **Spring Boot 3.3.4** | Core backend application framework |
| **Telegram Integration** | **TelegramBots 10.x** | Modern Spring Boot Long-Polling starter (`telegrambots-springboot-longpolling-starter`) |
| **Data Integration** | **Spring RestClient** | Synchronous OpenF1 HTTP client with Caffeine response caching |
| **Database & ORM** | **PostgreSQL 16 + Spring Data JPA** | Relational storage for user profiles, preferences, timezones, and notification logs |
| **Scheduling Engine** | **Spring Scheduling (`@EnableScheduling`)** | Background jobs (`ReminderScheduler`, `ResultsBroadcastScheduler`) for push alerts |
| **Configuration** | `application.yml` + `.env` | Environment configuration via `springboot3-dotenv` |
| **Containerization** | **Docker & Docker Compose** | Isolated PostgreSQL service containerization |

---

## Project Structure

```
src/main/java/testTgbot/F1notification/
├── F1TelegramBotApplication.java   # Spring Boot entry point
├── bot/                            # Telegram handlers, updates router & inline keyboards
├── circuit/                        # Circuit metadata catalog & message formatting
├── config/                         # Application & bot configuration properties
├── notify/                         # Reminder schedulers, broadcast engines & loggers
├── openf1/                         # OpenF1 REST client, DTOs, & API parsers
└── user/                           # User entities, repositories, timezones & preference logic
```

---

##  Getting Started

### Prerequisites

- **Java 17** or higher
- **Maven 3.9+** (or use the included `./mvnw` wrapper)
- **Docker & Docker Compose** (for PostgreSQL database)
- A Telegram bot token obtained from [@BotFather](https://t.me/BotFather)

### 1. Clone & Setup Database

Run PostgreSQL container locally via Docker Compose:

```bash
docker compose up -d
```

*PostgreSQL will be exposed on port **5434** (database: `f1bot`, user/password: `postgres`).*

### 2. Configure Environment Variables

Create a `.env` file in the project root directory:

```env
BOT_TOKEN=your_telegram_bot_token
BOT_USERNAME=your_bot_username

DB_URL=jdbc:postgresql://localhost:5434/f1bot
DB_USERNAME=postgres
DB_PASSWORD=postgres

SERVER_PORT=8081
REMINDER_MINUTES_BEFORE=15
```

### 3. Build & Run

Flyway applies schema migrations on startup. For an existing bot database, it baselines the Hibernate-created schema and applies the remaining migrations.

Run the application using the Maven wrapper:

```bash
./mvnw spring-boot:run
```

Or build the runnable JAR package:

```bash
./mvnw clean package -DskipTests
java -jar target/f1-telegram-bot-0.0.1-SNAPSHOT.jar
```

Open Telegram, search for your bot, and send `/start` to launch the main menu.

---

## Telegram Bot Commands & Navigation

| Command / Button | Functionality |
| :--- | :--- |
| `/start` | Registers user profile and displays the main interactive menu |
| **Next Race** | Shows upcoming Grand Prix info and live countdown |
| **Live Weekend** | Displays current race weekend session statuses |
| **Schedule** | Interactive season calendar with custom timezone conversions |
| **Results** | Grand Prix classifications & Qualifying results |
| **Standings** | Drivers' & Constructors' Championship leaderboards |
| **Circuits** | Track facts, lap records, and circuit details |
| **Settings** | Configure Timezone, Push Reminders, and Favorite Driver/Team |

---

## License

Distributed for educational and personal project use.
