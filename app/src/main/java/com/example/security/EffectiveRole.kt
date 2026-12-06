package com.example.security

import com.example.data.model.FarmEntity
import com.example.data.model.UserEntity
import com.example.data.model.UserRole

/**
 * The user as seen on [farm]. An account-level owner (FARMER) looking at a farm they do not own, i.e. the local copy of a
 * shared farm, is treated as a farm worker, so the role the farm's owner granted decides what they can see and do.
 * Administrators and existing workers are unchanged.
 */
fun effectiveUserOnFarm(user: UserEntity?, farm: FarmEntity?): UserEntity? =
    if (user != null && farm != null && user.role == UserRole.FARMER && farm.ownerUserId != user.id) user.copy(role = UserRole.FARM_WORKER) else user
