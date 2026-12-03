package com.ebookfrenzy.duvproject.di

import com.ebookfrenzy.duvproject.data.repository.AuthRepository
import com.ebookfrenzy.duvproject.data.repository.LocalOnBoardingRepository
import com.ebookfrenzy.duvproject.data.repository.NetworkAuthRepository
import com.ebookfrenzy.duvproject.data.repository.EntertainerSetupRepository
import com.ebookfrenzy.duvproject.data.repository.NetworkEntertainerSetupRepository
import com.ebookfrenzy.duvproject.data.repository.EventRepository
import com.ebookfrenzy.duvproject.data.repository.NetworkEventRepository
import com.ebookfrenzy.duvproject.data.repository.HireRepository
import com.ebookfrenzy.duvproject.data.repository.NetworkHireRepository
import com.ebookfrenzy.duvproject.data.repository.NetworkPaymentRepository
import com.ebookfrenzy.duvproject.data.repository.PaymentRepository
import com.ebookfrenzy.duvproject.data.repository.NetworkReviewRepository
import com.ebookfrenzy.duvproject.data.repository.ReviewRepository
import com.ebookfrenzy.duvproject.data.repository.NetworkNotificationRepository
import com.ebookfrenzy.duvproject.data.repository.NotificationRepository
import com.ebookfrenzy.duvproject.data.repository.AccountDeletionRepository
import com.ebookfrenzy.duvproject.data.repository.AccountRepository
import com.ebookfrenzy.duvproject.data.repository.NetworkAccountDeletionRepository
import com.ebookfrenzy.duvproject.data.repository.AccountSwitchRepository
import com.ebookfrenzy.duvproject.data.repository.NetworkAccountSwitchRepository
import com.ebookfrenzy.duvproject.data.repository.NetworkAccountRepository
import com.ebookfrenzy.duvproject.data.repository.PublicEventRepository
import com.ebookfrenzy.duvproject.data.repository.AuctionRepository
import com.ebookfrenzy.duvproject.data.repository.MyReviewsRepository
import com.ebookfrenzy.duvproject.data.repository.NetworkMyReviewsRepository
import com.ebookfrenzy.duvproject.data.repository.BiddingRepository
import com.ebookfrenzy.duvproject.data.repository.NetworkBiddingRepository
import com.ebookfrenzy.duvproject.data.repository.GigRepository
import com.ebookfrenzy.duvproject.data.repository.NetworkGigRepository
import com.ebookfrenzy.duvproject.data.repository.NetworkAuctionRepository
import com.ebookfrenzy.duvproject.data.repository.NetworkPublicEventRepository
import com.ebookfrenzy.duvproject.data.repository.OnBoardingRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/** Tells Hilt which implementation to use for each repository interface. */
@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindOnBoardingRepository(impl: LocalOnBoardingRepository): OnBoardingRepository

    @Binds
    @Singleton
    abstract fun bindAuthRepository(impl: NetworkAuthRepository): AuthRepository

    @Binds
    @Singleton
    abstract fun bindEntertainerSetupRepository(impl: NetworkEntertainerSetupRepository): EntertainerSetupRepository

    @Binds
    @Singleton
    abstract fun bindEventRepository(impl: NetworkEventRepository): EventRepository

    @Binds
    @Singleton
    abstract fun bindHireRepository(impl: NetworkHireRepository): HireRepository

    @Binds
    @Singleton
    abstract fun bindPaymentRepository(impl: NetworkPaymentRepository): PaymentRepository

    @Binds
    @Singleton
    abstract fun bindReviewRepository(impl: NetworkReviewRepository): ReviewRepository

    @Binds
    @Singleton
    abstract fun bindNotificationRepository(impl: NetworkNotificationRepository): NotificationRepository

    @Binds
    @Singleton
    abstract fun bindAccountRepository(impl: NetworkAccountRepository): AccountRepository

    @Binds
    @Singleton
    abstract fun bindPublicEventRepository(impl: NetworkPublicEventRepository): PublicEventRepository

    @Binds
    @Singleton
    abstract fun bindAuctionRepository(impl: NetworkAuctionRepository): AuctionRepository

    @Binds
    @Singleton
    abstract fun bindAccountSwitchRepository(impl: NetworkAccountSwitchRepository): AccountSwitchRepository

    @Binds
    @Singleton
    abstract fun bindAccountDeletionRepository(impl: NetworkAccountDeletionRepository): AccountDeletionRepository

    @Binds
    @Singleton
    abstract fun bindGigRepository(impl: NetworkGigRepository): GigRepository

    @Binds
    @Singleton
    abstract fun bindBiddingRepository(impl: NetworkBiddingRepository): BiddingRepository

    @Binds
    @Singleton
    abstract fun bindMyReviewsRepository(impl: NetworkMyReviewsRepository): MyReviewsRepository
}
