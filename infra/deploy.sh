#!/usr/bin/env bash
# Builds the application image, pushes it to ECR and creates/updates the CloudFormation stack.
# Creates billable AWS resources (ALB, Fargate task, RDS instance). Remove with: infra/destroy.sh
#
# Usage:  AWS_REGION=us-east-1 infra/deploy.sh
# Optional environment: STACK_NAME, BEDROCK_MODEL_ID, AI_CHAT_PROVIDER, CERTIFICATE_ARN, SKIP_TESTS
set -euo pipefail

STACK_NAME="${STACK_NAME:-healthdekho}"
REGION="${AWS_REGION:?Set AWS_REGION, for example AWS_REGION=us-east-1}"
BEDROCK_MODEL_ID="${BEDROCK_MODEL_ID:-anthropic.claude-opus-5-5}"
AI_CHAT_PROVIDER="${AI_CHAT_PROVIDER:-bedrock-converse}"
CERTIFICATE_ARN="${CERTIFICATE_ARN:-}"
SKIP_TESTS="${SKIP_TESTS:-false}"
REPO_NAME="${STACK_NAME}-app"
ROOT="$(cd "$(dirname "$0")/.." && pwd)"

ACCOUNT_ID="$(aws sts get-caller-identity --query Account --output text)"
REGISTRY="${ACCOUNT_ID}.dkr.ecr.${REGION}.amazonaws.com"
TAG="$(date +%Y%m%d%H%M%S)"
IMAGE_URI="${REGISTRY}/${REPO_NAME}:${TAG}"

echo "==> Account ${ACCOUNT_ID}, region ${REGION}, stack ${STACK_NAME}"

aws ecr describe-repositories --region "$REGION" --repository-names "$REPO_NAME" >/dev/null 2>&1 ||
  aws ecr create-repository --region "$REGION" --repository-name "$REPO_NAME" \
    --image-scanning-configuration scanOnPush=true >/dev/null

echo "==> Building and pushing ${IMAGE_URI}"
aws ecr get-login-password --region "$REGION" | docker login --username AWS --password-stdin "$REGISTRY"
docker build --platform linux/arm64 --build-arg "SKIP_TESTS=${SKIP_TESTS}" -t "$IMAGE_URI" "$ROOT"
docker push "$IMAGE_URI"

echo "==> Deploying CloudFormation stack (first run takes about 10-15 minutes, mostly RDS)"
aws cloudformation deploy \
  --region "$REGION" \
  --stack-name "$STACK_NAME" \
  --template-file "$ROOT/infra/healthdekho.yml" \
  --capabilities CAPABILITY_IAM \
  --no-fail-on-empty-changeset \
  --parameter-overrides \
    "ImageUri=${IMAGE_URI}" \
    "BedrockModelId=${BEDROCK_MODEL_ID}" \
    "AiChatProvider=${AI_CHAT_PROVIDER}" \
    "CertificateArn=${CERTIFICATE_ARN}"

aws cloudformation describe-stacks --region "$REGION" --stack-name "$STACK_NAME" \
  --query "Stacks[0].Outputs[?OutputKey=='ApplicationUrl'].OutputValue" --output text
