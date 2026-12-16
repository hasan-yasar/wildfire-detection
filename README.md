# Early Wildfire Smoke and Flame Detection: Backend

Spring Boot backend of a graduation project that watches camera feeds for smoke and flames and alerts people on their phones.

A YOLO model, running as a separate Flask service, analyses four cameras. This backend polls the model every second, stores each new alarm with a photo, sends a push notification, and serves the data and live video to the mobile app.

**Mobile app:** [wildfire-mobile](https://github.com/hasan-yasar/wildfire-mobile) (Flutter, Android)

## How it works

```mermaid
flowchart LR
    M["Detection model<br/>(YOLO + Flask)"] -- "status, photos, video" --> B["This backend<br/>(Spring Boot)"]
    B <--> D[("PostgreSQL")]
    B -- "REST API, live video" --> A["Mobile app<br/>(Flutter)"]
    B -- "new alarm" --> F["Firebase Cloud<br/>Messaging"]
    F -- "push notification" --> A
```

1. The poller asks the model for the state of all cameras once per second.
2. When a camera switches from normal to alarm, one alert is saved and its photo is downloaded.
3. After the database commit, a push notification goes to the devices of all active users.
4. An operator opens the alert in the app and marks it as acknowledged or as a false alarm.

## Features

- **Alerts:** paged list with status filter, photos, status workflow, deletion by admins
- **Live video:** MJPEG relay with a single connection per camera to the model, however many people are watching
- **Push notifications:** Firebase Cloud Messaging, with a per-camera cooldown against notification floods
- **Statistics:** detections per day and per camera, false alarm rate, detection and response times
- **Accounts:** `ADMIN` and `OPERATOR` roles, sign-up by invite code, password change, admin-issued reset codes

## Tech stack

Java 21 · Spring Boot 4.1 · Spring Security (JWT) · Spring Data JPA / Hibernate · PostgreSQL 17 · Flyway · Firebase Admin SDK · Maven · Docker Compose

## Getting started

You need JDK 21 or newer, Docker, and Python 3 if you want to use the mock model.

**1. Create a `.env` file** in the project root. It is ignored by Git and must never be committed.

```properties
DB_PASSWORD=choose-a-password
ADMIN_USERNAME=admin
ADMIN_PASSWORD=at-least-12-characters
JWT_SECRET=base64-key-of-at-least-32-bytes
```

| Variable | Purpose |
|---|---|
| `DB_PASSWORD` | Password of the PostgreSQL container |
| `ADMIN_USERNAME`, `ADMIN_PASSWORD` | First admin account, created only when there are no users yet |
| `JWT_SECRET` | Signing key for access tokens. Generate one with `openssl rand -base64 32` |
| `FIREBASE_CREDENTIALS_PATH` | Optional. Path to a Firebase service account file kept outside the repository. Without it the app runs with push notifications disabled |

**2. Start the database:**

```bash
docker compose up -d
```

**3. Run the backend:**

```bash
./mvnw spring-boot:run
```

Flyway creates the tables on the first start. Check that the server is up:

```bash
curl http://localhost:8080/api/ping
```

### Running without the real model

By default the backend connects to the hosted model. For offline development, start the mock server, which speaks the same API:

```bash
python3 tools/mock_flask.py
```

Then add these lines to `.env` and restart the backend. Set the time zone to that of your own computer:

```properties
flask.base-url=http://localhost:5050
flask.time-zone=Europe/Istanbul
```

Trigger an alarm on camera 3, then clear it:

```bash
curl -X POST http://localhost:5050/mock/fire/3
curl -X POST http://localhost:5050/mock/clear/3
```

## API overview

Send the access token as `Authorization: Bearer <token>`. Errors use the Problem Details format (RFC 9457).

| Endpoint | Access | Description |
|---|---|---|
| `GET /api/ping` | Public | Health check |
| `POST /api/auth/login`, `/refresh`, `/logout` | Public | Session handling |
| `POST /api/auth/register` | Public | Sign up with an invite code |
| `POST /api/auth/reset-password` | Public | Set a new password with a reset code |
| `POST /api/auth/change-password` | Signed in | Change your own password |
| `GET /api/auth/me` | Signed in | Current user |
| `GET /api/cameras` | Signed in | Cameras with their live state |
| `GET /api/cameras/{id}/stream` | Signed in | Live MJPEG video |
| `GET /api/alerts`, `/{id}`, `/{id}/image` | Signed in | Alert list, details and photo |
| `GET /api/alerts/summary`, `/stats` | Signed in | Summary and statistics |
| `PATCH /api/alerts/{id}/status` | Signed in | Acknowledge or mark as false alarm. Only admins can reopen |
| `DELETE /api/alerts` | Admin | Delete alerts and their photos |
| `PUT`, `DELETE /api/devices` | Signed in | Register or remove a device for push notifications |
| `GET`, `POST /api/users`, `PATCH`, `DELETE /api/users/{id}` | Admin | User management |
| `POST /api/users/{id}/reset-code` | Admin | Create a password reset code |
| `GET`, `POST /api/invites`, `DELETE /api/invites/{id}` | Admin | Invite codes |

## Security

- Access tokens last 15 minutes. Refresh tokens are replaced on every use, and reusing an old one closes that session.
- Passwords are hashed with BCrypt. Refresh tokens, invite codes and reset codes are stored only as SHA-256 hashes.
- Repeated failed sign-ins lock the account for a short time and are also limited per IP address.
- Disabling a user or changing a password ends the affected sessions right away.

## Project structure

```
src/main/java/com/coreAI/wildfire/
  alert/         alerts, status workflow, statistics, deletion
  auth/          sign-in, refresh tokens, registration, passwords
  camera/        cameras and their live state
  common/        shared helpers and error handling
  device/        phones registered for push notifications
  flask/         client and poller for the detection model
  image/         alert photo storage
  invite/        invite codes
  notification/  push notifications
  security/      JWT and access rules
  stream/        live video relay
  user/          user management
src/main/resources/db/migration/   Flyway migrations
tools/                             mock model server
```

## Tests

`./mvnw test` runs everything. It starts the full application, so the database must be running and `.env` must exist. The unit tests need neither:

```bash
./mvnw test -Dtest='UsernameGeneratorTest,MjpegParserTest'
```

## Limitations

- Built to run as a single server: rate limits, viewer limits and notification cooldowns are kept in memory.
- Push notifications go to every active user. There is no per-camera subscription.
- This is a student project and is not a certified fire safety system.
