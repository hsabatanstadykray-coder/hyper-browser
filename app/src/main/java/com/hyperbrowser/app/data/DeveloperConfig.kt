package com.hyperbrowser.app.data

/**
 * Editable developer configuration. Update these values to change the links and
 * contact details shown on the About screen without touching the UI code.
 */
object DeveloperConfig {
    const val DEVELOPER_NAME = "Hyper Browser Team"
    const val CONTACT_EMAIL = "support@hyperbrowser.app"
    const val GITHUB_REPO = "https://github.com/hsabatanstadykray-coder/hyper-browser"
    const val DEVELOPER_WEBSITE = GITHUB_REPO
    const val PRIVACY_POLICY_URL = "$GITHUB_REPO/blob/main/docs/privacy-policy.md"
    const val TERMS_OF_SERVICE_URL = "$GITHUB_REPO/blob/main/docs/terms-of-service.md"
    const val SHARE_APP_URL = "$GITHUB_REPO/releases/latest"
    const val RATE_APP_URL = "https://play.google.com/store/apps/details?id=com.hyperbrowser.app"
    const val LEARN_MORE_URL = "$GITHUB_REPO#readme"
    const val COPYRIGHT_YEAR = "2026"
    const val VERSION_NAME = "1.0.1"
}
