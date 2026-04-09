# Dark Matter (Java / Maven)

This project lives at **`/home/marco/code/dark-matter-java`** (not under `dark-matter-node`).

Dark Matter is a Spring Boot web app with Thymeleaf templates and the LaunchDarkly Java server SDK. It mirrors the behavior of the original Flask `dark-matter` app and the `dark-matter-node` port: name-only login, compass navigation across four pages, the same feature flags, and the same LaunchDarkly custom events for metrics.

## Overview (behavior)

- **Login**: Enter your **name** only (no password). The name is used as the LaunchDarkly context name (`user-{name}`).
- **Navigation**: After login you land on **Upper Left**. You move with **Up / Down / Left / Right** across:
  - Upper Left → Right: Upper Right; Down: Lower Left  
  - Upper Right → Left: Upper Left; Down: Lower Right  
  - Lower Left → Right: Lower Right; Up: Upper Left  
  - Lower Right → Up: Upper Right; Left: Lower Left  
- **From page**: Each corner page shows where you came from.
- **Logout**: Clears the HTTP session and returns to login.
- **Compass metrics**: Navigation uses `GET /nav/go/{direction}` so the server can emit `nav_click_*` events.
- **Nav-area theme**: When the **`MAM_DARK_MODE`** flag is on, a light/dark toggle applies only to the navigation area (banner unchanged); preference is stored in `localStorage`.

## Feature flags (LaunchDarkly)

| Flag | Type | Effect |
|------|------|--------|
| `MAM_ABOUT` | boolean | Shows **About** in the banner and allows `/about`. If off, `/about` redirects to Upper Left. |
| `MAM_BG_COLOR` | string | Banner background color (HTML color names; default `white`). |
| `MAM_TOGGLE_CASE` | boolean | Shows the **switch→CASE** button and emits `nav_case_toggle_clicked`. |
| `MAM_DARK_MODE` | boolean | Shows the nav-area light/dark toggle and emits `ui_color_mode`. If off, nav stays light and the server reports `light` once per session. |
| `MAM_INLINE_ABOUT` | boolean | Renders About content below the compass on corner pages and POSTs load time for the `inline_about` metric. |

Custom events match the other ports: `nav_click_*`, `nav_case_toggle_clicked`, `ui_color_mode`, `inline_about` (with metric value).

## Prerequisites and environment variables

### Prerequisites

- **JDK 21** (matches Spring Boot parent and Dockerfile)
- **Maven 3.9+** (to build and run locally)
- Optional: **Docker** (to build/run the container)
- Optional: LaunchDarkly **server-side SDK key**

### Environment variables

| Variable | Required | Description |
|----------|----------|-------------|
| `LAUNCHDARKLY_SDK_KEY` | No | LaunchDarkly server SDK key. If unset, flags default to off / `white` and events are not sent. |
| `PORT` | No | HTTP port (default **5000**, same as the other apps). |
| `SECRET_KEY` | No | Not used in this demo (sessions use the default Spring cookie setup). You can add Spring Security later and wire this to session/crypto configuration. |

## How to run

### Maven (local)

```bash
cd /home/marco/code/dark-matter-java
mvn -q -DskipTests spring-boot:run
```

Or package and run the JAR:

```bash
mvn -q -DskipTests package
java -jar target/dark-matter-java-1.0.0-SNAPSHOT.jar
```

Open `http://127.0.0.1:5000`.

With LaunchDarkly:

```bash
export LAUNCHDARKLY_SDK_KEY=...
mvn -q -DskipTests spring-boot:run
```

### Docker

```bash
cd /home/marco/code/dark-matter-java
docker build -t dark-matter-java .
docker run -p 5000:5000 -e LAUNCHDARKLY_SDK_KEY=... dark-matter-java
```

## Project layout

- `src/main/java/com/example/darkmatter/web/PageController.java` — routes, session, and page model.
- `src/main/java/com/example/darkmatter/ld/LaunchDarklyService.java` — SDK client, flag reads, and `track` / `trackMetric` calls.
- `src/main/resources/templates/` — Thymeleaf + Layout Dialect (`layouts/main.html`, `nav-corner.html`, `about.html`, `login.html`).

The same Python `scripts/evaluate_inline_page_load.py` from the Flask repo can be used against this app if you point `DARK_MATTER_BASE_URL` at this server (same paths and POST body shapes).
