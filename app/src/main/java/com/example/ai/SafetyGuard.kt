package com.example.ai

import java.util.Locale

enum class SafetyLevel {
  SAFE,
  ASK,
  BLOCK,
}

data class SafetyVerdict(
  val level: SafetyLevel,
  val reason: String = "",
)

/**
 * Native Android port of KenKaiii/Roamies `safety.mjs` / `HANDS_OFF` rules.
 * Prevents autonomous Accessibility hands from tapping, swiping, or typing inside protected
 * sensitive apps (password managers, authenticators, banking/payment apps, credential prompts).
 */
object SafetyGuard {
  private val handsOffPackagePatterns: List<Pair<String, String>> =
    listOf(
      "com.x8bit.bitwarden" to "Bitwarden password manager",
      "com.onepassword" to "1Password",
      "com.agilebits.onepassword" to "1Password",
      "com.lastpass" to "LastPass",
      "com.dashlane" to "Dashlane",
      "keepass" to "KeePass password vault",
      "com.google.android.apps.authenticator2" to "Google Authenticator",
      "com.authy.authy" to "Authy authenticator",
      "com.duosecurity.duomobile" to "Duo Mobile",
      "com.azure.authenticator" to "Microsoft Authenticator",
      "com.google.android.apps.walletnfcrel" to "Google Wallet",
      "com.google.android.apps.nbu.paisa" to "Google Pay",
      "com.paypal.android.p2pmobile" to "PayPal",
      "com.venmo" to "Venmo",
      "com.squareup.cash" to "Cash App",
      "net.one97.paytm" to "Paytm",
      "com.phonepe.app" to "PhonePe",
      "com.android.systemui" to "System UI / Lockscreen",
      "biometric" to "Biometric prompt",
      "keyguard" to "Device lockscreen",
      "credential" to "Credential confirmation",
    )

  private val secretPathPatterns: List<Regex> =
    listOf(
      Regex("(^|/)\\.ssh(/|$)", RegexOption.IGNORE_CASE),
      Regex("(^|/)\\.gnupg(/|$)", RegexOption.IGNORE_CASE),
      Regex("(^|/)\\.env(\\.[\\w-]+)?$", RegexOption.IGNORE_CASE),
      Regex("\\.(pem|p12|pfx|keystore|jks|key)$", RegexOption.IGNORE_CASE),
      Regex("(^|/)id_(rsa|ed25519|ecdsa|dsa)(\\.pub)?$", RegexOption.IGNORE_CASE),
    )

  fun checkPackageHandsOff(packageName: String?): SafetyVerdict {
    val pkg = packageName.orEmpty().trim().lowercase(Locale.US)
    if (pkg.isBlank()) return SafetyVerdict(SafetyLevel.SAFE)

    // SystemUI notification shade/status bar is handled cautiously; block lockscreen/biometric/vaults
    for ((pattern, label) in handsOffPackagePatterns) {
      if (pkg.contains(pattern)) {
        return SafetyVerdict(
          level = SafetyLevel.BLOCK,
          reason = "Protected app ($label): autonomous hands are disabled here for your safety.",
        )
      }
    }
    return SafetyVerdict(SafetyLevel.SAFE)
  }

  fun checkFilePathAccess(path: String?): SafetyVerdict {
    val normalized = path.orEmpty().replace('\\', '/')
    if (secretPathPatterns.any { it.containsMatchIn(normalized) }) {
      return SafetyVerdict(
        level = SafetyLevel.BLOCK,
        reason = "Blocked access to sensitive credential/key file.",
      )
    }
    return SafetyVerdict(SafetyLevel.SAFE)
  }
}
