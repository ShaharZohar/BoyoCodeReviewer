package io.github.boyocodereview.core.rules

import io.github.boyocodereview.core.models.*

/**
 * Rule that analyzes AndroidManifest.xml for security risks.
 *
 * Detects:
 * - Dangerous permissions that expose sensitive user data
 * - Exported components (activities, services, receivers, providers) without permission requirements
 * - Debug mode enabled in manifest
 */
class AndroidPermissionsRule : Rule {

    override val id = "security.android-permissions"
    override val name = "Android Permissions"
    override val description = "Detects dangerous permissions and insecurely exported components in AndroidManifest.xml"
    override val defaultSeverity = Severity.WARNING
    override val category = Category.SECURITY

    // Permissions that grant access to sensitive user data or device capabilities
    private val dangerousPermissions = mapOf(
        "READ_CONTACTS" to "Allows reading user contacts",
        "WRITE_CONTACTS" to "Allows modifying user contacts",
        "READ_CALL_LOG" to "Allows reading call history",
        "WRITE_CALL_LOG" to "Allows modifying call history",
        "PROCESS_OUTGOING_CALLS" to "Allows intercepting outgoing calls",
        "SEND_SMS" to "Allows sending SMS messages (potential premium SMS fraud)",
        "RECEIVE_SMS" to "Allows reading incoming SMS (can intercept 2FA codes)",
        "READ_SMS" to "Allows reading SMS messages (can expose 2FA codes)",
        "RECEIVE_MMS" to "Allows reading MMS messages",
        "READ_PHONE_STATE" to "Allows reading device identifiers and call state",
        "CALL_PHONE" to "Allows making phone calls without user confirmation",
        "CAMERA" to "Allows access to device camera",
        "RECORD_AUDIO" to "Allows recording audio through the microphone",
        "ACCESS_FINE_LOCATION" to "Allows precise GPS location tracking",
        "ACCESS_COARSE_LOCATION" to "Allows approximate location tracking",
        "ACCESS_BACKGROUND_LOCATION" to "Allows location access while app is in background",
        "READ_EXTERNAL_STORAGE" to "Allows reading files from external storage",
        "WRITE_EXTERNAL_STORAGE" to "Allows writing files to external storage",
        "GET_ACCOUNTS" to "Allows access to accounts on the device",
        "USE_BIOMETRIC" to "Allows use of biometric hardware",
        "BODY_SENSORS" to "Allows access to body sensors (heart rate, etc.)"
    )

    override fun evaluate(context: RuleContext): List<RuleViolation> {
        val severity = context.config.severity ?: defaultSeverity
        val violations = mutableListOf<RuleViolation>()

        val manifestFiles = context.sourceFiles.filter { file ->
            file.language == SourceFile.Language.XML &&
                file.name.equals("AndroidManifest.xml", ignoreCase = true)
        }

        for (manifest in manifestFiles) {
            violations.addAll(checkPermissions(manifest, severity))
            violations.addAll(checkExportedComponents(manifest, severity))
            violations.addAll(checkDebugFlag(manifest, severity))
        }

        return violations
    }

    private fun checkPermissions(file: SourceFile, severity: Severity): List<RuleViolation> {
        val violations = mutableListOf<RuleViolation>()

        file.lines.forEachIndexed { index, line ->
            for ((permission, description) in dangerousPermissions) {
                if (line.contains("android.permission.$permission") &&
                    line.contains("uses-permission")
                ) {
                    violations.add(
                        RuleViolation(
                            ruleId = id,
                            ruleName = name,
                            severity = severity,
                            message = "Dangerous permission declared: $permission — $description",
                            file = file.relativePath,
                            line = index + 1,
                            snippet = line.trim(),
                            suggestion = "Ensure this permission is strictly necessary. Request at runtime and explain why to the user."
                        )
                    )
                }
            }
        }

        return violations
    }

    private fun checkExportedComponents(file: SourceFile, severity: Severity): List<RuleViolation> {
        val violations = mutableListOf<RuleViolation>()
        val exportedPattern = Regex("""android:exported\s*=\s*["']true["']""")
        val permissionPattern = Regex("""android:permission\s*=\s*["'][^"']+["']""")
        val componentTags = listOf("<activity", "<service", "<receiver", "<provider")

        var i = 0
        while (i < file.lines.size) {
            val line = file.lines[i]
            val isComponent = componentTags.any { line.trim().startsWith(it) }

            if (isComponent && exportedPattern.containsMatchIn(line)) {
                // Check within the component block (~10 lines) for a permission attribute
                val blockEnd = minOf(i + 10, file.lines.size)
                val block = file.lines.subList(i, blockEnd).joinToString(" ")
                val hasPermission = permissionPattern.containsMatchIn(block) ||
                    block.contains("android:readPermission") ||
                    block.contains("android:writePermission")

                if (!hasPermission) {
                    val componentType = componentTags.firstOrNull { line.trim().startsWith(it) }
                        ?.removePrefix("<") ?: "component"
                    violations.add(
                        RuleViolation(
                            ruleId = id,
                            ruleName = name,
                            severity = severity,
                            message = "Exported $componentType has no permission requirement — any app can access it",
                            file = file.relativePath,
                            line = i + 1,
                            snippet = line.trim(),
                            suggestion = "Add android:permission attribute or set android:exported=\"false\" if external access is not needed"
                        )
                    )
                }
            }
            i++
        }

        return violations
    }

    @Suppress("UNUSED_PARAMETER")
    private fun checkDebugFlag(file: SourceFile, severity: Severity): List<RuleViolation> {
        val violations = mutableListOf<RuleViolation>()
        val debugPattern = Regex("""android:debuggable\s*=\s*["']true["']""")

        file.lines.forEachIndexed { index, line ->
            if (debugPattern.containsMatchIn(line)) {
                violations.add(
                    RuleViolation(
                        ruleId = id,
                        ruleName = name,
                        severity = Severity.ERROR,
                        message = "android:debuggable=\"true\" is set in manifest — enables ADB debugging on production builds",
                        file = file.relativePath,
                        line = index + 1,
                        snippet = line.trim(),
                        suggestion = "Remove android:debuggable from the manifest. The build system sets it automatically based on build variant."
                    )
                )
            }
        }

        return violations
    }
}
