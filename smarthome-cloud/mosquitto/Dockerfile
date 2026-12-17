FROM eclipse-mosquitto:2.0
COPY entrypoint.sh /entrypoint.sh
COPY mosquitto.conf /mosquitto/config/mosquitto.conf
USER root
RUN chmod +x /entrypoint.sh && mkdir -p /mosquitto/dynamic
ENTRYPOINT ["/entrypoint.sh"]