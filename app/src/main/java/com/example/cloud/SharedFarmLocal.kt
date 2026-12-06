package com.example.cloud

import com.example.data.database.SyncDao
import com.example.data.model.FarmEntity
import com.example.data.model.FarmMemberEntity
import com.example.data.model.FarmType
import com.example.data.model.SharedFarmLinkEntity
import com.example.security.FarmRole

/**
 * The on-device side of a shared farm: which local farms are shared, and the member's local copy of a farm they joined.
 * The local copy is what lets every existing screen work unchanged; the cloud rules remain the authority on access.
 */
class SharedFarmLocal(private val dao: SyncDao) {

    /** Owner: from now on this farm's records sync to the shared farm. */
    suspend fun markShared(farmId: String, ownerUid: String, localUserId: String) =
        dao.upsertSharedLink(SharedFarmLinkEntity(farmId = farmId, ownerUid = ownerUid, isOwner = true, localUserId = localUserId))

    /** Member: create (or refresh) the local copy of the farm and the member's switches, then link it. */
    suspend fun join(info: SharedFarmInfo, me: SharedMember, localUserId: String) {
        if (dao.getFarmById(info.id) == null) {
            dao.upsertFarm(
                FarmEntity(
                    id = info.id, ownerUserId = "shared:" + info.ownerUid, name = info.name, location = "", district = "-",
                    farmType = FarmType.MIXED, currency = info.currency
                )
            )
        }
        applyMembership(info.id, localUserId, me)
        dao.upsertSharedLink(SharedFarmLinkEntity(farmId = info.id, ownerUid = info.ownerUid, isOwner = false, localUserId = localUserId))
    }

    /** Applies the role and switches granted in the cloud to the member's local row. */
    suspend fun applyMembership(farmId: String, localUserId: String, me: SharedMember) {
        val existing = dao.getFarmMember(farmId, localUserId)
        val base = existing ?: FarmMemberEntity(farmId = farmId, userId = localUserId, memberName = me.name, memberEmail = me.email)
        val s = me.switches
        dao.upsertFarmMember(
            base.copy(
                memberName = me.name.ifBlank { base.memberName }, memberEmail = me.email, roleLabel = me.roleLabel,
                canManagePoultry = s["canManagePoultry"] == true, canRecordFeed = s["canRecordFeed"] == true,
                canRecordHealth = s["canRecordHealth"] == true, canRecordMortality = s["canRecordMortality"] == true,
                canRecordEggs = s["canRecordEggs"] == true, canViewFinance = s["canViewFinance"] == true,
                canManageSettings = s["canManageSettings"] == true, updatedAt = System.currentTimeMillis()
            )
        )
    }

    /** The member left or was removed: forget the shared copy, including every record that came with it. */
    suspend fun forget(farmId: String) {
        dao.deleteQueueForFarm(farmId)
        dao.deleteFarmCascade(farmId)
        dao.deleteSharedLink(farmId)
    }

    @Suppress("unused") val roles = FarmRole.assignable
}
