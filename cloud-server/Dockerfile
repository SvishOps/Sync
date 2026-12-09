FROM python:3.12-alpine

WORKDIR /app
RUN pip install --no-cache-dir websockets==13.1

COPY server.py /app/server.py

EXPOSE 8716
VOLUME ["/data"]

ENV SYNC_CLOUD_PORT=8716
ENV SYNC_CLOUD_DB=/data/sync_cloud.db

CMD ["python", "/app/server.py"]
