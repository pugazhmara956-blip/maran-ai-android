# Build from the repo root:  docker build -f deployment/docker/Dockerfile -t kurama-backend .
FROM python:3.13-slim

ENV PYTHONUNBUFFERED=1
WORKDIR /app

COPY backend/requirements.txt /app/backend/requirements.txt
RUN pip install --no-cache-dir -r /app/backend/requirements.txt

# memory.py finds database/schema.sql two levels above backend/kurama, so keep this layout.
COPY backend /app/backend
COPY database /app/database

WORKDIR /app/backend
EXPOSE 8000
CMD ["uvicorn", "kurama.api:make_app", "--factory", "--host", "0.0.0.0", "--port", "8000"]
