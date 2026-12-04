package com.example.cloud

import android.content.Context
import com.example.R
import com.example.data.model.FarmEntity
import com.example.security.FarmRole
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

/** A person on a shared farm. [roleLabel] is a [FarmRole.label], or "Owner". */
data class SharedMember(val uid: String, val email: String, val name: String, val roleLabel: String, val switches: Map<String, Boolean>) {
    val isOwner get() = roleLabel == SharedFarmDocs.OWNER
}
data class SharedInvite(val farmId: String, val email: String, val roleLabel: String, val farmName: String = "")
data class SharedFarmInfo(val id: String, val name: String, val ownerUid: String, val currency: String)

/**
 * The exact documents the Firestore rules accept (`firestore.rules`, "Shared farms"). Kept free of Firebase types so the
 * shape can be unit-tested against the rules file: if the two drift apart, a test fails.
 */
object SharedFarmDocs {
    const val OWNER = "Owner"
    val SWITCHES = listOf("canManagePoultry", "canRecordFeed", "canRecordHealth", "canRecordMortality", "canRecordEggs", "canViewFinance", "canManageSettings")
    val MEMBER_KEYS = listOf("uid", "email", "name", "roleLabel", "addedBy", "createdAt", "updatedAt") + SWITCHES
    val INVITE_KEYS = listOf("email", "roleLabel", "invitedBy", "createdAt") + SWITCHES
    val FARM_KEYS = listOf("name", "ownerUid", "currency", "createdAt", "updatedAt")
    val AUDIT_KEYS = listOf("actorUid", "actorName", "action", "details", "createdAt")

    /** Invitation ids are the lower-cased email, which is what the rules compare to the signed-in account. */
    fun normalizeEmail(raw: String): String = raw.trim().lowercase()
    fun isValidEmail(email: String) = Regex("^[^\\s@/]+@[^\\s@/]+\\.[^\\s@/]{2,}$").matches(email) && email.length in 5..200

    fun switchesFor(role: FarmRole): Map<String, Boolean> {
        val m = role.applyTo(com.example.data.model.FarmMemberEntity(farmId = "", userId = "", memberName = "", memberEmail = ""))
        return mapOf(
            "canManagePoultry" to m.canManagePoultry, "canRecordFeed" to m.canRecordFeed, "canRecordHealth" to m.canRecordHealth,
            "canRecordMortality" to m.canRecordMortality, "canRecordEggs" to m.canRecordEggs, "canViewFinance" to m.canViewFinance,
            "canManageSettings" to m.canManageSettings
        )
    }

