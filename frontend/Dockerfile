# syntax=docker/dockerfile:1
FROM node:22-alpine AS build
WORKDIR /app
COPY package.json package-lock.json ./
RUN npm ci --no-audit --no-fund
COPY . .
RUN npm run build

# Static files plus a reverse proxy for /api, so browser and API share one origin (refresh cookie).
FROM nginxinc/nginx-unprivileged:1.29-alpine
# Pull in OS security fixes released after the base image was built (found by the Trivy gate).
USER root
RUN apk upgrade --no-cache
USER 101
COPY nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=build /app/dist /usr/share/nginx/html
EXPOSE 8080
