package com.example.sharedexpenses.data.repository

import com.example.sharedexpenses.data.local.ActivityDao
import com.example.sharedexpenses.data.local.ActivityEntity
import com.example.sharedexpenses.data.local.RequestType
import com.example.sharedexpenses.data.local.UserDao
import com.example.sharedexpenses.data.local.UserEntity
import com.example.sharedexpenses.data.prefs.NotificationLevel
import com.example.sharedexpenses.data.prefs.PreferencesStore
import com.example.sharedexpenses.data.remote.FirestoreSync
import com.google.firebase.FirebaseException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.tasks.await

enum class AuthResult { OK, WRONG_LOGIN, EMAIL_TAKEN, INVALID_FIELDS, NO_CONNECTION }

/**
 * F01-F04: login with Firebase Authentication, profile in Room + Firestore.
 * The user id is the Firebase uid, so the same id is used in every group on every phone.
 */
class UserRepository(
    private val auth: FirebaseAuth,
    private val remote: FirestoreSync,
    private val userDao: UserDao,
    private val activityDao: ActivityDao,
    private val prefs: PreferencesStore,
    private val sync: SyncRepository,
    /** Removes everything stored on this phone (used at log out, so the next user starts clean). */
    private val clearLocalData: suspend () -> Unit,
) {
    /** Firebase remembers the login between app starts. null = logged out. */
    val currentUserId: Flow<String?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { trySend(it.currentUser?.uid) }
        auth.addAuthStateListener(listener) // called right away with the current state
        awaitClose { auth.removeAuthStateListener(listener) }
    }.distinctUntilChanged()

    val notificationLevel: Flow<NotificationLevel> = prefs.notificationLevel

    @OptIn(ExperimentalCoroutinesApi::class)
    val currentUser: Flow<UserEntity?> = currentUserId.flatMapLatest { id ->
        if (id == null) flowOf(null) else userDao.observe(id)
    }

    val activity: Flow<List<ActivityEntity>> = activityDao.observeAll()

    suspend fun logIn(email: String, password: String): AuthResult {
        return try {
            val user = auth.signInWithEmailAndPassword(email.trim(), password).await().user
                ?: return AuthResult.WRONG_LOGIN
            // Load the profile now, so the screens have a name to show right away.
            userDao.upsert(
                remote.fetchUser(user.uid)
                    ?: UserEntity(user.uid, email.trim().substringBefore('@'), email.trim(), "")
            )
            AuthResult.OK
        } catch (e: FirebaseAuthException) {
            AuthResult.WRONG_LOGIN // no such user / wrong password
        } catch (e: FirebaseException) {
            AuthResult.NO_CONNECTION
        }
    }

    suspend fun register(name: String, email: String, phone: String, password: String): AuthResult {
        return try {
            val uid = auth.createUserWithEmailAndPassword(email.trim(), password).await().user?.uid
                ?: return AuthResult.NO_CONNECTION
            userDao.upsert(UserEntity(uid, name.trim(), email.trim(), phone.trim()))
            // The profile reaches Firestore through the outbox, like every other change.
            sync.enqueue(RequestType.UPDATE_PROFILE, uid, name.trim())
            AuthResult.OK
        } catch (e: FirebaseAuthUserCollisionException) {
            AuthResult.EMAIL_TAKEN
        } catch (e: FirebaseAuthException) {
            AuthResult.INVALID_FIELDS // e.g. Firebase rejects the email or password format
        } catch (e: FirebaseException) {
            AuthResult.NO_CONNECTION
        }
    }

    /** The email is the Firebase login, so it is not changed here (F02 covers name and phone). */
    suspend fun updateProfile(name: String, phone: String) {
        val id = currentUserId.first() ?: return
        val user = userDao.get(id) ?: return
        userDao.upsert(user.copy(name = name.trim(), phone = phone.trim()))
        sync.enqueue(RequestType.UPDATE_PROFILE, id, name.trim())
    }

    suspend fun setNotificationLevel(level: NotificationLevel) = prefs.setNotificationLevel(level)

    suspend fun logOut() {
        auth.signOut()
        clearLocalData()
    }
}