    fun farm(name: String, ownerUid: String, currency: String): Map<String, Any> =
        mapOf("name" to name.trim().take(100), "ownerUid" to ownerUid, "currency" to currency, "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp())

    fun ownerMember(uid: String, email: String, name: String): Map<String, Any> =
        mapOf("uid" to uid, "email" to email, "name" to name.take(100), "roleLabel" to OWNER, "addedBy" to uid,
            "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp()) + SWITCHES.associateWith { true }

    fun invite(email: String, role: FarmRole, invitedBy: String): Map<String, Any> =
        mapOf("email" to email, "roleLabel" to role.label, "invitedBy" to invitedBy, "createdAt" to FieldValue.serverTimestamp()) + switchesFor(role)

    fun acceptedMember(uid: String, email: String, name: String, inv: SharedInvite, addedBy: String, switches: Map<String, Boolean>): Map<String, Any> =
        mapOf("uid" to uid, "email" to email, "name" to name.take(100), "roleLabel" to inv.roleLabel, "addedBy" to addedBy,
            "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp()) + switches

    fun audit(actorUid: String, actorName: String, action: String, details: String): Map<String, Any> =
        mapOf("actorUid" to actorUid, "actorName" to actorName.take(100), "action" to action.take(60), "details" to details.take(500), "createdAt" to FieldValue.serverTimestamp())
}

/**
 * Shared-farm membership on Cloud Firestore. Security does not depend on this class: the rules decide who may read or
 * change anything. Everything here needs a real (non-anonymous) sign-in.
 */
class SharedFarmRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(FirebaseFirestore.getInstance(context.applicationContext.getString(R.string.firestore_database_id)))

    private fun me() = auth.currentUser?.takeUnless { it.isAnonymous } ?: error("Sign in with Google to share a farm.")
    private fun farms() = db.collection("sharedFarms")
    private fun members(farmId: String) = farms().document(farmId).collection("members")
    private fun invites(farmId: String) = farms().document(farmId).collection("invites")

    /** Publishes [farm] as a shared farm owned by the signed-in user. Safe to call once per farm id. */
    suspend fun shareFarm(farm: FarmEntity) {
        val u = me()
        val batch = db.batch()
        batch.set(farms().document(farm.id), SharedFarmDocs.farm(farm.name, u.uid, farm.currency))
        batch.set(members(farm.id).document(u.uid), SharedFarmDocs.ownerMember(u.uid, u.email.orEmpty().lowercase(), u.displayName.orEmpty()))
        batch.commit().await()
        audit(farm.id, "FARM_SHARED", farm.name)
    }

    suspend fun getFarm(farmId: String): SharedFarmInfo? = farms().document(farmId).get().await().takeIf { it.exists() }?.let {
        SharedFarmInfo(it.id, it.getString("name").orEmpty(), it.getString("ownerUid").orEmpty(), it.getString("currency").orEmpty())
    }

    suspend fun listMembers(farmId: String): List<SharedMember> =
        members(farmId).get().await().documents.map(::member).sortedWith(compareByDescending<SharedMember> { it.isOwner }.thenBy { it.name.lowercase() })

    suspend fun listInvites(farmId: String): List<SharedInvite> =
        invites(farmId).get().await().documents.map { SharedInvite(farmId, it.getString("email").orEmpty(), it.getString("roleLabel").orEmpty()) }

    suspend fun invite(farmId: String, rawEmail: String, role: FarmRole) {
        val email = SharedFarmDocs.normalizeEmail(rawEmail)
        require(SharedFarmDocs.isValidEmail(email)) { "Enter a valid email address." }
        invites(farmId).document(email).set(SharedFarmDocs.invite(email, role, me().uid)).await()
        audit(farmId, "MEMBER_INVITED", "$email as ${role.label}")
    }

    suspend fun withdrawInvite(farmId: String, email: String) {
        invites(farmId).document(email).delete().await()
        audit(farmId, "INVITE_WITHDRAWN", email)
    }

    suspend fun changeRole(farmId: String, target: SharedMember, role: FarmRole) {
        members(farmId).document(target.uid).update(mapOf("roleLabel" to role.label, "updatedAt" to FieldValue.serverTimestamp()) + SharedFarmDocs.switchesFor(role)).await()
        audit(farmId, "ROLE_CHANGED", "${target.email}: ${target.roleLabel} -> ${role.label}")
    }

    suspend fun remove(farmId: String, target: SharedMember) {
        audit(farmId, "MEMBER_REMOVED", target.email) // written first: after removal the actor is still a member, so this succeeds either way
        members(farmId).document(target.uid).delete().await()
    }

    suspend fun leave(farmId: String) {
        val u = me()
        audit(farmId, "MEMBER_LEFT", u.email.orEmpty())
        members(farmId).document(u.uid).delete().await()
    }

    /** Invitations addressed to the signed-in, verified email, across all farms. */
    suspend fun myInvitations(): List<SharedInvite> {
        val email = me().email?.lowercase() ?: return emptyList()
        return db.collectionGroup("invites").whereEqualTo("email", email).get().await().documents.mapNotNull { d ->
            val farmId = d.reference.parent.parent?.id ?: return@mapNotNull null
            SharedInvite(farmId, email, d.getString("roleLabel").orEmpty())
        }
    }

    /** Joins the farm with exactly the role and switches the owner granted; the invitation is consumed in the same batch. */
    suspend fun accept(inv: SharedInvite) {
        val u = me()
        val email = u.email!!.lowercase()
        val granted = invites(inv.farmId).document(email).get().await()
        val switches = SharedFarmDocs.SWITCHES.associateWith { granted.getBoolean(it) == true }
        val batch = db.batch()
        batch.set(members(inv.farmId).document(u.uid), SharedFarmDocs.acceptedMember(u.uid, email, u.displayName.orEmpty(), inv, granted.getString("invitedBy").orEmpty(), switches))
        batch.delete(invites(inv.farmId).document(email))
        batch.commit().await()
        audit(inv.farmId, "MEMBER_JOINED", "$email as ${inv.roleLabel}")
    }

    /** My memberships, newest information from the farm documents themselves. */
    suspend fun myFarms(): List<SharedFarmInfo> {
        val uid = me().uid
        return db.collectionGroup("members").whereEqualTo("uid", uid).get().await().documents
            .mapNotNull { it.reference.parent.parent?.id }.distinct().mapNotNull { runCatching { getFarm(it) }.getOrNull() }
    }

    /** Append-only, server-timestamped, attributed to the signed-in uid by the rules. Failure never blocks the action. */
    suspend fun audit(farmId: String, action: String, details: String) {
        val u = auth.currentUser ?: return
        runCatching { farms().document(farmId).collection("auditLog").add(SharedFarmDocs.audit(u.uid, u.displayName.orEmpty(), action, details)).await() }
    }

    private fun member(d: DocumentSnapshot) = SharedMember(
        d.id, d.getString("email").orEmpty(), d.getString("name").orEmpty(), d.getString("roleLabel").orEmpty(),
        SharedFarmDocs.SWITCHES.associateWith { d.getBoolean(it) == true }
    )
}
