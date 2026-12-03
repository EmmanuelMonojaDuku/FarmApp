package com.example.ui.navigation

import com.example.data.model.FarmMemberEntity
import com.example.data.model.UserRole

/**
 * Role-based module visibility. Owners (FARMER) see everything except platform admin;
 * ADMIN sees platform-level modules; workers see only what their per-farm permissions allow.
 */
fun MainTab.isAllowedFor(role: UserRole?, worker: FarmMemberEntity?): Boolean = when (role) {
    null -> false
    UserRole.ADMIN -> this != MainTab.CROPS && this != MainTab.OPERATIONS &&
        this != MainTab.PLANNING && this != MainTab.PEOPLE
    UserRole.FARMER -> this != MainTab.ADMIN
    UserRole.FARM_WORKER -> when (this) {
        MainTab.OVERVIEW, MainTab.PLANNING, MainTab.NOTIFICATIONS, MainTab.SETTINGS -> true
        MainTab.LIVESTOCK -> worker?.canManagePoultry ?: true
        MainTab.OPERATIONS, MainTab.CROPS -> worker?.canRecordFeed ?: true
        MainTab.FINANCE, MainTab.REPORTS -> worker?.canViewFinance ?: false
        MainTab.INTELLIGENCE -> true
        MainTab.PEOPLE, MainTab.MARKETPLACE, MainTab.ENTERPRISES, MainTab.ADMIN -> false
    }
}

fun visibleModules(role: UserRole?, worker: FarmMemberEntity?): List<MainTab> =
    (MainTab.primary + if (role == UserRole.ADMIN) listOf(MainTab.ADMIN) else emptyList())
        .filter { it.isAllowedFor(role, worker) }
