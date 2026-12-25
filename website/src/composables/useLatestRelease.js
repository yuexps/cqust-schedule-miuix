import { ref, onMounted } from 'vue'

const DEFAULT_GITHUB_URL = 'https://github.com/yuexps/cqust-schedule-miuix/releases/latest'
const DEFAULT_GITEE_URL = 'https://gitee.com/yuexps/cqust-schedule-miuix/releases/latest'

function formatFileSize(bytes) {
  const value = Number(bytes)
  if (!Number.isFinite(value) || value <= 0) return ''
  return `${(value / (1024 * 1024)).toFixed(2)} MB`
}

function extractSha256(asset) {
  if (typeof asset?.sha256 === 'string' && asset.sha256.trim()) {
    return asset.sha256.trim()
  }
  if (typeof asset?.digest === 'string' && asset.digest.startsWith('sha256:')) {
    return asset.digest.slice('sha256:'.length).trim()
  }
  return ''
}

function buildAssetInfo(tagName, asset, fallbackName, source) {
  const fileName = asset?.name || fallbackName
  const direct = asset?.browser_download_url
  const explicitGithub = asset?.github_download_url
  const explicitGitee = asset?.gitee_download_url
  return {
    name: fileName,
    sizeText: formatFileSize(asset?.size),
    sha256: extractSha256(asset),
    githubUrl:
      explicitGithub ||
      (source === 'github' && direct
        ? direct
        : `https://github.com/yuexps/cqust-schedule-miuix/releases/download/${tagName}/${fileName}`),
    giteeUrl:
      explicitGitee ||
      (source === 'gitee' && direct
        ? direct
        : `https://gitee.com/yuexps/cqust-schedule-miuix/releases/download/${tagName}/${fileName}`),
  }
}

function extractReleaseInfo(data, source) {
  if (!data || !data.tag_name) return null
  const tagName = data.tag_name
  const assets = Array.isArray(data.assets) ? data.assets : []
  const apkAssets = assets.filter((a) => a.name && a.name.toLowerCase().endsWith('.apk'))
  const ipaAssets = assets.filter((a) => a.name && a.name.toLowerCase().endsWith('.ipa'))

  const apkArm64Asset =
    apkAssets.find((a) => a.name.toLowerCase().includes('arm64-v8a')) || apkAssets[0] || null
  const apkX86Asset =
    apkAssets.find((a) => a.name.toLowerCase().includes('x86_64')) || null
  const ipaWidgetAsset =
    ipaAssets.find((a) => a.name.toLowerCase().includes('-widget')) || null
  const ipaAsset =
    ipaAssets.find((a) => !a.name.toLowerCase().includes('-widget')) || ipaAssets[0] || null

  const apk = buildAssetInfo(tagName, apkArm64Asset, `cqust-schedule-${tagName}-arm64-v8a.apk`, source)
  const apkX86 = apkX86Asset
    ? buildAssetInfo(tagName, apkX86Asset, apkX86Asset.name, source)
    : null
  const ipa = ipaAsset
    ? buildAssetInfo(tagName, ipaAsset, ipaAsset.name, source)
    : {
        name: `cqust-schedule-${tagName}-ios-arm64-unsigned.ipa`,
        sizeText: '',
        sha256: '',
        githubUrl: DEFAULT_GITHUB_URL,
        giteeUrl: DEFAULT_GITEE_URL,
      }
  const ipaWidget = ipaWidgetAsset
    ? buildAssetInfo(tagName, ipaWidgetAsset, ipaWidgetAsset.name, source)
    : null

  return {
    tagName,
    body: typeof data.body === 'string' ? data.body.trim() : '',
    apkName: apk.name,
    apkSizeText: apk.sizeText,
    apkSha256: apk.sha256,
    apkGithubUrl: apk.githubUrl,
    apkGiteeUrl: apk.giteeUrl,
    apkX86Name: apkX86?.name || '',
    apkX86SizeText: apkX86?.sizeText || '',
    apkX86Sha256: apkX86?.sha256 || '',
    apkX86GithubUrl: apkX86?.githubUrl || '',
    apkX86GiteeUrl: apkX86?.giteeUrl || '',
    ipaName: ipa.name,
    ipaSizeText: ipa.sizeText,
    ipaSha256: ipa.sha256,
    ipaGithubUrl: ipa.githubUrl,
    ipaGiteeUrl: ipa.giteeUrl,
    ipaWidgetName: ipaWidget?.name || '',
    ipaWidgetSizeText: ipaWidget?.sizeText || '',
    ipaWidgetSha256: ipaWidget?.sha256 || '',
    ipaWidgetGithubUrl: ipaWidget?.githubUrl || '',
    ipaWidgetGiteeUrl: ipaWidget?.giteeUrl || '',
    hasApkX86Asset: Boolean(apkX86Asset),
    hasIpaWidgetAsset: Boolean(ipaWidgetAsset),
    isReady: true,
  }
}

