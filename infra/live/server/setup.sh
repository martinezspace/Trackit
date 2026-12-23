#!/bin/bash
# Runs once, when the server is made. What TrackIt itself needs comes later, with scripts/deploy.sh.
set -euxo pipefail

dnf install -y docker
mkdir -p /usr/local/lib/docker/cli-plugins
curl -fsSL -o /tmp/compose https://github.com/docker/compose/releases/download/v5.8.1/docker-compose-linux-aarch64
echo "e169103deb35aa6633a78eca0a2a0658275d573dd689a33c839c71badfa00cce  /tmp/compose" | sha256sum -c
install -m 755 /tmp/compose /usr/local/lib/docker/cli-plugins/docker-compose

# Saves the server from running out of memory for a moment, such as while all services start
dd if=/dev/zero of=/swap bs=1M count=2048 status=none
chmod 600 /swap
mkswap /swap
echo '/swap none swap sw 0 0' >> /etc/fstab
swapon -a

# The disk with the database. It's attached a moment after the start, and formatted only when it's empty.
for _ in $(seq 60); do [ -e /dev/sdf ] && break; sleep 5; done
blkid /dev/sdf || mkfs.xfs /dev/sdf
mkdir -p /data
echo "UUID=$(blkid -s UUID -o value /dev/sdf) /data xfs defaults,nofail 0 2" >> /etc/fstab
systemctl daemon-reload
mount /data
# Without the disk, Docker would start an empty database on the wrong one
mkdir -p /etc/systemd/system/docker.service.d
printf '[Unit]\nRequiresMountsFor=/data\n' > /etc/systemd/system/docker.service.d/data.conf
systemctl daemon-reload
systemctl enable --now docker
mkdir -p /opt/trackit
touch /opt/trackit/ready
