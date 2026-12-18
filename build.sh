#!/bin/sh
set -eu
cd "$(dirname "$0")"
(cd frontend && npm ci && npm test && npm run build)
cd backend
rm -rf src/main/resources/static
cp -R ../frontend/dist src/main/resources/static
sh mvnw clean verify
cp target/ledger.jar ../ledger.jar
