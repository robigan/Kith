package com.robigan.TheRealDex

import app.cash.sqldelight.db.SqlDriver
import com.robigan.TheRealDex.data.DexRepository
import com.robigan.TheRealDex.data.SampleData
import com.robigan.TheRealDex.di.appModule
import com.robigan.TheRealDex.presentation.AppViewModel
import com.robigan.TheRealDex.presentation.ContactEditorViewModel
import com.robigan.TheRealDex.presentation.GroupDetailViewModel
import com.robigan.TheRealDex.presentation.GroupsViewModel
import com.robigan.TheRealDex.presentation.LogInteractionViewModel
import com.robigan.TheRealDex.presentation.PeopleViewModel
import com.robigan.TheRealDex.presentation.ProfileViewModel
import com.robigan.TheRealDex.presentation.SmartViewViewModel
import com.robigan.TheRealDex.presentation.TodayViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.koin.core.parameter.parametersOf
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotSame
import kotlin.test.assertSame

/** Resolves every screen model the way `Dex` does, through the real modules, with an in-memory database. */
class KoinGraphTest {
    @Test
    fun everyScreenModelResolvesWithItsParameters() = runTest {
        Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
        val koin = koinApplication {
            modules(appModule, module { single<SqlDriver> { testDriver() } })
        }.koin
        val repo = koin.get<DexRepository>()
        assertSame(repo, koin.get<DexRepository>())
        koin.get<SampleData>().load()
        koin.get<AppViewModel>().start()

        val snapshot = repo.snapshot().first()
        val priya = snapshot.people.first { it.contact.name == "Priya Nair" }.contact
        val group = snapshot.groups.first()
        val view = snapshot.smartViews.first()

        val profile = koin.get<ProfileViewModel> { parametersOf(priya.id) }
        assertEquals("Priya Nair", profile.state.first { it.name.isNotEmpty() }.name)

        val log = koin.get<LogInteractionViewModel> { parametersOf(listOf(priya.id), null) }
        assertEquals(listOf("Priya Nair"), log.state.first { it.participants.isNotEmpty() }.participants.map { it.name })

        val groupDetail = koin.get<GroupDetailViewModel> { parametersOf(group.id) }
        assertEquals(group.name, groupDetail.state.first { it.name.isNotEmpty() }.name)

        val smartView = koin.get<SmartViewViewModel> { parametersOf(view.id) }
        assertEquals(view.name, smartView.state.first { it.name.isNotEmpty() }.name)

        val today = koin.get<TodayViewModel>()
        assertNotSame(today, koin.get<TodayViewModel>())
        listOf(
            profile, log, groupDetail, smartView, today,
            koin.get<PeopleViewModel>(), koin.get<GroupsViewModel>(), koin.get<ContactEditorViewModel>(),
        ).forEach { it.clear() }
        koin.close()
        Dispatchers.resetMain()
    }
}
