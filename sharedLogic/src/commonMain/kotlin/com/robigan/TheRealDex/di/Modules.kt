package com.robigan.TheRealDex.di

import app.cash.sqldelight.db.SqlDriver
import com.robigan.TheRealDex.data.DexRepository
import com.robigan.TheRealDex.data.SampleData
import com.robigan.TheRealDex.data.SourceSync
import com.robigan.TheRealDex.db.DexDatabase
import com.robigan.TheRealDex.domain.DateProvider
import com.robigan.TheRealDex.domain.SystemDateProvider
import com.robigan.TheRealDex.presentation.AppViewModel
import com.robigan.TheRealDex.presentation.ContactEditorViewModel
import com.robigan.TheRealDex.presentation.GroupDetailViewModel
import com.robigan.TheRealDex.presentation.GroupsViewModel
import com.robigan.TheRealDex.presentation.LogInteractionViewModel
import com.robigan.TheRealDex.presentation.PeopleViewModel
import com.robigan.TheRealDex.presentation.ProfileViewModel
import com.robigan.TheRealDex.presentation.SmartViewViewModel
import com.robigan.TheRealDex.presentation.TodayViewModel
import org.koin.core.module.Module
import org.koin.dsl.bind
import org.koin.dsl.module
import org.koin.plugin.module.dsl.create
import org.koin.plugin.module.dsl.factory
import org.koin.plugin.module.dsl.single

/** Provides the SqlDriver for the platform. */
expect val platformModule: Module

fun buildDatabase(driver: SqlDriver): DexDatabase = DexDatabase(driver)

val dataModule = module {
    single { create(::buildDatabase) }
    single<SystemDateProvider>() bind DateProvider::class
    single<DexRepository>()
    single<SourceSync>()
    single<SampleData>()
}

/** View models are factories: each screen gets its own. Ids come from `parametersOf` (see [Dex]). */
val viewModelModule = module {
    factory<AppViewModel>()
    factory<TodayViewModel>()
    factory<PeopleViewModel>()
    factory<GroupsViewModel>()
    factory<ContactEditorViewModel>()
    factory<ProfileViewModel>()
    factory<LogInteractionViewModel>()
    factory<GroupDetailViewModel>()
    factory<SmartViewViewModel>()
}

val appModule = module {
    includes(platformModule, dataModule, viewModelModule)
}
