# Strata – Backend

![Java](https://img.shields.io/badge/-Java-007396?style=for-the-badge&logo=coffeescript&logoColor=white)
![Spring](https://img.shields.io/badge/-Spring-6DB33F?style=for-the-badge&logo=spring&logoColor=white)
![MongoDB](https://img.shields.io/badge/MongoDB-4EA94B?style=for-the-badge&logo=mongodb&logoColor=white)
![Docker](https://img.shields.io/badge/Docker-2496ED?style=for-the-badge&logo=docker&logoColor=white)

This repository contains the Backend of the Strata system. It analyzes the Git history of a repository,
combines it with structural metrics and exposes the results via a REST API and WebSocket.

Static code analysis with SonarQube is optional. Without it, the backend returns only the behavioral
analysis computed from Git.

## 🐳 Running with Docker

Requirements: [Docker](https://docs.docker.com/get-docker/) with Docker Compose.

### 1. Create the `.env` file

```bash
cp .env.example .env
```

The example values work for local development. Before exposing the application anywhere,
change the MongoDB password and generate a new `JWT_SECRET` (`openssl rand -base64 128`).

### 2. Start the services

Without SonarQube (Git analysis only):

```bash
docker compose up -d
```

With SonarQube (Git analysis + static code analysis):

```bash
docker compose --profile sonar up -d
```

To start SonarQube every time without the `--profile` flag, uncomment `COMPOSE_PROFILES=sonar` in `.env`.

SonarQube needs about a minute to start. Analyses started before it is ready skip static analysis.

### 3. Open the application

| Service                | URL                                              |
| :--------------------- | :----------------------------------------------- |
| Backend API            | `http://localhost:8080/api`                      |
| Swagger documentation  | `http://localhost:8080/api/swagger-ui.html`      |
| SonarQube (if enabled) | `http://localhost:9000`                          |
| MongoDB                | `mongodb://localhost:27017` (this computer only) |

The frontend is a separate project and runs at `http://localhost:4200`.

### Useful commands

```bash
docker compose logs -f backend               # follow backend logs
docker compose --profile sonar stop sonar    # stop only SonarQube
docker compose up -d --build backend         # rebuild after code changes
docker compose --profile sonar down          # stop everything
docker compose --profile sonar down -v       # stop everything and delete all data
```

## 🔍 SonarQube

The `docker-compose.yml` pins SonarQube Community Build `26.10`, the last version that bundles the
Rust, Ruby and Scala analyzers. Newer versions dropped them, so do not upgrade without checking
the list of bundled plugins.

The backend logs in to SonarQube as `admin` / `admin` and generates its own access token.
If you change the admin password in the SonarQube UI, set `SONAR_PASSWORD` (or a ready
`SONAR_TOKEN`) in `.env`.

When SonarQube is not running, the backend logs a single warning and continues with Git analysis only.

## ⚙️ Configuration

The backend is configured with environment variables. In Docker, secrets come from `.env`
and the remaining values are set in `docker-compose.yml`.

### `.env`

| Variable           | Description                                               |
| :----------------- | :-------------------------------------------------------- |
| `MONGO_USERNAME`   | MongoDB root user, used by both MongoDB and the backend.  |
| `MONGO_PASSWORD`   | MongoDB root password.                                    |
| `JWT_SECRET`       | Secret key for signing JWTs (`openssl rand -base64 128`). |
| `COMPOSE_PROFILES` | Set to `sonar` to start SonarQube by default.             |

### Required

| Variable      | Description                                                              |
| :------------ | :----------------------------------------------------------------------- |
| `MONGODB_URI` | MongoDB connection string. In Docker it is built from the `.env` values. |
| `JWT_SECRET`  | Secret key for signing JWTs.                                             |

### Optional

**General:**

| Variable                                | Default                     | Description                                         |
| :-------------------------------------- | :-------------------------- | :-------------------------------------------------- |
| `MONGODB_DATABASE`                      | `strata`                    | MongoDB database name.                              |
| `HOST_BASE_URL`                         | `http://localhost:8080/api` | Base URL of the backend API.                        |
| `CORS_ALLOWED_ORIGINS`                  | `http://localhost:4200/`    | Frontend origins allowed by CORS.                   |
| `LOGGING_LEVEL`                         | `INFO`                      | Application logging level.                          |
| `PROJECT_BASE_DIRECTORY`                | `/tmp/strata`               | Directory for cloned repositories.                  |
| `REPOSITORIES_MIN_FREE_SPACE_GB`        | `20`                        | Minimum free disk space (GB) required for analysis. |
| `REPOSITORIES_CLEANUP_STRATEGY`         | `LEAST_RECENTLY_USED`       | How old repositories are removed to free space.     |
| `CLONE_MONITORING_INTERVAL_PERCENTAGE`  | `20`                        | Progress step (%) reported while cloning.           |
| `UPDATE_MONITORING_INTERVAL_PERCENTAGE` | `50`                        | Progress step (%) reported while updating.          |
| `ANALYSIS_SESSION_RETENTION_HOURS`      | `48`                        | How long analysis session results are kept.         |

**SonarQube:**

| Variable                 | Default                 | Description                                   |
| :----------------------- | :---------------------- | :-------------------------------------------- |
| `SONAR_HOST_URL`         | `http://localhost:9000` | SonarQube URL.                                |
| `SONAR_LOGIN`            | `admin`                 | SonarQube user used to generate a token.      |
| `SONAR_PASSWORD`         | `admin`                 | Password of that user.                        |
| `SONAR_TOKEN`            | -                       | Ready access token (skips generating one).    |
| `SONAR_SCANNER_PATH`     | `sonar-scanner`         | Path to the SonarScanner CLI.                 |
| `SONAR_LOG_SONAR_OUTPUT` | `false`                 | Write SonarScanner output to the backend log. |

**Cookies:**

| Variable           | Default     | Description                                          |
| :----------------- | :---------- | :--------------------------------------------------- |
| `COOKIE_SECURE`    | `false`     | Send cookies over HTTPS only (`true` in production). |
| `COOKIE_DOMAIN`    | `localhost` | Cookie domain.                                       |
| `COOKIE_SAME_SITE` | `Lax`       | SameSite policy for session cookies.                 |

**Google (optional, set in `.env`):**

| Variable                         | Description                                                                               |
| :------------------------------- | :---------------------------------------------------------------------------------------- |
| `GOOGLE_CLIENT_ID`               | OAuth2 client ID for Google login.                                                        |
| `GOOGLE_CLIENT_SECRET`           | OAuth2 client secret.                                                                     |
| `LOGIN_REDIRECT_URL`             | Frontend URL to redirect to after login.                                                  |
| `GOOGLE_PROJECT_ID`              | Google Cloud project ID, used to translate issue messages.                                |
| `GOOGLE_APPLICATION_CREDENTIALS` | Path to the Google Cloud service account key. Without it, issue messages stay in English. |

## 💻 Running from the IDE

Requirements: Java 25, Maven, Git, and for full analysis also `cloc`, `lizard`, Node.js and SonarScanner CLI
(see the `Dockerfile` for the exact list).

1. Start only the databases: `docker compose up -d mongodb` (add `--profile sonar` and `sonar` for SonarQube).
2. Set at least `MONGODB_URI=mongodb://root:secret@localhost:27017/strata?authSource=admin` and `JWT_SECRET`,
   either as environment variables or in `src/main/resources/.env.properties` (ignored by Git).
3. Run the application: `./mvnw spring-boot:run`.
