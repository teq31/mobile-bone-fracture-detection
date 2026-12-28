# Deployment (Lab 8)

The app runs on a Linux server with Docker Compose, from the image published to
`ghcr.io` by the CD workflow. Deployment is triggered from GitHub Actions
(`.github/workflows/deploy.yml`), manually via "Run workflow".

## One-time server setup

1. Create a Linux VM with at least 2 GB RAM (the ONNX model needs memory).
   Azure (GitHub Student Pack) or Oracle Cloud Always Free. Open ports 22 and
   8080.

2. Install Docker on the VM:

   ```
   curl -fsSL https://get.docker.com | sh
   ```

3. Create the deploy folder:

   ```
   mkdir -p ~/bonefracture
   ```

## GitHub Secrets

Set these in the repository (Settings -> Secrets and variables -> Actions).
Never put them in the code.

| Secret | What it is |
|---|---|
| `DEPLOY_HOST` | server public IP or hostname |
| `DEPLOY_USER` | SSH user (e.g. `azureuser`) |
| `DEPLOY_SSH_KEY` | private SSH key for that user |
| `DB_PASSWORD` | database password |
| `JWT_SECRET` | JWT signing secret, 32+ characters |
| `ADMIN_EMAIL` | first administrator email |
| `ADMIN_PASSWORD` | first administrator password |
| `GHCR_TOKEN` | token that can pull from ghcr.io |

## Deploy

GitHub -> Actions -> "Deploy" -> Run workflow. Optional `image_tag` input
(`latest` by default, or a commit SHA).

The workflow copies `docker-compose.prod.yml` to the server, writes `.env` from
the secrets, logs in to ghcr.io, runs `docker compose pull` and
`up -d`, then polls `http://<host>:8080/actuator/health` until it reports `UP`
(or fails the run).

## Done when

`http://<host>:8080/actuator/health` answers `UP` from outside the server (for
example from a phone on mobile data).

## Logs

The backend logs are kept across restarts by the Docker json-file driver with
rotation (`max-size: 10m`, `max-file: 5` in `docker-compose.prod.yml`), so a
restart or a crash does not lose them, and they cannot fill the disk.

Follow the logs on the server:

```
docker compose -f docker-compose.prod.yml logs -f backend
```

Only the MOP monitor lines (analysis pipeline and analysis access):

```
docker compose -f docker-compose.prod.yml logs -f backend | grep MOP
```

## Still to do

- HTTPS in front of the app (reverse proxy such as Caddy with Let's Encrypt) is
  Ianis's part; until then the endpoint is plain HTTP.
- The CD workflow that builds and pushes the image to `ghcr.io` is Federica's
  part; this deploy assumes the image is already there.
