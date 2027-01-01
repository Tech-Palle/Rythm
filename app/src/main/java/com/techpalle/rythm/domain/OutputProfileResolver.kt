package com.techpalle.rythm.domain

/**
 * Pure device reconciliation and profile precedence. No Android dependency so
 * identity collisions, renames, restarts and ordering are JVM-testable.
 *
 * Precedence:
 *  1. profile assigned to this exact device,
 *  2. profile assigned to the output category (for example all Bluetooth),
 *  3. global settings.
 */
object OutputProfileResolver {

    /** Bluetooth categories share the "All Bluetooth" assignment. */
    fun isBluetoothCategory(category: OutputCategory): Boolean =
        category == OutputCategory.BLUETOOTH_A2DP || category == OutputCategory.BLUETOOTH_LE_AUDIO

    /** Reconciles connected devices into persisted records, preserving user data. */
    fun reconcile(
        snapshot: OutputSnapshot,
        settings: OutputProfileSettings,
        nowMs: Long,
    ): OutputProfileSettings {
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
        if (!settings.autoSwitch) {
            return ProfileResolution(
                confidence = IdentityConfidence.UNKNOWN,
                match = ProfileMatch.GLOBAL,
                applied = false,
                reason = "auto_switch_off",
                effectiveSettings = global,
            )
        }
        val output = snapshot.primary ?: return ProfileResolution(
            confidence = IdentityConfidence.UNKNOWN,
            match = ProfileMatch.NONE,
            applied = false,
            reason = "no_connected_output",
            effectiveSettings = global,
        )
        val deviceId = output.device.deviceId
        val record = settings.devices.firstOrNull { it.id == deviceId }
        val category = record?.categoryOverride ?: output.category
        val normalizedGlobal = global.normalized()

        // 1. Exact device assignment.
        val assigned = record?.assignedProfileId?.let { id ->
            settings.profiles.firstOrNull { it.id == id }
        }
        if (assigned != null) {
            return finish(
                settings, normalizedGlobal, record, assigned,
                ProfileMatch.EXACT_DEVICE, IdentityConfidence.USER_ASSIGNED,
                "exact_device", approvedDeviceIds,
            )
        }

        // 2. Category assignment (Bluetooth A2DP and LE Audio share All Bluetooth).
        val categoryProfileId = categoryProfileIdFor(settings, category)
        val categoryProfile = categoryProfileId?.let { id ->
            settings.profiles.firstOrNull { it.id == id }
        }
        if (categoryProfile != null) {
            return finish(
                settings, normalizedGlobal, record, categoryProfile,
                ProfileMatch.CATEGORY, IdentityConfidence.CATEGORY_ONLY,
                "category", approvedDeviceIds,
            )
        }

        // 3. Global settings.
        return ProfileResolution(
            device = record,
            match = ProfileMatch.GLOBAL,
            confidence = IdentityConfidence.UNKNOWN,
            applied = false,
            reason = "global",
            effectiveSettings = normalizedGlobal,
        )
    }

    /** Returns the assigned category profile id, checking both Bluetooth keys. */
    fun categoryProfileIdFor(
        settings: OutputProfileSettings,
        category: OutputCategory,
    ): String? {
        settings.categoryProfileIds[category.name]?.let { return it }
        if (isBluetoothCategory(category)) {
            val alt = if (category == OutputCategory.BLUETOOTH_A2DP) {
                OutputCategory.BLUETOOTH_LE_AUDIO
            } else {
                OutputCategory.BLUETOOTH_A2DP
            }
            settings.categoryProfileIds[alt.name]?.let { return it }
        }
        return null
    }

    private fun finish(
        settings: OutputProfileSettings,
        global: SoundIntelligenceSettings,
        record: DeviceRecord?,
        profile: DeviceProfile,
        match: ProfileMatch,
        confidence: IdentityConfidence,
        reason: String,
        approvedDeviceIds: Set<String>,
    ): ProfileResolution {
        val firstTime = settings.askBeforeFirstApply &&
            record != null &&
            record.id !in settings.approvedDeviceIds &&
            record.id !in approvedDeviceIds
        // Never apply a profile before the user answers the first-time prompt.
        return ProfileResolution(
            device = record,
            profile = profile,
            match = match,
            confidence = confidence,
            askRequired = firstTime,
            applied = !firstTime,
            reason = reason,
            effectiveSettings = if (firstTime) global else profile.settings.normalized(),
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
                record.copy(assignedProfileId = record.assignedProfileId ?: profileId, lastSeenAtMs = nowMs)
            } else record
        },
    )
}
