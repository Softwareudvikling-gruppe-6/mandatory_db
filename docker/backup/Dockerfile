FROM mysql:9.7.2

COPY backup.sh /usr/local/bin/backup.sh
COPY restore.sh /usr/local/bin/restore.sh
COPY schedule.sh /usr/local/bin/schedule.sh

RUN chmod 755 /usr/local/bin/backup.sh /usr/local/bin/restore.sh /usr/local/bin/schedule.sh

USER mysql

ENTRYPOINT ["/usr/local/bin/backup.sh"]
