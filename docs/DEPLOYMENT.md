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
```

The PostgreSQL service runs in Compose; the existing `postgres_data` volume is retained across deployments. Do not run `docker compose down -v`, which would delete the database data. The AI service connects to this database using the same `DB_NAME`, `DB_USERNAME`, and `DB_PASSWORD`.

Generate `REFUND_ENCRYPTION_KEY` as a Base64-encoded 32-byte key and keep it stable; changing it makes previously encrypted refund bank details unreadable. The workflow deploys commit-specific image tags and also updates `latest`. Compose publishes Backend ports `8081` and `8085`, and AI port `8000`; allow only required inbound traffic in the EC2 security group.

On the 2 CPU / 2 GiB instance, container limits are 640 MiB / 0.9 CPU for Backend, 640 MiB / 0.5 CPU for AI, and 384 MiB / 0.4 CPU for PostgreSQL (1,664 MiB and 1.8 CPU combined), leaving host resources available.
