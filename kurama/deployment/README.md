# deployment/

- `docker/Dockerfile`: backend image. Build from the repo root: `docker build -f deployment/docker/Dockerfile -t kurama-backend .`
- CI lives at `.github/workflows/ci.yml` (GitHub only reads workflows from that folder). It runs the backend tests and the Android debug build.
