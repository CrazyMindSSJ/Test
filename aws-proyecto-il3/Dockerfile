# Etapa 1: Construcción de dependencias
FROM python:3.12-slim AS builder
WORKDIR /build
COPY app/requirements.txt .
RUN pip install --no-cache-dir --prefix=/install -r requirements.txt

# Etapa 2: Imagen final mínima y segura
FROM python:3.12-slim
WORKDIR /app

# Crear usuario sin privilegios (seguridad)
RUN useradd --create-home --shell /bin/bash appuser

COPY --from=builder /install /usr/local
COPY app/main.py .

USER appuser
EXPOSE 8080

HEALTHCHECK --interval=30s --timeout=3s --start-period=5s --retries=3 \
  CMD python -c "import urllib.request; urllib.request.urlopen('http://localhost:8080/health')" || exit 1

CMD ["gunicorn", "--bind", "0.0.0.0:8080", "--workers", "2", "main:app"]
