package com.ebookfrenzy.duvproject.data.repository

import com.ebookfrenzy.duvproject.data.local.TokenStore
import com.ebookfrenzy.duvproject.data.remote.ApiResult
import com.ebookfrenzy.duvproject.data.remote.AuthApi
import com.ebookfrenzy.duvproject.data.remote.apiCall
import com.google.gson.Gson
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The drawer's "Switch to Entertainer Account" / "Switch to User Account". Every account can use the user side;
 * the entertainer side needs the entertainer role, which a user gets the first time they switch.
 */
interface AccountSwitchRepository {
    val hasEntertainerRole: Boolean
    fun switchToUser()
    /** Adds the entertainer role first if the account doesn't have it yet. */
    suspend fun switchToEntertainer(): ApiResult<Unit>
}

class NetworkAccountSwitchRepository @Inject constructor(
    private val api: AuthApi,
    private val tokens: TokenStore,
    private val gson: Gson,
) : AccountSwitchRepository {

    override val hasEntertainerRole: Boolean get() = tokens.isEntertainer

    override fun switchToUser() = tokens.showSide(entertainer = false)

    override suspend fun switchToEntertainer(): ApiResult<Unit> {
        if (!tokens.isEntertainer) {
            when (val result = apiCall(gson) { api.becomeEntertainer() }) {
                is ApiResult.Failure -> return result
                is ApiResult.Success -> withContext(Dispatchers.IO) { tokens.save(result.data) }
            }
        }
        tokens.showSide(entertainer = true)
        return ApiResult.Success(Unit)
    }
}
