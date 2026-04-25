#!/usr/bin/env bash
set -euo pipefail

namespace="${DOCKERHUB_NAMESPACE:-${1:-turou}}"
tag="${IMAGE_TAG:-${2:-latest}}"
platforms="${PLATFORMS:-linux/amd64,linux/arm64}"

if [[ -z "$namespace" || "$namespace" == "your-dockerhub-username" ]]; then
  echo "Set DOCKERHUB_NAMESPACE to your Docker Hub username or organization." >&2
  exit 1
fi

if ! docker info >/dev/null 2>&1; then
  echo "Docker is not running." >&2
  exit 1
fi

if ! docker buildx inspect icv-analysis-builder >/dev/null 2>&1; then
  docker buildx create --name icv-analysis-builder --use >/dev/null
else
  docker buildx use icv-analysis-builder
fi

docker buildx build \
  --platform "$platforms" \
  --tag "$namespace/icv-analysis-backend:$tag" \
  --push \
  ./backend

docker buildx build \
  --platform "$platforms" \
  --tag "$namespace/icv-analysis-backend-py:$tag" \
  --push \
  ./backend-py

docker buildx build \
  --platform "$platforms" \
  --tag "$namespace/icv-analysis-frontend:$tag" \
  --push \
  ./frontend

echo "Published:"
echo "  $namespace/icv-analysis-backend:$tag"
echo "  $namespace/icv-analysis-backend-py:$tag"
echo "  $namespace/icv-analysis-frontend:$tag"
