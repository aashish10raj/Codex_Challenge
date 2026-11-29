FROM postgres:16-alpine
# PostgreSQL sources non-executable init scripts on the first startup.
COPY --chmod=0644 dev/init-runtime.sh /docker-entrypoint-initdb.d/10-runtime.sh
