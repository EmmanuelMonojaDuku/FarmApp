package com.example.data.repository

import com.example.data.database.AuditLogDao
import com.example.data.database.FarmDao
import com.example.data.database.UserDao
import com.example.data.database.hashPassword
import com.example.security.PasswordHasher
import com.example.data.model.AuditLogEntity
import com.example.data.model.UserEntity
import com.example.data.model.UserRole
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.random.Random

class AuthRepository(
    private val userDao: UserDao,
    private val farmDao: FarmDao,
    private val auditLogDao: AuditLogDao? = null
) {
    private val _currentUser = MutableStateFlow<UserEntity?>(null)
    val currentUser: StateFlow<UserEntity?> = _currentUser.asStateFlow()

    // In-memory offline reset codes (email -> 6-digit code)
    private val pendingResetCodes = mutableMapOf<String, String>()

    fun getAllUsers(): Flow<List<UserEntity>> = userDao.getAllUsers()

    suspend fun login(email: String, password: String): Result<UserEntity> {
        val cleanEmail = email.trim().lowercase()
        val user = userDao.getUserByEmail(cleanEmail)
            ?: return Result.failure(Exception("No account found for $cleanEmail"))

        if (!user.isActive) {
            return Result.failure(Exception("This account has been deactivated by an administrator."))
        }

        val check = PasswordHasher.verify(password, user.passwordHash)
        if (check == PasswordHasher.Verification.NO_MATCH) {
            return Result.failure(Exception("Incorrect password. Please try again."))
        }
        // Accounts created with an older, weaker hash are upgraded the first time their owner signs in.
        val signedIn = if (check == PasswordHasher.Verification.MATCH_UPGRADE) {
            val upgraded = hashPassword(password)
            userDao.updatePasswordHash(user.id, upgraded)
            user.copy(passwordHash = upgraded)
        } else user

        _currentUser.value = signedIn
        auditLogDao?.insertLog(
            AuditLogEntity(
                farmId = signedIn.activeFarmId,
                userId = signedIn.id,
                actorName = signedIn.fullName,
                action = "USER_LOGIN",
                details = "${signedIn.role.name} signed in"
            )
        )
        return Result.success(signedIn)
    }

    suspend fun register(
        fullName: String,
        email: String,
        password: String,
        role: UserRole,
        phoneNumber: String
    ): Result<UserEntity> {
        val cleanEmail = email.trim().lowercase()
        if (fullName.isBlank()) {
            return Result.failure(Exception("Please enter your full name."))
        }
        if (cleanEmail.isBlank() || !cleanEmail.contains("@")) {
            return Result.failure(Exception("Please enter a valid email address."))
        }
        if (password.length < 6) {
            return Result.failure(Exception("Password must be at least 6 characters."))
        }
        if (userDao.getUserByEmail(cleanEmail) != null) {
            return Result.failure(Exception("An account with this email already exists."))
        }

        val newUser = UserEntity(
            fullName = fullName.trim(),
            email = cleanEmail,
            passwordHash = hashPassword(password),
            phoneNumber = phoneNumber.trim(),
            role = role,
            emailVerified = false
        )
        userDao.insertUser(newUser)
        _currentUser.value = newUser
        auditLogDao?.insertLog(
            AuditLogEntity(
                userId = newUser.id,
                actorName = newUser.fullName,
                action = "USER_REGISTERED",
                details = "Registered new ${role.name} account ($cleanEmail)"
            )
        )
        return Result.success(newUser)
    }

    suspend fun requestPasswordReset(email: String): Result<String> {
        val cleanEmail = email.trim().lowercase()
        val user = userDao.getUserByEmail(cleanEmail)
            ?: return Result.failure(Exception("No account registered with $cleanEmail"))

        val code = Random.nextInt(100000, 999999).toString()
        pendingResetCodes[cleanEmail] = code
        auditLogDao?.insertLog(
            AuditLogEntity(
                userId = user.id,
                actorName = user.fullName,
                action = "PASSWORD_RESET_REQUESTED",
                details = "Reset code generated for $cleanEmail"
            )
        )
        return Result.success(code)
    }

    suspend fun resetPassword(email: String, code: String, newPassword: String): Result<Unit> {
        val cleanEmail = email.trim().lowercase()
        val expected = pendingResetCodes[cleanEmail]
        if (expected == null || expected != code.trim()) {
            return Result.failure(Exception("Invalid or expired verification code."))
        }
        if (newPassword.length < 6) {
            return Result.failure(Exception("New password must be at least 6 characters."))
        }
        val user = userDao.getUserByEmail(cleanEmail)
            ?: return Result.failure(Exception("Account not found."))

        userDao.updatePasswordHash(user.id, hashPassword(newPassword))
        pendingResetCodes.remove(cleanEmail)
        auditLogDao?.insertLog(
            AuditLogEntity(
                userId = user.id,
                actorName = user.fullName,
                action = "PASSWORD_RESET_COMPLETED",
                details = "Password reset successfully"
            )
        )
        return Result.success(Unit)
    }

    suspend fun changePassword(userId: String, currentPass: String, newPass: String): Result<Unit> {
        val user = userDao.getUserById(userId)
            ?: return Result.failure(Exception("User not found."))
        if (PasswordHasher.verify(currentPass, user.passwordHash) == PasswordHasher.Verification.NO_MATCH) {
            return Result.failure(Exception("Current password is incorrect."))
        }
        if (newPass.length < 6) {
            return Result.failure(Exception("New password must be at least 6 characters."))
        }
        userDao.updatePasswordHash(user.id, hashPassword(newPass))
        _currentUser.value = user.copy(passwordHash = hashPassword(newPass), updatedAt = System.currentTimeMillis())
        auditLogDao?.insertLog(
            AuditLogEntity(
                farmId = user.activeFarmId,
                userId = user.id,
                actorName = user.fullName,
                action = "PASSWORD_CHANGED",
                details = "Updated account password"
            )
        )
        return Result.success(Unit)
    }

    suspend fun verifyEmail(userId: String): Result<Unit> {
        userDao.markEmailVerified(userId)
        val current = _currentUser.value
        if (current != null && current.id == userId) {
            _currentUser.value = current.copy(emailVerified = true, updatedAt = System.currentTimeMillis())
        }
        auditLogDao?.insertLog(
            AuditLogEntity(
                userId = userId,
                actorName = current?.fullName ?: "User",
                action = "EMAIL_VERIFIED",
                details = "Verified email address"
            )
        )
        return Result.success(Unit)
    }

    suspend fun toggleUserActive(user: UserEntity) {
        val updated = user.copy(isActive = !user.isActive, updatedAt = System.currentTimeMillis())
        userDao.updateUser(updated)
        auditLogDao?.insertLog(
            AuditLogEntity(
                userId = user.id,
                actorName = _currentUser.value?.fullName ?: "Admin",
                action = if (updated.isActive) "USER_ACTIVATED" else "USER_SUSPENDED",
                details = "Updated status for ${user.email}"
            )
        )
    }

    suspend fun quickDemoLogin(role: UserRole): UserEntity {
        val existing = userDao.getFirstUserByRole(role)
        if (existing != null) {
            _currentUser.value = existing
            return existing
        }

        val demoUser = when (role) {
            UserRole.FARMER -> UserEntity(
                id = "user_demo_farmer",
                fullName = "Mukasa Daniel",
                email = "mukasa@shambahub.ug",
                passwordHash = hashPassword("demo1234"),
                phoneNumber = "+256 701 445 890",
                role = UserRole.FARMER,
                activeFarmId = "farm_wakiso_sunrise",
                emailVerified = true
            )
            UserRole.FARM_WORKER -> UserEntity(
                id = "user_demo_worker",
                fullName = "Kato Joseph",
                email = "kato@shambahub.ug",
                passwordHash = hashPassword("demo1234"),
                phoneNumber = "+256 772 318 220",
                role = UserRole.FARM_WORKER,
                activeFarmId = "farm_wakiso_sunrise",
                emailVerified = true
            )
            UserRole.ADMIN -> UserEntity(
                id = "user_demo_admin",
                fullName = "Nakato Sarah",
                email = "nakato@shambahub.ug",
                passwordHash = hashPassword("demo1234"),
                phoneNumber = "+256 752 908 112",
                role = UserRole.ADMIN,
                activeFarmId = "farm_wakiso_sunrise",
                emailVerified = true
            )
        }
        userDao.insertUser(demoUser)
        _currentUser.value = demoUser
        return demoUser
    }

    suspend fun updateUserActiveFarm(userId: String, farmId: String) {
        userDao.updateActiveFarm(userId, farmId)
        _currentUser.value = _currentUser.value?.let {
            if (it.id == userId) it.copy(activeFarmId = farmId) else it
        }
    }

    suspend fun signInWithGoogleUser(
        firebaseUid: String,
        email: String,
        displayName: String
    ): UserEntity {
        val cleanEmail = email.trim().lowercase().ifBlank { "$firebaseUid@google.shambahub.ug" }
        val existingByEmail = userDao.getUserByEmail(cleanEmail)
        val existingById = existingByEmail ?: userDao.getUserById(firebaseUid)
        if (existingById != null) {
            val verified = if (!existingById.emailVerified) {
                userDao.markEmailVerified(existingById.id)
                existingById.copy(emailVerified = true, updatedAt = System.currentTimeMillis())
            } else existingById
            _currentUser.value = verified
            auditLogDao?.insertLog(
                AuditLogEntity(
                    farmId = verified.activeFarmId,
                    userId = verified.id,
                    actorName = verified.fullName,
                    action = "GOOGLE_SIGN_IN",
                    details = "Signed in via Google (${verified.email})"
                )
            )
            return verified
        }

        val resolvedName = displayName.trim().ifBlank { cleanEmail.substringBefore("@").replaceFirstChar { it.uppercase() } }
        val newUser = UserEntity(
            id = firebaseUid,
            fullName = resolvedName,
            email = cleanEmail,
            passwordHash = PasswordHasher.unusablePassword(),
            phoneNumber = "",
            role = UserRole.FARMER,
            activeFarmId = null,
            emailVerified = true
        )
        userDao.insertUser(newUser)
        _currentUser.value = newUser
        auditLogDao?.insertLog(
            AuditLogEntity(
                userId = newUser.id,
                actorName = newUser.fullName,
                action = "GOOGLE_ACCOUNT_CREATED",
                details = "Created ShambaHub farmer profile via Google ($cleanEmail)"
            )
        )
        return newUser
    }

    fun logout() {
        _currentUser.value = null
    }
}
