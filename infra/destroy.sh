#!/usr/bin/env bash
# Deletes the stack (including the database and all its data) and the ECR repository.
set -euo pipefail
STACK_NAME="${STACK_NAME:-healthdekho}"
REGION="${AWS_REGION:?Set AWS_REGION}"

read -r -p "Delete stack '${STACK_NAME}' in ${REGION}, including its database? Type the stack name to confirm: " answer
[ "$answer" = "$STACK_NAME" ] || { echo "Cancelled."; exit 1; }

aws cloudformation delete-stack --region "$REGION" --stack-name "$STACK_NAME"
aws cloudformation wait stack-delete-complete --region "$REGION" --stack-name "$STACK_NAME"
aws ecr delete-repository --region "$REGION" --repository-name "${STACK_NAME}-app" --force >/dev/null || true
echo "Deleted."
