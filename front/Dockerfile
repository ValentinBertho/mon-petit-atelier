FROM node:22-alpine AS build
WORKDIR /app
COPY package*.json ./
RUN npm ci
COPY . .
# Build local/Docker : apiUrl relatif (/api) proxyé par nginx vers le backend.
# Pour un build "prod cloud" classique : docker build --build-arg BUILD_CONFIG=production
ARG BUILD_CONFIG=docker
RUN npm run build -- --configuration ${BUILD_CONFIG}

FROM nginx:alpine
COPY --from=build /app/dist/front/browser /usr/share/nginx/html
COPY nginx.conf /etc/nginx/conf.d/default.conf
EXPOSE 80
CMD ["nginx", "-g", "daemon off;"]
