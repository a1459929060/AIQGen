# syntax=docker/dockerfile:1
# ============ 构建阶段：Vite 打包 ============
FROM node:20-alpine AS build
WORKDIR /app

COPY package*.json ./
RUN npm install --no-audit --no-fund

COPY . .
RUN npm run build

# ============ 运行阶段：Nginx 托管静态资源并反代 API ============
FROM nginx:1.27-alpine
COPY nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=build /app/dist /usr/share/nginx/html

EXPOSE 80