// 模块级共享缓存，避免切换页面重复请求 API 触发限流
const releaseInfo = ref({
  tagName: '',
  body: '',
  apkName: '',
  apkSizeText: '',
  apkSha256: '',
  apkGithubUrl: DEFAULT_GITHUB_URL,
  apkGiteeUrl: DEFAULT_GITEE_URL,
  apkX86Name: '',
  apkX86SizeText: '',
  apkX86Sha256: '',
  apkX86GithubUrl: '',
  apkX86GiteeUrl: '',
  ipaName: '',
  ipaSizeText: '',
  ipaSha256: '',
  ipaGithubUrl: DEFAULT_GITHUB_URL,
  ipaGiteeUrl: DEFAULT_GITEE_URL,
  ipaWidgetName: '',
  ipaWidgetSizeText: '',
  ipaWidgetSha256: '',
  ipaWidgetGithubUrl: '',
  ipaWidgetGiteeUrl: '',
  hasApkX86Asset: false,
  hasIpaWidgetAsset: false,
  isReady: false,
})
const versionText = ref('')
let inFlightPromise = null

async function syncLatestRelease() {
  if (releaseInfo.value.isReady) return
  if (inFlightPromise) return inFlightPromise

  inFlightPromise = (async () => {
    try {
      const manifestRes = await fetch(`./latest.json?_=${Date.now()}`)
      if (manifestRes.ok) {
        const info = extractReleaseInfo(await manifestRes.json(), 'manifest')
        if (info) {
          releaseInfo.value = info
          versionText.value = info.tagName
          return
        }
      }
    } catch {
      // 同源 latest.json 不可用时回退到 Gitee API
    }

    try {
      const giteeRes = await fetch('https://gitee.com/api/v5/repos/yuexps/cqust-schedule-miuix/releases/latest')
      if (giteeRes.ok) {
        const info = extractReleaseInfo(await giteeRes.json(), 'gitee')
        if (info) {
          releaseInfo.value = info
          versionText.value = info.tagName
          return
        }
      }
    } catch {
      // Gitee 失败时回退到 GitHub
    }

    try {
      const ghRes = await fetch('https://api.github.com/repos/yuexps/cqust-schedule-miuix/releases/latest', {
        headers: { Accept: 'application/vnd.github.v3+json' },
      })
      if (ghRes.ok) {
        const info = extractReleaseInfo(await ghRes.json(), 'github')
        if (info) {
          releaseInfo.value = info
          versionText.value = info.tagName
          return
        }
      }
    } catch {
      // 均失败时保留兜底 releases 页面链接
    }
  })()

  try {
    await inFlightPromise
  } finally {
    inFlightPromise = null
  }
}

// 获取 GitHub / Gitee 最新 Release 的 4 个安装包下载链接
export function useLatestRelease() {
  async function openDownload(channel, platform = 'android', variant = 'default') {
    if (!releaseInfo.value.isReady) {
      await syncLatestRelease()
    }
    let targetUrl = ''
    if (platform === 'ios') {
      if (variant === 'widget' && releaseInfo.value.hasIpaWidgetAsset) {
        targetUrl = channel === 'gitee' ? releaseInfo.value.ipaWidgetGiteeUrl : releaseInfo.value.ipaWidgetGithubUrl
      } else {
        targetUrl = channel === 'gitee' ? releaseInfo.value.ipaGiteeUrl : releaseInfo.value.ipaGithubUrl
      }
    } else {
      if (variant === 'x86' && releaseInfo.value.hasApkX86Asset) {
        targetUrl = channel === 'gitee' ? releaseInfo.value.apkX86GiteeUrl : releaseInfo.value.apkX86GithubUrl
      } else {
        targetUrl = channel === 'gitee' ? releaseInfo.value.apkGiteeUrl : releaseInfo.value.apkGithubUrl
      }
    }
    if (targetUrl) {
      window.location.href = targetUrl
    }
  }

  onMounted(syncLatestRelease)

  return {
    releaseInfo,
    versionText,
    openDownload,
  }
}
