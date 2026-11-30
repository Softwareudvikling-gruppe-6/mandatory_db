FROM swaggerapi/swagger-ui:v5.32.15
LABEL org.opencontainers.image.source=https://github.com/Softwareudvikling-gruppe-6/mandatory_db
COPY swagger-initializer.js /tmp/swagger-initializer.js
ENTRYPOINT ["/bin/sh", "-ec"]
CMD ["/docker-entrypoint.sh nginx -t && cp /tmp/swagger-initializer.js /usr/share/nginx/html/swagger-initializer.js && gzip -c /usr/share/nginx/html/swagger-initializer.js > /usr/share/nginx/html/swagger-initializer.js.gz && exec nginx -g 'daemon off;'"]
