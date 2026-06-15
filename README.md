# ReviewPilot

GitHub bot that reviews pull requests automatically using Gemini AI. When a PR is opened or updated, it fetches the diff, sends it to Gemini, and posts a structured review comment with issues, suggestions, and a score.

## How it works

1. GitHub sends a webhook to `/api/webhook/github` when a PR is opened or updated
2. Service verifies the HMAC-SHA256 signature
3. Returns 200 OK immediately, hands off to async background thread
4. Background thread fetches the diff, chunks it if large, sends to Gemini
5. Gemini returns structured JSON review
6. Bot posts the review as a PR comment

The async part is important — GitHub times out webhooks at 10 seconds. Doing the Gemini call synchronously would hit that limit on any reasonably sized PR.

## Stack

- Java 21
- Spring Boot 3.2
- Gemini 2.5 Flash (free tier, ~1500 requests/day)
- Deployed on Render (free)

## Setup

You need three things: a GitHub token, a Gemini API key, and a webhook secret.

**GitHub token** — Settings → Developer settings → Personal access tokens → classic → `repo` scope

**Gemini key** — aistudio.google.com → Get API key (no card required)

**Webhook secret** — any random string, run `openssl rand -hex 32` if you want

```bash
git clone https://github.com/yourusername/reviewpilot
cd reviewpilot

export GITHUB_TOKEN=ghp_...
export WEBHOOK_SECRET=your_secret
export GEMINI_API_KEY=your_key

mvn clean package -DskipTests
java -jar target/reviewpilot-0.0.1-SNAPSHOT.jar
```

## Deploy to Render

Push to GitHub, connect on render.com as a Docker service, add the three env vars, deploy. Copy the Render URL for the next step.

## Configure webhook on GitHub

Repo → Settings → Webhooks → Add webhook
- URL: `https://your-app.onrender.com/api/webhook/github`
- Content type: `application/json`
- Secret: same as WEBHOOK_SECRET
- Events: Pull requests only

## Keep Render awake

Render free tier sleeps after 15 mins. Add a monitor on uptimerobot.com pointing to `https://your-app.onrender.com/api/health` every 10 minutes.

## Config

| Variable | What it is |
|---|---|
| `GITHUB_TOKEN` | GitHub PAT with repo scope |
| `WEBHOOK_SECRET` | HMAC secret, must match GitHub webhook config |
| `GEMINI_API_KEY` | From aistudio.google.com |

Optional in `application.yml`:
- `review.max-diff-chars` — max chars per chunk sent to Gemini (default 60000)
- `review.skip-files` — patterns to skip, e.g. lockfiles, minified JS

## Limitations

- No retry logic on Gemini 429s yet
- Large PRs get chunked and reviewed separately, summary is from first chunk
- Render free tier has cold starts if UptimeRobot isn't set up
