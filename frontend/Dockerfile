FROM node:24-alpine AS build
WORKDIR /build
COPY package.json package-lock.json ./
RUN npm ci --no-audit --no-fund
COPY . .
ENV VITE_API_URL=/api
RUN npm run build

FROM nginx:1.28-alpine
ENV PORT=8080 BACKEND_UPSTREAM=http://backend:8080 NGINX_ENVSUBST_FILTER="^(PORT|BACKEND_UPSTREAM)$"
COPY --from=build /build/dist/ /usr/share/nginx/html/
COPY nginx.conf.template /etc/nginx/templates/default.conf.template
EXPOSE 8080
