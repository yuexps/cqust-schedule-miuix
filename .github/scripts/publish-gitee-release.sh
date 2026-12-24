#!/usr/bin/env bash
# 创建/更新 Gitee Release，按需上传缺失附件（幂等、串行、失败重试）
set -e

GITEE_REPO="${GITEE_REPO:-yuexps/cqust-schedule-miuix}"
ASSETS_DIR="${ASSETS_DIR:-release_assets}"
GITEE_PUSH_BRANCH="${GITEE_PUSH_BRANCH:-true}"
API_BASE="https://gitee.com/api/v5/repos/${GITEE_REPO}"
GITEE_REMOTE="https://yuexps:${GITEE_TOKEN}@gitee.com/${GITEE_REPO}.git"

if [ -z "${GITEE_TOKEN:-}" ]; then
  echo "GITEE_TOKEN not set, skipping Gitee release publish."
  exit 0
fi

if [ "$GITEE_PUSH_BRANCH" = "true" ]; then
  # 确保目标分支已同步到 Gitee，避免创建 Release 时因分支缺失返回 400
  echo "Syncing branch '${TARGET_COMMITISH}' to Gitee before creating release..."
  if ! git push --force "$GITEE_REMOTE" "HEAD:refs/heads/${TARGET_COMMITISH}"; then
    echo "Warning: Direct push of branch '${TARGET_COMMITISH}' failed, checking Gitee default branch..."
    DEFAULT_BRANCH=$(curl -sS "${API_BASE}?access_token=${GITEE_TOKEN}" | jq -r '.default_branch // "main"')
    TARGET_COMMITISH="$DEFAULT_BRANCH"
    echo "Fallback target_commitish to '${TARGET_COMMITISH}'"
  fi
fi

PRERELEASE_JSON=false
if [ "${PRERELEASE:-false}" = "true" ]; then PRERELEASE_JSON=true; fi

echo "Checking existing Gitee Release for ${TAG_NAME}..."
EXISTING_RELEASE=$(curl -sS "${API_BASE}/releases/tags/${TAG_NAME}?access_token=${GITEE_TOKEN}")
RELEASE_ID=$(echo "$EXISTING_RELEASE" | jq -r '.id // empty' 2>/dev/null || true)

PAYLOAD_FILE="gitee_release_payload.json"
jq -n \
  --arg access_token "$GITEE_TOKEN" \
  --arg tag_name "$TAG_NAME" \
  --arg name "${RELEASE_TITLE:-$TAG_NAME}" \
  --arg body "${RELEASE_BODY:-}" \
  --arg target_commitish "${TARGET_COMMITISH:-}" \
  --argjson prerelease "$PRERELEASE_JSON" \
  '{access_token: $access_token, tag_name: $tag_name, name: $name, body: $body, prerelease: $prerelease, target_commitish: $target_commitish}' \
  > "$PAYLOAD_FILE"
chmod 600 "$PAYLOAD_FILE"

if [ -n "$RELEASE_ID" ]; then
  echo "Updating existing Gitee Release (ID: $RELEASE_ID)..."
  RESP_CODE=$(curl -sS -o gitee_release.json -w "%{http_code}" -X PATCH \
    "${API_BASE}/releases/${RELEASE_ID}" \
    -H "Content-Type: application/json" --data-binary "@${PAYLOAD_FILE}")
else
  echo "Creating new Gitee Release for ${TAG_NAME} (target_commitish=${TARGET_COMMITISH})..."
  RESP_CODE=$(curl -sS -o gitee_release.json -w "%{http_code}" -X POST \
    "${API_BASE}/releases" \
    -H "Content-Type: application/json" --data-binary "@${PAYLOAD_FILE}")
fi
rm -f "$PAYLOAD_FILE"

if [ "$RESP_CODE" -lt 200 ] || [ "$RESP_CODE" -ge 300 ]; then
  echo "Error: Failed to save Gitee release (HTTP $RESP_CODE):"
  cat gitee_release.json
  exit 1
fi

RELEASE_ID=$(jq -r '.id // empty' gitee_release.json 2>/dev/null || true)
if [ -z "$RELEASE_ID" ]; then
  echo "Error: Missing release ID in Gitee response:"
  cat gitee_release.json
  exit 1
fi

list_gitee_attachments() {
  curl -sS "${API_BASE}/releases/${RELEASE_ID}/attach_files?access_token=${GITEE_TOKEN}&per_page=100"
}

find_attachment_id() {
  local name="$1" size="$2"
  list_gitee_attachments | jq -r --arg n "$name" --argjson s "$size" \
    '.[] | select(.name == $n and .size == $s) | .id' | head -n 1
}

upload_gitee_asset() {
  local file="$1" base size resp code attempt existing_id stale_id
  base=$(basename "$file")
  size=$(wc -c < "$file" | tr -d ' ')

  existing_id=$(find_attachment_id "$base" "$size")
  if [ -n "$existing_id" ]; then
    echo "Skip ${base} (already uploaded, id ${existing_id})"
    return 0
  fi

  stale_id=$(list_gitee_attachments | jq -r --arg n "$base" '.[] | select(.name == $n) | .id' | head -n 1)
  if [ -n "$stale_id" ]; then
    echo "Deleting stale attachment ${base} (id ${stale_id})..."
    curl -sS -o /dev/null -X DELETE \
      "${API_BASE}/releases/${RELEASE_ID}/attach_files/${stale_id}?access_token=${GITEE_TOKEN}" || true
  fi

  for attempt in 1 2 3; do
    echo "Uploading ${base} (attempt ${attempt})..."
    resp="gitee_uploads/${base}.json"
    code=$(curl -sS --connect-timeout 15 --max-time 3600 --speed-limit 256 --speed-time 300 \
      -o "${resp}" -w "%{http_code}" -X POST \
      "${API_BASE}/releases/${RELEASE_ID}/attach_files" \
      -F "access_token=${GITEE_TOKEN}" \
      -F "file=@${file}") || code="000"
    if [ "$code" -ge 200 ] && [ "$code" -lt 300 ]; then
      echo "Uploaded ${base} (HTTP ${code})"
      return 0
    fi
    echo "Warning: upload ${base} failed (HTTP ${code})" >&2
    # 响应丢失但服务端已收下时按成功处理
    if [ -n "$(find_attachment_id "$base" "$size")" ]; then
      echo "Attachment ${base} already present on Gitee"
      return 0
    fi
    if [ "$attempt" -lt 3 ]; then sleep 15; fi
  done
  echo "Error: Failed to upload ${base}" >&2
  return 1
}

mkdir -p gitee_uploads
UPLOAD_FAILED=0
for ASSET_FILE in "${ASSETS_DIR}"/*; do
  [ -f "$ASSET_FILE" ] || continue
  if ! upload_gitee_asset "$ASSET_FILE"; then UPLOAD_FAILED=1; fi
done
if [ "$UPLOAD_FAILED" -ne 0 ]; then
  echo "Error: Gitee 附件上传存在失败，未标记 GITEE_PUBLISHED" >&2
  exit 1
fi
echo "GITEE_PUBLISHED=true" >> "${GITHUB_ENV:-/dev/null}"
