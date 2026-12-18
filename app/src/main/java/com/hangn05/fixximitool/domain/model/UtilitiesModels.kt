package com.hangn05.fixximitool.domain.model

enum class LocalePreset(
    val tag: String,
    val label: String,
    val description: String
) {
    VI_VN(
        tag = "vi-VN",
        label = "vi-VN (Chuẩn)",
        description = "Chuẩn SetEdit phổ biến cho HyperOS CN"
    ),
    VI_VN_EN_US(
        tag = "vi-VN,en-US",
        label = "vi-VN,en-US (Kèm Anh)",
        description = "Ưu tiên Tiếng Việt, thiếu sẽ lùi về Tiếng Anh"
    );

    companion object {
        fun fromTagOrDefault(tag: String?): LocalePreset {
            return entries.firstOrNull { it.tag.equals(tag?.trim(), ignoreCase = true) } ?: VI_VN
        }
    }
}

enum class ArabicFixAppTarget(
    val packageName: String,
    val displayName: String
) {
    WEATHER(
        packageName = "com.miui.weather2",
        displayName = "Thời tiết (Weather)"
    ),
    GALLERY(
        packageName = "com.miui.gallery",
        displayName = "Thư viện (Gallery)"
    )
}

enum class MtzSourceType {
    BUNDLED_ASSET,
    USER_DOCUMENT
}

data class SetEditLocaleState(
    val currentSystemLocales: String? = null,
    val deviceEffectiveLocales: String = "",
    val originalSnapshotLocales: String? = null,
    val hasOriginalSnapshot: Boolean = false,
    val selectedPreset: LocalePreset = LocalePreset.VI_VN,
    val isVietnameseActive: Boolean = false,
    val lastCheckedAtMillis: Long? = null
)

data class ArabicFixAppStatus(
    val target: ArabicFixAppTarget,
    val isInstalled: Boolean = false,
    val versionName: String? = null,
    val versionCode: Long? = null,
    val currentPerAppLocale: String? = null,
    val isEnglishForced: Boolean = false,
    val statusNote: String = "Chưa kiểm tra"
)

data class MtzThemeMetadata(
    val sourceType: MtzSourceType,
    val sourceRef: String,
    val fileName: String,
    val sanitizedFileName: String,
    val title: String,
    val author: String,
    val uiVersion: String,
    val sizeBytes: Long,
    val detectedModules: List<String>,
    val isValid: Boolean,
    val validationMessage: String? = null,
    val isAlreadyStagedOnDevice: Boolean = false,
    val stagedPath: String? = null
)

data class UtilitiesUiState(
    val isRefreshing: Boolean = false,
    val isWorking: Boolean = false,
    val workingMessage: String? = null,
    val setEditState: SetEditLocaleState = SetEditLocaleState(),
    val arabicApps: List<ArabicFixAppStatus> = ArabicFixAppTarget.entries.map {
        ArabicFixAppStatus(target = it)
    },
    val bundledThemes: List<MtzThemeMetadata> = emptyList(),
    val selectedUserTheme: MtzThemeMetadata? = null,
    val isThemeManagerInstalled: Boolean = false
)
