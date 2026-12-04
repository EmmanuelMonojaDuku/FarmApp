package com.example.security

import com.example.data.model.FarmMemberEntity

/**
 * The farm-level roles a member can hold. Each role is a preset of the per-member permission switches already stored on
 * [FarmMemberEntity], so no schema change is needed and an owner can still fine-tune any switch afterwards.
 *
 * Platform Administrator is a separate app-level role (`UserRole.ADMIN`); Farm Owner is `UserRole.FARMER`.
 * Limits of the current switches: they gate whole modules (livestock, operations/crops, finance/reports, settings).
 * A "Viewer" therefore sees only the overview, planning and notifications; finer read-only access to individual
 * modules needs a view/edit split that arrives with the full permission model.
 */
enum class FarmRole(
    val label: String,
    private val livestock: Boolean, private val feed: Boolean, private val health: Boolean,
    private val mortality: Boolean, private val eggs: Boolean, private val finance: Boolean, private val settings: Boolean
) {
    MANAGER("Farm Manager", true, true, true, true, true, true, false),
    SUPERVISOR("Supervisor", true, true, true, true, true, false, false),
    WORKER("Farm Worker", true, true, false, true, true, false, false),
    ACCOUNTANT("Accountant", false, false, false, false, false, true, false),
    VETERINARIAN("Veterinary Professional", true, true, true, true, false, false, false),
    AGRONOMIST("Agronomist", false, true, false, false, false, false, false),
    VIEWER("Viewer", false, false, false, false, false, false, false);

    fun applyTo(m: FarmMemberEntity): FarmMemberEntity = m.copy(
        roleLabel = label, canManagePoultry = livestock, canRecordFeed = feed, canRecordHealth = health,
        canRecordMortality = mortality, canRecordEggs = eggs, canViewFinance = finance, canManageSettings = settings
    )

    companion object {
        val assignable: List<FarmRole> = entries
        fun fromLabel(label: String): FarmRole? = entries.firstOrNull { it.label.equals(label.trim(), ignoreCase = true) }
    }
}
