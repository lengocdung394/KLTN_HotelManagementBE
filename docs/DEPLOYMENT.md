# Production deployment

The workflow in `.github/workflows/deploy.yml` runs backend tests on pull requests to `main`. A successful push to `main` builds and pushes the Backend and AI service images to Docker Hub, then deploys both to EC2. The AI image is built from the `main` branch of `tbozi/SenViet_AI_Service`.

Create these Docker Hub repositories before the first push:

- `<DOCKER_USERNAME>/hotelmanagement-be`
- `<DOCKER_USERNAME>/senviet-ai-service`

Create these GitHub Actions secrets in the Backend repository:

- `DOCKER_USERNAME`
- `DOCKER_PASSWORD` (prefer a Docker Hub access token)
- `EC2_HOST`
- `EC2_USER`
- `EC2_SSH_KEY`
- `EC2_KNOWN_HOSTS`

`EC2_KNOWN_HOSTS` should contain the verified SSH host key line(s) for the EC2 instance. Verify its fingerprint before saving it as a secret.

## EC2 setup

Install Docker Engine and the Docker Compose plugin, and ensure `EC2_USER` can run Docker commands without `sudo`. Create `~/senviet/.env` on EC2 before the first deployment, and restrict it to the EC2 user (`chmod 600 ~/senviet/.env`). Do not commit this file.

Required entries:

```dotenv
DOCKER_USERNAME=your-docker-hub-username
DB_HOST=your-postgresql-host
DB_PORT=5432
DB_NAME=hotelmanagement
DB_USERNAME=your-database-user
DB_PASSWORD=your-database-password
GEMINI_API_KEY=your-gemini-api-key
JWT_SECRET=your-long-random-jwt-secret
REFUND_ENCRYPTION_KEY=your-base64-encoded-32-byte-key
FRONTEND_URL=https://your-frontend-domain
# Required only for automatic PayOS bank-refund payouts
CLIENT_ID_CHI=your-payout-client-id
API_KEY_CHI=your-payout-api-key
CHECKSUM_KEY_CHI=your-payout-checksum-key
```

The PostgreSQL service runs in Compose; the existing `postgres_data` volume is retained across deployments. Do not run `docker compose down -v`, which would delete the database data. The AI service connects to this database using the same `DB_NAME`, `DB_USERNAME`, and `DB_PASSWORD`.

Generate `REFUND_ENCRYPTION_KEY` as a Base64-encoded 32-byte key and keep it stable; changing it makes previously encrypted refund bank details unreadable. The workflow deploys commit-specific image tags and also updates `latest`. Caddy publishes ports `80` and `443`; Backend, AI, and database ports stay private to the Compose network.

Automatic bank-refund payouts require valid PayOS payout credentials in the EC2 `.env`. If any of `CLIENT_ID_CHI`, `API_KEY_CHI`, or `CHECKSUM_KEY_CHI` is missing, automatic payout requests are rejected with the missing variable names; manual refunds remain available.

## Public API with Caddy

Create an `A` record for `api.senviet.tobo.id.vn` pointing to the EC2 public IPv4 address. Allow inbound TCP ports `80` and `443` in the EC2 security group so Caddy can receive traffic and obtain/renew its HTTPS certificate. Keep ports `8081`, `8085`, `8000`, and `5432` closed to inbound Internet traffic.

The deployment workflow copies `Caddyfile` to `~/senviet`; Caddy automatically provisions HTTPS and routes requests over the private Compose network: `/socket.io*` to Socket.IO (`backend:8085`), AI paths (`/ai*`, `/admin-ai*`, `/api/admin-ai*`, `/api/translate*`) to `ai-service:8000`, and all other paths to Backend (`backend:8081`).

Use the same origin for all Vercel FE service URLs, then redeploy:

- Staff FE: `VITE_API_URL`, `VITE_SOCKET_URL`, and `VITE_AI_SERVICE_URL` = `https://api.senviet.tobo.id.vn`
- Customer FE: `VITE_API_URL`, `VITE_SOCKET_URL`, and `VITE_AI_URL` = `https://api.senviet.tobo.id.vn`

On the 2 CPU / 2 GiB instance, container limits are 640 MiB / 0.9 CPU for Backend, 96 MiB / 0.05 CPU for Caddy, 640 MiB / 0.5 CPU for AI, and 384 MiB / 0.4 CPU for PostgreSQL (1,760 MiB and 1.85 CPU combined), leaving host resources available.
