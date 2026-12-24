import { ref, onMounted } from 'vue'

const DEFAULT_GITHUB_URL = 'https://github.com/yuexps/cqust-schedule-miuix/releases/latest'
const DEFAULT_GITEE_URL = 'https://gitee.com/yuexps/cqust-schedule-miuix/releases/latest'

function buildPlatformUrls(tagName, asset, fallbackName, source) {
  const fileName = asset?.name || fallbackName
  const direct = asset?.browser_download_url
  const explicitGithub = asset?.github_download_url
  const explicitGitee = asset?.gitee_download_url
  return {
    name: fileName,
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

  const apkAsset =
    apkAssets.find((a) => a.name.toLowerCase().includes('arm64-v8a')) || apkAssets[0] || null
  const apkX86Asset =
    apkAssets.find((a) => a.name.toLowerCase().includes('x86_64')) || null

  const ipaWidgetAsset =
    ipaAssets.find((a) => a.name.toLowerCase().includes('-widget')) || null
  const ipaAsset =
    ipaAssets.find((a) => !a.name.toLowerCase().includes('-widget')) || ipaAssets[0] || null

  const apk = buildPlatformUrls(tagName, apkAsset, `cqust-schedule-${tagName}-arm64-v8a.apk`, source)
  const apkX86 = apkX86Asset
    ? buildPlatformUrls(tagName, apkX86Asset, apkX86Asset.name, source)
    : null
  const ipa = ipaAsset
    ? buildPlatformUrls(tagName, ipaAsset, ipaAsset.name, source)
    : {
        name: `cqust-schedule-${tagName}.ipa`,
        githubUrl: DEFAULT_GITHUB_URL,
        giteeUrl: DEFAULT_GITEE_URL,
      }
  const ipaWidget = ipaWidgetAsset
    ? buildPlatformUrls(tagName, ipaWidgetAsset, ipaWidgetAsset.name, source)
    : null

  return {
    tagName,
    apkName: apk.name,
    apkGithubUrl: apk.githubUrl,
    apkGiteeUrl: apk.giteeUrl,
    apkX86Name: apkX86?.name || '',
    apkX86GithubUrl: apkX86?.githubUrl || '',
    apkX86GiteeUrl: apkX86?.giteeUrl || '',
    ipaName: ipa.name,
    ipaGithubUrl: ipa.githubUrl,
    ipaGiteeUrl: ipa.giteeUrl,
    ipaWidgetName: ipaWidget?.name || '',
    ipaWidgetGithubUrl: ipaWidget?.githubUrl || '',
    ipaWidgetGiteeUrl: ipaWidget?.giteeUrl || '',
    hasIpaAsset: Boolean(ipaAsset),
    hasIpaWidgetAsset: Boolean(ipaWidgetAsset),
    hasApkX86Asset: Boolean(apkX86Asset),
    isReady: true,
  }
}

// 模块级共享缓存，避免切换页面重复请求 API 触发限流
const releaseInfo = ref({
  tagName: '',
  apkName: '',
  apkGithubUrl: DEFAULT_GITHUB_URL,
  apkGiteeUrl: DEFAULT_GITEE_URL,
  apkX86Name: '',
  apkX86GithubUrl: '',
  apkX86GiteeUrl: '',
  ipaName: '',
  ipaGithubUrl: DEFAULT_GITHUB_URL,
  ipaGiteeUrl: DEFAULT_GITEE_URL,
  ipaWidgetName: '',
  ipaWidgetGithubUrl: '',
  ipaWidgetGiteeUrl: '',
  hasIpaAsset: false,
  hasIpaWidgetAsset: false,
  hasApkX86Asset: false,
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
      // 均失败时保留兜底 releases 页面链接，不显示占位文案
    }
  })()

  try {
    await inFlightPromise
  } finally {
    inFlightPromise = null
  }
}

// 获取 GitHub / Gitee 最新 Release 的 APK 与 IPA 下载链接
export function useLatestRelease() {
  async function openDownload(channel, platform = 'android') {
    if (!releaseInfo.value.isReady) {
      await syncLatestRelease()
    }
    let targetUrl = ''
    if (platform === 'ios') {
      targetUrl = channel === 'gitee' ? releaseInfo.value.ipaGiteeUrl : releaseInfo.value.ipaGithubUrl
    } else {
      targetUrl = channel === 'gitee' ? releaseInfo.value.apkGiteeUrl : releaseInfo.value.apkGithubUrl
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
