package com.ebookfrenzy.duvproject.data.repository

import com.ebookfrenzy.duvproject.data.local.TokenStore
import com.ebookfrenzy.duvproject.data.remote.AccountApi
import com.ebookfrenzy.duvproject.data.remote.ApiResult
import com.ebookfrenzy.duvproject.data.remote.apiCall
import com.ebookfrenzy.duvproject.data.remote.dto.DeleteAccountBody
import com.ebookfrenzy.duvproject.data.remote.requireSuccess
import com.google.gson.Gson
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Settings > "Delete my account". On success this device is signed out too. */
interface AccountDeletionRepository {
    suspend fun deleteAccount(password: String): ApiResult<Unit>
}

class NetworkAccountDeletionRepository @Inject constructor(
    private val api: AccountApi,
    private val tokens: TokenStore,
    private val gson: Gson,
) : AccountDeletionRepository {

    override suspend fun deleteAccount(password: String): ApiResult<Unit> {
        val result = apiCall(gson) { api.deleteAccount(DeleteAccountBody(password)).requireSuccess() }
        if (result is ApiResult.Success) withContext(Dispatchers.IO) { tokens.clear() }
        return result
    }
}
