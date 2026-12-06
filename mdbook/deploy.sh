#!/usr/bin/env bash
set -euo pipefail

RSYNC_SSH="ssh -i ~/.ssh/id_rsa -o StrictHostKeyChecking=no"

rsync -avz --delete \
  -e "$RSYNC_SSH" \
  /home/otaku/pjDFKI/000_KnowledgeWork/githubATIC/mdbook/book/ \
  mschroeder@serv-4100.kl.dfki.de:/home/mschroeder/etc/www/demo/atic/mdbook/

echo "Deployed successfully to http://serv-4100.kl.dfki.de:8020/demo/atic/mdbook/"
