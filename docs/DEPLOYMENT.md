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
COMPOSE_PROFILES=tunnel
CLOUDFLARE_TUNNEL_TOKEN=your-cloudflare-tunnel-token
```

The PostgreSQL service runs in Compose; the existing `postgres_data` volume is retained across deployments. Do not run `docker compose down -v`, which would delete the database data. The AI service connects to this database using the same `DB_NAME`, `DB_USERNAME`, and `DB_PASSWORD`.

Generate `REFUND_ENCRYPTION_KEY` as a Base64-encoded 32-byte key and keep it stable; changing it makes previously encrypted refund bank details unreadable. The workflow deploys commit-specific image tags and also updates `latest`. Compose publishes Backend ports `8081` and `8085`; keep AI port `8000` private to the Compose network.

## Cloudflare Tunnel

Create a remotely-managed tunnel in Cloudflare Zero Trust and add public hostnames for the AI service (`http://ai-service:8000`) and Socket.IO (`http://backend:8085`). Add its tunnel token to `~/senviet/.env` on EC2; do not commit or paste the token into chat. Setting `COMPOSE_PROFILES=tunnel` enables the `cloudflared` container during deployment.

Keep inbound ports `8000` and `8085` closed in the EC2 security group; Cloudflare Tunnel reaches both services over the Compose network. Set `VITE_SOCKET_URL` in both Staff FE and Customer FE Vercel projects to `https://<socket-public-hostname>` and redeploy them. The Staff FE's `VITE_AI_SERVICE_URL` and Customer FE's AI rewrite should use the AI public hostname. Replace the placeholders with hostnames created in Cloudflare; Quick Tunnels are temporary and only suitable for testing.

On the 2 CPU / 2 GiB instance, container limits are 640 MiB / 0.9 CPU for Backend, 640 MiB / 0.5 CPU for AI, 384 MiB / 0.4 CPU for PostgreSQL, and 96 MiB / 0.1 CPU for Cloudflare Tunnel (1,760 MiB and 1.9 CPU combined), leaving host resources available.
