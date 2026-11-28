package com.ebookfrenzy.duvproject.data.local

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.ebookfrenzy.duvproject.data.remote.dto.AuthResponse
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/** Keeps the login session (tokens + who is logged in), encrypted with a key held in the Android Keystore. */
@Singleton
class TokenStore @Inject constructor(@ApplicationContext context: Context) {

    private val prefs: SharedPreferences = EncryptedSharedPreferences.create(
        context,
        FILE_NAME,
        MasterKey.Builder(context).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(),
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
    )

    val accessToken: String? get() = prefs.getString(KEY_ACCESS, null)
    val refreshToken: String? get() = prefs.getString(KEY_REFRESH, null)
    val isLoggedIn: Boolean get() = refreshToken != null

    /** True when the logged-in account has the Entertainer role. */
    val isEntertainer: Boolean get() = prefs.getBoolean(KEY_ENTERTAINER, false)

    /**
     * Which side of the app the person last chose (drawer "Switch to …"): the entertainer screens or the user
     * screens. Until they switch, it follows the role. Kept apart from [save] so a token refresh never flips it.
     */
    val showsEntertainerSide: Boolean get() = prefs.getBoolean(KEY_ENTERTAINER_SIDE, isEntertainer) && isEntertainer

    @Synchronized
    fun showSide(entertainer: Boolean) = prefs.edit { putBoolean(KEY_ENTERTAINER_SIDE, entertainer) }

    /** The signed-in user's first name, for greetings ("Hello, Ada"). */
    val firstName: String? get() = prefs.getString(KEY_FIRST_NAME, null)

    /** "Ada Obi", for the drawer header; null before the name is known. */
    val fullName: String? get() = listOfNotNull(firstName, prefs.getString(KEY_LAST_NAME, null))
        .filter { it.isNotBlank() }.joinToString(" ").ifBlank { null }

    @Synchronized
    fun save(auth: AuthResponse) = prefs.edit {
        putString(KEY_ACCESS, auth.accessToken)
        putString(KEY_REFRESH, auth.refreshToken)
        putBoolean(KEY_ENTERTAINER, ROLE_ENTERTAINER in auth.user.roles)
        putString(KEY_FIRST_NAME, auth.user.firstName)
        putString(KEY_LAST_NAME, auth.user.lastName)
    }

    /** After Edit Profile, so greetings and the drawer use the new name. */
    @Synchronized
    fun saveName(firstName: String, lastName: String) = prefs.edit {
        putString(KEY_FIRST_NAME, firstName)
        putString(KEY_LAST_NAME, lastName)
    }

    @Synchronized
    fun clear() = prefs.edit { clear() }

    private companion object {
        const val FILE_NAME = "duv_session"
        const val KEY_ACCESS = "access_token"
        const val KEY_REFRESH = "refresh_token"
        const val KEY_ENTERTAINER = "is_entertainer"
        const val KEY_FIRST_NAME = "first_name"
        const val KEY_LAST_NAME = "last_name"
        const val KEY_ENTERTAINER_SIDE = "entertainer_side"
        const val ROLE_ENTERTAINER = "ENTERTAINER"
    }
}
