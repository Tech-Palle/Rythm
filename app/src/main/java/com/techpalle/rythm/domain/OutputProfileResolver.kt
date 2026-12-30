package com.techpalle.rythm.domain

/**
 * Pure device reconciliation and profile precedence. No Android dependency so
 * identity collisions, renames, restarts and ordering are JVM-testable.
 *
 * Precedence (never applies a different device's profile by category alone):
 *  1. profile explicitly assigned to this exact device id,
 *  2. the user's customised profile for this device,
 *  3. the category profile the user chose,
 *  4. global settings.
 */
object OutputProfileResolver {

    /** Reconciles connected devices into persisted records, preserving user data. */
    fun reconcile(
        snapshot: OutputSnapshot,
        settings: OutputProfileSettings,
        nowMs: Long,
    ): OutputProfileSettings {
        if (!settings.autoDetect) return settings
        val records = settings.devices.toMutableList()
        val seen = settings.seenDeviceIds.toHashSet()
        for (state in snapshot.connected) {
            val id = state.device.deviceId
            val fingerprint = state.device.addressFingerprint
            val index = records.indexOfFirst { record ->
                record.id == id || (
                    fingerprint.length >= 8 &&
                        record.addressFingerprint == fingerprint &&
                        record.category == state.category &&
                        state.device.type.toString() == record.id.substringBefore('|')
                    )
            }
            if (index >= 0) {
                // Rename: keep the existing id, alias, assignment and favourite flag.
                val existing = records[index]
                val renamed = existing.name != state.device.displayName
                records[index] = existing.copy(
                    name = state.device.displayName,
                    addressFingerprint = fingerprint,
                    category = existing.categoryOverride ?: state.category,
                    lastSeenAtMs = if (renamed) nowMs else existing.lastSeenAtMs,
                )
            } else {
                records += DeviceRecord(
                    id = id,
                    name = state.device.displayName,
                    category = state.category,
                    addressFingerprint = fingerprint,
                    lastSeenAtMs = nowMs,
                )
            }
            seen += id
        }
        return settings.copy(
            devices = records.take(OutputProfileSettings.MAX_DEVICES),
            seenDeviceIds = seen.toList().take(OutputProfileSettings.MAX_DEVICES),
            lastDeviceId = snapshot.primary?.device?.deviceId ?: settings.lastDeviceId,
        )
    }

    /** Resolves which settings to apply to both DSP decks for [snapshot]. */
    fun resolve(
        snapshot: OutputSnapshot,
        settings: OutputProfileSettings,
        global: SoundIntelligenceSettings,
        approvedDeviceIds: Set<String> = emptySet(),
    ): ProfileResolution {
        if (!settings.autoDetect || !settings.autoSwitch) {
            return ProfileResolution(
                confidence = IdentityConfidence.UNKNOWN,
                applied = false,
                reason = if (!settings.autoDetect) "auto-detect off" else "auto-switch off",
                effectiveSettings = global,
            )
        }
        val output = snapshot.primary ?: return ProfileResolution(
            confidence = IdentityConfidence.UNKNOWN,
            applied = false,
            reason = "no connected output",
            effectiveSettings = global,
        )
        val deviceId = output.device.deviceId
        val record = settings.devices.firstOrNull { it.id == deviceId }
        val category = record?.categoryOverride ?: output.category
        val normalizedGlobal = global.normalized()

        // 1. Exact device assignment (user picked this profile for this hardware).
        val assigned = record?.assignedProfileId?.let { id ->
            settings.profiles.firstOrNull { it.id == id }
        }
        if (assigned != null) {
            return finish(
                settings, normalizedGlobal, record, output.category, assigned,
                IdentityConfidence.USER_ASSIGNED, "assigned to device", approvedDeviceIds,
            )
        }

        // 2. User-customised profile for this exact device (by id or address fingerprint).
        val deviceProfile = settings.profiles.firstOrNull { profile ->
            profile.userCustomised && (
                profile.id == "$deviceId|profile" ||
                    profile.name == record?.displayName && profile.category == category
                )
        }
        if (deviceProfile != null) {
            val confidence = if (output.device.productName.equals(record?.name, ignoreCase = true)) {
                IdentityConfidence.NAME_MATCH
            } else {
                IdentityConfidence.USER_ASSIGNED
            }
            return finish(
                settings, normalizedGlobal, record, output.category, deviceProfile,
                confidence, "customised for device", approvedDeviceIds,
            )
        }

        // 3. User-chosen category profile; only when a matching category record exists.
        val categoryProfileId = settings.categoryProfileIds[category.name]
        val categoryProfile = categoryProfileId?.let { id ->
            settings.profiles.firstOrNull { it.id == id && it.category == category }
        }
        if (categoryProfile != null) {
            return finish(
                settings, normalizedGlobal, record, output.category, categoryProfile,
                IdentityConfidence.CATEGORY_ONLY, "category profile", approvedDeviceIds,
            )
        }

        // 4. Restore last profile on reconnect only for the same exact device id.
        if (settings.restoreLastProfile &&
            settings.lastDeviceId == deviceId &&
            settings.lastProfileId != null
        ) {
            val last = settings.profiles.firstOrNull { it.id == settings.lastProfileId }
            if (last != null && (last.userCustomised || record?.assignedProfileId == last.id)) {
                return finish(
                    settings, normalizedGlobal, record, output.category, last,
                    IdentityConfidence.USER_ASSIGNED, "restored on reconnect", approvedDeviceIds,
                )
            }
        }

        return ProfileResolution(
            device = record,
            confidence = if (record == null) IdentityConfidence.UNKNOWN else IdentityConfidence.NAME_MATCH,
            applied = false,
            reason = "global settings",
            effectiveSettings = normalizedGlobal,
        )
    }

    private fun finish(
        settings: OutputProfileSettings,
        global: SoundIntelligenceSettings,
        record: DeviceRecord?,
        category: OutputCategory,
        profile: DeviceProfile,
        confidence: IdentityConfidence,
        reason: String,
        approvedDeviceIds: Set<String>,
    ): ProfileResolution {
        val firstTime = settings.askBeforeFirstApply &&
            record != null && record.id !in settings.approvedDeviceIds && record.id !in approvedDeviceIds
        val safeProfile = if (profile.category == category || confidence == IdentityConfidence.USER_ASSIGNED) {
            profile
        } else {
            null
        }
        return ProfileResolution(
            device = record,
            profile = safeProfile,
            confidence = confidence,
            askRequired = firstTime && safeProfile != null,
            applied = safeProfile != null && !firstTime,
            reason = reason,
            effectiveSettings = safeProfile?.settings?.normalized() ?: global,
        )
    }

    /** Applies a user-approved profile to one exact device, marking it seen. */
    fun approve(
        settings: OutputProfileSettings,
        deviceId: String,
        profileId: String,
        nowMs: Long = 0L,
    ): OutputProfileSettings = settings.copy(
        seenDeviceIds = (settings.seenDeviceIds + deviceId).distinct().take(OutputProfileSettings.MAX_DEVICES),
        approvedDeviceIds = (settings.approvedDeviceIds + deviceId).distinct().take(OutputProfileSettings.MAX_DEVICES),
        lastDeviceId = deviceId,
        lastProfileId = profileId,
        devices = settings.devices.map { record ->
            if (record.id == deviceId) {
                record.copy(assignedProfileId = profileId, lastSeenAtMs = nowMs)
            } else record
        },
    )
}
