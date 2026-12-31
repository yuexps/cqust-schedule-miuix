#!/usr/bin/env bash
# 根据 release_assets 生成官网 latest.json 并提交推送
set -e

ASSETS_DIR="${ASSETS_DIR:-release_assets}"
GITEE_REPO="${GITEE_REPO:-yuexps/cqust-schedule-miuix}"

mkdir -p website/public
ASSETS_JSON="[]"
for ASSET_FILE in "${ASSETS_DIR}"/*; do
  [ -f "$ASSET_FILE" ] || continue
  FILE_NAME=$(basename "$ASSET_FILE")
  FILE_SIZE=$(wc -c < "$ASSET_FILE" | tr -d ' ')
  FILE_SHA256=$(sha256sum "$ASSET_FILE" | awk '{print $1}')
  GH_URL="https://github.com/yuexps/cqust-schedule-miuix/releases/download/${TAG_NAME}/${FILE_NAME}"
  if [ "${GITEE_PUBLISHED:-false}" = "true" ]; then
    GITEE_URL="https://gitee.com/${GITEE_REPO}/releases/download/${TAG_NAME}/${FILE_NAME}"
  else
    GITEE_URL=""
  fi
  ASSETS_JSON=$(echo "$ASSETS_JSON" | jq \
    --arg name "$FILE_NAME" \
    --argjson size "$FILE_SIZE" \
    --arg sha256 "$FILE_SHA256" \
    --arg gh "$GH_URL" \
    --arg gitee "$GITEE_URL" \
    '. + [{name: $name, size: $size, sha256: $sha256, github_download_url: $gh, gitee_download_url: $gitee}]')
done

jq -n \
  --arg tag_name "$TAG_NAME" \
  --arg name "$RELEASE_TITLE" \
  --arg body "${RELEASE_NOTES:-}" \
  --arg html_url "https://cqust.msfxp.top/#/download" \
  --arg min_supported_version "${MIN_SUPPORTED_VERSION:-}" \
  --arg force_update_reason "${FORCE_UPDATE_REASON:-}" \
  --argjson assets "$ASSETS_JSON" \
  '{tag_name: $tag_name, name: $name, body: $body, html_url: $html_url, assets: $assets}
   + (if $min_supported_version != "" then {min_supported_version: $min_supported_version} else {} end)
   + (if $force_update_reason != "" then {force_update_reason: $force_update_reason} else {} end)' \
  > website/public/latest.json

if git diff --quiet website/public/latest.json && git ls-files --error-unmatch website/public/latest.json >/dev/null 2>&1; then
  echo "website/public/latest.json unchanged, skipping push."
  exit 0
fi

git config user.name "github-actions[bot]"
git config user.email "github-actions[bot]@users.noreply.github.com"
git add website/public/latest.json
git commit -m "chore(website): update latest.json for ${TAG_NAME}"
git pull --rebase origin "$TARGET_BRANCH"
git push origin "HEAD:${TARGET_BRANCH}"
