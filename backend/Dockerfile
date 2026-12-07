FROM python:3.11-slim
WORKDIR /srv
COPY requirements-selfhost.txt .
RUN pip install --no-cache-dir -r requirements-selfhost.txt
COPY server.py clerk_auth.py ./
ENV PORT=8001
CMD ["sh", "-c", "uvicorn server:app --host 0.0.0.0 --port ${PORT}"]
