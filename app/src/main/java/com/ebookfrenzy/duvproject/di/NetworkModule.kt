package com.ebookfrenzy.duvproject.di

import com.ebookfrenzy.duvproject.BuildConfig
import com.ebookfrenzy.duvproject.data.remote.AuthApi
import com.ebookfrenzy.duvproject.data.remote.EntertainerApi
import com.ebookfrenzy.duvproject.data.remote.EventApi
import com.ebookfrenzy.duvproject.data.remote.HireApi
import com.ebookfrenzy.duvproject.data.remote.PaymentApi
import com.ebookfrenzy.duvproject.data.remote.ReviewApi
import com.ebookfrenzy.duvproject.data.remote.NotificationApi
import com.ebookfrenzy.duvproject.data.remote.AccountApi
import com.ebookfrenzy.duvproject.data.remote.AuctionApi
import com.ebookfrenzy.duvproject.data.remote.BiddingApi
import com.ebookfrenzy.duvproject.data.remote.GigApi
import com.ebookfrenzy.duvproject.data.remote.AuthInterceptor
import com.ebookfrenzy.duvproject.data.remote.TokenAuthenticator
import com.google.gson.Gson
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit
import javax.inject.Named
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {

    @Provides
    @Singleton
    fun provideGson(): Gson = Gson()

    /** Plain client: no auth headers or refresh logic. Used for the token refresh call itself. */
    @Provides
    @Singleton
    @Named("baseClient")
    fun provideBaseClient(): OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .apply {
            if (BuildConfig.DEBUG) {
                // BASIC = method, URL and status only, so passwords and tokens never reach logcat.
                addInterceptor(
                    HttpLoggingInterceptor().apply {
                        level = HttpLoggingInterceptor.Level.BASIC
                        redactHeader("Authorization")
                    },
                )
            }
        }
        .build()

    @Provides
    @Singleton
    fun provideAuthedClient(
        @Named("baseClient") base: OkHttpClient,
        authInterceptor: AuthInterceptor,
        authenticator: TokenAuthenticator,
    ): OkHttpClient = base.newBuilder()
        .addInterceptor(authInterceptor)
        .authenticator(authenticator)
        .build()

    @Provides
    @Singleton
    fun provideRetrofit(client: OkHttpClient, gson: Gson): Retrofit = Retrofit.Builder()
        .baseUrl(BuildConfig.API_BASE_URL)
        .client(client)
        .addConverterFactory(GsonConverterFactory.create(gson))
        .build()

    @Provides
    @Singleton
    fun provideAuthApi(retrofit: Retrofit): AuthApi = retrofit.create(AuthApi::class.java)

    @Provides
    @Singleton
    fun provideEntertainerApi(retrofit: Retrofit): EntertainerApi = retrofit.create(EntertainerApi::class.java)

    @Provides
    @Singleton
    fun provideEventApi(retrofit: Retrofit): EventApi = retrofit.create(EventApi::class.java)

    @Provides
    @Singleton
    fun provideHireApi(retrofit: Retrofit): HireApi = retrofit.create(HireApi::class.java)

    @Provides
    @Singleton
    fun providePaymentApi(retrofit: Retrofit): PaymentApi = retrofit.create(PaymentApi::class.java)

    @Provides
    @Singleton
    fun provideReviewApi(retrofit: Retrofit): ReviewApi = retrofit.create(ReviewApi::class.java)

    @Provides
    @Singleton
    fun provideNotificationApi(retrofit: Retrofit): NotificationApi = retrofit.create(NotificationApi::class.java)

    @Provides
    @Singleton
    fun provideAccountApi(retrofit: Retrofit): AccountApi = retrofit.create(AccountApi::class.java)

    @Provides
    @Singleton
    fun provideAuctionApi(retrofit: Retrofit): AuctionApi = retrofit.create(AuctionApi::class.java)

    @Provides
    @Singleton
    fun provideGigApi(retrofit: Retrofit): GigApi = retrofit.create(GigApi::class.java)

    @Provides
    @Singleton
    fun provideBiddingApi(retrofit: Retrofit): BiddingApi = retrofit.create(BiddingApi::class.java)

    @Provides
    @Singleton
    @Named(TokenAuthenticator.REFRESH_API)
    fun provideRefreshApi(@Named("baseClient") base: OkHttpClient, gson: Gson): AuthApi = Retrofit.Builder()
        .baseUrl(BuildConfig.API_BASE_URL)
        .client(base)
        .addConverterFactory(GsonConverterFactory.create(gson))
        .build()
        .create(AuthApi::class.java)
}
