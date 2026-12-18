package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.chess.BoardTheme
import com.example.chess.HumanLikeEngine
import com.example.chess.SideChoice
import com.example.chess.ThinkSpeed
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.Locale

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "chess_helper_prefs")

enum class AppLanguage(val code: String) {
    SYSTEM("system"),
    ENGLISH("en"),
    ARABIC("ar"),
    FRENCH("fr");

    fun resolveIsArabic(systemLocale: Locale = Locale.getDefault()): Boolean = when (this) {
        ARABIC -> true
        ENGLISH, FRENCH -> false
        SYSTEM -> systemLocale.language.equals("ar", ignoreCase = true)
    }

    fun resolveLocale(systemLocale: Locale = Locale.getDefault()): Locale = when (this) {
        ARABIC -> Locale("ar")
        ENGLISH -> Locale.ENGLISH
        FRENCH -> Locale.FRENCH
        SYSTEM -> systemLocale
    }

    fun nextToggle(systemLocale: Locale = Locale.getDefault()): AppLanguage =
        if (resolveIsArabic(systemLocale)) ENGLISH else ARABIC

    companion object {
        fun fromCode(code: String?): AppLanguage = entries.firstOrNull { it.code == code } ?: SYSTEM
    }
}

enum class HelperFeatureKey(
    val id: String,
    val displayNameEn: String,
    val displayNameAr: String
) {
    POWER("power", "Helper ON / OFF", "تشغيل / إيقاف المساعد"),
    ENGINE("engine", "Engine: Normal / Aggressive", "المحرك: كلاسيكي / هجومي"),
    MATE("mate", "Fast Checkmate 100%", "كش مات سريع 100%"),
    DRAWS("draws", "Avoid draws", "تجنب التعادل"),
    HUMAN("human", "Human-Like", "أسلوب بشري"),
    HIDE_DEBUG("hidedebug", "Hide debug", "إخفاء التفاصيل"),
    ELO("elo", "Type your Elo", "تقييم Elo"),
    THINK("think", "Think time", "وقت التفكير"),
    SIDE("side", "My piece", "لوني"),
    BOTH("both", "Both sides", "كلا الطرفين"),
    AUTO("auto", "Auto move (Practice)", "تحريك تلقائي للتدريب"),
    HOWTO("howto", "How to use", "طريقة الاستخدام");

    fun displayName(isArabic: Boolean): String = if (isArabic) displayNameAr else displayNameEn
}

data class HelperSettings(
    val enabled: Boolean = true,
    val side: SideChoice = SideChoice.AUTO,
    val thinkSpeed: ThinkSpeed = ThinkSpeed.NORMAL,
    val eloText: String = "",
    val humanLike: Boolean = false,
    val aggressive: Boolean = false,
    val fastMate: Boolean = true,
    val avoidDraws: Boolean = false,
    val bothSides: Boolean = true,
    val autoMovePractice: Boolean = false,
    val hideDebug: Boolean = true,
    val useCloudEval: Boolean = true,
    val showQuickControls: Boolean = true,
    val boardTheme: BoardTheme = BoardTheme.SLATE,
    val hiddenFeatures: Set<String> = emptySet(),
    val playVsComputer: Boolean = false,
    val language: AppLanguage = AppLanguage.SYSTEM,
    val legalAgreementAccepted: Boolean = false,
    val legalAgreementAcceptedAt: Long = 0L
) {
    fun eloNumber(): Int {
        val parsed = eloText.filter { it.isDigit() }.toIntOrNull() ?: return 0
        return if (parsed >= HumanLikeEngine.ELO_MIN) {
            parsed.coerceAtMost(HumanLikeEngine.ELO_MAX)
        } else 0
    }

    fun isFeatureVisible(key: HelperFeatureKey): Boolean = key.id !in hiddenFeatures
}

class SettingsRepository(private val context: Context) {
    private object Keys {
        val ENABLED = booleanPreferencesKey("enabled")
        val SIDE = stringPreferencesKey("side")
        val THINK = intPreferencesKey("think")
        val ELO = stringPreferencesKey("elo")
        val HUMAN = booleanPreferencesKey("human")
        val AGGRESSIVE = booleanPreferencesKey("aggressive")
        val FAST_MATE = booleanPreferencesKey("fast_mate")
        val AVOID_DRAWS = booleanPreferencesKey("avoid_draws")
        val BOTH_SIDES = booleanPreferencesKey("both_sides")
        val AUTO_MOVE = booleanPreferencesKey("auto_move_practice")
        val HIDE_DEBUG = booleanPreferencesKey("hide_debug")
        val USE_CLOUD = booleanPreferencesKey("use_cloud_eval")
        val SHOW_QUICK = booleanPreferencesKey("show_quick_controls")
        val BOARD_THEME = stringPreferencesKey("board_theme")
        val HIDDEN_FEATURES = stringSetPreferencesKey("hidden_features")
        val PLAY_VS_CPU = booleanPreferencesKey("play_vs_cpu")
        val LANGUAGE = stringPreferencesKey("app_language")
        val LEGAL_ACCEPTED = booleanPreferencesKey("legal_agreement_accepted")
        val LEGAL_ACCEPTED_AT = longPreferencesKey("legal_agreement_accepted_at")
    }

    val settingsFlow: Flow<HelperSettings> = context.dataStore.data.map { p ->
        HelperSettings(
            enabled = p[Keys.ENABLED] ?: true,
            side = SideChoice.fromCode(p[Keys.SIDE] ?: "auto"),
            thinkSpeed = ThinkSpeed.fromIndex(p[Keys.THINK] ?: 1),
            eloText = p[Keys.ELO] ?: "",
            humanLike = p[Keys.HUMAN] ?: false,
            aggressive = p[Keys.AGGRESSIVE] ?: false,
            fastMate = p[Keys.FAST_MATE] ?: true,
            avoidDraws = p[Keys.AVOID_DRAWS] ?: false,
            bothSides = p[Keys.BOTH_SIDES] ?: true,
            autoMovePractice = p[Keys.AUTO_MOVE] ?: false,
            hideDebug = p[Keys.HIDE_DEBUG] ?: true,
            useCloudEval = p[Keys.USE_CLOUD] ?: true,
            showQuickControls = p[Keys.SHOW_QUICK] ?: true,
            boardTheme = BoardTheme.fromId(p[Keys.BOARD_THEME] ?: "slate"),
            hiddenFeatures = p[Keys.HIDDEN_FEATURES] ?: emptySet(),
            playVsComputer = p[Keys.PLAY_VS_CPU] ?: false,
            language = AppLanguage.fromCode(p[Keys.LANGUAGE]),
            legalAgreementAccepted = p[Keys.LEGAL_ACCEPTED] ?: false,
            legalAgreementAcceptedAt = p[Keys.LEGAL_ACCEPTED_AT] ?: 0L
        )
    }

    suspend fun update(transform: (HelperSettings) -> HelperSettings) {
        context.dataStore.edit { prefs ->
            val current = HelperSettings(
                enabled = prefs[Keys.ENABLED] ?: true,
                side = SideChoice.fromCode(prefs[Keys.SIDE] ?: "auto"),
                thinkSpeed = ThinkSpeed.fromIndex(prefs[Keys.THINK] ?: 1),
                eloText = prefs[Keys.ELO] ?: "",
                humanLike = prefs[Keys.HUMAN] ?: false,
                aggressive = prefs[Keys.AGGRESSIVE] ?: false,
                fastMate = prefs[Keys.FAST_MATE] ?: true,
                avoidDraws = prefs[Keys.AVOID_DRAWS] ?: false,
                bothSides = prefs[Keys.BOTH_SIDES] ?: true,
                autoMovePractice = prefs[Keys.AUTO_MOVE] ?: false,
                hideDebug = prefs[Keys.HIDE_DEBUG] ?: true,
                useCloudEval = prefs[Keys.USE_CLOUD] ?: true,
                showQuickControls = prefs[Keys.SHOW_QUICK] ?: true,
                boardTheme = BoardTheme.fromId(prefs[Keys.BOARD_THEME] ?: "slate"),
                hiddenFeatures = prefs[Keys.HIDDEN_FEATURES] ?: emptySet(),
                playVsComputer = prefs[Keys.PLAY_VS_CPU] ?: false,
                language = AppLanguage.fromCode(prefs[Keys.LANGUAGE]),
                legalAgreementAccepted = prefs[Keys.LEGAL_ACCEPTED] ?: false,
                legalAgreementAcceptedAt = prefs[Keys.LEGAL_ACCEPTED_AT] ?: 0L
            )
            val next = transform(current)
            prefs[Keys.ENABLED] = next.enabled
            prefs[Keys.SIDE] = next.side.code
            prefs[Keys.THINK] = next.thinkSpeed.index
            prefs[Keys.ELO] = next.eloText
            prefs[Keys.HUMAN] = next.humanLike
            prefs[Keys.AGGRESSIVE] = next.aggressive
            prefs[Keys.FAST_MATE] = next.fastMate
            prefs[Keys.AVOID_DRAWS] = next.avoidDraws
            prefs[Keys.BOTH_SIDES] = next.bothSides
            prefs[Keys.AUTO_MOVE] = next.autoMovePractice
            prefs[Keys.HIDE_DEBUG] = next.hideDebug
            prefs[Keys.USE_CLOUD] = next.useCloudEval
            prefs[Keys.SHOW_QUICK] = next.showQuickControls
            prefs[Keys.BOARD_THEME] = next.boardTheme.id
            prefs[Keys.HIDDEN_FEATURES] = next.hiddenFeatures
            prefs[Keys.PLAY_VS_CPU] = next.playVsComputer
            prefs[Keys.LANGUAGE] = next.language.code
            prefs[Keys.LEGAL_ACCEPTED] = next.legalAgreementAccepted
            prefs[Keys.LEGAL_ACCEPTED_AT] = next.legalAgreementAcceptedAt
        }
    }
}
